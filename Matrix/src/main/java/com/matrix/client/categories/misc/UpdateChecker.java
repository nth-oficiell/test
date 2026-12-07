package com.matrix.client.categories.misc;

import ai.auth.Module;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.ModuleConfigAutosave;
import com.matrix.client.config.StartupGuard;
import com.matrix.client.config.UpdateBackup;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.utils.IconsPngType;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import net.fabricmc.loader.api.FabricLoader;

public class UpdateChecker extends Module {
   private static final String UPDATE_URL = "https://raw.githubusercontent.com/nth-oficiell/test/refs/heads/vibe/vortex-394c92/Matrix/update.json";
   private static final long MIN_JAR_BYTES = 1000000L;
   private static final HttpClient HTTP_CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8L)).build();
   private final BooleanSetting toastSetting;
   private final BooleanSetting autoInstall;
   private final ButtonBase checkNowButton;
   private final ButtonBase restoreSettingsButton;
   private final ButtonBase rollbackButton;
   private volatile boolean checking = false;
   private volatile boolean latestVersionLoaded = false;
   private volatile String latestVersion = null;
   private volatile String latestJarUrl = null;
   private volatile long latestJarBytes = 0L;
   private volatile String latestMinecraft = null;
   private volatile boolean latestVersionWasNew = false;
   private volatile boolean latestVersionWasNewNotified = false;
   private volatile boolean latestVersionWasInstalled = false;

   public UpdateChecker() {
      super("UpdateChecker", IconsPngType.MISC);
      this.toastSetting = new BooleanSetting("Toast", "Show a notification when a new version is found", true);
      this.autoInstall = new BooleanSetting("Auto Install", "Download the new version and remove the old jar", true);
      this.checkNowButton = new ButtonBase("Check Now", "Look for a newer Matrix release now", "Check", this::checkForUpdate);
      this.restoreSettingsButton = new ButtonBase(
         "Restore Settings",
         "Copy the newest settings backup back over the config (restart to apply)",
         "Restore",
         this::restoreSettingsBackup
      );
      this.rollbackButton = new ButtonBase(
         "Rollback Jar",
         "Put the previous Matrix jar back in mods; it loads on the next launch and Auto Install is turned off",
         "Rollback",
         this::rollbackJar
      );
      this.rollbackButton.getSupplier(() -> {
         Path previous = UpdateBackup.newestJarBackup(getCurrentVersion());
         return previous == null ? "None" : "To " + UpdateBackup.versionOf(previous);
      });
      this.addSettings(
         new ConfigSetting[]{this.toastSetting, this.autoInstall, this.checkNowButton, this.restoreSettingsButton, this.rollbackButton}
      );
      cleanupStaleUpdateFiles();
   }

   @Override
   protected void onEnable() {
      this.checkForUpdate();
   }

   @Override
   public void onConfigLoaded() {
      this.checkForUpdate();
   }

   public void checkForUpdate() {
      if (this.checking) {
         return;
      }

      this.checking = true;
      Thread checkThread = new Thread(this::runCheck, "Matrix-UpdateChecker");
      checkThread.setDaemon(true);
      checkThread.start();
   }

   private void runCheck() {
      try {
         JsonObject json = this.fetchManifest();
         if (json == null) {
            return;
         }

         // A manifest listing several builds is read per Minecraft version: a 26.3 client must not
         // install the 1.21.11 jar, and a version that is only announced is not installable at all.
         JsonObject build = this.selectBuild(json);
         if (build == null) {
            this.handleFailure("No Matrix build for Minecraft " + getGameVersion() + " yet");
            return;
         }

         String status = build.has("status") ? build.get("status").getAsString() : "ready";
         if (!"ready".equals(status)) {
            this.handleFailure("Matrix for Minecraft " + getGameVersion() + " is still porting");
            return;
         }

         String version = build.has("version") ? build.get("version").getAsString() : "";
         String jarUrl = build.has("jar") ? build.get("jar").getAsString() : "";
         String expectedSha256 = build.has("sha256") ? build.get("sha256").getAsString() : "";
         long expectedBytes = build.has("size") && build.get("size").isJsonPrimitive() ? build.get("size").getAsLong() : 0L;
         String manifestMinecraft = build.has("minecraft") ? build.get("minecraft").getAsString().trim() : "";
         if (version.isBlank()) {
            return;
         }

         // A manifest without a checksum cannot vouch for what it would install, so it is not installed.
         if (expectedSha256.isBlank()) {
            this.handleFailure("Update manifest has no checksum");
            return;
         }

         // The file name carries the game version: a jar named for another Minecraft version is not
         // installed here even when the manifest labels its entry with this one.
         if (!manifestMinecraft.isBlank()) {
            String expectedJarName = "matrix-client-" + version + "-mc" + manifestMinecraft + ".jar";
            String actualJarName = jarUrl.substring(jarUrl.lastIndexOf('/') + 1);
            if (!actualJarName.equals(expectedJarName)) {
               this.handleFailure(
                  "Update file " + actualJarName + " does not match Matrix " + version + " for Minecraft " + manifestMinecraft
               );
               return;
            }
         }

         if (!version.equals(this.latestVersion)) {
            this.latestVersionWasNewNotified = false;
            this.latestVersionWasInstalled = false;
         }

         this.latestVersion = version;
         this.latestJarUrl = jarUrl;
         this.latestJarBytes = expectedBytes;
         this.latestMinecraft = manifestMinecraft;
         // Only a strictly newer version is an update: a manifest rolled back to an older build
         // must not replace a newer local jar.
         this.latestVersionWasNew = UpdatePolicy.isNewer(version, getCurrentVersion());
         this.latestVersionLoaded = true;

         if (this.latestVersionWasNew && !this.latestVersionWasInstalled && this.autoInstall.isEnabled() && !jarUrl.isBlank()) {
            if (!this.manifestFitsThisGame()) {
               // A jar built for another Minecraft version would only break the launch.
               this.latestVersionWasNew = false;
               this.handleFailure("Update " + version + " targets Minecraft " + this.latestMinecraft + " \u2014 you run " + getGameVersion());
            } else {
               this.installUpdate(jarUrl, version, expectedSha256, expectedBytes);
            }
         }
      } finally {
         this.checking = false;
      }
   }

   /** The entry for the running Minecraft version, or the legacy flat manifest when it has no list. */
   private JsonObject selectBuild(JsonObject manifest) {
      if (!manifest.has("builds") || !manifest.get("builds").isJsonArray()) {
         return manifest;
      }

      String running = getGameVersion();
      for (JsonElement element : manifest.getAsJsonArray("builds")) {
         if (!element.isJsonObject()) {
            continue;
         }

         JsonObject candidate = element.getAsJsonObject();
         String target = candidate.has("minecraft") ? candidate.get("minecraft").getAsString().trim() : "";
         if (target.equals(running)) {
            return candidate;
         }
      }

      return null;
   }

   /** One retry, so a single dropped connection does not hide an update for the whole session. */
   private JsonObject fetchManifest() {
      for (int attempt = 1; attempt <= 2; attempt++) {
         try {
            HttpRequest request = HttpRequest.newBuilder(URI.create(UPDATE_URL))
               .timeout(Duration.ofSeconds(8L))
               .header("Cache-Control", "no-cache")
               .GET()
               .build();
            HttpResponse<String> response = HTTP_CLIENT.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
               throw new IOException("HTTP " + response.statusCode());
            }

            return JsonParser.parseString(response.body()).getAsJsonObject();
         } catch (Exception e) {
            System.err.println("[UpdateChecker] manifest check " + attempt + "/2 failed: " + e.getMessage());
            if (attempt == 1) {
               try {
                  Thread.sleep(750L);
               } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  return null;
               }
            }
         }
      }

      return null;
   }

   private void installUpdate(String jarUrl, String version, String expectedSha256, long expectedBytes) {
      Path tempFile = null;

      try {
         Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
         Files.createDirectories(modsDir);
         Path target = modsDir.resolve("Matrix-" + UpdatePolicy.sanitizeVersion(version) + ".jar");
         tempFile = modsDir.resolve("Matrix-" + UpdatePolicy.sanitizeVersion(version) + ".jar.update");
         HttpRequest request = HttpRequest.newBuilder(URI.create(jarUrl))
            .timeout(Duration.ofSeconds(120L))
            .header("Cache-Control", "no-cache")
            .GET()
            .build();
         HttpResponse<Path> response = HTTP_CLIENT
            .send(
               request,
               HttpResponse.BodyHandlers
                  .ofFile(tempFile, StandardOpenOption.CREATE, StandardOpenOption.TRUNCATE_EXISTING, StandardOpenOption.WRITE)
            );
         if (response.statusCode() != 200 || !Files.isRegularFile(tempFile) || Files.size(tempFile) < MIN_JAR_BYTES || !UpdatePolicy.hasZipMagic(tempFile)) {
            Files.deleteIfExists(tempFile);
            this.handleFailure("Update download failed (HTTP " + response.statusCode() + ")");
            return;
         }

         if (expectedBytes > 0 && Files.size(tempFile) != expectedBytes) {
            long actual = Files.size(tempFile);
            Files.deleteIfExists(tempFile);
            this.handleFailure("Update download has the wrong size (" + actual + " bytes, expected " + expectedBytes + ")");
            return;
         }

         if (!UpdatePolicy.sha256Matches(tempFile, expectedSha256)) {
            Files.deleteIfExists(tempFile);
            this.handleFailure("Update download is corrupt (checksum mismatch)");
            return;
         }

         if (target.equals(currentModOrigin())) {
            Files.deleteIfExists(tempFile);
            this.latestVersionWasInstalled = true;
            this.latestVersionWasNewNotified = true;
            if (this.toastSetting.isEnabled()) {
               DisabledEnabled.getInstance()
                  .handleDisabledEnabled("Update Installed", "Matrix " + version + " is ready \u2014 restart the game", true);
            }
         } else {
            // Keep a way back before the jar that is running gets replaced.
            boolean settingsSaved = this.backupBeforeInstall();
            if (this.removeOldModJar()) {
               Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
               this.latestVersionWasInstalled = true;
               this.latestVersionWasNewNotified = true;
               if (this.toastSetting.isEnabled()) {
                  DisabledEnabled.getInstance()
                     .handleDisabledEnabled(
                        "Update Installed",
                        "Matrix " + version + " is ready \u2014 restart the game" + (settingsSaved ? " (settings and jar backed up)" : ""),
                        true
                     );
               }
            } else {
               Files.deleteIfExists(tempFile);
               this.handleFailure("Close the game, then it will update on the next launch");
            }
         }
      } catch (Exception e) {
         System.err.println("[UpdateChecker] " + e.getMessage());
         if (tempFile != null) {
            try {
               Files.deleteIfExists(tempFile);
            } catch (Exception ignore) {
            }
         }

         this.handleFailure("Update could not be installed");
      }
   }

   private boolean removeOldModJar() {
      Path oldJar = currentModOrigin();
      if (oldJar == null || !Files.isRegularFile(oldJar) || oldJar.getFileName() == null || !oldJar.getFileName().toString().endsWith(".jar")) {
         return true;
      }

      try {
         Files.deleteIfExists(oldJar);
         return true;
      } catch (Exception deleteFailed) {
         try {
            Files.move(oldJar, oldJar.resolveSibling(oldJar.getFileName() + ".matrixold"), StandardCopyOption.REPLACE_EXISTING);
            return true;
         } catch (Exception renameFailed) {
            System.err.println("[UpdateChecker] old jar " + oldJar.getFileName() + " is still in use, update will retry after restart");
            return false;
         }
      }
   }

   private static Path currentModOrigin() {
      try {
         return FabricLoader.getInstance().getModContainer("matrixclient").map(mod -> (Path)mod.getOrigin()).orElse(null);
      } catch (Throwable e) {
         return null;
      }
   }

   private static void cleanupStaleUpdateFiles() {
      try {
         Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
         if (!Files.isDirectory(modsDir)) {
            return;
         }

         try (DirectoryStream<Path> stream = Files.newDirectoryStream(modsDir, "*.{matrixold,update}")) {
            for (Path staleFile : stream) {
               try {
                  Files.deleteIfExists(staleFile);
               } catch (Exception ignore) {
               }
            }
         }
      } catch (Throwable e) {
      }
   }

   /** Flushes the config, then snapshots the settings and keeps the jar about to be replaced. */
   private boolean backupBeforeInstall() {
      try {
         ModuleConfigAutosave.saveNow();
      } catch (Throwable ignored) {
      }

      boolean settingsSaved = UpdateBackup.snapshotSettings(getCurrentVersion()) != null;
      UpdateBackup.retainJar(currentModOrigin(), getCurrentVersion());
      return settingsSaved;
   }

   private void restoreSettingsBackup() {
      try {
         int files = UpdateBackup.restoreLatestSettings();
         if (files <= 0) {
            this.handleFailure("No settings backup to restore");
            return;
         }

         this.handleSuccess("Settings Restored", files + " file(s) copied back \u2014 restart the game to apply them");
      } catch (Exception e) {
         System.err.println("[UpdateChecker] settings restore failed: " + e.getMessage());
         this.handleFailure("Settings restore failed");
      }
   }

   private void rollbackJar() {
      Path previous = UpdateBackup.newestJarBackup(getCurrentVersion());
      if (previous == null) {
         this.handleFailure("No previous jar to roll back to");
         return;
      }

      Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
      Path target = modsDir.resolve("Matrix-" + UpdateBackup.versionOf(previous) + ".jar");
      if (target.equals(currentModOrigin())) {
         this.handleSuccess("Rollback", "Matrix " + UpdateBackup.versionOf(previous) + " is already the loaded jar");
         return;
      }

      if (this.prepareRollback(previous)) {
         this.handleSuccess(
            "Rollback Ready",
            "Matrix " + UpdateBackup.versionOf(previous) + " will load on the next launch \u2014 Auto Install is off"
         );
      } else {
         this.handleFailure("Close the game, then it will roll back on the next launch");
      }
   }

   /** Puts the previous jar back in mods and turns Auto Install off; false when mods/ is locked. */
   private boolean prepareRollback(Path previous) {
      Path modsDir = FabricLoader.getInstance().getGameDir().resolve("mods");
      Path target = modsDir.resolve("Matrix-" + UpdateBackup.versionOf(previous) + ".jar");
      try {
         Files.createDirectories(modsDir);
         Files.copy(previous, target, StandardCopyOption.REPLACE_EXISTING);
         if (!this.removeOldModJar()) {
            Files.deleteIfExists(target);
            return false;
         }

         // Auto Install would immediately put the newer jar back, so the choice is made explicit.
         this.autoInstall.handle(false);
         return true;
      } catch (Exception e) {
         System.err.println("[UpdateChecker] rollback failed: " + e.getMessage());
         try {
            Files.deleteIfExists(target);
         } catch (Exception ignore) {
         }

         return false;
      }
   }

   /** Called once a start has proven itself: undoes a start that never got there. */
   public void recoverFromFailedStart() {
      if (!StartupGuard.lastStartFailed() || !getCurrentVersion().equals(StartupGuard.failedStartVersion())) {
         return;
      }

      Path previous = UpdateBackup.newestJarBackup(getCurrentVersion());
      if (previous == null) {
         this.handleFailure("Matrix " + getCurrentVersion() + " did not start last time, and no previous jar is available");
         return;
      }

      if (this.prepareRollback(previous)) {
         this.handleFailure(
            "Matrix "
               + getCurrentVersion()
               + " did not start last time \u2014 "
               + UpdateBackup.versionOf(previous)
               + " is back in mods, restart the game"
         );
      } else {
         this.handleFailure("Matrix " + getCurrentVersion() + " did not start last time, but mods/ is locked");
      }
   }

   /** A manifest that names another Minecraft version is not installable here. */
   private boolean manifestFitsThisGame() {
      String manifest = this.latestMinecraft;
      String running = getGameVersion();
      return manifest == null || manifest.isBlank() || "?".equals(running) || manifest.equals(running);
   }

   private void handleSuccess(String title, String text) {
      if (this.toastSetting.isEnabled()) {
         DisabledEnabled.getInstance().handleDisabledEnabled(title, text, true);
      }
   }

   private void handleFailure(String toastText) {
      if (this.toastSetting.isEnabled()) {
         DisabledEnabled.getInstance().handleDisabledEnabled("Updater", toastText, false);
      }
   }

   public static String getGameVersion() {
      try {
         return FabricLoader.getInstance()
            .getModContainer("minecraft")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
            .orElse("?");
      } catch (Throwable e) {
         return "?";
      }
   }

   public static String getCurrentVersion() {
      try {
         return FabricLoader.getInstance()
            .getModContainer("matrixclient")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
            .orElse("?");
      } catch (Throwable e) {
         return "?";
      }
   }

   public boolean isUpdateAvailable() {
      return this.latestVersionLoaded && this.latestVersionWasNew;
   }

   public String getLatestVersion() {
      return this.latestVersion;
   }

   public void notifyIfUpdateAvailable() {
      if (
         this.isEnabled()
            && this.toastSetting.isEnabled()
            && this.isUpdateAvailable()
            && !this.latestVersionWasNewNotified
            && !this.latestVersionWasInstalled
      ) {
         this.latestVersionWasNewNotified = true;
         DisabledEnabled.getInstance()
            .handleDisabledEnabled("Update Available", "Matrix " + this.latestVersion + " is out \u2014 you are on " + getCurrentVersion(), true);
      }
   }
}

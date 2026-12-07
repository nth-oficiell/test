package com.matrix.client.config;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Remembers that a start began, so the next launch can tell that the previous one never got far
 * enough to be healthy. A jar that crashes during bootstrap writes nothing here either (the mixin
 * stage runs before this code), but a client that dies after init, a frozen loading screen or a
 * hard crash while joining is caught: the state stays on "starting" and the updater offers the
 * previous jar.
 *
 * <pre>config/matrixclient/update/startup.txt  version=2.1.26 / phase=starting|ok / attempts=N</pre>
 */
public final class StartupGuard {
   private static final String DIRECTORY = "update";
   private static final String FILE_NAME = "startup.txt";
   private static final String STARTING = "starting";
   private static final String OK = "ok";
   private static final int HEALTHY_TICKS = 60;

   private static boolean previousStartFailed;
   private static String previousStartVersion;
   private static String currentVersion = "?";
   private static int ticks;
   private static boolean confirmed;

   private StartupGuard() {
   }

   /** Called first thing at client init: reads the previous attempt, then claims this one. */
   public static void recordStart(String version) {
      currentVersion = version == null || version.isBlank() ? "?" : version.trim();
      Map<String, String> state = read();
      previousStartFailed = STARTING.equals(state.get("phase"));
      previousStartVersion = state.get("version");
      int attempts = 1;
      if (currentVersion.equals(previousStartVersion)) {
         attempts = parseAttempts(state.get("attempts")) + 1;
      }

      ticks = 0;
      confirmed = false;
      write(currentVersion, STARTING, attempts);
   }

   /** The client ran long enough (or stopped cleanly): this start counts as good. */
   public static void markHealthy() {
      if (confirmed) {
         return;
      }

      confirmed = true;
      write(currentVersion, OK, 0);
   }

   /** Called every client tick; returns true once, when this start becomes healthy. */
   public static boolean tick() {
      if (confirmed) {
         return false;
      }

      if (++ticks < HEALTHY_TICKS) {
         return false;
      }

      markHealthy();
      return true;
   }

   /** True when the previous start of this version began but never reported itself healthy. */
   public static boolean lastStartFailed() {
      return previousStartFailed;
   }

   public static String failedStartVersion() {
      return previousStartVersion;
   }

   private static Path stateFile() {
      try {
         return FabricLoader.getInstance().getConfigDir().resolve("matrixclient").resolve(DIRECTORY).resolve(FILE_NAME);
      } catch (Throwable e) {
         return Path.of(System.getProperty("user.dir"), "config", "matrixclient", DIRECTORY, FILE_NAME);
      }
   }

   private static Map<String, String> read() {
      Map<String, String> values = new HashMap<>();
      Path file = stateFile();
      try {
         if (!Files.isRegularFile(file)) {
            return values;
         }

         for (String line : Files.readAllLines(file)) {
            int separator = line.indexOf('=');
            if (separator > 0) {
               values.put(line.substring(0, separator).trim(), line.substring(separator + 1).trim());
            }
         }
      } catch (Exception ignore) {
      }

      return values;
   }

   private static void write(String version, String phase, int attempts) {
      Path file = stateFile();
      try {
         Files.createDirectories(file.getParent());
         Files.writeString(file, "version=" + version + "\nphase=" + phase + "\nattempts=" + attempts + "\n");
      } catch (Exception ignore) {
      }
   }

   private static int parseAttempts(String text) {
      try {
         return text == null ? 0 : Integer.parseInt(text.trim());
      } catch (Exception e) {
         return 0;
      }
   }
}

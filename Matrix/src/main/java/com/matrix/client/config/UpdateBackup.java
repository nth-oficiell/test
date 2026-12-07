package com.matrix.client.config;

import java.io.IOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * What a self-update leaves behind so it can be undone: a snapshot of the settings folder taken just
 * before the jar is replaced, and the jar that was replaced. Plain file plumbing (no Minecraft
 * classes), so the layout can be exercised offline.
 *
 * <pre>
 * config/matrixclient/backups/20261207-161500-2.1.24/...   settings snapshots (newest 5 kept)
 * config/matrixclient/jar-backup/matrix-client-2.1.24.jar   replaced jars (newest 2 kept)
 * </pre>
 */
public final class UpdateBackup {
   public static final String BACKUPS_DIR = "backups";
   public static final String JAR_DIR = "jar-backup";
   private static final String JAR_PREFIX = "matrix-client-";
   private static final String JAR_SUFFIX = ".jar";
   private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");
   /** Only folders this class created count as a snapshot: {@code 20261207-161500-2.1.24}. */
   private static final Pattern SNAPSHOT_NAME = Pattern.compile("\\d{8}-\\d{6}-.+");
   private static final int MAX_SETTINGS_SNAPSHOTS = 5;
   private static final int MAX_JARS = 2;

   private UpdateBackup() {
   }

   public static Path configRoot() {
      try {
         return FabricLoader.getInstance().getConfigDir().resolve("matrixclient");
      } catch (Throwable e) {
         return Path.of(System.getProperty("user.dir"), "config", "matrixclient");
      }
   }

   public static Path backupsRoot() {
      return configRoot().resolve(BACKUPS_DIR);
   }

   public static Path jarDir() {
      return configRoot().resolve(JAR_DIR);
   }

   /** Copies the settings folder (never its own backups) and returns the new snapshot, or null. */
   public static Path snapshotSettings(String label) {
      Path root = configRoot();
      if (!Files.isDirectory(root)) {
         return null;
      }

      Path target = backupsRoot().resolve(STAMP.format(LocalDateTime.now()) + "-" + sanitize(label));
      try {
         copyTree(root, target);
         pruneDirectories(backupsRoot(), MAX_SETTINGS_SNAPSHOTS);
         return target;
      } catch (Exception e) {
         System.err.println("[UpdateBackup] settings snapshot failed: " + e.getMessage());
         deleteTree(target);
         return null;
      }
   }

   /** Newest first. */
   public static List<Path> settingsSnapshots() {
      List<Path> snapshots = new ArrayList<>();
      Path root = backupsRoot();
      if (!Files.isDirectory(root)) {
         return snapshots;
      }

      try (Stream<Path> stream = Files.list(root)) {
         stream.filter(Files::isDirectory).filter(UpdateBackup::isSnapshot).forEach(snapshots::add);
      } catch (Exception e) {
         return snapshots;
      }

      snapshots.sort(Comparator.comparing((Path path) -> path.getFileName().toString()).reversed());
      return snapshots;
   }

   public static Path latestSettingsSnapshot() {
      List<Path> snapshots = settingsSnapshots();
      return snapshots.isEmpty() ? null : snapshots.get(0);
   }

   /** Copies the newest snapshot back over the live config; returns how many files were written. */
   public static int restoreLatestSettings() throws IOException {
      Path snapshot = latestSettingsSnapshot();
      if (snapshot == null) {
         return 0;
      }

      Path root = configRoot();
      int[] written = {0};
      Files.walkFileTree(snapshot, new SimpleFileVisitor<>() {
         @Override
         public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
            if (attributes.isRegularFile()) {
               Path destination = root.resolve(snapshot.relativize(file).toString());
               Files.createDirectories(destination.getParent());
               Files.copy(file, destination, StandardCopyOption.REPLACE_EXISTING);
               written[0]++;
            }

            return FileVisitResult.CONTINUE;
         }

         @Override
         public FileVisitResult visitFileFailed(Path file, IOException error) {
            return FileVisitResult.CONTINUE;
         }
      });
      return written[0];
   }

   /** Keeps a copy of the jar an update is about to replace; returns where it landed, or null. */
   public static Path retainJar(Path jar, String version) {
      if (jar == null || !Files.isRegularFile(jar)) {
         return null;
      }

      try {
         Files.createDirectories(jarDir());
         Path target = jarDir().resolve(JAR_PREFIX + sanitize(version) + JAR_SUFFIX);
         if (Files.isRegularFile(target) && Files.size(target) == Files.size(jar)) {
            return target;
         }

         Files.copy(jar, target, StandardCopyOption.REPLACE_EXISTING);
         pruneJars();
         return target;
      } catch (Exception e) {
         System.err.println("[UpdateBackup] jar backup failed: " + e.getMessage());
         return null;
      }
   }

   /** Newest first, only real backups of a replaced jar. */
   public static List<Path> jarBackups() {
      List<Path> jars = new ArrayList<>();
      Path root = jarDir();
      if (!Files.isDirectory(root)) {
         return jars;
      }

      try (Stream<Path> stream = Files.list(root)) {
         stream.filter(Files::isRegularFile)
            .filter(path -> path.getFileName().toString().startsWith(JAR_PREFIX) && path.getFileName().toString().endsWith(JAR_SUFFIX))
            .forEach(jars::add);
      } catch (Exception e) {
         return jars;
      }

      jars.sort(Comparator.comparing(UpdateBackup::lastModified).reversed());
      return jars;
   }

   /** Newest backup whose version is not {@code current}; null when there is nothing to undo. */
   public static Path newestJarBackup(String currentVersion) {
      String current = sanitize(currentVersion);
      for (Path jar : jarBackups()) {
         if (!versionOf(jar).equals(current)) {
            return jar;
         }
      }

      return null;
   }

   public static String versionOf(Path jar) {
      String name = jar.getFileName() == null ? "" : jar.getFileName().toString();
      String trimmed = name.startsWith(JAR_PREFIX) ? name.substring(JAR_PREFIX.length()) : name;
      return trimmed.endsWith(JAR_SUFFIX) ? trimmed.substring(0, trimmed.length() - JAR_SUFFIX.length()) : trimmed;
   }

   private static boolean isSnapshot(Path directory) {
      return directory.getFileName() != null && SNAPSHOT_NAME.matcher(directory.getFileName().toString()).matches();
   }

   private static long lastModified(Path path) {
      try {
         return Files.getLastModifiedTime(path).toMillis();
      } catch (Exception e) {
         return 0L;
      }
   }

   private static void copyTree(Path source, Path target) throws IOException {
      Files.createDirectories(target);
      Files.walkFileTree(source, new SimpleFileVisitor<>() {
         @Override
         public FileVisitResult preVisitDirectory(Path directory, BasicFileAttributes attributes) throws IOException {
            if (directory.equals(source)) {
               return FileVisitResult.CONTINUE;
            }

            String name = directory.getFileName() == null ? "" : directory.getFileName().toString();
            if (name.equals(BACKUPS_DIR) || name.equals(JAR_DIR)) {
               return FileVisitResult.SKIP_SUBTREE;
            }

            Files.createDirectories(target.resolve(source.relativize(directory).toString()));
            return FileVisitResult.CONTINUE;
         }

         @Override
         public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
            if (attributes.isRegularFile()) {
               Path destination = target.resolve(source.relativize(file).toString());
               Files.createDirectories(destination.getParent());
               Files.copy(file, destination, StandardCopyOption.REPLACE_EXISTING);
            }

            return FileVisitResult.CONTINUE;
         }

         @Override
         public FileVisitResult visitFileFailed(Path file, IOException error) {
            return FileVisitResult.CONTINUE;
         }
      });
   }

   private static void pruneDirectories(Path root, int keep) {
      List<Path> entries = new ArrayList<>();
      try (Stream<Path> stream = Files.list(root)) {
         stream.filter(Files::isDirectory).filter(UpdateBackup::isSnapshot).forEach(entries::add);
      } catch (Exception e) {
         return;
      }

      entries.sort(Comparator.comparing((Path path) -> path.getFileName().toString()).reversed());
      for (int index = keep; index < entries.size(); index++) {
         deleteTree(entries.get(index));
      }
   }

   private static void pruneJars() {
      List<Path> jars = jarBackups();
      for (int index = MAX_JARS; index < jars.size(); index++) {
         deleteTree(jars.get(index));
      }
   }

   private static void deleteTree(Path path) {
      try {
         if (!Files.exists(path)) {
            return;
         }

         Files.walkFileTree(path, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
               Files.deleteIfExists(file);
               return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path directory, IOException error) throws IOException {
               Files.deleteIfExists(directory);
               return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFileFailed(Path file, IOException error) {
               return FileVisitResult.CONTINUE;
            }
         });
      } catch (Exception ignore) {
      }
   }

   private static String sanitize(String value) {
      String text = value == null ? "" : value.trim();
      StringBuilder builder = new StringBuilder(text.length());
      for (int index = 0; index < text.length(); index++) {
         char character = text.charAt(index);
         boolean allowed = character >= 'a' && character <= 'z'
            || character >= 'A' && character <= 'Z'
            || character >= '0' && character <= '9'
            || character == '.' || character == '_' || character == '-';
         builder.append(allowed ? character : '-');
      }

      return builder.length() == 0 ? "unknown" : builder.toString();
   }
}

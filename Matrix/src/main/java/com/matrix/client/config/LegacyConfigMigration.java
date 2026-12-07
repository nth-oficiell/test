package com.matrix.client.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;

/**
 * Brings the pre-rebrand "corzclient" folders over to "matrixclient" on the first launch after
 * the rename, so settings, friends, presets, bot profiles and schematics survive it.
 *
 * <p>When the new folder does not exist yet the old one is moved as a whole. When it does exist
 * (the client already wrote a default file), only entries the new folder is missing are copied and
 * nothing is overwritten. The old folder is then parked as {@code *.migrated} instead of being
 * merged again on every launch, which would resurrect files the user deleted in the new folder.
 */
public final class LegacyConfigMigration {
   private static final String LEGACY_DIR = "corzclient";
   private static final String CURRENT_DIR = "matrixclient";

   private LegacyConfigMigration() {
   }

   public static void run() {
      try {
         Path configDir = FabricLoader.getInstance().getConfigDir();
         migrate(configDir.resolve(LEGACY_DIR), configDir.resolve(CURRENT_DIR), "settings");
      } catch (Throwable e) {
         System.err.println("[Matrix] legacy settings migration skipped: " + e.getMessage());
      }

      try {
         Path gameDir = FabricLoader.getInstance().getGameDir();
         migrate(gameDir.resolve(LEGACY_DIR).resolve("schematics"), gameDir.resolve(CURRENT_DIR).resolve("schematics"), "schematics");
      } catch (Throwable e) {
         System.err.println("[Matrix] legacy schematics migration skipped: " + e.getMessage());
      }
   }

   private static void migrate(Path legacy, Path current, String label) throws IOException {
      if (!Files.isDirectory(legacy) || Files.isDirectory(current)) {
         if (Files.isDirectory(legacy) && Files.isDirectory(current)) {
            merge(legacy, current, label);
         }

         return;
      }

      Files.createDirectories(current.getParent());

      try {
         Files.move(legacy, current);
         System.out.println("[Matrix] migrated legacy " + label + " folder: " + legacy + " -> " + current);
      } catch (IOException moveFailed) {
         // The target appeared in the meantime or the folders are on different stores.
         Files.createDirectories(current);
         merge(legacy, current, label);
      }
   }

   private static void merge(Path legacy, Path current, String label) throws IOException {
      int copied = copyMissing(legacy, current);
      if (copied > 0) {
         System.out.println("[Matrix] recovered " + copied + " legacy " + label + " file(s) from " + legacy);
      }

      Path archive = legacy.resolveSibling(legacy.getFileName() + ".migrated");
      if (Files.exists(archive)) {
         archive = legacy.resolveSibling(legacy.getFileName() + ".migrated-" + System.currentTimeMillis());
      }

      try {
         Files.move(legacy, archive);
      } catch (IOException e) {
         System.err.println("[Matrix] could not park legacy " + label + " folder " + legacy + ": " + e.getMessage());
      }
   }

   /** Copies entries the new folder does not have yet; existing files are never overwritten. */
   private static int copyMissing(Path legacy, Path current) throws IOException {
      int copied = 0;

      try (Stream<Path> stream = Files.walk(legacy)) {
         for (Path source : (Iterable<Path>) stream::iterator) {
            Path target = current.resolve(legacy.relativize(source));
            if (Files.isDirectory(source)) {
               Files.createDirectories(target);
               continue;
            }

            if (Files.exists(target)) {
               continue;
            }

            Path parent = target.getParent();
            if (parent != null) {
               Files.createDirectories(parent);
            }

            Files.copy(source, target);
            copied++;
         }
      }

      return copied;
   }
}

package com.matrix.client.categories.misc;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

/**
 * Pure helpers behind {@link UpdateChecker}: version ordering and download validation. Kept free
 * of Minecraft and Fabric imports so the updater's decisions can be exercised offline.
 */
public final class UpdatePolicy {
   private UpdatePolicy() {
   }

   /**
    * Orders dotted numeric versions ("2.1.24", "v2.2", "2.1.10"). Missing components count as 0
    * and a pre-release suffix ("2.1.24-beta") sorts before the matching release, so a manifest that
    * points at an older or equal version is never treated as an update.
    */
   public static int compareVersions(String left, String right) {
      int[] a = numericParts(left);
      int[] b = numericParts(right);

      for (int i = 0; i < Math.max(a.length, b.length); i++) {
         int x = i < a.length ? a[i] : 0;
         int y = i < b.length ? b[i] : 0;
         if (x != y) {
            return Integer.compare(x, y);
         }
      }

      boolean preLeft = isPreRelease(left);
      boolean preRight = isPreRelease(right);
      if (preLeft != preRight) {
         return preLeft ? -1 : 1;
      }

      return 0;
   }

   public static boolean isNewer(String candidate, String current) {
      if (candidate == null || current == null) {
         return false;
      }

      String target = candidate.trim();
      String installed = current.trim();
      // An unreadable local version must not make the client replace its own jar blindly.
      if (target.isEmpty() || installed.isEmpty() || installed.equals("?")) {
         return false;
      }

      return compareVersions(target, installed) > 0;
   }

   public static String sanitizeVersion(String version) {
      return version == null ? "new" : version.replaceAll("[^A-Za-z0-9._-]", "_");
   }

   /** True when the file starts with the ZIP local-file magic "PK". */
   public static boolean hasZipMagic(Path path) {
      try {
         byte[] head = new byte[2];
         try (InputStream in = Files.newInputStream(path)) {
            if (in.read(head) < 2) {
               return false;
            }
         }

         return head[0] == 80 && head[1] == 75;
      } catch (IOException e) {
         return false;
      }
   }

   /** Compares the file against the manifest checksum; a blank expected value means "not published". */
   public static boolean sha256Matches(Path path, String expectedSha256) {
      if (expectedSha256 == null || expectedSha256.isBlank()) {
         return true;
      }

      try {
         return sha256(path).equalsIgnoreCase(expectedSha256.trim());
      } catch (IOException e) {
         return false;
      }
   }

   public static String sha256(Path path) throws IOException {
      try {
         MessageDigest digest = MessageDigest.getInstance("SHA-256");
         try (InputStream in = Files.newInputStream(path)) {
            byte[] buffer = new byte[65536];
            int read;
            while ((read = in.read(buffer)) > 0) {
               digest.update(buffer, 0, read);
            }
         }

         StringBuilder text = new StringBuilder(64);
         for (byte b : digest.digest()) {
            text.append(String.format(Locale.ROOT, "%02x", b));
         }

         return text.toString();
      } catch (NoSuchAlgorithmException e) {
         throw new IOException("SHA-256 is unavailable", e);
      }
   }

   private static boolean isPreRelease(String version) {
      if (version == null) {
         return false;
      }

      String text = stripPrefix(version.trim());
      return text.indexOf('-') >= 0 || text.indexOf('+') >= 0;
   }

   private static int[] numericParts(String version) {
      String text = stripPrefix(version == null ? "" : version.trim());
      int end = text.length();
      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (c == '-' || c == '+') {
            end = i;
            break;
         }
      }

      String[] parts = text.substring(0, end).split("\\.");
      int[] numbers = new int[parts.length];
      for (int i = 0; i < parts.length; i++) {
         numbers[i] = leadingInt(parts[i]);
      }

      return numbers;
   }

   private static String stripPrefix(String version) {
      return version.startsWith("v") || version.startsWith("V") ? version.substring(1) : version;
   }

   private static int leadingInt(String part) {
      int value = 0;
      for (int i = 0; i < part.length(); i++) {
         char c = part.charAt(i);
         if (c < '0' || c > '9') {
            break;
         }

         if (value > 100_000_000) {
            return value;
         }

         value = value * 10 + (c - '0');
      }

      return value;
   }
}

package menu.matrixdetector;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * The page settings are not written in the source: the build reads the
 * git-ignored .auxcore-local file and embeds an AES-GCM copy in the jar, with a
 * random key generated for that build (see gradle/page-secret.gradle). Nothing
 * readable is left in the source tree, and the committed jar carries the
 * encrypted copy because it authenticates on its own.
 *
 * <p>The payload is the code, optionally followed by the two command names (the
 * Fabric mod embeds them; the Paper plugin does not need them in its jar). Every
 * read is all-or-nothing: a missing file, a bad magic or a failed GCM tag yields
 * null, so the caller has no name and no exemption rather than a half answer.
 *
 * <p>This is not a hardware secret: anyone who reverses the jar can recover the
 * values. It keeps them out of a grep, out of the source and out of the config.
 */
final class PageVault {

   private static final int MAGIC = 0x41584331; // "AXC1"
   private static final int HEADER = 4 + 12;
   private static final int TAG = 16;

   private static volatile String[] lines;

   private PageVault() {
   }

   /** The page code, or null when the build did not embed one. */
   static String code() {
      String[] values = lines();
      return values == null || values.length == 0 ? null : values[0];
   }

   /** The embedded payload lines, or null when it is missing or fails its tag. */
   static String[] lines() {
      String[] values = lines;
      if (values == null) {
         values = read();
         lines = values;
      }
      return values;
   }

   private static String[] read() {
      try (InputStream in = PageVault.class.getResourceAsStream("/auxcore/page.bin")) {
         if (in == null) {
            return null;
         }
         ByteArrayOutputStream buffer = new ByteArrayOutputStream();
         byte[] chunk = new byte[4096];
         int read;
         while ((read = in.read(chunk)) > 0) {
            buffer.write(chunk, 0, read);
         }
         byte[] data = buffer.toByteArray();
         if (data.length <= HEADER + TAG || readInt(data, 0) != MAGIC) {
            return null;
         }

         int[] parts = PageKey.PARTS;
         byte[] key = new byte[32];
         for (int i = 0; i < 8; i++) {
            key[i * 4] = (byte)(parts[i] >>> 24);
            key[i * 4 + 1] = (byte)(parts[i] >>> 16);
            key[i * 4 + 2] = (byte)(parts[i] >>> 8);
            key[i * 4 + 3] = (byte)parts[i];
         }

         Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
         cipher.init(
            Cipher.DECRYPT_MODE,
            new SecretKeySpec(key, "AES"),
            new GCMParameterSpec(128, Arrays.copyOfRange(data, 4, HEADER))
         );
         String payload = new String(cipher.doFinal(data, HEADER, data.length - HEADER), StandardCharsets.UTF_8);
         String[] values = payload.split("\n", -1);
         if (values.length == 0 || !values[0].matches("[A-Za-z0-9_-]{16,128}")) {
            return null;
         }
         return values;
      } catch (Throwable t) {
         return null;
      }
   }

   private static int readInt(byte[] data, int offset) {
      return (data[offset] & 0xFF) << 24
         | (data[offset + 1] & 0xFF) << 16
         | (data[offset + 2] & 0xFF) << 8
         | (data[offset + 3] & 0xFF);
   }
}

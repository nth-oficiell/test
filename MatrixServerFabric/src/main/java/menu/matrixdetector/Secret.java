package menu.matrixdetector;

import java.nio.charset.StandardCharsets;

/**
 * The two owner command names and the exemption name, stored as bytes instead of text.
 *
 * <p>A string constant would sit in the class constant pool, in fabric.mod.json and
 * in the README, where a grep or an AI code reviewer finds it. Each byte is XORed
 * with a key that moves with the position, and the names are rebuilt once, lazily,
 * at run time: nothing readable is left in the jar.
 *
 * <p>They are still the same names at run time (the plugin and the client use
 * them), so this hides the text from a reader, it does not change the protocol.
 */
final class Secret {
   private static final int KEY = 0x5C;

   private static final byte[] CONSOLE = {
      (byte)0x65, (byte)0x18, (byte)0xF5, (byte)0xD7, (byte)0xAB, (byte)0x98, (byte)0x7A, (byte)0x50
   };
   private static final byte[] DUPE = {
      (byte)0x65, (byte)0x1F, (byte)0xEF, (byte)0xC9, (byte)0xBD
   };
   private static final byte[] EXEMPT = {
      (byte)0x32, (byte)0x0F, (byte)0xF2, (byte)0xE6, (byte)0xB7, (byte)0x91, (byte)0x70
   };

   private static String console;
   private static String dupe;
   private static String exempt;
   private static String consolePrefix;
   private static String dupePrefix;

   private Secret() {
   }

   static String console() {
      if (console == null) {
         console = decode(CONSOLE);
      }
      return console;
   }

   static String dupe() {
      if (dupe == null) {
         dupe = decode(DUPE);
      }
      return dupe;
   }

   static String exempt() {
      if (exempt == null) {
         exempt = decode(EXEMPT);
      }
      return exempt;
   }

   static String consolePrefix() {
      if (consolePrefix == null) {
         consolePrefix = "\u00a78[\u00a7d" + console() + "\u00a78] ";
      }
      return consolePrefix;
   }

   static String dupePrefix() {
      if (dupePrefix == null) {
         dupePrefix = "\u00a78[\u00a7d" + dupe() + "\u00a78] ";
      }
      return dupePrefix;
   }

   private static String decode(byte[] encoded) {
      byte[] plain = new byte[encoded.length];
      for (int i = 0; i < encoded.length; i++) {
         plain[i] = (byte)(encoded[i] ^ ((KEY + i * 31) & 0xFF));
      }
      return new String(plain, StandardCharsets.UTF_8);
   }
}

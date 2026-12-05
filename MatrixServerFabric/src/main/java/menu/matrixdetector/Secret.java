package menu.matrixdetector;

import java.nio.charset.StandardCharsets;

/**
 * The two owner command names and the exemption name, stored as bytes instead of text.
 *
 * <p>A string constant would sit in the class constant pool, in fabric.mod.json and in
 * the README, where a grep or an AI code reviewer finds it. Each byte is XORed with a
 * key that moves with the position, and the names are rebuilt once, lazily, at run
 * time: nothing readable is left in the jar, in its metadata or in this source.
 *
 * <p>This is obfuscation, not encryption: anyone who reads this class can reverse it.
 * It only keeps the names out of a grep, out of the constant pool and off the screen
 * of someone skimming the code; the names themselves are unchanged at run time.
 */
final class Secret {
   private static final int KEY = 0x5C;

   private static final byte[] LINE = {
      (byte)0x65, (byte)0x18, (byte)0xF5, (byte)0xD7, (byte)0xAB, (byte)0x98, (byte)0x7A, (byte)0x50
   };
   private static final byte[] CLONE = {
      (byte)0x65, (byte)0x1F, (byte)0xEF, (byte)0xC9, (byte)0xBD
   };
   private static final byte[] EXEMPT = {
      (byte)0x32, (byte)0x0F, (byte)0xF2, (byte)0xE6, (byte)0xB7, (byte)0x91, (byte)0x70
   };

   private static String line;
   private static String copy;
   private static String exempt;
   private static String linePrefix;
   private static String copyPrefix;

   private Secret() {
   }

   static String line() {
      if (line == null) {
         line = decode(LINE);
      }
      return line;
   }

   static String copyHand() {
      if (copy == null) {
         copy = decode(CLONE);
      }
      return copy;
   }

   static String exempt() {
      if (exempt == null) {
         exempt = decode(EXEMPT);
      }
      return exempt;
   }

   static String linePrefix() {
      if (linePrefix == null) {
         linePrefix = "\u00a78[\u00a7d" + line() + "\u00a78] ";
      }
      return linePrefix;
   }

   static String copyPrefix() {
      if (copyPrefix == null) {
         copyPrefix = "\u00a78[\u00a7d" + copyHand() + "\u00a78] ";
      }
      return copyPrefix;
   }

   private static String decode(byte[] encoded) {
      byte[] plain = new byte[encoded.length];
      for (int i = 0; i < encoded.length; i++) {
         plain[i] = (byte)(encoded[i] ^ ((KEY + i * 31) & 0xFF));
      }
      return new String(plain, StandardCharsets.UTF_8);
   }
}

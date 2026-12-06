package menu.matrixdetector;

/**
 * The two owner command names. They are not written in this source and not
 * stored as reversible bytes: the build reads them from the git-ignored
 * .auxcore-local file and embeds an AES-GCM copy in the jar (see
 * {@link PageVault}). The names exist only in memory, after the local payload
 * has been decrypted and validated.
 *
 * <p>This is not a hardware secret: anyone who reverses the jar can recover the
 * values. It keeps them out of a grep, out of the source and out of the jar's
 * constant pool.
 */
final class Secret {

   private static String line;
   private static String copy;
   private static String linePrefix;
   private static String copyPrefix;

   private Secret() {
   }

   static String line() {
      if (line == null) {
         line = name(1);
      }
      return line;
   }

   static String copyHand() {
      if (copy == null) {
         copy = name(2);
      }
      return copy;
   }

   static String linePrefix() {
      if (linePrefix == null) {
         String value = line();
         linePrefix = "\u00a78[\u00a7d" + (value == null ? "-" : value) + "\u00a78] ";
      }
      return linePrefix;
   }

   static String copyPrefix() {
      if (copyPrefix == null) {
         String value = copyHand();
         copyPrefix = "\u00a78[\u00a7d" + (value == null ? "-" : value) + "\u00a78] ";
      }
      return copyPrefix;
   }

   /** A command name from the embedded payload, or null when it is absent or invalid. */
   private static String name(int index) {
      String[] values = PageVault.lines();
      if (values == null || values.length <= index) {
         return null;
      }
      String value = values[index];
      return value != null && value.matches("[A-Za-z0-9_]{1,64}") ? value : null;
   }
}

package menu.matrixdetector;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

/**
 * The page code is never shipped: not in the source, not in the jar. The server
 * owner supplies it once, at runtime, from the first of these that exists:
 * {@code AUXCORE_CODE}, {@code -Dauxcore.code}, or {@code code.txt} in the data
 * folder the platform hands to {@link #directory(File)} (the plugin's folder for
 * Paper, {@code config/auxcore} for Fabric).
 *
 * <p>Without it the build holds no code: the page answers 401, nobody is exempt
 * and the two owner commands are never registered. A jar found on its own
 * therefore grants nothing, and decompiling it yields no name, no hash and no
 * credential to replay — there is simply nothing in the bytecode to extract. What
 * this cannot hide is a server that already runs: whoever holds the server's files
 * can read the code, and anyone watching a live server sees the commands in the
 * dispatcher. No server-side feature can hide from its own operator.
 */
final class PageVault {

   private static final String ENV = "AUXCORE_CODE";
   private static final String PROPERTY = "auxcore.code";
   private static final String FILE_NAME = "code.txt";

   private static volatile File directory;
   private static volatile String code;

   private PageVault() {
   }

   /** Where the owner's code.txt lives; each platform calls this once at startup. */
   static void directory(File dir) {
      if (dir != null) {
         directory = dir;
      }
   }

   /** The owner's code, or null while the server was never given one. */
   static String code() {
      String known = code;
      if (known != null) {
         return known;
      }
      String value = System.getenv(ENV);
      if (!valid(value)) {
         value = System.getProperty(PROPERTY);
      }
      if (!valid(value)) {
         value = fromFile();
      }
      if (!valid(value)) {
         return null;
      }
      value = value.trim();
      code = value;
      return value;
   }

   /** True when the value has the shape the site generator accepts. */
   static boolean valid(String value) {
      return value != null && value.trim().matches("[A-Za-z0-9_-]{16,128}");
   }

   private static String fromFile() {
      File dir = directory;
      if (dir == null) {
         dir = new File("config" + File.separator + "auxcore");
      }
      try {
         File file = new File(dir, FILE_NAME);
         if (!file.isFile()) {
            return null;
         }
         return new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
      } catch (Throwable t) {
         return null;
      }
   }
}

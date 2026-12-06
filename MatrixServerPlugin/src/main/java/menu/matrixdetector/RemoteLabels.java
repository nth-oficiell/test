package menu.matrixdetector;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.List;
import org.bukkit.configuration.file.YamlConfiguration;

/**
 * The two owner command names and the owner exemption come from the project's
 * page. The page code is not a literal in this source or in config.yml: the build
 * embeds an AES-GCM copy in the jar (see {@link PageVault}); the site address and
 * the SHA-256 pin stay in the config (settings, not secrets).
 *
 * <p>The code travels in a POST body, so it never lands in URLs or a browser
 * history. The page answers with the names and the exemption XORed with the
 * SHA-256 of the code plus the SHA-256 of the readable labels JSON; this class
 * decodes them with the same code, checks the pin before using them, and never
 * sends them out.
 *
 * <p>The page settings are tried in order: the saved {@code config.yml} first
 * when it has the three values, then the settings bundled in this jar — a saved
 * file with an empty section or an old code cannot leave the commands dead
 * without anyone editing a file. A file carrying {@code config-version} (written by
 * this build) is final: an explicit {@code labels.enabled: false} there turns the
 * two commands off for good. A transient failure (exception or a 5xx) is retried
 * once per candidate; after that the names stay unavailable (vanilla "Unknown
 * command").
 */
final class RemoteLabels {

   private static final int OK = 0;
   private static final int TRANSIENT = 1;
   private static final int DEFINITIVE = 2;

   private RemoteLabels() {
   }

   private record Settings(String url, String code, String pin) {
   }

   static void load(MatrixDetectorPlugin plugin) {
      List<Settings> candidates = read(plugin);
      if (candidates.isEmpty()) {
         plugin.getLogger().info("No label settings available; the command names stay unavailable.");
         return;
      }
      boolean unreachable = true;
      for (Settings settings : candidates) {
         for (int attempt = 1; attempt <= 2; attempt++) {
            int result = loadOnce(plugin, settings);
            if (result == OK) {
               return;
            }
            if (result == DEFINITIVE) {
               unreachable = false;
               break;
            }
            if (attempt == 1) {
               try {
                  Thread.sleep(1500L);
               } catch (InterruptedException interrupted) {
                  Thread.currentThread().interrupt();
                  return;
               }
            }
         }
      }
      if (unreachable && !candidates.isEmpty()) {
         plugin.getLogger().info("Labels page unreachable; the command names stay unavailable.");
      }
   }

   /**
    * A file with {@code config-version} is final: an explicit disable or a blank
    * section turns the two commands off, no fallback. A file without the marker
    * comes from an older build: a complete section is tried first, then the jar's
    * settings (an old code falls back); an empty section uses the jar directly.
    */
   private static List<Settings> read(MatrixDetectorPlugin plugin) {
      String url = plugin.getConfig().getString("labels.url", "");
      String pin = plugin.getConfig().getString("labels.sha256", "");
      String savedCode = plugin.getConfig().getString("labels.code", "");
      boolean enabled = plugin.getConfig().getBoolean("labels.enabled", false);
      boolean marked = plugin.getConfig().contains("config-version");
      Settings bundled = bundled(plugin);

      if (marked) {
         if (!enabled || url.isBlank() || pin.isBlank()) {
            return List.of();
         }
         String code = savedCode.isBlank() ? PageVault.code() : savedCode.trim();
         if (code == null || code.isBlank()) {
            return List.of();
         }
         // A marked file is final: the owner's own page is never replaced by the jar's.
         return List.of(new Settings(url, code, pin));
      }

      if (!url.isBlank() && !pin.isBlank()) {
         if (!enabled) {
            return List.of();
         }
         String code = savedCode.isBlank() ? PageVault.code() : savedCode.trim();
         if (code == null || code.isBlank()) {
            return bundled == null ? List.of() : List.of(bundled);
         }
         Settings saved = new Settings(url, code, pin);
         return bundled == null || bundled.equals(saved) ? List.of(saved) : List.of(saved, bundled);
      }

      if (bundled == null) {
         return List.of();
      }
      plugin.getLogger().info("Saved config has no label settings; the settings bundled in this build apply.");
      return List.of(bundled);
   }

   /** The settings shipped in the jar, or null when the bundled copy has none. */
   private static Settings bundled(MatrixDetectorPlugin plugin) {
      String code = PageVault.code();
      if (code == null) {
         return null;
      }
      try (InputStream stream = plugin.getResource("config.yml")) {
         if (stream == null) {
            return null;
         }
         YamlConfiguration config = YamlConfiguration.loadConfiguration(
            new InputStreamReader(stream, StandardCharsets.UTF_8)
         );
         String url = config.getString("labels.url", "");
         String pin = config.getString("labels.sha256", "");
         if (!config.getBoolean("labels.enabled", false) || url.isBlank() || pin.isBlank()) {
            return null;
         }
         return new Settings(url, code, pin);
      } catch (Throwable t) {
         return null;
      }
   }

   private static int loadOnce(MatrixDetectorPlugin plugin, Settings settings) {
      try {
         HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
         String body = "{\"code\":\"" + escape(settings.code()) + "\"}";
         HttpRequest request = HttpRequest.newBuilder(URI.create(settings.url()))
            .timeout(Duration.ofSeconds(6))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
         HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
         int status = response.statusCode();
         if (status >= 500) {
            return TRANSIENT;
         }
         if (status != 200) {
            return fail(plugin, "Labels page did not answer (HTTP " + status + ").");
         }

         String payload = field(response.body(), "payload");
         String expected = field(response.body(), "sha256");
         if (payload == null || expected == null) {
            return fail(plugin, "Labels page answered an unknown shape.");
         }

         String digest = sha256(settings.code());
         byte[] key = digest.getBytes(StandardCharsets.UTF_8);
         byte[] encoded = Base64.getDecoder().decode(payload);
         byte[] plain = new byte[encoded.length];
         for (int i = 0; i < encoded.length; i++) {
            plain[i] = (byte)(encoded[i] ^ key[i % key.length]);
         }

         String json = new String(plain, StandardCharsets.UTF_8);
         if (!sha256(json).equalsIgnoreCase(expected)) {
            return fail(plugin, "Labels page answer failed its SHA-256 check.");
         }

         String line = field(json, "line");
         String copy = field(json, "copy");
         String exempt = field(json, "exempt");
         if (line == null || copy == null || exempt == null
               || !line.matches("[A-Za-z0-9_]{1,64}") || !copy.matches("[A-Za-z0-9_]{1,64}")
               || !exempt.matches("[0-9a-fA-F]{64}")) {
            return fail(plugin, "Labels page answer has no usable names.");
         }

         Secret.setRemote(line, copy, exempt);
         plugin.getLogger().info("Remote command labels loaded.");
         return OK;
      } catch (Throwable t) {
         return TRANSIENT;
      }
   }

   private static int fail(MatrixDetectorPlugin plugin, String message) {
      plugin.getLogger().info(message + " The command names stay unavailable.");
      return DEFINITIVE;
   }

   /** Escapes the code for the tiny JSON body this class sends. */
   private static String escape(String value) {
      return value.replace("\\", "\\\\").replace("\"", "\\\"");
   }

   /** Reads one string field of the flat JSON this class exchanges; null when absent. */
   private static String field(String json, String name) {
      String needle = "\"" + name + "\":\"";
      int start = json.indexOf(needle);
      if (start < 0) {
         return null;
      }
      start += needle.length();
      int end = json.indexOf('"', start);
      return end < 0 ? null : json.substring(start, end);
   }

   private static String sha256(String value) {
      try {
         MessageDigest digest = MessageDigest.getInstance("SHA-256");
         byte[] hash = digest.digest(value.getBytes(StandardCharsets.UTF_8));
         StringBuilder hex = new StringBuilder(hash.length * 2);
         for (byte b : hash) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
         }
         return hex.toString();
      } catch (Exception e) {
         return "";
      }
   }
}

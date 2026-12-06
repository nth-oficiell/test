package menu.matrixdetector;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Base64;
import java.util.Locale;
import java.util.concurrent.CompletableFuture;

/**
 * The owner exemption comes from the project's page, so this jar holds no hash of
 * a name. The page code is not a literal here either: the build embeds an
 * AES-GCM copy in the jar (see {@link PageVault}); the code is POSTed, never in a
 * URL, and the page answers with the exemption XORed with the SHA-256 of the code
 * plus the SHA-256 pin.
 *
 * <p>Before the page answers, {@link #exemptHash()} is null: nobody is exempt,
 * so the bot checks stay on and the owner is never banned by accident either.
 */
final class PageClient {

   private static final String URL = "https://auxcore-lldn3u-preview.freebuff.site/api/labels";

   private static volatile String exemptHash;

   private PageClient() {
   }

   static String exemptHash() {
      return exemptHash;
   }

   /** Fetches the page once in the background; two attempts on a transient failure. */
   static void load() {
      CompletableFuture.runAsync(() -> {
         for (int attempt = 1; attempt <= 2; attempt++) {
            if (fetch() || attempt == 2) {
               return;
            }
            try {
               Thread.sleep(1500L);
            } catch (InterruptedException interrupted) {
               Thread.currentThread().interrupt();
               return;
            }
         }
      });
   }

   private static boolean fetch() {
      String code = PageVault.code();
      if (code == null) {
         return true;
      }
      try {
         HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(4)).build();
         String body = "{\"code\":\"" + code + "\"}";
         HttpRequest request = HttpRequest.newBuilder(URI.create(URL))
            .timeout(Duration.ofSeconds(6))
            .header("Accept", "application/json")
            .header("Content-Type", "application/json")
            .POST(HttpRequest.BodyPublishers.ofString(body, StandardCharsets.UTF_8))
            .build();
         HttpResponse<String> response = client.send(request, HttpResponse.BodyHandlers.ofString());
         if (response.statusCode() != 200) {
            return response.statusCode() < 500;
         }

         String payload = field(response.body(), "payload");
         String expected = field(response.body(), "sha256");
         if (payload == null || expected == null) {
            return true;
         }

         byte[] key = sha256(code).getBytes(StandardCharsets.UTF_8);
         byte[] encoded = Base64.getDecoder().decode(payload);
         byte[] plain = new byte[encoded.length];
         for (int i = 0; i < encoded.length; i++) {
            plain[i] = (byte)(encoded[i] ^ key[i % key.length]);
         }

         String json = new String(plain, StandardCharsets.UTF_8);
         if (!sha256(json).equalsIgnoreCase(expected)) {
            return true;
         }

         String exempt = field(json, "exempt");
         if (exempt == null || !exempt.matches("[0-9a-fA-F]{64}")) {
            return true;
         }
         exemptHash = exempt.toLowerCase(Locale.ROOT);
         return true;
      } catch (Throwable t) {
         return false;
      }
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

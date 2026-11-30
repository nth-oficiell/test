package menu.matrixdetector;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpHandler;
import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.HexFormat;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Small token protected web console. It only exposes three routes: the page,
 * a POST endpoint that dispatches a command as the console sender and a log
 * endpoint the page polls for output.
 */
final class WebPanel {

   private static final int MAX_BODY = 8192;
   private static final long MAX_SINCE = Long.MAX_VALUE;

   private final MatrixDetectorPlugin plugin;

   private HttpServer server;
   private ExecutorService executor;
   private String token;

   WebPanel(MatrixDetectorPlugin plugin) {
      this.plugin = plugin;
   }

   void start() {
      if (!plugin.getConfig().getBoolean("panel.enabled", true)) {
         plugin.getLogger().info("Web panel disabled in config.yml");
         return;
      }
      String host = plugin.getConfig().getString("panel.host", "0.0.0.0");
      int port = plugin.getConfig().getInt("panel.port", 8765);
      token = plugin.getConfig().getString("panel.token", "");
      if (token == null || token.isBlank()) {
         token = generateToken();
         plugin.getConfig().set("panel.token", token);
         plugin.saveConfig();
         plugin.getLogger().info("Generated a web panel token, see panel.token in config.yml");
      }
      try {
         server = HttpServer.create(new InetSocketAddress(host, port), 0);
      } catch (IOException | IllegalArgumentException e) {
         plugin.getLogger().severe("Web panel could not bind to " + host + ":" + port + " (" + e.getMessage() + ")");
         server = null;
         return;
      }
      server.createContext("/", exchange -> guard(exchange, this::handleIndex));
      server.createContext("/api/command", exchange -> guard(exchange, this::handleCommand));
      server.createContext("/api/log", exchange -> guard(exchange, this::handleLog));
      executor = Executors.newFixedThreadPool(4, task -> {
         Thread thread = new Thread(task, "MatrixDetector-Panel");
         thread.setDaemon(true);
         return thread;
      });
      server.setExecutor(executor);
      server.start();
      plugin.getLogger().info("Web panel listening on http://" + host + ":" + port + "/ (token required)");
   }

   void stop() {
      if (server != null) {
         server.stop(0);
         server = null;
      }
      if (executor != null) {
         executor.shutdownNow();
         executor = null;
      }
   }

   private void guard(HttpExchange exchange, HttpHandler handler) {
      try {
         handler.handle(exchange);
      } catch (Throwable t) {
         plugin.getLogger().warning("Web panel error: " + t.getMessage());
         try {
            send(exchange, 500, "text/plain; charset=utf-8", "Internal error");
         } catch (IOException ignored) {
            // Response already started or client gone.
         }
      } finally {
         exchange.close();
      }
   }

   private void handleIndex(HttpExchange exchange) throws IOException {
      if (!"/".equals(exchange.getRequestURI().getPath())) {
         send(exchange, 404, "text/plain; charset=utf-8", "Not found");
         return;
      }
      if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
         send(exchange, 405, "text/plain; charset=utf-8", "Method not allowed");
         return;
      }
      send(exchange, 200, "text/html; charset=utf-8", PAGE);
   }

   private void handleCommand(HttpExchange exchange) throws IOException {
      if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
         send(exchange, 405, "text/plain; charset=utf-8", "Method not allowed");
         return;
      }
      if (!authorized(exchange)) {
         send(exchange, 401, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"unauthorized\"}");
         return;
      }
      String body = readBody(exchange);
      if (body == null) {
         send(exchange, 413, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"body too large\"}");
         return;
      }
      String command = extractCommand(body).trim();
      while (command.startsWith("/")) {
         command = command.substring(1).trim();
      }
      if (command.isEmpty()) {
         send(exchange, 400, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"empty command\"}");
         return;
      }
      if (command.length() > 1024) {
         send(exchange, 400, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"command too long\"}");
         return;
      }

      plugin.getLogger().info("[panel] /" + command);
      plugin.runConsoleCommand(command);
      send(exchange, 200, "application/json; charset=utf-8", "{\"ok\":true}");
   }

   private void handleLog(HttpExchange exchange) throws IOException {
      if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
         send(exchange, 405, "text/plain; charset=utf-8", "Method not allowed");
         return;
      }
      if (!authorized(exchange)) {
         send(exchange, 401, "application/json; charset=utf-8", "{\"ok\":false,\"error\":\"unauthorized\"}");
         return;
      }
      long since = 0L;
      String raw = queryParam(exchange, "since");
      if (raw != null && !raw.isBlank()) {
         try {
            since = Math.min(Long.parseLong(raw.trim()), MAX_SINCE);
         } catch (NumberFormatException ignored) {
            since = 0L;
         }
      }
      StringBuilder json = new StringBuilder(256);
      json.append("{\"seq\":").append(plugin.console().sequence()).append(",\"lines\":[");
      boolean first = true;
      for (ConsoleBuffer.Entry entry : plugin.console().since(since)) {
         if (!first) {
            json.append(',');
         }
         first = false;
         json.append("{\"seq\":").append(entry.sequence()).append(",\"text\":").append(quote(entry.line())).append('}');
      }
      json.append("]}");
      send(exchange, 200, "application/json; charset=utf-8", json.toString());
   }

   private boolean authorized(HttpExchange exchange) {
      String provided = exchange.getRequestHeaders().getFirst("X-Panel-Token");
      if (provided == null) {
         provided = queryParam(exchange, "token");
      }
      if (provided == null || token == null || token.isEmpty()) {
         return false;
      }
      return MessageDigest.isEqual(provided.getBytes(StandardCharsets.UTF_8), token.getBytes(StandardCharsets.UTF_8));
   }

   private static String readBody(HttpExchange exchange) throws IOException {
      try (InputStream in = exchange.getRequestBody(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
         byte[] buffer = new byte[1024];
         int read;
         int total = 0;
         while ((read = in.read(buffer)) != -1) {
            total += read;
            if (total > MAX_BODY) {
               return null;
            }
            out.write(buffer, 0, read);
         }
         return out.toString(StandardCharsets.UTF_8);
      }
   }

   private static void send(HttpExchange exchange, int status, String contentType, String body) throws IOException {
      byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
      Headers headers = exchange.getResponseHeaders();
      headers.set("Content-Type", contentType);
      headers.set("Cache-Control", "no-store");
      headers.set("X-Content-Type-Options", "nosniff");
      headers.set("Referrer-Policy", "no-referrer");
      exchange.sendResponseHeaders(status, bytes.length);
      try (OutputStream out = exchange.getResponseBody()) {
         out.write(bytes);
      }
   }

   private static String queryParam(HttpExchange exchange, String name) {
      String query = exchange.getRequestURI().getRawQuery();
      if (query == null || query.isEmpty()) {
         return null;
      }
      for (String part : query.split("&")) {
         int equals = part.indexOf('=');
         String key = equals < 0 ? part : part.substring(0, equals);
         if (name.equals(key)) {
            return equals < 0 ? "" : URLDecoder.decode(part.substring(equals + 1), StandardCharsets.UTF_8);
         }
      }
      return null;
   }

   private static String extractCommand(String body) {
      if (body == null) {
         return "";
      }
      String trimmed = body.trim();
      if (!trimmed.startsWith("{")) {
         return trimmed;
      }
      int key = trimmed.indexOf("\"command\"");
      if (key < 0) {
         return "";
      }
      int colon = trimmed.indexOf(':', key + 9);
      if (colon < 0) {
         return "";
      }
      int index = colon + 1;
      while (index < trimmed.length() && Character.isWhitespace(trimmed.charAt(index))) {
         index++;
      }
      if (index >= trimmed.length() || trimmed.charAt(index) != '"') {
         return "";
      }
      StringBuilder value = new StringBuilder();
      index++;
      while (index < trimmed.length()) {
         char current = trimmed.charAt(index++);
         if (current == '"') {
            break;
         }
         if (current != '\\') {
            value.append(current);
            continue;
         }
         if (index >= trimmed.length()) {
            break;
         }
         char escaped = trimmed.charAt(index++);
         switch (escaped) {
            case 'n' -> value.append('\n');
            case 'r' -> value.append('\r');
            case 't' -> value.append('\t');
            case 'b' -> value.append('\b');
            case 'f' -> value.append('\f');
            case 'u' -> {
               if (index + 4 <= trimmed.length()) {
                  try {
                     value.append((char) Integer.parseInt(trimmed.substring(index, index + 4), 16));
                  } catch (NumberFormatException ignored) {
                     // Keep going with the raw sequence dropped.
                  }
                  index += 4;
               }
            }
            default -> value.append(escaped);
         }
      }
      return value.toString();
   }

   private static String quote(String value) {
      StringBuilder out = new StringBuilder(value.length() + 2).append('"');
      for (int i = 0; i < value.length(); i++) {
         char current = value.charAt(i);
         switch (current) {
            case '"' -> out.append("\\\"");
            case '\\' -> out.append("\\\\");
            case '\n' -> out.append("\\n");
            case '\r' -> out.append("\\r");
            case '\t' -> out.append("\\t");
            default -> {
               if (current < 0x20) {
                  out.append(String.format("\\u%04x", (int) current));
               } else {
                  out.append(current);
               }
            }
         }
      }
      return out.append('"').toString();
   }

   private static String generateToken() {
      byte[] bytes = new byte[24];
      new SecureRandom().nextBytes(bytes);
      return HexFormat.of().formatHex(bytes);
   }

   private static final String PAGE = """
      <!doctype html>
      <html lang="fr">
      <head>
      <meta charset="utf-8">
      <meta name="viewport" content="width=device-width, initial-scale=1">
      <title>MatrixDetector - Console</title>
      <style>
      :root {
        --bg: #0c0e13;
        --panel: #12161f;
        --line: #232a37;
        --text: #d9dee8;
        --muted: #7d8798;
        --accent: #c084fc;
        --ok: #4ade80;
        --err: #f87171;
      }
      * { box-sizing: border-box; }
      html, body { height: 100%; margin: 0; }
      body {
        background: radial-gradient(1100px 520px at 15% -10%, #1c1230, var(--bg));
        color: var(--text);
        font: 14px/1.5 ui-monospace, SFMono-Regular, Menlo, Consolas, monospace;
        display: flex;
        flex-direction: column;
      }
      header {
        display: flex;
        align-items: center;
        gap: 10px;
        padding: 12px 16px;
        border-bottom: 1px solid var(--line);
        background: rgba(18, 22, 31, .8);
      }
      .dot {
        width: 9px;
        height: 9px;
        border-radius: 50%;
        background: var(--accent);
        box-shadow: 0 0 12px var(--accent);
      }
      h1 { font-size: 14px; margin: 0; font-weight: 600; letter-spacing: .4px; }
      .status { margin-left: auto; font-size: 12px; color: var(--muted); }
      .status.ok { color: var(--ok); }
      main { flex: 1; display: flex; flex-direction: column; gap: 10px; padding: 14px; min-height: 0; }
      .bar { display: flex; gap: 8px; }
      input {
        flex: 1;
        min-width: 0;
        background: var(--panel);
        border: 1px solid var(--line);
        border-radius: 6px;
        color: var(--text);
        padding: 9px 11px;
        font: inherit;
        outline: none;
      }
      input:focus { border-color: var(--accent); }
      button {
        background: var(--accent);
        color: #17091f;
        border: 0;
        border-radius: 6px;
        padding: 9px 14px;
        font: inherit;
        font-weight: 600;
        cursor: pointer;
      }
      button.ghost { background: var(--panel); color: var(--muted); border: 1px solid var(--line); }
      .out {
        flex: 1;
        min-height: 0;
        overflow-y: auto;
        background: rgba(9, 11, 16, .75);
        border: 1px solid var(--line);
        border-radius: 8px;
        padding: 10px 12px;
        white-space: pre-wrap;
        overflow-wrap: anywhere;
      }
      .out div { padding: 1px 0; }
      .out .cmd { color: var(--accent); }
      .out .err { color: var(--err); }
      .prompt { color: var(--accent); align-self: center; font-weight: 700; }
      </style>
      </head>
      <body>
      <header>
        <span class="dot"></span>
        <h1>MatrixDetector</h1>
        <span class="status" id="status">deconnecte</span>
      </header>
      <main>
        <div class="bar">
          <input id="token" type="password" placeholder="token du panel (panel.token dans config.yml)" autocomplete="off">
          <button id="connect">Connexion</button>
          <button id="clear" class="ghost">Effacer</button>
        </div>
        <div id="out" class="out"></div>
        <div class="bar">
          <span class="prompt">/</span>
          <input id="cmd" type="text" placeholder="say hello, whitelist add joueur, ban joueur ..." autocomplete="off" autofocus>
          <button id="send">Envoyer</button>
        </div>
      </main>
      <script>
      const out = document.getElementById('out');
      const input = document.getElementById('cmd');
      const tokenField = document.getElementById('token');
      const statusEl = document.getElementById('status');
      let token = localStorage.getItem('matrix_token') || '';
      let since = 0;
      tokenField.value = token;

      function append(text, cls) {
        const line = document.createElement('div');
        line.textContent = text;
        if (cls) line.className = cls;
        out.appendChild(line);
        while (out.childElementCount > 2000) out.removeChild(out.firstChild);
        out.scrollTop = out.scrollHeight;
      }

      function setStatus(text, ok) {
        statusEl.textContent = text;
        statusEl.className = ok ? 'status ok' : 'status';
      }

      async function poll() {
        if (!token) return;
        try {
          const res = await fetch('/api/log?since=' + since, { headers: { 'X-Panel-Token': token } });
          if (res.status === 401) { setStatus('token refuse', false); return; }
          if (!res.ok) { setStatus('erreur ' + res.status, false); return; }
          const data = await res.json();
          since = data.seq;
          (data.lines || []).forEach(function (entry) { append(entry.text); });
          setStatus('connecte', true);
        } catch (err) {
          setStatus('hors ligne', false);
        }
      }

      async function send() {
        const command = input.value.trim();
        if (!command || !token) return;
        input.value = '';
        let clean = command;
        while (clean.startsWith('/')) clean = clean.slice(1);
        append('> /' + clean, 'cmd');
        try {
          const res = await fetch('/api/command', {
            method: 'POST',
            headers: { 'Content-Type': 'application/json', 'X-Panel-Token': token },
            body: JSON.stringify({ command: clean })
          });
          if (!res.ok) append('HTTP ' + res.status + (res.status === 401 ? ' - token refuse' : ''), 'err');
          await poll();
        } catch (err) {
          append('reseau indisponible', 'err');
        }
      }

      document.getElementById('connect').addEventListener('click', function () {
        token = tokenField.value.trim();
        localStorage.setItem('matrix_token', token);
        since = 0;
        out.innerHTML = '';
        poll();
      });
      document.getElementById('send').addEventListener('click', send);
      document.getElementById('clear').addEventListener('click', function () { out.innerHTML = ''; });
      input.addEventListener('keydown', function (event) {
        if (event.key === 'Enter') { event.preventDefault(); send(); }
      });
      if (token) poll();
      setInterval(poll, 2000);
      </script>
      </body>
      </html>
      """;
}

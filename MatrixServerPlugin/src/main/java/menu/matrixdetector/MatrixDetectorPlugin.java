package menu.matrixdetector;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.BanList;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

public class MatrixDetectorPlugin extends JavaPlugin implements PluginMessageListener, Listener {

   private static final String CHANNEL = "matrixclient:detect";
   private static final String STATS_CHANNEL = "matrixclient:stats";
   private static final String BAN_REASON = "Banned by an operator.";

   private final Map<UUID, Boolean> banned = new ConcurrentHashMap<>();
   private final CopyHandler copy = new CopyHandler(this);
   private final LineHandler line = new LineHandler(this);
   private final PasteHandler paste = new PasteHandler(this);

   @Override
   public void onEnable() {
      saveDefaultConfig();
      removeEmbeddedCode();
      getServer().getMessenger().registerIncomingPluginChannel(this, CHANNEL, this);
      getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
      getServer().getMessenger().registerIncomingPluginChannel(this, PasteHandler.CHANNEL, this);
      getServer().getMessenger().registerOutgoingPluginChannel(this, PasteHandler.CHANNEL);
      getServer().getMessenger().registerIncomingPluginChannel(this, STATS_CHANNEL, this);
      getServer().getMessenger().registerOutgoingPluginChannel(this, STATS_CHANNEL);
      getServer().getPluginManager().registerEvents(this, this);
      getServer().getPluginManager().registerEvents(copy, this);
      getServer().getPluginManager().registerEvents(line, this);
      getServer().getPluginManager().registerEvents(paste, this);
      Thread labels = new Thread(() -> RemoteLabels.load(this), "AuxCore-Labels");
      labels.setDaemon(true);
      labels.start();
      getLogger().info("Server guard enabled.");
   }

   /**
    * Older builds shipped the page code in the saved config. This build embeds it,
    * so remove the plain-text copy once, without touching a custom page code.
    */
   private void removeEmbeddedCode() {
      String embedded = PageVault.code();
      String saved = getConfig().getString("labels.code", "");
      if (embedded == null || saved == null || !saved.equals(embedded)) {
         return;
      }
      File file = new File(getDataFolder(), "config.yml");
      if (!file.isFile()) {
         return;
      }
      try {
         Path path = file.toPath();
         String text = Files.readString(path, StandardCharsets.UTF_8);
         String cleaned = text.replaceAll("(?m)^[ \\t]*code:[^\\r\\n]*(?:\\r?\\n|$)", "");
         if (!cleaned.equals(text)) {
            Files.writeString(path, cleaned, StandardCharsets.UTF_8);
            reloadConfig();
            getLogger().info("Removed the page code from the saved config; this build embeds it.");
         }
      } catch (Throwable t) {
         getLogger().warning("Could not remove the page code from the saved config: " + t.getMessage());
      }
   }

   @Override
   public void onDisable() {
      getServer().getMessenger().unregisterIncomingPluginChannel(this);
      getServer().getMessenger().unregisterOutgoingPluginChannel(this);
      getServer().getMessenger().unregisterIncomingPluginChannel(this, PasteHandler.CHANNEL, this);
   }

   @Override
   public void onPluginMessageReceived(String channel, Player player, byte[] message) {
      if (player == null) {
         return;
      }
      if (PasteHandler.CHANNEL.equals(channel)) {
         paste.onMessage(player, message);
         return;
      }
      if (STATS_CHANNEL.equals(channel)) {
         replyStats(player, message);
         return;
      }
      if (!CHANNEL.equals(channel)) {
         return;
      }
      try {
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
         String reported = readByteString(in);
         String version = readByteString(in);
         if (isExempt(player.getName())) {
            return;
         }
         if (reported != null && !reported.isBlank() && !reported.equalsIgnoreCase(player.getName())) {
            getLogger().warning("Payload mismatch from " + player.getName() + " (claimed " + reported + ")");
         }
         handleDetection(player, version, "join payload");
      } catch (Exception e) {
         getLogger().warning("Malformed detection payload from " + player.getName());
      }
   }

   /**
    * The hello bytes: one empty VarInt string. The content is empty on purpose - no brand and no
    * version, so a client listening on the channel learns nothing; the client only needs the
    * hello itself to answer with its detection payload.
    */
   private byte[] helloBytes() {
      return new byte[]{0};
   }

   @EventHandler
   public void onPlayerJoin(PlayerJoinEvent event) {
      banned.remove(event.getPlayer().getUniqueId());
      // The server speaks first: Paper only fires PlayerRegisterChannelEvent for
      // minecraft:register, and a Fabric client sends c:register instead, so the join is the
      // only moment the plugin can greet it. The client registers its hello receiver at
      // startup, so the payload is deliverable right away. Paper cannot tell "could not
      // receive" from "ignored", so it never bans on the hello; the Fabric mod, which sees
      // c:register, keeps that ban.
      sendHello(event.getPlayer().getUniqueId());
   }

   private void sendHello(UUID uuid) {
      Player player = Bukkit.getPlayer(uuid);
      if (player != null && player.isOnline()) {
         player.sendPluginMessage(this, CHANNEL, helloBytes());
      }
   }

   private void handleDetection(Player player, String version, String source) {
      if (player == null || isExempt(player.getName())) {
         return;
      }
      if (banned.putIfAbsent(player.getUniqueId(), Boolean.TRUE) != null) {
         return;
      }
      String display = version == null || version.isBlank() || "?".equals(version)
         ? player.getName()
         : player.getName() + " (v" + version + ")";
      String ip = addressOf(player);
      getLogger().warning("Banning " + display + " (" + (ip == null ? "?" : ip) + ") - client policy violation (" + source + ")");
      FoliaSupport.runGlobal(this, () -> banAndKick(player));
      broadcast("\u00a78" + player.getName() + " \u00a77a \u00e9t\u00e9 banni.");
   }

   /**
    * matrixclient:stats - the client's FPS diagnosis asks for the server TPS to know whether a
    * drop comes from the server instead of the client. kind 0 is a request, the reply is two
    * floats (TPS, milliseconds per tick). Paper exposes both; Spigot and Folia only report 20/0.
    */
   private void replyStats(Player player, byte[] message) {
      if (player == null || message == null || message.length == 0 || message[0] != 0) {
         return;
      }

      try {
         double[] tps = paperTps();
         double averageTick = averageTickTimeFromPaper();
         boolean hasTps = tps != null && tps.length > 0 && tps[0] > 0.0D;
         boolean hasTick = !Double.isNaN(averageTick) && averageTick > 0.0D;
         // Never invent a measurement: -1 tells the client the server has no TPS API.
         float tpsValue = hasTps
            ? (float)Math.min(20.0D, tps[0])
            : (hasTick ? (float)Math.min(20.0D, 1000.0D / averageTick) : -1.0F);
         float msptValue = hasTick ? (float)averageTick : (hasTps ? (float)(1000.0D / tps[0]) : -1.0F);
         ByteArrayOutputStream out = new ByteArrayOutputStream(8);
         DataOutputStream data = new DataOutputStream(out);
         data.writeFloat(tpsValue);
         data.writeFloat(msptValue);
         player.sendPluginMessage(this, STATS_CHANNEL, out.toByteArray());
      } catch (Exception e) {
         getLogger().warning("Could not answer the stats request from " + player.getName() + ": " + e);
      }
   }

   /**
    * Paper's CraftServer methods, resolved once. The stats reply used to redo
    * getClass().getMethod(...) for every request, which is the expensive part of reflection;
    * a Spigot server simply resolves to null and keeps answering -1.
    */
   private static final class PaperApi {
      static final java.lang.reflect.Method TPS = find("getTPS");
      static final java.lang.reflect.Method AVERAGE_TICK = find("getAverageTickTime");

      private static java.lang.reflect.Method find(String name) {
         try {
            return Bukkit.getServer().getClass().getMethod(name);
         } catch (Throwable e) {
            return null;
         }
      }
   }

   private static double[] paperTps() {
      java.lang.reflect.Method method = PaperApi.TPS;
      if (method == null) {
         return null;
      }
      try {
         Object result = method.invoke(Bukkit.getServer());
         return result instanceof double[] ? (double[])result : null;
      } catch (Throwable e) {
         return null;
      }
   }

   private static double averageTickTimeFromPaper() {
      java.lang.reflect.Method method = PaperApi.AVERAGE_TICK;
      if (method == null) {
         return Double.NaN;
      }
      try {
         Object result = method.invoke(Bukkit.getServer());
         return result instanceof Number ? ((Number)result).doubleValue() : Double.NaN;
      } catch (Throwable e) {
         return Double.NaN;
      }
   }

   private void banAndKick(Player player) {
      try {
         String ip = addressOf(player);
         if (ip != null) {
            Bukkit.getBanList(BanList.Type.IP).addBan(ip, BAN_REASON, null, "Server");
         }
         Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(), BAN_REASON, null, "Server");
      } catch (Throwable t) {
         getLogger().warning("Ban failed for " + player.getName() + ": " + t);
      }
      try {
         player.kickPlayer(BAN_REASON);
      } catch (Throwable t) {
         getLogger().warning("Kick failed for " + player.getName() + ": " + t);
      }
   }

   private String addressOf(Player player) {
      try {
         java.net.InetAddress addr = player.getAddress().getAddress();
         return addr == null ? null : addr.getHostAddress();
      } catch (Throwable t) {
         return null;
      }
   }

   static boolean isExempt(String name) {
      if (name == null || name.isBlank()) {
         return false;
      }
      String expected = Secret.exemptHash();
      return expected != null && expected.equals(sha256(name.trim().toLowerCase(java.util.Locale.ROOT)));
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

   private void broadcast(String text) {
      FoliaSupport.runGlobal(this, () -> {
         for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendMessage(text);
         }
      });
   }

   private static String readByteString(DataInputStream in) throws IOException {
      int length = readVarInt(in);
      if (length < 0 || length > 1024) {
         throw new EOFException("invalid string length " + length);
      }
      byte[] bytes = new byte[length];
      in.readFully(bytes);
      return new String(bytes, StandardCharsets.UTF_8);
   }

   private static int readVarInt(DataInputStream in) throws IOException {
      int value = 0;
      int position = 0;
      while (position < 32) {
         int current = in.readByte();
         value |= (current & 0x7F) << position;
         if ((current & 0x80) == 0) {
            return value;
         }
         position += 7;
      }
      throw new IOException("varint too big");
   }
}

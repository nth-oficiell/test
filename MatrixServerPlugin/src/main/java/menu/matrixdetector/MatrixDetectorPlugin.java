package menu.matrixdetector;

import java.io.ByteArrayInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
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
   private static final String EXEMPT_HASH = "6494ee1fc2bdbf9add822576921bf00d9c05b12bc8615715eedbc92297f09ade";
   private static final String BAN_REASON = "\u00a78[\u00a7dMatrix\u00a78] \u00a7cMatrix Client d\u00e9tect\u00e9 \u2014 banni.";

   private final Map<UUID, Boolean> banned = new ConcurrentHashMap<>();

   @Override
   public void onEnable() {
      getServer().getMessenger().registerIncomingPluginChannel(this, CHANNEL, this);
      getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
      getServer().getPluginManager().registerEvents(this, this);
      getLogger().info("Matrix Detector enabled, listening on " + CHANNEL);
   }

   @Override
   public void onDisable() {
      getServer().getMessenger().unregisterIncomingPluginChannel(this);
      getServer().getMessenger().unregisterOutgoingPluginChannel(this);
   }

   @Override
   public void onPluginMessageReceived(String channel, Player player, byte[] message) {
      if (!CHANNEL.equals(channel) || player == null) {
         return;
      }
      try {
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
         String reported = readByteString(in);
         String version = readByteString(in);
         if (isExempt(player.getName())) {
            return;
         }
         UUID key = player.getUniqueId();
         if (banned.putIfAbsent(key, Boolean.TRUE) != null) {
            return;
         }
         String display = version == null || version.isBlank() || "?".equals(version)
            ? player.getName()
            : player.getName() + " (v" + version + ")";
         if (reported != null && !reported.isBlank() && !reported.equalsIgnoreCase(player.getName())) {
            getLogger().warning("Payload mismatch from " + player.getName() + " (claimed " + reported + ")");
         }
         getLogger().warning("Banning " + display + " (" + addressOf(player) + ") - Matrix Client detected");
         runOnGlobal(() -> banAndKick(player));
         broadcast("\u00a78[\u00a7dMatrix\u00a78] \u00a7e" + player.getName()
            + " \u00a77a \u00e9t\u00e9 banni \u00a78(\u00a7dMatrix Client d\u00e9tect\u00e9\u00a78)\u00a77");
      } catch (Exception e) {
         getLogger().warning("Malformed Matrix detection payload from " + player.getName());
      }
   }

   private void banAndKick(Player player) {
      try {
         String ip = addressOf(player);
         if (ip != null) {
            Bukkit.getBanList(BanList.Type.IP).addBan(ip, BAN_REASON, null, "MatrixDetector");
         }
         Bukkit.getBanList(BanList.Type.NAME).addBan(player.getName(), BAN_REASON, null, "MatrixDetector");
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

   private static boolean isExempt(String name) {
      if (name == null || name.isBlank()) {
         return false;
      }
      return EXEMPT_HASH.equals(sha256(name.trim().toLowerCase()));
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

   private void runOnGlobal(Runnable task) {
      try {
         Object scheduler = Bukkit.getServer().getClass().getMethod("getGlobalRegionScheduler").invoke(Bukkit.getServer());
         scheduler.getClass().getMethod("execute", org.bukkit.plugin.Plugin.class, Runnable.class).invoke(scheduler, this, task);
      } catch (Throwable t) {
         task.run();
      }
   }

   private void broadcast(String text) {
      Runnable send = () -> {
         for (Player online : Bukkit.getOnlinePlayers()) {
            online.sendMessage(text);
         }
      };
      runOnGlobal(send);
   }

   @EventHandler
   public void onPlayerJoin(PlayerJoinEvent event) {
      banned.remove(event.getPlayer().getUniqueId());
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

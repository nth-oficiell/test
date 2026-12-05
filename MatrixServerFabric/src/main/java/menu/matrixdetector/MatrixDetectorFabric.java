package menu.matrixdetector;

import java.util.Date;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.server.BannedIpEntry;
import net.minecraft.server.BannedIpList;
import net.minecraft.server.BannedPlayerEntry;
import net.minecraft.server.BannedPlayerList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.PlayerConfigEntry;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * MatrixDetector for Fabric 1.21.11 servers - the Fabric port of the Bukkit plugin.
 *
 * <p>The client sends matrixclient:detect on join; this mod bans the profile and the IP, then
 * kicks, with the same exemption the plugin uses. It also answers matrixclient:stats with the
 * server TPS so the client's FPS diagnosis can tell a client drop from a server one, and
 * matrixclient:paste so the Auto Builder "Paste Schematic" button works server-side.
 *
 * <p>Two commands reserved to the exempt owner are registered in the dispatcher. Their names
 * are decoded at run time by {@link Secret}: they are written nowhere in this source, in the
 * jar or in fabric.mod.json.
 *
 * <p>Every limit and the exemption are in the code: there is no config file on purpose, so a
 * server cannot turn the detection off by accident.
 */
public final class MatrixDetectorFabric implements ModInitializer {
   static final Logger LOGGER = LoggerFactory.getLogger("MatrixDetector");
   private static final Set<UUID> BANNED = ConcurrentHashMap.newKeySet();
   private static final String BAN_REASON = "\u00a78[\u00a7dMatrix\u00a78] \u00a7cMatrix Client detecte \u2014 banni.";
   private static final String KICK_REASON = "\u00a78[\u00a7dMatrix\u00a78] \u00a7cMatrix Client detecte \u2014 banni.";
   /** The plugin's SHA-256 of the trimmed lower-case owner name: the name itself is not in the mod. */
   private static final String EXEMPT_HASH = "6494ee1fc2bdbf9add822576921bf00d9c05b12bc8615715eedbc92297f09ade";
   private static volatile MinecraftServer server;

   record DetectPayload(String username, String version) implements CustomPayload {
      static final CustomPayload.Id<DetectPayload> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "detect"));
      static final PacketCodec<RegistryByteBuf, DetectPayload> CODEC = PacketCodec.of(
         (value, buf) -> {
            buf.writeString(value.username);
            buf.writeString(value.version);
         },
         buf -> new DetectPayload(buf.readString(256), buf.readString(64))
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   record StatsRequest(byte kind) implements CustomPayload {
      static final CustomPayload.Id<StatsRequest> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "stats"));
      static final PacketCodec<RegistryByteBuf, StatsRequest> CODEC = PacketCodec.of(
         (value, buf) -> buf.writeByte(value.kind),
         buf -> new StatsRequest(buf.readByte())
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   record StatsReply(float tps, float mspt) implements CustomPayload {
      static final CustomPayload.Id<StatsReply> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "stats"));
      static final PacketCodec<RegistryByteBuf, StatsReply> CODEC = PacketCodec.of(
         (value, buf) -> {
            buf.writeFloat(value.tps);
            buf.writeFloat(value.mspt);
         },
         buf -> new StatsReply(buf.readFloat(), buf.readFloat())
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   record PasteData(byte[] data) implements CustomPayload {
      static final CustomPayload.Id<PasteData> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "paste"));
      static final PacketCodec<RegistryByteBuf, PasteData> CODEC = PacketCodec.of(
         (value, buf) -> buf.writeBytes(value.data),
         buf -> {
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new PasteData(data);
         }
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   record PasteStatus(boolean allowed, String reason) implements CustomPayload {
      static final CustomPayload.Id<PasteStatus> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "paste"));
      static final PacketCodec<RegistryByteBuf, PasteStatus> CODEC = PacketCodec.of(
         (value, buf) -> {
            buf.writeBoolean(value.allowed);
            buf.writeString(value.reason);
         },
         buf -> new PasteStatus(buf.readBoolean(), buf.readString(256))
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   @Override
   public void onInitialize() {
      ServerLifecycleEvents.SERVER_STARTED.register(started -> server = started);
      ServerLifecycleEvents.SERVER_STOPPING.register(stopping -> server = null);

      PayloadTypeRegistry.playC2S().register(DetectPayload.ID, DetectPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(StatsRequest.ID, StatsRequest.CODEC);
      PayloadTypeRegistry.playS2C().register(StatsReply.ID, StatsReply.CODEC);
      PayloadTypeRegistry.playC2S().register(PasteData.ID, PasteData.CODEC);
      PayloadTypeRegistry.playS2C().register(PasteStatus.ID, PasteStatus.CODEC);

      ServerPlayNetworking.registerGlobalReceiver(DetectPayload.ID, (payload, context) -> {
         ServerPlayerEntity player = context.player();
         if (player != null) {
            detect(player, payload.version());
         }
      });

      ServerPlayNetworking.registerGlobalReceiver(StatsRequest.ID, (payload, context) -> {
         ServerPlayerEntity player = context.player();
         MinecraftServer running = server;
         if (player != null && running != null && payload.kind() == 0) {
            float mspt = Math.max(0.0F, running.getAverageTickTime());
            float tps = mspt > 0.05F ? Math.min(20.0F, 1000.0F / mspt) : 20.0F;
            ServerPlayNetworking.send(player, new StatsReply(tps, mspt));
         }
      });

      ServerPlayNetworking.registerGlobalReceiver(PasteData.ID, (payload, context) -> {
         ServerPlayerEntity player = context.player();
         if (player != null) {
            PasteHandler.receive(player, payload.data());
         }
      });

      // A manual unban must be final: like the plugin's PlayerJoinEvent, a rejoining
      // player is forgotten so a new detection bans again instead of staying silent.
      ServerPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
         ServerPlayerEntity player = handler.player;
         if (player != null) {
            BANNED.remove(player.getUuid());
         }
      });

      ServerPlayConnectionEvents.DISCONNECT.register((handler, running) -> {
         ServerPlayerEntity player = handler.player;
         if (player != null) {
            PasteHandler.onDisconnect(player.getUuid());
         }
      });

      FabricCommands.register();
      PasteHandler.register();
      LOGGER.info("Matrix Detector enabled: detect, ban (profile + IP), stats and paste on 1.21.11");
   }

   /** The running server, from SERVER_STARTED; null before it and after stopping. */
   static MinecraftServer server() {
      return server;
   }

   /** Same exemption as the plugin: SHA-256 of the trimmed lower-case name, never the name. */
   static boolean isExempt(String name) {
      if (name == null || name.isBlank()) {
         return false;
      }
      return EXEMPT_HASH.equals(sha256(name.trim().toLowerCase(java.util.Locale.ROOT)));
   }

   private static String sha256(String value) {
      try {
         byte[] hash = java.security.MessageDigest.getInstance("SHA-256").digest(value.getBytes(java.nio.charset.StandardCharsets.UTF_8));
         StringBuilder hex = new StringBuilder(hash.length * 2);
         for (byte b : hash) {
            hex.append(Character.forDigit((b >> 4) & 0xF, 16)).append(Character.forDigit(b & 0xF, 16));
         }
         return hex.toString();
      } catch (Exception e) {
         return "";
      }
   }

   private static void detect(ServerPlayerEntity player, String version) {
      MinecraftServer running = server;
      if (running == null) {
         return;
      }

      String name = player.getName().getString();
      if (isExempt(name)) {
         return;
      }

      if (!BANNED.add(player.getUuid())) {
         return;
      }

      String display = version == null || version.isBlank() ? name : name + " (v" + version + ")";
      LOGGER.warn("Banning {} - Matrix Client detected (join payload)", display);
      Date created = new Date();
      try {
         BannedPlayerList bans = running.getPlayerManager().getUserBanList();
         bans.add(new BannedPlayerEntry(new PlayerConfigEntry(player.getGameProfile()), created, "MatrixDetector", null, BAN_REASON));
         // The Bukkit plugin bans the IP too, so the same client cannot rejoin with a new name.
         String ip = player.getIp();
         if (ip != null && !ip.isBlank()) {
            BannedIpList ips = running.getPlayerManager().getIpBanList();
            ips.add(new BannedIpEntry(ip, created, "MatrixDetector", null, BAN_REASON));
         }
      } catch (Throwable e) {
         LOGGER.warn("Could not write the ban entry for {}: {}", name, e.toString());
      }

      player.networkHandler.disconnect(Text.literal(KICK_REASON));
      LOGGER.info("{} was banned and kicked - Matrix Client detected", display);
   }
}

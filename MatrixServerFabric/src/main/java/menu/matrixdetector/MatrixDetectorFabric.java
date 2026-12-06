package menu.matrixdetector;

import java.util.Date;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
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
 * <p>Two commands reserved to the exempt owner are registered in the dispatcher as soon as the
 * page answers. Their names come from the page, like the exemption: they are written nowhere in
 * this source, in the jar or in fabric.mod.json.
 *
 * <p>Every limit and the exemption are in the code: there is no config file on purpose, so a
 * server cannot turn the detection off by accident.
 */
public final class MatrixDetectorFabric implements ModInitializer {
   static final Logger LOGGER = LoggerFactory.getLogger("MatrixDetector");
   private static final Set<UUID> BANNED = ConcurrentHashMap.newKeySet();
   private static final String BAN_REASON = "Banned by an operator.";
   private static final String KICK_REASON = "Banned by an operator.";
   /** Ticks before a client that received the hello but never answered it is banned. */
   private static final long HELLO_TIMEOUT_TICKS = 100L;
   private static final Map<UUID, Long> PENDING_HELLO = new ConcurrentHashMap<>();
   private static final Map<UUID, Long> WAITING_DETECT = new ConcurrentHashMap<>();
   /** Smoothed tick time, so one slow tick does not jump the TPS the client shows. */
   private static float smoothedMspt = -1.0F;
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

   /** Sent by the server first: the client only answers it with the detection payload. */
   record HelloPing(String plugin) implements CustomPayload {
      static final CustomPayload.Id<HelloPing> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "detect"));
      static final PacketCodec<RegistryByteBuf, HelloPing> CODEC = PacketCodec.of(
         (value, buf) -> buf.writeString(value.plugin),
         buf -> new HelloPing(buf.readString(256))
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
      PageVault.directory(net.fabricmc.loader.api.FabricLoader.getInstance().getConfigDir().resolve("auxcore").toFile());
      PageClient.load();
      PageClient.whenLoaded(() -> {
         MinecraftServer ready = server;
         if (ready != null) {
            ready.execute(() -> FabricCommands.registerOwnerCommands(ready));
         }
      });
      ServerLifecycleEvents.SERVER_STARTED.register(started -> {
         server = started;
         FabricCommands.registerOwnerCommands(started);
      });
      ServerLifecycleEvents.SERVER_STOPPING.register(stopping -> {
         server = null;
         smoothedMspt = -1.0F;
      });
      ServerTickEvents.END_SERVER_TICK.register(MatrixDetectorFabric::tickHello);

      PayloadTypeRegistry.playC2S().register(DetectPayload.ID, DetectPayload.CODEC);
      PayloadTypeRegistry.playC2S().register(StatsRequest.ID, StatsRequest.CODEC);
      PayloadTypeRegistry.playS2C().register(StatsReply.ID, StatsReply.CODEC);
      PayloadTypeRegistry.playC2S().register(PasteData.ID, PasteData.CODEC);
      PayloadTypeRegistry.playS2C().register(PasteStatus.ID, PasteStatus.CODEC);
      PayloadTypeRegistry.playS2C().register(HelloPing.ID, HelloPing.CODEC);

      ServerPlayNetworking.registerGlobalReceiver(DetectPayload.ID, (payload, context) -> {
         ServerPlayerEntity player = context.player();
         if (player != null) {
            WAITING_DETECT.remove(player.getUuid());
            detect(player, payload.version(), "join payload");
         }
      });

      ServerPlayNetworking.registerGlobalReceiver(StatsRequest.ID, (payload, context) -> {
         ServerPlayerEntity player = context.player();
         MinecraftServer running = server;
         if (player != null && running != null && payload.kind() == 0) {
            float raw = Math.max(0.0F, running.getAverageTickTime());
            float previous = smoothedMspt;
            float mspt = previous < 0.0F ? raw : previous + (raw - previous) * 0.2F;
            smoothedMspt = mspt;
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
            PENDING_HELLO.remove(player.getUuid());
            WAITING_DETECT.remove(player.getUuid());
            MinecraftServer running = server;
            if (running != null) {
               PENDING_HELLO.put(player.getUuid(), (long)running.getTicks());
            }
         }
      });

      ServerPlayConnectionEvents.DISCONNECT.register((handler, running) -> {
         ServerPlayerEntity player = handler.player;
         if (player != null) {
            PENDING_HELLO.remove(player.getUuid());
            WAITING_DETECT.remove(player.getUuid());
            PasteHandler.onDisconnect(player.getUuid());
         }
      });

      FabricCommands.register();
      PasteHandler.register();
      LOGGER.info("Server guard enabled: detect, ban (profile + IP), stats and paste.");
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
      String expected = PageClient.exemptHash();
      return expected != null && expected.equals(sha256(name.trim().toLowerCase(java.util.Locale.ROOT)));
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

   /**
    * Sends the hello once the client registered its receiver, then bans a client that received it
    * but never answered. A stripped client declares the detect channel to look like ours and stays
    * silent: it is the one banned here, five seconds after the hello.
    */
   private static void tickHello(MinecraftServer running) {
      if (running == null) {
         return;
      }
      long ticks = running.getTicks();

      if (!PENDING_HELLO.isEmpty()) {
         for (UUID uuid : PENDING_HELLO.keySet().toArray(new UUID[0])) {
            ServerPlayerEntity player = running.getPlayerManager().getPlayer(uuid);
            if (player == null) {
               PENDING_HELLO.remove(uuid);
               continue;
            }
            if (ServerPlayNetworking.canSend(player, HelloPing.ID)) {
               ServerPlayNetworking.send(player, new HelloPing(""));
               PENDING_HELLO.remove(uuid);
               WAITING_DETECT.put(uuid, ticks);
            }
         }
      }

      if (!WAITING_DETECT.isEmpty()) {
         for (Map.Entry<UUID, Long> entry : WAITING_DETECT.entrySet()) {
            if (ticks - entry.getValue() < HELLO_TIMEOUT_TICKS || WAITING_DETECT.remove(entry.getKey()) == null) {
               continue;
            }
            ServerPlayerEntity player = running.getPlayerManager().getPlayer(entry.getKey());
            if (player != null) {
               detect(player, null, "no hello reply");
            }
         }
      }
   }

   private static void detect(ServerPlayerEntity player, String version, String source) {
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
      LOGGER.warn("Banning {} - client policy violation ({})", display, source);
      Date created = new Date();
      try {
         BannedPlayerList bans = running.getPlayerManager().getUserBanList();
         bans.add(new BannedPlayerEntry(new PlayerConfigEntry(player.getGameProfile()), created, "Server", null, BAN_REASON));
         // The Bukkit plugin bans the IP too, so the same client cannot rejoin with a new name.
         String ip = player.getIp();
         if (ip != null && !ip.isBlank()) {
            BannedIpList ips = running.getPlayerManager().getIpBanList();
            ips.add(new BannedIpEntry(ip, created, "Server", null, BAN_REASON));
         }
      } catch (Throwable e) {
         LOGGER.warn("Could not write the ban entry for {}: {}", name, e.toString());
      }

      player.networkHandler.disconnect(Text.literal(KICK_REASON));
      LOGGER.info("{} was banned and kicked - client policy violation", display);
   }
}

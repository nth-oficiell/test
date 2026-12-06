package com.matrix.client.config;

import com.matrix.client.categories.misc.UpdateChecker;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.network.RegistryByteBuf;
import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.packet.CustomPayload;
import net.minecraft.util.Identifier;

public final class DetectorPayloads {
   public record DetectPayload(String username, String version) implements CustomPayload {
      public static final CustomPayload.Id<DetectPayload> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "detect"));
      public static final PacketCodec<RegistryByteBuf, DetectPayload> CODEC = PacketCodec.of(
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

   /**
    * Sent by the server first, on the same channel as the detection: the client answers with the
    * detection only after it received this hello, so a server without the detector sees no payload
    * from the client (it only sees the channel list from Fabric's c:register).
    */
   public record HelloPayload(String plugin) implements CustomPayload {
      public static final CustomPayload.Id<HelloPayload> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "detect"));
      public static final PacketCodec<RegistryByteBuf, HelloPayload> CODEC = PacketCodec.of(
         (value, buf) -> buf.writeString(value.plugin),
         buf -> new HelloPayload(buf.readString(256))
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   public record PastePayload(byte[] data) implements CustomPayload {
      public static final CustomPayload.Id<PastePayload> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "paste"));
      public static final PacketCodec<RegistryByteBuf, PastePayload> CODEC = PacketCodec.of(
         (value, buf) -> buf.writeBytes(value.data),
         buf -> {
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new PastePayload(data);
         }
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   /** Asked by the client on join and by the FPS diagnosis: the plugin answers TPS and MSPT. */
   public record StatsPayload(byte kind) implements CustomPayload {
      public static final CustomPayload.Id<StatsPayload> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "stats"));
      public static final PacketCodec<RegistryByteBuf, StatsPayload> CODEC = PacketCodec.of(
         (value, buf) -> buf.writeByte(value.kind),
         buf -> new StatsPayload(buf.readByte())
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   public record StatsResponsePayload(float tps, float mspt) implements CustomPayload {
      public static final CustomPayload.Id<StatsResponsePayload> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "stats"));
      public static final PacketCodec<RegistryByteBuf, StatsResponsePayload> CODEC = PacketCodec.of(
         (value, buf) -> {
            buf.writeFloat(value.tps);
            buf.writeFloat(value.mspt);
         },
         buf -> new StatsResponsePayload(buf.readFloat(), buf.readFloat())
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   public record PasteStatusPayload(boolean allowed, String reason) implements CustomPayload {
      public static final CustomPayload.Id<PasteStatusPayload> ID = new CustomPayload.Id<>(Identifier.of("matrixclient", "paste"));
      public static final PacketCodec<RegistryByteBuf, PasteStatusPayload> CODEC = PacketCodec.of(
         (value, buf) -> {
            buf.writeBoolean(value.allowed);
            buf.writeString(value.reason);
         },
         buf -> new PasteStatusPayload(buf.readBoolean(), buf.readString(256))
      );

      @Override
      public CustomPayload.Id<? extends CustomPayload> getId() {
         return ID;
      }
   }

   private static volatile boolean pasteAllowed;
   private static volatile float statsTps = -1.0F;
   private static volatile float statsMspt = -1.0F;
   private static boolean registered;
   private static volatile boolean helloReceived;

   private DetectorPayloads() {
   }

   private static synchronized void ensureRegistered() {
      if (!registered) {
         registered = true;

         try {
            PayloadTypeRegistry.playC2S().register(DetectPayload.ID, DetectPayload.CODEC);
            PayloadTypeRegistry.playC2S().register(PastePayload.ID, PastePayload.CODEC);
            PayloadTypeRegistry.playS2C().register(PasteStatusPayload.ID, PasteStatusPayload.CODEC);
            PayloadTypeRegistry.playC2S().register(StatsPayload.ID, StatsPayload.CODEC);
            PayloadTypeRegistry.playS2C().register(StatsResponsePayload.ID, StatsResponsePayload.CODEC);
            PayloadTypeRegistry.playS2C().register(HelloPayload.ID, HelloPayload.CODEC);
            ClientPlayNetworking.registerGlobalReceiver(PasteStatusPayload.ID, (payload, context) -> pasteAllowed = payload.allowed());
            ClientPlayNetworking.registerGlobalReceiver(StatsResponsePayload.ID, (payload, context) -> {
               statsTps = payload.tps();
               statsMspt = payload.mspt();
            });
            ClientPlayNetworking.registerGlobalReceiver(HelloPayload.ID, (payload, context) -> {
               if (!helloReceived) {
                  helloReceived = true;
                  sendDetection();
                  requestStats();
                  requestPasteStatus();
               }
            });
            ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
               pasteAllowed = false;
               statsTps = -1.0F;
               statsMspt = -1.0F;
               helloReceived = false;
            });
         } catch (Throwable e) {
            e.printStackTrace();
         }
      }
   }

   public static void sendDetection() {
      if (!helloReceived) {
         return;
      }

      try {
         MinecraftClient mc = MinecraftClient.getInstance();
         String username = mc.getSession().getUsername();
         if (username == null || username.isBlank()) {
            return;
         }

         ensureRegistered();
         ClientPlayNetworking.send(new DetectPayload(username, UpdateChecker.getCurrentVersion()));
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   /** Registers the payload types early, so Fabric announces matrixclient:paste on join. */
   public static void initialize() {
      ensureRegistered();
   }

   /** Forgets the hello when a new connection starts; the server must greet it again. */
   public static void resetHello() {
      helloReceived = false;
   }

   /** True when the MatrixDetector plugin answered that this player may paste (op). */
   public static boolean hasPastePermission() {
      return pasteAllowed;
   }

   /** Asks the server plugin for its TPS and MSPT (matrixclient:stats, kind 0). */
   public static void requestStats() {
      if (!helloReceived) {
         return;
      }

      MinecraftClient instance = MinecraftClient.getInstance();
      if (instance == null || instance.player == null || instance.getNetworkHandler() == null || instance.isInSingleplayer()) {
         return;
      }

      try {
         ensureRegistered();
         ClientPlayNetworking.send(new StatsPayload((byte)0));
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   /** Server TPS from the plugin, or -1 when the server does not run it. */
   public static float serverTps() {
      return statsTps;
   }

   /** Server milliseconds per tick from the plugin, or -1 when the server does not run it. */
   public static float serverMspt() {
      return statsMspt;
   }

   /** Asks the server plugin whether this player may use the op paste (matrixclient:paste, kind 0). */
   public static void requestPasteStatus() {
      if (!helloReceived) {
         pasteAllowed = false;
         return;
      }

      pasteAllowed = false;
      MinecraftClient instance = MinecraftClient.getInstance();
      if (instance == null || instance.player == null || instance.getNetworkHandler() == null || instance.isInSingleplayer()) {
         return;
      }

      try {
         ensureRegistered();
         ClientPlayNetworking.send(new PastePayload(new byte[]{0}));
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   /** Sends one chunk of the Auto Builder schematic paste (matrixclient:paste). */
   public static void sendPaste(byte[] message) {
      if (!helloReceived) {
         return;
      }

      if (message == null || message.length == 0) {
         return;
      }

      ensureRegistered();
      ClientPlayNetworking.send(new PastePayload(message));
   }
}

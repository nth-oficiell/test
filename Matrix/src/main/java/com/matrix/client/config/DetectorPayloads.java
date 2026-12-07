package com.matrix.client.config;

import com.matrix.client.categories.misc.UpdateChecker;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public final class DetectorPayloads {
   public record DetectPayload(String username, String version) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<DetectPayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("matrixclient", "detect"));
      public static final StreamCodec<RegistryFriendlyByteBuf, DetectPayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> {
            buf.writeUtf(value.username);
            buf.writeUtf(value.version);
         },
         buf -> new DetectPayload(buf.readUtf(256), buf.readUtf(64))
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   /**
    * Sent by the server first, on the same channel as the detection: the client answers with the
    * detection only after it received this hello, so a server without the detector sees no payload
    * from the client (it only sees the channel list from Fabric's c:register).
    */
   public record HelloPayload(String plugin) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<HelloPayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("matrixclient", "detect"));
      public static final StreamCodec<RegistryFriendlyByteBuf, HelloPayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> buf.writeUtf(value.plugin),
         buf -> new HelloPayload(buf.readUtf(256))
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record PastePayload(byte[] data) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<PastePayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("matrixclient", "paste"));
      public static final StreamCodec<RegistryFriendlyByteBuf, PastePayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> buf.writeBytes(value.data),
         buf -> {
            byte[] data = new byte[buf.readableBytes()];
            buf.readBytes(data);
            return new PastePayload(data);
         }
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   /** Asked by the client on join and by the FPS diagnosis: the plugin answers TPS and MSPT. */
   public record StatsPayload(byte kind) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<StatsPayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("matrixclient", "stats"));
      public static final StreamCodec<RegistryFriendlyByteBuf, StatsPayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> buf.writeByte(value.kind),
         buf -> new StatsPayload(buf.readByte())
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record StatsResponsePayload(float tps, float mspt) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<StatsResponsePayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("matrixclient", "stats"));
      public static final StreamCodec<RegistryFriendlyByteBuf, StatsResponsePayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> {
            buf.writeFloat(value.tps);
            buf.writeFloat(value.mspt);
         },
         buf -> new StatsResponsePayload(buf.readFloat(), buf.readFloat())
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record PasteStatusPayload(boolean allowed, String reason) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<PasteStatusPayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("matrixclient", "paste"));
      public static final StreamCodec<RegistryFriendlyByteBuf, PasteStatusPayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> {
            buf.writeBoolean(value.allowed);
            buf.writeUtf(value.reason);
         },
         buf -> new PasteStatusPayload(buf.readBoolean(), buf.readUtf(256))
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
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
            PayloadTypeRegistry.serverboundPlay().register(DetectPayload.ID, DetectPayload.CODEC);
            PayloadTypeRegistry.serverboundPlay().register(PastePayload.ID, PastePayload.CODEC);
            PayloadTypeRegistry.clientboundPlay().register(PasteStatusPayload.ID, PasteStatusPayload.CODEC);
            PayloadTypeRegistry.serverboundPlay().register(StatsPayload.ID, StatsPayload.CODEC);
            PayloadTypeRegistry.clientboundPlay().register(StatsResponsePayload.ID, StatsResponsePayload.CODEC);
            PayloadTypeRegistry.clientboundPlay().register(HelloPayload.ID, HelloPayload.CODEC);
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
         Minecraft mc = Minecraft.getInstance();
         String username = mc.getUser().getName();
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

      Minecraft instance = Minecraft.getInstance();
      if (instance == null || instance.player == null || instance.getConnection() == null || instance.isLocalServer()) {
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
      Minecraft instance = Minecraft.getInstance();
      if (instance == null || instance.player == null || instance.getConnection() == null || instance.isLocalServer()) {
         return;
      }

      try {
         ensureRegistered();
         ClientPlayNetworking.send(new PastePayload(new byte[]{0}));
      } catch (Throwable e) {
         e.printStackTrace();
      }
   }

   /** Sends one chunk of the Auto PipelineBuilder schematic paste (matrixclient:paste). */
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

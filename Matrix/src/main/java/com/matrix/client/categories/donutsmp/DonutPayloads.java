package com.matrix.client.categories.donutsmp;

import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import com.matrix.client.utils.DonutActivityStore;
import com.matrix.client.utils.DonutBaseStore;

public final class DonutPayloads {
   public record BasesPayload(byte[] data) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<BasesPayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("donutlarp", "bases"));
      public static final StreamCodec<RegistryFriendlyByteBuf, BasesPayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> buf.writeByteArray(value.data),
         buf -> {
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return new BasesPayload(bytes);
         }
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   public record ActivityPayload(byte[] data) implements CustomPacketPayload {
      public static final CustomPacketPayload.Type<ActivityPayload> ID = new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("donutlarp", "activity"));
      public static final StreamCodec<RegistryFriendlyByteBuf, ActivityPayload> CODEC = StreamCodec.ofMember(
         (value, buf) -> buf.writeByteArray(value.data),
         buf -> {
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return new ActivityPayload(bytes);
         }
      );

      @Override
      public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
         return ID;
      }
   }

   private DonutPayloads() {
   }

   public static void register() {
      try {
         PayloadTypeRegistry.clientboundPlay().register(BasesPayload.ID, BasesPayload.CODEC);
      } catch (Throwable e) {
         System.err.println("[Matrix] failed to register a donut payload: " + e);
      }
      try {
         PayloadTypeRegistry.clientboundPlay().register(ActivityPayload.ID, ActivityPayload.CODEC);
      } catch (Throwable e) {
         System.err.println("[Matrix] failed to register a donut payload: " + e);
      }
      try {
         ClientPlayNetworking.registerGlobalReceiver(BasesPayload.ID, (payload, context) ->
            context.client().execute(() -> DonutBaseStore.handle(payload.data())));
      } catch (Throwable e) {
         System.err.println("[Matrix] failed to register a donut payload: " + e);
      }
      try {
         ClientPlayNetworking.registerGlobalReceiver(ActivityPayload.ID, (payload, context) ->
            context.client().execute(() -> DonutActivityStore.handle(payload.data())));
      } catch (Throwable e) {
         System.err.println("[Matrix] failed to register a donut payload: " + e);
      }
   }
}

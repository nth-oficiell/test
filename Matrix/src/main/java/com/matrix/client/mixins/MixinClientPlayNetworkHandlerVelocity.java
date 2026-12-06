package com.matrix.client.mixins;

import com.matrix.client.categories.combat.Velocity;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.entity.Entity;
import net.minecraft.network.packet.s2c.play.EntityVelocityUpdateS2CPacket;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scales the knockback packet before the client applies it to you. */
@Mixin({ClientPlayNetworkHandler.class})
public class MixinClientPlayNetworkHandlerVelocity {
   @Inject(method = {"method_11132(Lnet/minecraft/class_2743;)V"}, at = {@At("HEAD")}, cancellable = true)
   private void matrixVelocityReduce(EntityVelocityUpdateS2CPacket packet, CallbackInfo callbackInfo) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.world == null || client.player == null) {
         return;
      }

      Entity entity = client.world.getEntityById(packet.getEntityId());
      if (entity != client.player) {
         return;
      }

      double horizontal = Velocity.scaleHorizontal();
      double vertical = Velocity.scaleVertical();
      if (horizontal == 1.0 && vertical == 1.0) {
         return;
      }

      Vec3d velocity = packet.getVelocity();
      client.player.setVelocityClient(new Vec3d(velocity.x * horizontal, velocity.y * vertical, velocity.z * horizontal));
      callbackInfo.cancel();
   }
}

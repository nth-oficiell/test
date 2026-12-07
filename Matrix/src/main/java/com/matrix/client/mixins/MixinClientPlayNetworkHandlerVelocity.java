package com.matrix.client.mixins;

import com.matrix.client.categories.combat.Velocity;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Scales the knockback packet before the client applies it to you. */
@Mixin({ClientPacketListener.class})
public class MixinClientPlayNetworkHandlerVelocity {
   @Inject(method = {"method_11132(Lnet/minecraft/class_2743;)V"}, at = {@At("HEAD")}, cancellable = true)
   private void matrixVelocityReduce(ClientboundSetEntityMotionPacket packet, CallbackInfo callbackInfo) {
      Minecraft client = Minecraft.getInstance();
      if (client.level == null || client.player == null) {
         return;
      }

      Entity entity = client.level.getEntity(packet.getId());
      if (entity != client.player) {
         return;
      }

      double horizontal = Velocity.scaleHorizontal();
      double vertical = Velocity.scaleVertical();
      if (horizontal == 1.0 && vertical == 1.0) {
         return;
      }

      Vec3 velocity = packet.getMovement();
      client.player.lerpMotion(new Vec3(velocity.x * horizontal, velocity.y * vertical, velocity.z * horizontal));
      callbackInfo.cancel();
   }
}

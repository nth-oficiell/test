package com.matrix.client.mixins;

import com.matrix.client.entity.ClientThreadUtils;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({ClientPacketListener.class})
public class MixinClientPlayNetworkHandlerCombat {
   @Inject(
      method = {"method_11132(Lnet/minecraft/class_2743;)V"},
      at = {@At("TAIL")}
   )
   private void matrixSelfVelocity(ClientboundSetEntityMotionPacket entityVelocityUpdateS2CPacke, CallbackInfo callbackInfo) {
      ClientThreadUtils.handleInstanceThread(entityVelocityUpdateS2CPacke.getId());
   }

   @Inject(
      method = {"method_11124(Lnet/minecraft/class_2664;)V"},
      at = {@At("TAIL")}
   )
   private void matrixSelfExplosion(ClientboundExplodePacket explosionS2CPacket, CallbackInfo callbackInfo) {
      explosionS2CPacket.playerKnockback().ifPresent(ClientThreadUtils::handleThreadInstance);
   }
}

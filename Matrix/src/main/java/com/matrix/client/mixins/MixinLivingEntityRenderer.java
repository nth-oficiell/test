package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.combat.SilentAim;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.world.entity.LivingEntity;
import ai.auth.Module;

@Mixin({LivingEntityRenderer.class})
public class MixinLivingEntityRenderer {
   @Inject(
      method = {"method_62355(Lnet/minecraft/class_1309;Lnet/minecraft/class_10042;F)V"},
      at = {@At("TAIL")}
   )
   private void matrix_silentAimPose(LivingEntity renderedEntity, LivingEntityRenderState livingEntityRenderState, float tickDelta, CallbackInfo callbackInfo) {
      if (renderedEntity == Module.mc.player) {
         if (SilentAim.isRevealPoseActive()) {
            livingEntityRenderState.bodyRot = SilentAim.getLockedYaw();
            livingEntityRenderState.yRot = 0.0F;
            livingEntityRenderState.xRot = SilentAim.getLockedPitch();
         }
      }
   }
}

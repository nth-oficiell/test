package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.utils.CrystalPvpTickController;
import com.matrix.client.utils.SwordPlayer;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.blaze3d.platform.FramerateLimitTracker.FramerateThrottleReason;

@Mixin({FramerateLimitTracker.class})
public class MixinInactivityFpsLimiter {
   @Inject(
      method = {"method_66514()Lnet/minecraft/class_9919$class_10601;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrixBotKeepsFrames(CallbackInfoReturnable<FramerateThrottleReason> callbackInfoReturnable) {
      if (CrystalPvpTickController.isGloballyEngaged()) {
         callbackInfoReturnable.setReturnValue(FramerateThrottleReason.NONE);
      } else if (SwordPlayer.isFightActive()) {
         callbackInfoReturnable.setReturnValue(FramerateThrottleReason.NONE);
      }
   }
}

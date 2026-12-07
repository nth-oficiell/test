package com.matrix.client.mixins;

import com.matrix.client.categories.movement.NoSlow;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Restores horizontal speed after vanilla applies the 0.2 use-item factor (method_6007 = tick). */
@Mixin({LocalPlayer.class})
public class MixinClientPlayerEntityNoSlow {
   @Inject(method = {"method_6007()V"}, at = {@At("TAIL")})
   private void matrixNoSlow(CallbackInfo callbackInfo) {
      LocalPlayer self = (LocalPlayer)(Object)this;
      if (!NoSlow.active() || !self.isUsingItem()) {
         return;
      }

      Vec3 velocity = self.getDeltaMovement();
      double vanilla = NoSlow.vanillaFactor();
      double target = NoSlow.target();
      if (vanilla <= 0.0 || target <= vanilla) {
         return;
      }

      double ratio = target / vanilla;
      self.setDeltaMovement(velocity.x * ratio, velocity.y, velocity.z * ratio);
   }
}

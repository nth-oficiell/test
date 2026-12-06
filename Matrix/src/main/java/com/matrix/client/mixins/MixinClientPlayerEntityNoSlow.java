package com.matrix.client.mixins;

import com.matrix.client.categories.movement.NoSlow;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Restores horizontal speed after vanilla applies the 0.2 use-item factor (method_6007 = tick). */
@Mixin({ClientPlayerEntity.class})
public class MixinClientPlayerEntityNoSlow {
   @Inject(method = {"method_6007()V"}, at = {@At("TAIL")})
   private void matrixNoSlow(CallbackInfo callbackInfo) {
      ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
      if (!NoSlow.active() || !self.isUsingItem()) {
         return;
      }

      Vec3d velocity = self.getVelocity();
      double vanilla = NoSlow.vanillaFactor();
      double target = NoSlow.target();
      if (vanilla <= 0.0 || target <= vanilla) {
         return;
      }

      double ratio = target / vanilla;
      self.setVelocity(velocity.x * ratio, velocity.y, velocity.z * ratio);
   }
}

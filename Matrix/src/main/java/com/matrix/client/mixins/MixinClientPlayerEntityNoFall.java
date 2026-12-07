package com.matrix.client.mixins;

import com.matrix.client.categories.movement.NoFall;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Spoofs onGround on every movement packet while falling (method_3136 = sendMovementPackets). */
@Mixin({LocalPlayer.class})
public class MixinClientPlayerEntityNoFall {
   @Unique
   private boolean matrixWasOnGround;

   @Inject(method = {"method_3136()V"}, at = {@At("HEAD")})
   private void matrixNoFall(CallbackInfo callbackInfo) {
      LocalPlayer self = (LocalPlayer)(Object)this;
      this.matrixWasOnGround = self.onGround();
      if (!NoFall.shouldSpoof(self)) {
         return;
      }

      self.setOnGround(true);
      if (NoFall.shouldClearDistance()) {
         self.fallDistance = 0.0F;
      }
   }

   /** Puts the real onGround back for the rest of the tick (Bridge, Auto MLG, jump logic). */
   @Inject(method = {"method_3136()V"}, at = {@At("RETURN")})
   private void matrixNoFallRestore(CallbackInfo callbackInfo) {
      LocalPlayer self = (LocalPlayer)(Object)this;
      if (self.onGround() != this.matrixWasOnGround) {
         self.setOnGround(this.matrixWasOnGround);
      }
   }
}

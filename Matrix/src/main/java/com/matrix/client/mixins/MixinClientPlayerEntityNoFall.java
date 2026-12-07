package com.matrix.client.mixins;

import com.matrix.client.categories.movement.NoFall;
import net.minecraft.client.network.ClientPlayerEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Spoofs onGround on every movement packet while falling (method_3136 = sendMovementPackets). */
@Mixin({ClientPlayerEntity.class})
public class MixinClientPlayerEntityNoFall {
   @Unique
   private boolean matrixWasOnGround;

   @Inject(method = {"method_3136()V"}, at = {@At("HEAD")})
   private void matrixNoFall(CallbackInfo callbackInfo) {
      ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
      this.matrixWasOnGround = self.isOnGround();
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
      ClientPlayerEntity self = (ClientPlayerEntity)(Object)this;
      if (self.isOnGround() != this.matrixWasOnGround) {
         self.setOnGround(this.matrixWasOnGround);
      }
   }
}

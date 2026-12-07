package com.matrix.client.mixins;

import com.matrix.client.world.MathClampUtils;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.SwordInspect;
import ai.auth.Module;

@Mixin({LivingEntity.class})
public abstract class MixinLivingEntity {
   @Inject(
      method = {"method_6043()V"},
      at = {@At("TAIL")}
   )
   private void matrixJumpMoveFix(CallbackInfo callbackInfo) {
      if (((Object) this) == Module.mc.player) {
         if (MathClampUtils.isClampSettled()) {
            LivingEntity self = (LivingEntity)((net.minecraft.world.entity.LivingEntity) (Object) (this));
            if (self.isSprinting()) {
               float real = self.getYRot() * (float) (Math.PI / 180.0);
               float srv = MathClampUtils.getYaw() * (float) (Math.PI / 180.0);
               Vec3 v = self.getDeltaMovement();
               double nx = v.x + Mth.sin(real) * 0.2 - Mth.sin(srv) * 0.2;
               double nz = v.z - Mth.cos(real) * 0.2 + Mth.cos(srv) * 0.2;
               self.setDeltaMovement(nx, v.y, nz);
            }
         }
      }
   }

   @Inject(
      method = {"method_23667(Lnet/minecraft/class_1268;Z)V"},
      at = {@At("TAIL")}
   )
   private void matrix$knifeSwing(InteractionHand hand, boolean matrixknifeSwingFlag, CallbackInfo callbackInfo) {
      LivingEntity self = (LivingEntity)((net.minecraft.world.entity.LivingEntity) (Object) (this));
      if (self.swinging && self.swingTime == -1 && self.swingingArm == hand) {
         SwordInspect.handle(self, hand);
      }
   }
}

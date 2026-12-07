package com.matrix.client.mixins;

import com.matrix.client.render.ClampMatrixUtils;
import com.matrix.client.render.ClampMatrixUtils.Rig;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;
import com.matrix.client.categories.movement.Freecam;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.DeltaAngle;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

@Mixin({Camera.class})
public abstract class MixinCamera {
   @Shadow
   private boolean detached;
   @Shadow
   private Vec3 position;
   @Shadow
   private float yRot;
   @Shadow
   private float xRot;
   private DeltaAngle cachedEvent;
   private float capturedTickDelta;
   private boolean dispatchedThisUpdate;

   @Shadow
   protected abstract void setPosition(Vec3 vec);

   @Shadow
   protected abstract void setPosition(double posValue, double posValue2, double posValue3);

   @Shadow
   protected abstract void setRotation(float rotationValue, float rotationValue2);

   @Shadow
   protected abstract void move(float mixinCameraValue, float mixinCameraValue2, float side);

   @Shadow
   private float getMaxZoom(float clipToValue) {
      throw new AssertionError();
   }

   @Inject(
      method = {"method_19321(Lnet/minecraft/class_1937;Lnet/minecraft/class_1297;ZZF)V"},
      at = {@At("HEAD")}
   )
   private void captureTickDelta(Level world, Entity entity, boolean captureTickFlag, boolean captureTickFlag2, float capturedTickDelta, CallbackInfo callbackInfo) {
      this.capturedTickDelta = capturedTickDelta;
      this.dispatchedThisUpdate = false;
   }

   @ModifyArgs(
      method = {"method_19321(Lnet/minecraft/class_1937;Lnet/minecraft/class_1297;ZZF)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4184;method_19325(FF)V"
      )
   )
   private void modifyRotation(Args args) {
      if (!this.dispatchedThisUpdate) {
         float defYaw = (Float)args.get(0);
         float defPitch = (Float)args.get(1);
         this.dispatchCameraEvent(defYaw, defPitch);
      }

      if (this.cachedEvent != null && this.cachedEvent.isFlag()) {
         args.set(0, this.cachedEvent.getAngleDegrees());
         args.set(1, this.cachedEvent.getLerp());
      }
   }

   @ModifyArgs(
      method = {"method_19321(Lnet/minecraft/class_1937;Lnet/minecraft/class_1297;ZZF)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_4184;method_19327(DDD)V"
      )
   )
   private void modifyPos(Args args) {
      if (!this.dispatchedThisUpdate) {
         Entity entity = Minecraft.getInstance().getCameraEntity();
         float y = entity != null ? entity.getViewYRot(this.capturedTickDelta) : 0.0F;
         float p = entity != null ? entity.getViewXRot(this.capturedTickDelta) : 0.0F;
         this.dispatchCameraEvent(y, p);
      }

      if (this.cachedEvent != null && this.cachedEvent.isFlag() && this.cachedEvent.isAngleInitialized()) {
         args.set(0, this.cachedEvent.getAmount());
         args.set(1, this.cachedEvent.getPreviousAngleDegrees());
         args.set(2, this.cachedEvent.getDeltaAngleAmount());
      }
   }

   private void dispatchCameraEvent(float dispatchCameraValue, float defPitch) {
      this.cachedEvent = new DeltaAngle(0.0, 0.0, 0.0, dispatchCameraValue, defPitch, this.capturedTickDelta);
      ModuleRegistry.dispatchCameraAngle(this.cachedEvent);
      this.dispatchedThisUpdate = true;
   }

   @Inject(
      method = {"method_19321(Lnet/minecraft/class_1937;Lnet/minecraft/class_1297;ZZF)V"},
      at = {@At("TAIL")}
   )
   private void matrixFreecamView(Level world, Entity entity, boolean matrixFreecamFlag, boolean matrixFreecamFlag2, float matrixFreecamValue, CallbackInfo callbackInfo) {
      if (Freecam.isInstanceFlag()) {
         Freecam freecam = Freecam.getInstance();
         this.setRotation(freecam.getLerpForFloat(matrixFreecamValue), freecam.getLerp(matrixFreecamValue));
         this.setPosition(freecam.getLerpAmount(matrixFreecamValue));
      } else if (ClampMatrixUtils.isFrameCamera() && entity != null && this.position != null) {
         try {
            Rig rig = ClampMatrixUtils.getAmountDegrees(entity, matrixFreecamValue, this.position.x, this.position.y, this.position.z, this.yRot, this.xRot);
            if (rig.degreesActive) {
               this.detached = true;
            }

            this.setRotation(rig.degreesAmount, rig.rigAmount);
            this.setPosition(rig.clampAmount, rig.posY, rig.posZ);
            if (rig.rigDistance > 0.001F) {
               float back = ClampMatrixUtils.getClampAmount(this.getMaxZoom(rig.rigDistance), rig.rigDistance);
               float side = ClampMatrixUtils.getAmountClamp(rig, back * rig.matrixFreecamAmount);
               if (side > 0.001F) {
                  this.move(0.0F, 0.0F, side);
                  back = Math.min(back, this.getMaxZoom(back));
               }

               this.move(-back, 0.0F, 0.0F);
            }
         } catch (Throwable e) {
            ClampMatrixUtils.handleFrameClamp("camera", e);
         }
      }
   }
}

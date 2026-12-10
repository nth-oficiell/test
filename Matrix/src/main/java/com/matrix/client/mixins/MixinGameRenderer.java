package com.matrix.client.mixins;

import com.matrix.client.render.ClampMatrixUtils;
import com.matrix.client.render.FramebufferSimpleUtils;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import net.minecraft.client.Camera;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import com.matrix.client.compat.PerspectiveProjectionMatrixBuffer;
import net.minecraft.client.renderer.fog.FogRenderer;
import net.minecraft.client.renderer.fog.FogRenderer.FogMode;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.misc.FOVSlider;
import com.matrix.client.categories.visuals.Cinematic;
import com.matrix.client.categories.misc.Zoom;
import com.matrix.client.categories.movement.Freecam;
import com.matrix.client.utils.FpsHistory;
import com.matrix.client.categories.visuals.NameTags;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.FovOptionsUtils;

@Mixin({GameRenderer.class})
public abstract class MixinGameRenderer {
   @Shadow
   @Final
   private Camera mainCamera;
   @Shadow
   @Final
   private GuiRenderer guiRenderer;
   @Shadow
   @Final
   private FogRenderer fogRenderer;

   @ModifyExpressionValue(
      method = {"method_3172(FZLorg/joml/Matrix4f;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_5498;method_31034()Z"
      )}
   )
   private boolean matrixFreecamHands(boolean matrixFreecamFlag) {
      if (Freecam.isInstanceFlag()) {
         return Freecam.isBaseInstanceBooleanBase();
      } else {
         return ClampMatrixUtils.isFrameCamera() ? false : matrixFreecamFlag;
      }
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At("HEAD")}
   )
   private void matrix$gui3dFrame(DeltaTracker renderTickCounter, boolean matrixgui3dFrameFlag, CallbackInfo callbackInfo) {
      FpsHistory.updateTimeAmount();
      ClampMatrixUtils.updateFrameFlag();
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_437;method_47413(Lnet/minecraft/class_332;IIF)V"
      )}
   )
   private void matrix$gui3dBegin(DeltaTracker renderTickCounter, boolean matrixgui3dBeginFlag, CallbackInfo callbackInfo) {
      if (ClampMatrixUtils.isFlagFrame()) {
         try {
            this.guiRenderer.render(this.fogRenderer.getBuffer(FogMode.NONE));
         } catch (Throwable e) {
            ClampMatrixUtils.handleFlag(e);
         }
      }

      FramebufferSimpleUtils.updateFramebufferSimple();
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11228;method_70890(Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V",
         shift = Shift.AFTER
      )}
   )
   private void matrix$gui3dEnd(DeltaTracker renderTickCounter, boolean matrixgui3dEndFlag, CallbackInfo callbackInfo) {
      FramebufferSimpleUtils.updateCompositeFramebuffer();
   }

   @Inject(
      method = {"method_3192(Lnet/minecraft/class_9779;Z)V"},
      at = {@At("RETURN")}
   )
   private void matrix$gui3dLeave(DeltaTracker renderTickCounter, boolean matrixgui3dLeaveFlag, CallbackInfo callbackInfo) {
      FramebufferSimpleUtils.updateCompositeBegin();
   }

   @WrapOperation(
      method = {"method_3188(Lnet/minecraft/class_9779;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11286;method_71123(Lorg/joml/Matrix4f;)Lcom/mojang/blaze3d/buffers/GpuBufferSlice;"
      )
   )
   private GpuBufferSlice matrix_captureProjection(PerspectiveProjectionMatrixBuffer rawProjectionMatrix, Matrix4f matrix, Operation<GpuBufferSlice> original) {
      NameTags.MATRIX4F.set(matrix);
      return original.call(rawProjectionMatrix, matrix);
   }

   @Inject(
      method = {"method_3188(Lnet/minecraft/class_9779;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_3695;method_15405(Ljava/lang/String;)V",
         ordinal = 1
      )}
   )
   private void onWorldRender(DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      Camera cam = Module.mc.gameRenderer.getMainCamera();
      NameTags.MATRIX4_FMATRIX4F.identity();
      NameTags.MATRIX4F3.set(new Matrix4f().rotation(cam.rotation().conjugate(new Quaternionf())));
   }

   @ModifyReturnValue(
      method = {"method_3196(Lnet/minecraft/class_4184;FZ)F"},
      at = {@At("RETURN")}
   )
   private float matrix_customFovAndZoom(float matrixCustomValue, @Local(argsOnly = true) boolean matrixCustomFlag) {
      float result = matrixCustomValue;
      FOVSlider customFov = (FOVSlider)ModuleRegistry.getModule(FOVSlider.class);
      if (customFov != null && customFov.isEnabled()) {
         result = customFov.getFovTime(matrixCustomValue);
      }

      Cinematic cinematic = (Cinematic)ModuleRegistry.getModule(Cinematic.class);
      if (cinematic != null && cinematic.isEnabled()) {
         result = cinematic.applyFov(result);
      }

      Zoom zoom = (Zoom)ModuleRegistry.getModule(Zoom.class);
      if (zoom != null) {
         double factor = zoom.getToggleHold();
         if (factor > 1.0001) {
            result = (float)(result / factor);
         }
      }

      if (matrixCustomFlag && ClampMatrixUtils.isFrameCamera()) {
         result = ClampMatrixUtils.getPanelsFrame(result);
      }

      if (matrixCustomFlag) {
         FovOptionsUtils.handleAmount(result);
      }

      return result;
   }

   @Inject(
      method = {"method_3202()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onShouldRenderBlockOutline(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (Freecam.isInstanceFlag() || ClampMatrixUtils.isFrameCamera()) {
         callbackInfoReturnable.setReturnValue(false);
      }
   }
}

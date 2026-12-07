package com.matrix.client.mixins;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Camera;
import net.minecraft.client.CloudStatus;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.CustomSky;

@Mixin({LevelRenderer.class})
public abstract class MixinWorldRendererCustomSky {
   @Shadow
   @Final
   private LevelTargetBundle targets;

   @Inject(
      method = {"method_62200(Lnet/minecraft/class_9909;Lnet/minecraft/class_4184;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$customSky(FrameGraphBuilder frameGraphBuilder, Camera camera, GpuBufferSlice gpuBufferSlice, CallbackInfo callbackInfo) {
      CustomSky sf = CustomSky.getCustomSky();
      if (sf != null) {
         float vis = sf.getAmount();
         if (!(vis < 1.0F)) {
            this.matrix$addSkyPass(frameGraphBuilder, gpuBufferSlice, sf, 1.0F);
            callbackInfo.cancel();
         }
      }
   }

   @Inject(
      method = {"method_62200(Lnet/minecraft/class_9909;Lnet/minecraft/class_4184;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;)V"},
      at = {@At("RETURN")}
   )
   private void matrix$customSkyFade(FrameGraphBuilder frameGraphBuilder, Camera camera, GpuBufferSlice gpuBufferSlice, CallbackInfo callbackInfo) {
      CustomSky sf = CustomSky.getCustomSky();
      if (sf != null) {
         float vis = sf.getEasedFade();
         if (!(vis <= 0.0F) && !(vis >= 1.0F)) {
            this.matrix$addSkyPass(frameGraphBuilder, gpuBufferSlice, sf, vis);
         }
      }
   }

   @Unique
   private void matrix$addSkyPass(FrameGraphBuilder frameGraphBuilder, GpuBufferSlice shaderFog, CustomSky customSky, float matrixaddSkyValue) {
      FramePass framePass = frameGraphBuilder.addPass("matrix_custom_sky");
      this.targets.main = framePass.readsAndWrites(this.targets.main);
      framePass.executes(() -> {
         RenderSystem.setShaderFog(shaderFog);
         customSky.handleFramebufferWindow(matrixaddSkyValue);
      });
   }

   @Inject(
      method = {"method_62204(Lnet/minecraft/class_9909;Lnet/minecraft/class_4063;Lnet/minecraft/class_243;JFIF)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$customSkyClouds(
      FrameGraphBuilder frameGraphBuilder, CloudStatus cloudRenderMode, Vec3 vec, long matrixcustomSkyValue, float matrixcustomSkyValue2, int matrixcustomSkyValue3, float matrixcustomSkyValue4, CallbackInfo callbackInfo
   ) {
      CustomSky sf = CustomSky.getCustomSky();
      if (sf != null && sf.isMax()) {
         callbackInfo.cancel();
      }
   }
}

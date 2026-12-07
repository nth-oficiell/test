package com.matrix.client.mixins;

import com.matrix.client.render.VectorDotUtils;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.framegraph.FramePass;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LevelTargetBundle;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({LevelRenderer.class})
public abstract class MixinWorldRendererTracers {
   @Shadow
   @Final
   private LevelTargetBundle targets;

   @Inject(
      method = {"method_62199(Lnet/minecraft/class_9909;Lnet/minecraft/class_12075;Lcom/mojang/blaze3d/buffers/GpuBufferSlice;Lorg/joml/Matrix4f;)V"},
      at = {@At("HEAD")},
      require = 0
   )
   private void matrix$tracerPass(FrameGraphBuilder frameGraphBuilder, CameraRenderState cameraRenderState, GpuBufferSlice shaderFog, Matrix4f matrix4f, CallbackInfo callbackInfo) {
      FramePass pass = frameGraphBuilder.addPass("matrix_tracers");
      this.targets.main = pass.readsAndWrites(this.targets.main);
      pass.executes(() -> {
         RenderSystem.setShaderFog(shaderFog);
         VectorDotUtils.updateDrawImmediate();
      });
   }
}

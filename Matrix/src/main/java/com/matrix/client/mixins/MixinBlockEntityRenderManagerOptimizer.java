package com.matrix.client.mixins;

import com.matrix.client.categories.misc.Optimizer;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Distance culling for block entities (chests, signs, banners, skulls, beds, ...). */
@Mixin({BlockEntityRenderDispatcher.class})
public class MixinBlockEntityRenderManagerOptimizer {
   @Inject(
      method = {"method_3555(Lnet/minecraft/class_11954;Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_12075;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$optimizerCullBlockEntity(
      BlockEntityRenderState state,
      PoseStack matrices,
      SubmitNodeCollector queue,
      CameraRenderState cameraState,
      CallbackInfo callbackInfo
   ) {
      if (Optimizer.shouldCullBlockEntity(state.blockPos, cameraState.pos)) {
         callbackInfo.cancel();
      }
   }
}

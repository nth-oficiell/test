package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.NoFarmLag;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

@Mixin({LevelRenderer.class})
public class MixinWorldRendererFarmLag {
   @Inject(
      method = {"method_8570(Lnet/minecraft/class_1922;Lnet/minecraft/class_2338;Lnet/minecraft/class_2680;Lnet/minecraft/class_2680;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$noFarmLagSkipRebuild(BlockGetter blockView, BlockPos pos2, BlockState state, BlockState blockState, int matrixnoFarmValue, CallbackInfo callbackInfo) {
      if (state != blockState && state.getBlock() == blockState.getBlock() && NoFarmLag.canRedstoneTorch(blockState)) {
         callbackInfo.cancel();
      }
   }
}

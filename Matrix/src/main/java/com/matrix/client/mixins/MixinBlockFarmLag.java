package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.visuals.NoFarmLag;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

@Mixin({Block.class})
public class MixinBlockFarmLag {
   @Inject(
      method = {"method_9607(Lnet/minecraft/class_2680;Lnet/minecraft/class_2680;Lnet/minecraft/class_2350;)Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void matrix$noFarmLagUncull(BlockState currentState, BlockState neighborState, Direction direction, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (NoFarmLag.canRedstoneTorch(neighborState)) {
         callbackInfoReturnable.setReturnValue(true);
      }
   }
}

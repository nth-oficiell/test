package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.NoFarmLag;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.state.BlockState;

@Mixin({RedStoneWireBlock.class})
public class MixinRedstoneWireFarmLag {
   @Inject(
      method = {"method_9496(Lnet/minecraft/class_2680;Lnet/minecraft/class_1937;Lnet/minecraft/class_2338;Lnet/minecraft/class_5819;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$noFarmLagDustParticles(BlockState blockState, Level world, BlockPos pos2, RandomSource random, CallbackInfo callbackInfo) {
      if (world.isClientSide() && NoFarmLag.canRedstoneTorch(blockState)) {
         callbackInfo.cancel();
      }
   }
}

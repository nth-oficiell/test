package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.bots.AutoBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

@Mixin({Level.class})
public class MixinWorldSetBlockState {
   @Inject(
      method = {"method_30092(Lnet/minecraft/class_2338;Lnet/minecraft/class_2680;II)Z"},
      at = {@At("HEAD")}
   )
   private void matrixContentHash(BlockPos pos, BlockState newState, int flags, int maxUpdateDepth, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      Level self = (Level)((net.minecraft.world.level.Level) (Object) (this));
      if (self.isClientSide()) {
         BlockState old = self.getBlockState(pos);
         if (old != newState) {
            AutoBuilder.onBlockStateChanged(pos, old, newState);
         }
      }
   }
}

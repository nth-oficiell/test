package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.misc.Fastbreak;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import ai.auth.ModuleRegistry;

@Mixin({MultiPlayerGameMode.class})
public abstract class MixinClientPlayerInteractionManagerProbe {
   @Inject(
      method = {"method_2899(Lnet/minecraft/class_2338;)Z"},
      at = {@At("HEAD")}
   )
   private void matrixOnBreakBlock(BlockPos pos2, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      Fastbreak fb = (Fastbreak)ModuleRegistry.getModule(Fastbreak.class);
      if (fb != null && fb.isEnabled() && fb.isBase()) {
         Minecraft mc = Minecraft.getInstance();
         if (mc.level != null) {
            BlockState original = mc.level.getBlockState(pos2);
            if (!original.isAir()) {
               fb.handlePaceToggle(pos2.immutable(), original);
            }
         }
      }
   }
}

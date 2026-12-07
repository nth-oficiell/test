package com.matrix.client.mixins;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.matrix.client.categories.visuals.NoFarmLag;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

@Mixin({Entity.class})
public class MixinEntityFarmLag {
   @WrapWithCondition(
      method = {"method_5746()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1937;method_8406(Lnet/minecraft/class_2394;DDDDDD)V"
      )}
   )
   private boolean matrix$noFarmLagSplash(Level world, ParticleOptions particleEffect, double matrixnoFarmValue, double matrixnoFarmValue2, double matrixnoFarmValue3, double matrixnoFarmValue4, double matrixnoFarmValue5, double matrixnoFarmValue6) {
      if (!world.isClientSide()) {
         return true;
      } else {
         NoFarmLag module = NoFarmLag.getNoFarmLag();
         return module == null || !module.canBase((Entity)((net.minecraft.world.entity.Entity) (Object) (this)));
      }
   }
}

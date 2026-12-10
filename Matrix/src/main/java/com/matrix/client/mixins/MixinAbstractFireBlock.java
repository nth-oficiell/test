package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.matrix.client.categories.visuals.CustomFlame;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;

@Mixin({BaseFireBlock.class})
public class MixinAbstractFireBlock {
   @WrapOperation(
      method = {"method_9496(Lnet/minecraft/class_2680;Lnet/minecraft/class_1937;Lnet/minecraft/class_2338;Lnet/minecraft/class_5819;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1937;method_8406(Lnet/minecraft/class_2394;DDDDDD)V"
      )
   )
   private void matrix_suppressFireSmoke(Level world, ParticleOptions particleEffect, double x, double y, double z, double velocityX, double velocityY, double velocityZ, Operation<Void> original) {
      if (!CustomFlame.isBaseRestyleWorldFire()) {
         original.call(world, particleEffect, x, y, z, velocityX, velocityY, velocityZ);
      }
   }
}

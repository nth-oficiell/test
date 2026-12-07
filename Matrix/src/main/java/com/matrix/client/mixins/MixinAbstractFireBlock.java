package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.matrix.client.categories.visuals.CustomFlame;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;

@Mixin({BaseFireBlock.class})
public class MixinAbstractFireBlock {
   @Redirect(
      method = {"method_9496(Lnet/minecraft/class_2680;Lnet/minecraft/class_1937;Lnet/minecraft/class_2338;Lnet/minecraft/class_5819;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1937;method_8406(Lnet/minecraft/class_2394;DDDDDD)V"
      )
   )
   private void matrix_suppressFireSmoke(Level world, ParticleOptions particleEffect, double x, double y, double z, double velocityX, double velocityY, double velocityZ) {
      if (!CustomFlame.isBaseRestyleWorldFire()) {
         world.addParticle(particleEffect, x, y, z, velocityX, velocityY, velocityZ);
      }
   }
}

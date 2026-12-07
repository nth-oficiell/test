package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import com.matrix.client.categories.misc.BoatFly;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import ai.auth.ModuleRegistry;

@Mixin({AbstractBoat.class})
public class MixinAbstractBoatEntity {
   @Redirect(
      method = {"method_5773()V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_10255;method_5784(Lnet/minecraft/class_1313;Lnet/minecraft/class_243;)V"
      )
   )
   private void matrixBoatFlyMove(AbstractBoat abstractBoatEntity, MoverType movementType, Vec3 vec) {
      BoatFly boatFly = (BoatFly)ModuleRegistry.getModule(BoatFly.class);
      if (boatFly == null || !boatFly.isEnabled() || !boatFly.canPressedOptions(abstractBoatEntity, movementType)) {
         abstractBoatEntity.move(movementType, vec);
      }
   }
}

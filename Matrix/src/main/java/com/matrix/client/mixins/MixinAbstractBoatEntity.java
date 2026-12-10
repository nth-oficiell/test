package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.matrix.client.categories.misc.BoatFly;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;
import net.minecraft.world.phys.Vec3;
import ai.auth.ModuleRegistry;

@Mixin({AbstractBoat.class})
public class MixinAbstractBoatEntity {
   @WrapOperation(
      method = {"method_5773()V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_10255;method_5784(Lnet/minecraft/class_1313;Lnet/minecraft/class_243;)V"
      )
   )
   private void matrixBoatFlyMove(AbstractBoat abstractBoatEntity, MoverType movementType, Vec3 vec, Operation<Void> original) {
      BoatFly boatFly = (BoatFly)ModuleRegistry.getModule(BoatFly.class);
      if (boatFly == null || !boatFly.isEnabled() || !boatFly.canPressedOptions(abstractBoatEntity, movementType)) {
         original.call(abstractBoatEntity, movementType, vec);
      }
   }
}

package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.movement.Freecam;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;

@Mixin({KeyMapping.class})
public class MixinKeyBinding {
   @Inject(
      method = {"method_1434()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void freecam_blockInputs(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (Freecam.isInstanceFlag()) {
         if (!Freecam.isFlag()) {
            KeyMapping self = (KeyMapping)((net.minecraft.client.KeyMapping) (Object) (this));
            if (this.isMovementKey(self)) {
               callbackInfoReturnable.setReturnValue(false);
            }
         }
      }
   }

   private boolean isMovementKey(KeyMapping keyBinding) {
      Options o = Minecraft.getInstance().options;
      return keyBinding == o.keyUp || keyBinding == o.keyDown || keyBinding == o.keyLeft || keyBinding == o.keyRight || keyBinding == o.keyJump || keyBinding == o.keyShift || keyBinding == o.keySprint;
   }
}

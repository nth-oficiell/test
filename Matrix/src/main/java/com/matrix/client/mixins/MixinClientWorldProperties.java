package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.visuals.CustomWorld;
import net.minecraft.client.multiplayer.ClientLevel.ClientLevelData;

@Mixin({ClientLevelData.class})
public class MixinClientWorldProperties {
   @Inject(
      method = {"method_217()J"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void matrix$timeOfDay(CallbackInfoReturnable<Long> callbackInfoReturnable) {
      CustomWorld cw = CustomWorld.getCustomWorld();
      if (cw != null) {
         callbackInfoReturnable.setReturnValue(cw.getValueJ(callbackInfoReturnable.getReturnValueJ()));
      }
   }
}

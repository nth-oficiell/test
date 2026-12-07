package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.NoExplosions;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import ai.auth.ModuleRegistry;

@Mixin({ClientLevel.class})
public class MixinWorldRenderer {
   @Inject(
      method = {"method_8444(Lnet/minecraft/class_1297;ILnet/minecraft/class_2338;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onProcessWorldEvent(Entity entity, int worldEventValue, BlockPos pos2, int worldEventValue2, CallbackInfo callbackInfo) {
      NoExplosions module = (NoExplosions)ModuleRegistry.getModule(NoExplosions.class);
      if (module != null && module.isEnabled()) {
         if (worldEventValue == 2003 && module.isOtherExplosions()) {
            callbackInfo.cancel();
         }
      }
   }
}

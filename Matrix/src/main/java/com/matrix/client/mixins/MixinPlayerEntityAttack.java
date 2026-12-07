package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.misc.AutoPromo;
import com.matrix.client.categories.movement.KeepSprint;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import ai.auth.Module;
import ai.auth.ModuleRegistry;

@Mixin({Player.class})
public abstract class MixinPlayerEntityAttack {
   @Inject(
      method = {"method_7324(Lnet/minecraft/class_1297;)V"},
      at = {@At("RETURN")}
   )
   private void onAttackReturn(Entity entity, CallbackInfo callbackInfo) {
      if (((Object) this) == Module.mc.player) {
         KeepSprint keepSprint = (KeepSprint)ModuleRegistry.getModule(KeepSprint.class);
         if (keepSprint != null && keepSprint.isEnabled()) {
            Module.mc.player.setSprinting(true);
         }

         if (entity instanceof Player victim) {
            AutoPromo autoPromo = (AutoPromo)ModuleRegistry.getModule(AutoPromo.class);
            if (autoPromo != null && autoPromo.isEnabled()) {
               autoPromo.handleUuidDeath(victim);
            }
         }
      }
   }
}

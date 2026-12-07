package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.combat.AutoTrap;
import com.matrix.client.categories.misc.NameProtect;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import ai.auth.Module;
import ai.auth.ModuleRegistry;

@Mixin({EntityRenderer.class})
public class MixinEntityRenderer<T extends Entity> {
   @Inject(
      method = {"method_62358(Lnet/minecraft/class_1297;)Lnet/minecraft/class_238;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void onGetBoundingBox(T t, CallbackInfoReturnable<AABB> callbackInfoReturnable) {
      if (t != Module.mc.player) {
         if (t instanceof Player) {
            AutoTrap autoTrap = (AutoTrap)ModuleRegistry.getModule(AutoTrap.class);
            if (autoTrap != null && autoTrap.isEnabled() && autoTrap.getHitboxExpand() > 0.0) {
               AABB box = (AABB)callbackInfoReturnable.getReturnValue();
               if (box != null) {
                  callbackInfoReturnable.setReturnValue(box.inflate(autoTrap.getHitboxExpand()));
               }
            }
         }
      }
   }

   @Inject(
      method = {"method_62354(Lnet/minecraft/class_1297;Lnet/minecraft/class_10017;F)V"},
      at = {@At("TAIL")}
   )
   private void matrix_maskNameLabel(Entity entity, EntityRenderState entityRenderState, float matrixMaskValue, CallbackInfo callbackInfo) {
      if (entityRenderState.nameTag != null) {
         if (entity == Module.mc.player || NameProtect.isFlag()) {
            entityRenderState.nameTag = NameProtect.getDisplayName(entityRenderState.nameTag);
         }
      }
   }
}

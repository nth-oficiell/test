package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.matrix.client.categories.visuals.SwordInspect;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import ai.auth.ModuleRegistry;

@Mixin({ItemModelResolver.class})
public abstract class MixinItemModelManager {
   @ModifyVariable(
      method = {"method_65597(Lnet/minecraft/class_10444;Lnet/minecraft/class_1799;Lnet/minecraft/class_811;Lnet/minecraft/class_1309;)V"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private ItemStack matrix$thirdPersonKnife(ItemStack modelThird, ItemStackRenderState itemRenderState, ItemStack itemStack, ItemDisplayContext itemDisplayContext, LivingEntity livingEntity) {
      SwordInspect si = (SwordInspect)ModuleRegistry.getModule(SwordInspect.class);
      return si == null ? modelThird : si.getModelThird(livingEntity, modelThird, itemDisplayContext);
   }
}

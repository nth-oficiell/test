package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.visuals.CustomFlame;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;

@Mixin({BlockBehaviour.class})
public class MixinAbstractBlockFireRender {
   @Inject(
      method = {"method_9604(Lnet/minecraft/class_2680;)Lnet/minecraft/class_2464;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix_hideFireForCustomFlame(BlockState blockState, CallbackInfoReturnable<RenderShape> callbackInfoReturnable) {
      if ((Object) this instanceof BaseFireBlock && CustomFlame.isBaseRestyleWorldFire()) {
         callbackInfoReturnable.setReturnValue(RenderShape.INVISIBLE);
      }
   }
}

package com.matrix.client.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.matrix.client.categories.visuals.SlowTools;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.item.HeldItemRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({HeldItemRenderer.class})
public class MixinHeldItemRendererSlowTools {
   @ModifyExpressionValue(
      method = {"renderFirstPersonItem"},
      at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/network/AbstractClientPlayerEntity;getItemUseTimeLeft()I")}
   )
   private int slowToolsUseTime(int useTimeLeft, @Local(argsOnly = true) AbstractClientPlayerEntity player) {
      return SlowTools.scaleUseTime(player, useTimeLeft);
   }
}

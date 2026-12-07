package com.matrix.client.mixins;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.matrix.client.categories.visuals.SlowTools;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin({ItemInHandRenderer.class})
public class MixinHeldItemRendererSlowTools {
   @ModifyExpressionValue(
      require = 0,
      method = {"renderArmWithItem"},
      at = {@At(value = "INVOKE", target = "Lnet/minecraft/client/player/AbstractClientPlayer;getUseItemRemainingTicks()I")}
   )
   private int slowToolsUseTime(int useTimeLeft, @Local(argsOnly = true) AbstractClientPlayer player) {
      return SlowTools.scaleUseTime(player, useTimeLeft);
   }
}

package com.matrix.client.mixins;

import com.matrix.client.config.MenuBackgrounds;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.LoadingOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin({LoadingOverlay.class})
public abstract class MixinSplashOverlay {
   @WrapOperation(
      require = 0,
      method = {"render"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/gui/GuiGraphicsExtractor;fill(IIIII)V"
      )
   )
   private void matrix$matrixLoadingBackground(GuiGraphicsExtractor instance, int x, int y, int width, int height, int color, Operation<Void> original) {
      MenuBackgrounds.draw(instance, (color >>> 24) / 255.0F);
   }
}

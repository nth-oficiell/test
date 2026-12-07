package com.matrix.client.mixins;

import com.matrix.client.gui.ScreenGuiApi;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

@Mixin({Window.class})
public class MixinWindow {
   @ModifyVariable(
      method = {"method_4476(IZ)I"},
      at = @At("HEAD"),
      argsOnly = true,
      ordinal = 0
   )
   private int matrix$forceMatrixGuiScale(int matrixforceMatrixGuiScale) {
      Minecraft mc = Minecraft.getInstance();
      if (mc != null && mc.screen instanceof ScreenGuiApi) {
         Window self = (Window)((com.mojang.blaze3d.platform.Window) (Object) (this));
         return ScreenGuiApi.getValue(self.getWidth(), self.getHeight());
      } else {
         return matrixforceMatrixGuiScale;
      }
   }
}

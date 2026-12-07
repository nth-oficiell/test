package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.matrix.client.categories.misc.NameProtect;
import net.minecraft.client.gui.Font;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

@Mixin({Font.class})
public class MixinTextRendererNameProtect {
   @ModifyVariable(
      method = {"method_27525(Lnet/minecraft/class_5348;)I"},
      at = @At("HEAD"),
      argsOnly = true,
      require = 0
   )
   private FormattedText matrix_maskMeasuredName(FormattedText stringVisitable) {
      return (FormattedText)(stringVisitable instanceof Component t && NameProtect.isFlag() ? NameProtect.getDisplayName(t) : stringVisitable);
   }
}

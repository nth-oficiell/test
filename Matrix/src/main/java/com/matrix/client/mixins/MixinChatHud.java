package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.matrix.client.categories.bots.AutoTpaHere;
import com.matrix.client.categories.bots.AutoAuctionFlipper;
import com.matrix.client.categories.bots.AutoBuilder;
import com.matrix.client.utils.ConfirmScreenHelper;
import net.minecraft.client.gui.components.ChatComponent;
import net.minecraft.network.chat.Component;
import com.matrix.client.categories.misc.NameProtect;

@Mixin({ChatComponent.class})
public class MixinChatHud {
   @ModifyVariable(
      method = {"method_44811(Lnet/minecraft/class_2561;Lnet/minecraft/class_7469;Lnet/minecraft/class_7591;)V"},
      at = @At("HEAD"),
      argsOnly = true,
      index = 1
   )
   private Component matrix_maskChatName(Component text) {
      if (text != null && AutoBuilder.isLowerCaseAvailable()) {
         AutoBuilder.onChatPurchaseMessage(text.getString());
      }

      if (text != null && AutoAuctionFlipper.hasActiveMessageMatchers()) {
         AutoAuctionFlipper.onChatMessageReceived(text.getString());
      }

      if (text != null && ConfirmScreenHelper.isLowerCase()) {
         ConfirmScreenHelper.setMoneyEnoughText(text.getString());
      }

      if (text != null && AutoTpaHere.isRunning()) {
         AutoTpaHere.recordOverlayMessage(text.getString());
      }

      return NameProtect.getDisplayName(text);
   }
}

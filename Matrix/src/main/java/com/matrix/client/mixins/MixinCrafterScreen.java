package com.matrix.client.mixins;

import com.matrix.client.inventory.CrafterToggledUtils;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CrafterScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.CrafterMenu;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({CrafterScreen.class})
public abstract class MixinCrafterScreen extends AbstractContainerScreen<CrafterMenu> {
   protected MixinCrafterScreen(CrafterMenu crafterScreenHandler, Inventory playerInventory, Component text) {
      super(crafterScreenHandler, playerInventory, text);
   }

   @Inject(
      method = {"method_25426()V"},
      at = {@At("TAIL")}
   )
   private void matrix$addPresetButtons(CallbackInfo callbackInfo) {
      if (CrafterToggledUtils.isFlag()) {
         int bx = this.leftPos + this.imageWidth + 4;
         int by = this.topPos + 4;
         this.addRenderableWidget(
            Button.builder(Component.literal("Save"), buttonWidget -> CrafterToggledUtils.handleScreenInstance(this.menu)).bounds(bx, by, 44, 18).build()
         );
         this.addRenderableWidget(
            Button.builder(Component.literal("Load"), buttonWidget2 -> CrafterToggledUtils.handleToggledCrafter(this.menu)).bounds(bx, by + 21, 44, 18).build()
         );
      }
   }
}

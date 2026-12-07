package com.matrix.client.utils;

import com.matrix.client.inventory.InventoryStackUtilsHandle;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.entity.player.Player;

public final class MouseInventoryScreen extends InventoryScreen {
   private final Object inputLockOwner;

   @Override
   public boolean keyPressed(KeyEvent keyInput) {
      return this.isInputBlocked() || super.keyPressed(keyInput);
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent click) {
      return this.isInputBlocked() || super.mouseReleased(click);
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean mouseClickedFlag) {
      return this.isInputBlocked() || super.mouseClicked(click, mouseClickedFlag);
   }

   @Override
   public boolean mouseScrolled(double mouseScrolledValue, double mouseScrolledValue2, double mouseScrolledValue3, double mouseScrolledValue4) {
      return this.isInputBlocked() || super.mouseScrolled(mouseScrolledValue, mouseScrolledValue2, mouseScrolledValue3, mouseScrolledValue4);
   }

   public MouseInventoryScreen(Player playerEntity, Object object) {
      super(playerEntity);
      this.inputLockOwner = object;
   }

   @Override
   public boolean charTyped(CharacterEvent charInput) {
      return this.isInputBlocked() || super.charTyped(charInput);
   }

   private boolean isInputBlocked() {
      return InventoryStackUtilsHandle.canFlagInventoryStackObject(this.inputLockOwner);
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent click, double mouseDraggedValue, double mouseDraggedValue2) {
      return this.isInputBlocked() || super.mouseDragged(click, mouseDraggedValue, mouseDraggedValue2);
   }
}

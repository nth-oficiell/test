package com.matrix.client.categories.misc;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.mixins.AccessorClientPlayerInteractionManager;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.world.inventory.ContainerInput;
import ai.auth.Module;

/**
 * Repairs the two desyncs that actually cost you fights: the server still holding an old hotbar
 * slot after a fast swap (the resync packet fixes it), and a cursor stack left over while no
 * screen is open (the -999 slot click settles it server-side).
 */
public class InventoryHealer extends Module {
   private final BooleanSetting auto = new BooleanSetting("Auto", "Repair automatically when a desync is seen", true);
   private final BooleanSetting slotSync = new BooleanSetting("Slot Sync", "Re-send the selected slot after a hotbar change", true);
   private final BooleanSetting cursor = new BooleanSetting("Cursor Repair", "Settle a cursor stack left without a screen", true);
   private final ButtonBase repair = new ButtonBase("Repair Now", "Force a slot resync and settle the cursor", "Repair", this::repair);
   private int lastSlot = -1;
   private int repairs;

   public InventoryHealer() {
      super("Inventory Healer", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.auto, this.slotSync, this.cursor, this.repair});
   }

   @Override
   protected void onDisable() {
      this.lastSlot = -1;
      this.repairs = 0;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.gameMode == null) {
         return;
      }

      int slot = mc.player.getInventory().getSelectedSlot();
      if (this.auto.isEnabled() && this.slotSync.isEnabled() && slot != this.lastSlot) {
         if (this.lastSlot != -1) {
            this.resyncSlot();
         }

         this.lastSlot = slot;
      }

      if (this.auto.isEnabled()
         && this.cursor.isEnabled()
         && mc.screen == null
         && !mc.player.containerMenu.getCarried().isEmpty()) {
         this.settleCursor();
      }
   }

   private void repair() {
      this.resyncSlot();
      this.settleCursor();
      DisabledEnabled.getInstance()
         .handleDisabledEnabled("Inventory Healer", this.repairs + (this.repairs == 1 ? " repair sent" : " repairs sent"), false);
   }

   private void resyncSlot() {
      if (mc.player == null || mc.gameMode == null) {
         return;
      }

      ((AccessorClientPlayerInteractionManager)mc.gameMode).matrixSyncSelectedSlot();
      this.repairs++;
   }

   private void settleCursor() {
      if (mc.player == null || mc.gameMode == null || mc.screen != null) {
         return;
      }

      mc.gameMode.handleContainerInput(mc.player.containerMenu.containerId, -999, 0, ContainerInput.PICKUP, mc.player);
      this.repairs++;
   }
}

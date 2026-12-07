package com.matrix.client.categories.donutsmp;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.InventorySelectedUtils;
import com.matrix.client.inventory.InventoryStackUtilsEmpty;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;

/**
 * AutoRepair - heals a damaged mending item in your main hand while you farm XP.
 *
 * <p>DonutSMP has no /repair command: mending repairs the items in your hands and your worn armor
 * when you pick up XP. This module remembers the hotbar slot that holds a damaged mending tool,
 * selects it, and once its durability is back above the threshold it selects the item you held
 * before (if you have not switched slots yourself), so the tool heals on its own without a menu.
 * It never guesses: only hotbar items with mending are
 * watched, a non-mending item is ignored, and while it runs you cannot fight with that slot (this is
 * for grinding XP, not for PvP).
 */
public class AutoRepair extends Module {
   private final IntegerSetting thresholdSetting = new IntegerSetting(
      "Threshold", "Repair an item once its remaining durability is at or below this percentage.", 20, 5, 90
   );
   private final BooleanSetting restoreSetting = new BooleanSetting(
      "Restore", "Select back the item you held once the repair is done.", true
   );
   private final BooleanSetting notifications = new BooleanSetting(
      "Notifications", "One chat line when it starts repairing an item.", false
   );
   private int repairSlot = -1;
   private int previousSlot = -1;
   private long lastSwitchMs;

   public AutoRepair() {
      super("AutoRepair", IconsPngType.DONUTSMP);
      this.addSettings(new ConfigSetting[]{this.thresholdSetting, this.restoreSetting, this.notifications});
   }

   @Override
   protected void onEnable() {
      this.repairSlot = -1;
      this.previousSlot = -1;
      this.lastSwitchMs = 0L;
   }

   @Override
   protected void onDisable() {
      this.repairSlot = -1;
      this.previousSlot = -1;
   }

   @Override
   public void onReset() {
      if (mc.player == null || mc.gameMode == null) {
         return;
      }
      if (mc.screen != null) {
         return;
      }

      Inventory inventory = mc.player.getInventory();
      int current = inventory.getSelectedSlot();

      if (this.repairSlot >= 0) {
         ItemStack repairing = inventory.getItem(this.repairSlot);
         if (!this.isDamagedMending(repairing)) {
            boolean restored = this.restoreSetting.isEnabled() && this.previousSlot >= 0 && current == this.repairSlot;
            if (restored) {
               InventorySelectedUtils.handleSelectedSlot(this.previousSlot);
            }
            this.repairSlot = -1;
            this.previousSlot = -1;
            return;
         }
         if (current != this.repairSlot) {
            InventorySelectedUtils.handleSelectedSlot(this.repairSlot);
         }
         return;
      }

      if (this.isDamagedMending(inventory.getItem(current))) {
         // The item is already in the main hand: watch it until mending fills it.
         this.repairSlot = current;
         this.previousSlot = current;
         return;
      }

      if (System.currentTimeMillis() - this.lastSwitchMs < 250L) {
         return;
      }
      int candidate = this.findDamagedMendingSlot();
      if (candidate < 0) {
         return;
      }

      this.repairSlot = candidate;
      this.previousSlot = current;
      InventorySelectedUtils.handleSelectedSlot(candidate);
      this.lastSwitchMs = System.currentTimeMillis();
      if (this.notifications.isEnabled()) {
         this.notifyPlayer("repairing slot " + (candidate + 1) + " until it is above the threshold - use it while farming XP, not in a fight.");
      }
   }

   private boolean isDamagedMending(ItemStack stack) {
      return stack != null
         && !stack.isEmpty()
         && InventoryStackUtilsEmpty.getEnchantmentsDefault(stack, Enchantments.MENDING) > 0
         && this.isDamaged(stack);
   }

   private boolean isDamaged(ItemStack stack) {
      int max = stack.getMaxDamage();
      if (max <= 0) {
         return false;
      }

      int remaining = max - stack.getDamageValue();
      return remaining * 100L <= (long)max * this.thresholdSetting.getValue();
   }

   private int findDamagedMendingSlot() {
      Inventory inventory = mc.player.getInventory();
      int best = -1;
      int bestRemaining = Integer.MAX_VALUE;
      for (int i = 0; i < 9; i++) {
         ItemStack stack = inventory.getItem(i);
         if (this.isDamagedMending(stack)) {
            int remaining = stack.getMaxDamage() - stack.getDamageValue();
            if (remaining < bestRemaining) {
               bestRemaining = remaining;
               best = i;
            }
         }
      }

      return best;
   }

   private void notifyPlayer(String text) {
      if (mc.player != null) {
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[AutoRepair]\u00a7r " + text), false);
      }
   }
}

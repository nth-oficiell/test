package com.matrix.client.categories.misc;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.component.DataComponentTypes;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;

/**
 * Eats from the hotbar once hunger drops to the configured level, then puts the slot you were
 * holding back. Golden apples are left alone by default: eating one at 19 hunger is a waste.
 */
public class AutoEat extends Module {
   private final IntegerSetting eatAt;
   private final BooleanSetting goldenApples;
   private int previousSlot = -1;
   private boolean eating;
   private int cooldown;

   public AutoEat() {
      super("AutoEat", IconsPngType.MISC);
      this.eatAt = new IntegerSetting("Eat At", "Eat once hunger drops to this level", 6, 1, 19);
      this.goldenApples = new BooleanSetting(
         "Golden Apples", "Also eat golden apples below full hunger instead of keeping them for emergencies", false
      );
      this.addSettings(new ConfigSetting[]{this.eatAt, this.goldenApples});
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.interactionManager == null) {
         this.stopEating();
         return;
      }

      if (this.cooldown > 0) {
         this.cooldown--;
      }

      if (this.eating) {
         if (mc.player.isUsingItem()) {
            mc.options.useKey.setPressed(true);
            return;
         }

         this.stopEating();
         this.cooldown = 20;
         return;
      }

      if (mc.currentScreen != null || this.cooldown > 0) {
         return;
      }

      int foodLevel = mc.player.getHungerManager().getFoodLevel();
      if (foodLevel > this.eatAt.getValue()) {
         return;
      }

      int slot = this.findFoodSlot(foodLevel);
      if (slot < 0) {
         return;
      }

      this.previousSlot = mc.player.getInventory().getSelectedSlot();
      mc.player.getInventory().setSelectedSlot(slot);
      mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
      mc.options.useKey.setPressed(true);
      this.eating = true;
   }

   private int findFoodSlot(int foodLevel) {
      for (int slot = 0; slot < 9; slot++) {
         ItemStack stack = mc.player.getInventory().getStack(slot);
         if (stack.isEmpty() || !stack.contains(DataComponentTypes.FOOD)) {
            continue;
         }

         boolean golden = stack.isOf(Items.GOLDEN_APPLE) || stack.isOf(Items.ENCHANTED_GOLDEN_APPLE);
         if (golden && !this.goldenApples.isEnabled() && foodLevel > 6) {
            continue;
         }

         return slot;
      }

      return -1;
   }

   private void stopEating() {
      if (this.eating) {
         mc.options.useKey.setPressed(false);
         this.eating = false;
      }

      if (this.previousSlot >= 0 && mc.player != null) {
         mc.player.getInventory().setSelectedSlot(this.previousSlot);
         this.previousSlot = -1;
      }
   }

   @Override
   protected void onDisable() {
      this.stopEating();
   }
}

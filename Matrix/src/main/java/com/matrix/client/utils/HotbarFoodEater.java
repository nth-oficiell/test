package com.matrix.client.utils;

import com.matrix.client.utils.Drill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class HotbarFoodEater {
   private int trackedFoodLevel = 20;
   private int foodLevelBeforeEating;
   private final Minecraft minecraftClient;
   private boolean eating;
   private final Drill drillSettings;
   private int eatCooldownTicks;
   private int previousSlot = -1;

   public boolean tickAutoEat() {
      LocalPlayer player = this.minecraftClient.player;
      if (player == null || this.minecraftClient.gameMode == null) {
         return false;
      } else if (!this.drillSettings.autoEatEnabled) {
         if (this.eating) {
            this.restorePreviousSlot(player);
         }

         return false;
      } else {
         int foodLevel = player.getFoodData().getFoodLevel();
         if (this.eating) {
            if (player.isUsingItem()) {
               this.minecraftClient.options.keyUse.setDown(true);
               return true;
            } else {
               if (foodLevel <= this.foodLevelBeforeEating) {
                  this.eatCooldownTicks = 20;
               }

               this.restorePreviousSlot(player);
               this.trackedFoodLevel = foodLevel;
               return false;
            }
         } else if (this.eatCooldownTicks > 0) {
            this.eatCooldownTicks--;
            return false;
         } else {
            if (foodLevel > this.trackedFoodLevel) {
               this.trackedFoodLevel = foodLevel;
            }

            int selectedSlot = foodLevel <= 10 ? findBestFoodSlot(player) : -1;
            if (selectedSlot < 0) {
               if (this.trackedFoodLevel - foodLevel < this.drillSettings.hungerDropToEat * 2) {
                  return false;
               }

               selectedSlot = findGoldenAppleSlot(player);
            }

            if (selectedSlot < 0) {
               return false;
            } else {
               this.previousSlot = player.getInventory().getSelectedSlot();
               player.getInventory().setSelectedSlot(selectedSlot);
               this.minecraftClient.gameMode.useItem(player, InteractionHand.MAIN_HAND);
               this.foodLevelBeforeEating = foodLevel;
               this.eating = true;
               this.minecraftClient.options.keyUse.setDown(player.isUsingItem());
               return true;
            }
         }
      }
   }

   private static int findBestFoodSlot(LocalPlayer player) {
      int nutritionApple = -1;
      int nutritionAppleValue = Integer.MIN_VALUE;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = player.getInventory().getItem(i);
         FoodProperties foodComponent = stack.isEmpty() ? null : stack.get(DataComponents.FOOD);
         if (foodComponent != null) {
            Item item = stack.getItem();
            if (item != Items.GOLDEN_APPLE
               && item != Items.ENCHANTED_GOLDEN_APPLE
               && item != Items.CHORUS_FRUIT
               && item != Items.PUFFERFISH
               && item != Items.SPIDER_EYE
               && item != Items.POISONOUS_POTATO
               && item != Items.SUSPICIOUS_STEW) {
               int nutritionAppleLimit = item == Items.ROTTEN_FLESH ? foodComponent.nutrition() - 100 : foodComponent.nutrition();
               if (nutritionAppleLimit > nutritionAppleValue) {
                  nutritionAppleValue = nutritionAppleLimit;
                  nutritionApple = i;
               }
            }
         }
      }

      return nutritionApple;
   }

   public HotbarFoodEater(Minecraft minecraftClient, Drill drill) {
      this.foodLevelBeforeEating = 20;
      this.minecraftClient = minecraftClient;
      this.drillSettings = drill;
   }

   private static int findGoldenAppleSlot(LocalPlayer player) {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = player.getInventory().getItem(i);
         if (stack.getItem() == Items.GOLDEN_APPLE || stack.getItem() == Items.ENCHANTED_GOLDEN_APPLE) {
            return i;
         }
      }

      return -1;
   }

   public void resetEating() {
      if (this.eating) {
         LocalPlayer player = this.minecraftClient.player;
         if (player != null) {
            this.restorePreviousSlot(player);
         } else {
            this.minecraftClient.options.keyUse.setDown(false);
         }
      }

      this.eating = false;
      this.previousSlot = -1;
      this.trackedFoodLevel = 20;
      this.foodLevelBeforeEating = 20;
      this.eatCooldownTicks = 0;
   }

   private void restorePreviousSlot(LocalPlayer player) {
      if (this.previousSlot >= 0 && this.previousSlot < 9) {
         player.getInventory().setSelectedSlot(this.previousSlot);
      }

      this.eating = false;
      this.previousSlot = -1;
      this.minecraftClient.options.keyUse.setDown(false);
   }
}

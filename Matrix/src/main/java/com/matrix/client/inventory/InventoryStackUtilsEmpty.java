package com.matrix.client.inventory;

import com.matrix.client.utils.DensityBreachType;
import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.component.Weapon;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;

public final class InventoryStackUtilsEmpty {
   private static final Minecraft inventoryStackMinecraftClien = Minecraft.getInstance();

   public static int getSelectedSlot(int selectedSlot) {
      if (inventoryStackMinecraftClien.player == null) {
         return -1;
      } else {
         Inventory inventory = inventoryStackMinecraftClien.player.getInventory();
         int selectedSlot2 = inventory.getSelectedSlot();
         if (canSwordsEmpty(inventory.getItem(selectedSlot2))) {
            return selectedSlot2;
         } else if (Inventory.isHotbarSlot(selectedSlot) && canSwordsEmpty(inventory.getItem(selectedSlot))) {
            return selectedSlot;
         } else {
            boolean[] booleans = new boolean[9];

            for (int i = 0; i < 9; i++) {
               booleans[i] = canSwordsEmpty(inventory.getItem(i));
            }

            return FlagInventoryUtils.getValue(booleans, selectedSlot2);
         }
      }
   }

   public static ItemStack getEmpty(int emptyValue) {
      return inventoryStackMinecraftClien.player != null && Inventory.isHotbarSlot(emptyValue) ? inventoryStackMinecraftClien.player.getInventory().getItem(emptyValue) : ItemStack.EMPTY;
   }

   public static int getEnchantmentsDefault(ItemStack itemStack, ResourceKey<Enchantment> registryKey) {
      if (itemStack != null && !itemStack.isEmpty() && registryKey != null) {
         ItemEnchantments orDefault = itemStack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);

         for (Holder registryEntry : orDefault.keySet()) {
            if (registryEntry.is(registryKey)) {
               return orDefault.getLevel(registryEntry);
            }
         }

         return 0;
      } else {
         return 0;
      }
   }

   public static boolean canSwordsEmpty(ItemStack itemStack) {
      return itemStack != null && !itemStack.isEmpty() && itemStack.is(ItemTags.SWORDS);
   }

   public static boolean canSecondsDisable(ItemStack itemStack) {
      if (itemStack != null && !itemStack.isEmpty()) {
         Weapon stack3 = itemStack.get(DataComponents.WEAPON);
         return stack3 != null && stack3.disableBlockingForSeconds() > 0.0F;
      } else {
         return false;
      }
   }

   private InventoryStackUtilsEmpty() {
   }

   public static int getInstanceSelected() {
      if (inventoryStackMinecraftClien.player == null) {
         return -1;
      } else {
         Inventory inventory = inventoryStackMinecraftClien.player.getInventory();
         boolean[] booleans = new boolean[9];

         for (int i = 0; i < 9; i++) {
            booleans[i] = canSecondsDisable(inventory.getItem(i));
         }

         return FlagInventoryUtils.getValue(booleans, inventory.getSelectedSlot());
      }
   }

   public static boolean canEmpty(ItemStack itemStack) {
      return itemStack != null && !itemStack.isEmpty() && itemStack.getItem() instanceof MaceItem;
   }

   public static boolean canAxesEmpty(ItemStack itemStack) {
      return canSwordsEmpty(itemStack) || canEmpty(itemStack) || canSecondsDisable(itemStack) || itemStack != null && !itemStack.isEmpty() && itemStack.is(ItemTags.AXES);
   }

   public static int getDensityInstance(DensityBreachType densityBreachType) {
      if (inventoryStackMinecraftClien.player == null) {
         return -1;
      } else {
         Inventory inventory = inventoryStackMinecraftClien.player.getInventory();

         ResourceKey registryKey = switch (densityBreachType == null ? DensityBreachType.ANY : densityBreachType) {
            case DENSITY -> Enchantments.DENSITY;
            case BREACH -> Enchantments.BREACH;
            case ANY -> null;
         };
         boolean[] booleans = new boolean[9];
         int[] ints = new int[9];

         for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getItem(i);
            booleans[i] = canEmpty(stack);
            ints[i] = booleans[i] && registryKey != null ? getEnchantmentsDefault(stack, registryKey) : 0;
         }

         return FlagInventoryUtils.getValue(booleans, ints, inventory.getSelectedSlot());
      }
   }
}

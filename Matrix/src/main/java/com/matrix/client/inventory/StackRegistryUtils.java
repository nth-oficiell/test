package com.matrix.client.inventory;

import com.matrix.client.utils.CpxVillagerData;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

public final class StackRegistryUtils {
   private StackRegistryUtils() {
   }

   public static ItemStack getPotionEmpty(CpxVillagerData cpxVillagerData) {
      return cpxVillagerData == null ? ItemStack.EMPTY : getItemStack(cpxVillagerData.offHand(), cpxVillagerData.potion());
   }

   public static ItemStack getItemStack(Identifier id, Identifier id2) {
      return getPotionGlint(id, id2, false);
   }

   public static ItemStack getPadGlint(CpxVillagerData cpxVillagerData) {
      return cpxVillagerData == null ? ItemStack.EMPTY : getPotionGlint(cpxVillagerData.padItem(), cpxVillagerData.potion(), cpxVillagerData.glint());
   }

   public static ItemStack getIconGlint(CpxVillagerData cpxVillagerData) {
      return cpxVillagerData == null ? ItemStack.EMPTY : getPotionGlint(cpxVillagerData.icon(), cpxVillagerData.potion(), cpxVillagerData.glint());
   }

   public static ItemStack getGlintPotion(CpxVillagerData cpxVillagerData) {
      return cpxVillagerData == null ? ItemStack.EMPTY : getPotionGlint(cpxVillagerData.mainHand(), cpxVillagerData.potion(), cpxVillagerData.glint());
   }

   public static ItemStack getPotionGlint(Identifier id, Identifier id2, boolean potionGlintFlag) {
      if (id == null) {
         return ItemStack.EMPTY;
      } else {
         Item item2 = BuiltInRegistries.ITEM.getValue(id);
         if (item2 != null && item2 != Items.AIR) {
            ItemStack defaultStack = item2.getDefaultInstance();
            if (id2 != null && defaultStack.has(DataComponents.POTION_CONTENTS)) {
               BuiltInRegistries.POTION.get(id2).ifPresent(reference -> defaultStack.set(DataComponents.POTION_CONTENTS, new PotionContents(reference)));
            }

            if (potionGlintFlag) {
               defaultStack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
            }

            return defaultStack;
         } else {
            return ItemStack.EMPTY;
         }
      }
   }
}

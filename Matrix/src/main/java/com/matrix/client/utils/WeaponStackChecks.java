package com.matrix.client.utils;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.item.component.Weapon;

public final class WeaponStackChecks {
   private WeaponStackChecks() {
   }

   public static boolean canShovelsPickaxes(ItemStack itemStack) {
      return itemStack != null && !itemStack.isEmpty() && (itemStack.is(ItemTags.PICKAXES) || itemStack.is(ItemTags.SHOVELS));
   }

   public static boolean isMace(ItemStack itemStack) {
      return itemStack != null && itemStack.getItem() instanceof MaceItem;
   }

   public static boolean isMeleeWeapon(ItemStack itemStack) {
      return itemStack != null && !itemStack.isEmpty()
         ? itemStack.is(ItemTags.SWORDS)
            || itemStack.is(ItemTags.AXES)
            || itemStack.is(ItemTags.SPEARS)
            || itemStack.getItem() instanceof MaceItem
            || itemStack.is(Items.TRIDENT)
         : false;
   }

   public static boolean canDisableShield(ItemStack itemStack) {
      if (itemStack != null && !itemStack.isEmpty()) {
         Weapon stack3 = itemStack.get(DataComponents.WEAPON);
         return stack3 != null && stack3.disableBlockingForSeconds() > 0.0F;
      } else {
         return false;
      }
   }
}

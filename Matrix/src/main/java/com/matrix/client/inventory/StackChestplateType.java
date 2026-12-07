package com.matrix.client.inventory;

import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public enum StackChestplateType {
   SWORD(null),
   AXE(null),
   MACE(null),
   TRIDENT(null),
   SPEAR(null),
   PICKAXE(null),
   SHOVEL(null),
   BOW(null),
   CROSSBOW(null),
   HELMET(EquipmentSlot.HEAD),
   CHESTPLATE(EquipmentSlot.CHEST),
   LEGGINGS(EquipmentSlot.LEGS),
   BOOTS(EquipmentSlot.FEET);
   private final EquipmentSlot chest;

   public boolean isChest() {
      return this.chest != null;
   }

   private StackChestplateType(EquipmentSlot chest) {
      this.chest = chest;
   }

   public EquipmentSlot getChest() {
      return this.chest;
   }

   public static StackChestplateType getArmorCrossbow(ItemStack stack) {
      if (stack == null || stack.isEmpty() || stack.getMaxStackSize() != 1) {
         return null;
      } else if (stack.is(ItemTags.SWORDS)) {
         return SWORD;
      } else if (stack.is(ItemTags.AXES)) {
         return AXE;
      } else if (stack.is(Items.MACE)) {
         return MACE;
      } else if (stack.is(Items.TRIDENT)) {
         return TRIDENT;
      } else if (stack.is(ItemTags.SPEARS)) {
         return SPEAR;
      } else if (stack.is(ItemTags.PICKAXES)) {
         return PICKAXE;
      } else if (stack.is(ItemTags.SHOVELS)) {
         return SHOVEL;
      } else if (stack.is(Items.BOW)) {
         return BOW;
      } else if (stack.is(Items.CROSSBOW)) {
         return CROSSBOW;
      } else if (stack.is(ItemTags.HEAD_ARMOR)) {
         return HELMET;
      } else if (stack.is(ItemTags.CHEST_ARMOR)) {
         return CHESTPLATE;
      } else if (stack.is(ItemTags.LEG_ARMOR)) {
         return LEGGINGS;
      } else {
         return stack.is(ItemTags.FOOT_ARMOR) ? BOOTS : null;
      }
   }
}

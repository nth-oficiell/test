package com.matrix.client.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;

public final class EffectStackUtils {
   public static int getSplashPotion(int splashPotionValue, int splashPotionLimit, Holder<MobEffect> registryEntry) {
      Minecraft instance = Minecraft.getInstance();
      if (instance.player == null) {
         return -1;
      } else {
         for (int i = splashPotionValue; i < splashPotionLimit; i++) {
            ItemStack stack = instance.player.getInventory().getItem(i);
            if (stack.getItem() == Items.SPLASH_POTION && (registryEntry == null || canEffectsEffect(stack, registryEntry))) {
               return i;
            }
         }

         return -1;
      }
   }

   private static boolean canEffectsEffect(ItemStack itemStack, Holder<MobEffect> registryEntry) {
      PotionContents effect2 = itemStack.get(DataComponents.POTION_CONTENTS);
      if (effect2 == null) {
         return false;
      } else {
         for (MobEffectInstance statusEffectInstance : effect2.getAllEffects()) {
            if (statusEffectInstance.getEffect().equals(registryEntry)) {
               return true;
            }
         }

         return false;
      }
   }

   private EffectStackUtils() {
   }
}

package com.matrix.client.utils;

import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.inventory.InventoryStackUtilsConst;
import com.matrix.client.inventory.InventoryStackUtilsHandle;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.categories.bots.AutoElytraPilot;
import com.matrix.client.categories.combat.AutoInventoryTotem;
import com.matrix.client.categories.bots.AutoAreaMiner;
import com.matrix.client.categories.bots.AutoBuilder;
import com.matrix.client.categories.bots.AutoElytraFinder;
import com.matrix.client.categories.movement.Scaffold;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.InventoryPlayerUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.BundleContents;
import net.minecraft.world.item.component.ItemContainerContents;
import net.minecraft.world.level.block.ShulkerBoxBlock;

public final class StackEmptyUtilsAbilities {
   public static boolean isFlag() {
      return !Scaffold.isGodBridge();
   }

   public static boolean canEmptyEqual(ItemStack stack, ItemStack itemStack) {
      return !stack.isEmpty() && !itemStack.isEmpty() ? stack.getCount() == itemStack.getCount() && ItemStack.isSameItemSameComponents(stack, itemStack) : stack.isEmpty() && itemStack.isEmpty();
   }

   private StackEmptyUtilsAbilities() {
   }

   public static boolean isFlag2() {
      return canFlag(AutoBuilder.class) || canFlag(AutoAreaMiner.class) || canFlag(AutoElytraFinder.class) || canFlag(AutoElytraPilot.class);
   }

   public static boolean canAbilitiesInteraction(Minecraft client, Object obj) {
      LocalPlayer player = client.player;
      if (player == null || client.level == null || client.gameMode == null) {
         return false;
      } else if (!player.isAlive() || player.isSpectator() || player.getAbilities().instabuild || player.isPassenger()) {
         return false;
      } else if (client.screen != null && !(client.screen instanceof InventoryScreen)) {
         return false;
      } else if (client.gameMode.isDestroying() || !canHandlerScreen(player)) {
         return false;
      } else {
         return InventoryStackUtilsHandle.canFlag(obj) && !isFlag3() && !InventoryStackUtilsConst.isFlag() ? !isFlag2() : false;
      }
   }

   public static void handleNetworkHandler(Minecraft client, int networkValue) {
      if (!(client.screen instanceof AbstractContainerScreen)) {
         if (client.getConnection() != null) {
            client.getConnection().send(new ServerboundContainerClosePacket(networkValue));
         }
      }
   }

   private static boolean canAbilitiesInteractionForMinecraftClientObject(Minecraft client, Object obj) {
      LocalPlayer player = client.player;
      if (player == null || client.level == null || client.gameMode == null) {
         return false;
      } else if (!player.isAlive() || player.isSpectator() || player.getAbilities().instabuild || player.isPassenger()) {
         return false;
      } else if (client.screen != null && !(client.screen instanceof InventoryScreen)) {
         return false;
      } else if (client.gameMode.isDestroying() || !canHandlerScreen(player)) {
         return false;
      } else {
         return InventoryStackUtilsHandle.canFlag(obj) && !canFlag(obj) && !InventoryStackUtilsConst.isFlag() ? !isFlag2() : false;
      }
   }

   public static boolean canPotionEffects(ItemStack stack) {
      if (!stack.is(Items.POTION) && !stack.is(Items.SPLASH_POTION) && !stack.is(Items.LINGERING_POTION)) {
         return false;
      } else {
         PotionContents potionContentsComponent = stack.get(DataComponents.POTION_CONTENTS);
         if (potionContentsComponent == null) {
            return false;
         } else {
            boolean potionEffects = false;

            for (MobEffectInstance statusEffectInstance : potionContentsComponent.getAllEffects()) {
               MobEffectCategory category = statusEffectInstance.getEffect().value().getCategory();
               if (category == MobEffectCategory.BENEFICIAL) {
                  return false;
               }

               if (category == MobEffectCategory.HARMFUL) {
                  potionEffects = true;
               }
            }

            return potionEffects;
         }
      }
   }

   public static boolean canFlag(Minecraft client, Object obj) {
      return !ExtUtils.isAction() && canAbilitiesInteractionForMinecraftClientObject(client, obj);
   }

   public static boolean canFlag(Object obj) {
      return SelectedInventoryUtils.isSelectedSlot()
         || AutoInventoryTotem.isHandSwapSlotActive()
         || InventoryPlayerUtils.isLivingSelected()
         || ClientThreadUtils.canFlag(obj);
   }

   public static boolean canEmptyStream(ItemStack stack) {
      if (stack.isEmpty()) {
         return false;
      } else if (stack.is(Items.TOTEM_OF_UNDYING) || stack.has(DataComponents.DEATH_PROTECTION)) {
         return true;
      } else if (stack.is(Items.ELYTRA) || stack.has(DataComponents.GLIDER)) {
         return true;
      } else if (stack.is(Items.ENCHANTED_BOOK) || stack.is(Items.ENDER_CHEST)) {
         return true;
      } else if (!stack.has(DataComponents.CUSTOM_NAME) && !stack.has(DataComponents.LODESTONE_TRACKER)) {
         if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() instanceof ShulkerBoxBlock) {
            return true;
         } else {
            ItemContainerContents containerComponent = stack.get(DataComponents.CONTAINER);
            if (containerComponent != null && containerComponent.nonEmptyStream().findAny().isPresent()) {
               return true;
            } else {
               BundleContents bundleContentsComponent = stack.get(DataComponents.BUNDLE_CONTENTS);
               return bundleContentsComponent != null && !bundleContentsComponent.isEmpty();
            }
         }
      } else {
         return true;
      }
   }

   public static boolean canHandlerScreen(LocalPlayer player) {
      return player.containerMenu == player.inventoryMenu && player.containerMenu.getCarried().isEmpty() && !player.isUsingItem();
   }

   public static boolean isFlag3() {
      return SelectedInventoryUtils.isSelectedSlot() || AutoInventoryTotem.isHandSwapSlotActive() || InventoryPlayerUtils.isLivingSelected() || ClientThreadUtils.isFlag6();
   }

   private static boolean canFlag(Class<? extends Module> class2) {
      Module iliIiiliiiii = ModuleRegistry.getModule(class2);
      return iliIiiliiiii != null && iliIiiliiiii.isEnabled();
   }

   public static int getValue(int stackEmptyValue) {
      return stackEmptyValue < 9 ? 36 + stackEmptyValue : stackEmptyValue;
   }

   public static boolean canAppleGolden(ItemStack stack) {
      return stack.has(DataComponents.FOOD) && !stack.is(Items.GOLDEN_APPLE) && !stack.is(Items.ENCHANTED_GOLDEN_APPLE);
   }

   public static boolean canFlagForMinecraftClientObject(Minecraft client, Object obj) {
      return !ExtUtils.isAction() && canAbilitiesInteraction(client, obj);
   }

   public static int getEqualComponents(LocalPlayer player, ItemStack stack) {
      int equalComponents = 0;

      for (int i = 0; i <= 40; i++) {
         if (i < 36 || i >= 40) {
            ItemStack stack2 = player.getInventory().getItem(i);
            if (!stack2.isEmpty() && ItemStack.isSameItemSameComponents(stack2, stack)) {
               equalComponents += stack2.getCount();
            }
         }
      }

      return equalComponents;
   }

   public static boolean canSprinting(LocalPlayer player) {
      return ExtUtils.getActionValue() >= 3 && !player.isSprinting();
   }

   public static boolean isModifyWorld(LocalPlayer player) {
      return player.getAbilities().mayBuild;
   }
}

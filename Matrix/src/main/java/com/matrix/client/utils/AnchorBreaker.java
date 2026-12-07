package com.matrix.client.utils;

import com.matrix.client.inventory.InventoryStackUtilsHandle;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.ItemEnchantments;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.HotbarSlotUtils;
import com.matrix.client.utils.ToolBreakerUtils;
import com.matrix.client.utils.HunterBody;

public final class AnchorBreaker {
   private boolean breakRequested;
   private final Object inventoryAccess;
   private final HunterBody hunterBody;
   private BlockPos targetBlock;
   private final Minecraft client = Minecraft.getInstance();
   private boolean targetedThisTick;
   private int toolSlotIndex = -1;
   private boolean swapInProgress;

   public boolean isSilkTouchPickaxeUsable(ItemStack stack) {
      return stack != null
         && !stack.isEmpty()
         && stack.is(ItemTags.PICKAXES)
         && hasEnchantment(stack, Enchantments.SILK_TOUCH)
         && (!stack.isDamageableItem() || stack.getMaxDamage() - stack.getDamageValue() >= 25);
   }

   public boolean isReadyToBreak() {
      if (this.targetedThisTick && this.breakRequested && this.targetBlock != null) {
         LocalPlayer player = this.client.player;
         if (player == null || this.client.level == null || this.client.screen != null || !player.onGround() || player.isUsingItem()) {
            return false;
         } else {
            return this.toolSlotIndex >= 0 && this.hunterBody.isSlotSelectedAndSettled(this.toolSlotIndex) ? HunterBody.isCrosshairOnBlock(this.client, this.targetBlock) : false;
         }
      } else {
         return false;
      }
   }

   public void cancelBreaking() {
      if (this.targetBlock != null && this.client.gameMode != null) {
         this.client.gameMode.stopDestroyBlock();
      }

      this.targetBlock = null;
      this.targetedThisTick = false;
      this.breakRequested = false;
   }

   public boolean isCrosshairOnTarget() {
      return HunterBody.isCrosshairOnBlock(this.client, this.targetBlock);
   }

   public static int countUsablePickaxes(Inventory playerInventory) {
      int stack = 0;

      for (int i = 0; i <= 35; i++) {
         if (isUsableMiningPickaxe(playerInventory.getItem(i))) {
            stack++;
         }
      }

      return stack;
   }

   static int findFreeHotbarSlot(Inventory playerInventory) {
      for (int i = 0; i <= 8; i++) {
         if (playerInventory.getItem(i).isEmpty()) {
            return i;
         }
      }

      for (int j = 0; j <= 8; j++) {
         ItemStack stack = playerInventory.getItem(j);
         if (!stack.is(ItemTags.PICKAXES) && stack.get(DataComponents.FOOD) == null && !stack.is(Items.ENDER_CHEST) && !stack.is(Items.TOTEM_OF_UNDYING)) {
            return j;
         }
      }

      return playerInventory.getSelectedSlot() == 8 ? 7 : 8;
   }

   public static boolean isUsableMiningPickaxe(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return false;
      } else {
         return !stack.is(Items.DIAMOND_PICKAXE) && !stack.is(Items.NETHERITE_PICKAXE) ? false : stack.getMaxDamage() - stack.getDamageValue() >= 25;
      }
   }

   public AnchorBreaker(HunterBody hunterBody, Object object) {
      this.hunterBody = hunterBody;
      this.inventoryAccess = object;
   }

   public void cancelIfIdle() {
      if (!this.targetedThisTick && this.targetBlock != null) {
         this.cancelBreaking();
      }
   }

   public BlockPos getTargetBlock() {
      return this.targetBlock;
   }

   public void setBreakRequested(boolean flag) {
      this.breakRequested = flag;
   }

   private static int findHotbarSlot(Inventory playerInventory, Predicate<ItemStack> predicate) {
      for (int i = 0; i < 9; i++) {
         if (predicate.test(playerInventory.getItem(i))) {
            return i;
         }
      }

      return -1;
   }

   private boolean trySwapFromInventory(Inventory playerInventory, Predicate<ItemStack> predicate) {
      if (!this.swapInProgress && !ExtUtils.isAction()) {
         LocalPlayer player = this.client.player;
         if (player.containerMenu != player.inventoryMenu) {
            return false;
         } else {
            for (int i = 9; i <= 35; i++) {
               if (predicate.test(playerInventory.getItem(i))) {
                  if (!InventoryStackUtilsHandle.canFlagForObject(this.inventoryAccess)) {
                     return true;
                  }

                  int screenValue = i;
                  int stackPickaxes = findFreeHotbarSlot(playerInventory);
                  ExtUtils.handleExt(
                     () -> {
                        LocalPlayer var4x = this.client.player;
                        if (var4x != null && this.client.gameMode != null && var4x.containerMenu == var4x.inventoryMenu) {
                           if (predicate.test(var4x.getInventory().getItem(screenValue))) {
                              this.client
                                 .gameMode
                                 .handleContainerInput(
                                    var4x.inventoryMenu.containerId,
                                    HotbarSlotUtils.toScreenSlot(screenValue),
                                    HotbarSlotUtils.requireHotbarSlot(stackPickaxes),
                                    ContainerInput.SWAP,
                                    var4x
                                 );
                           }
                        }
                     },
                     true
                  );
                  this.swapInProgress = true;
                  return true;
               }
            }

            return false;
         }
      } else {
         return true;
      }
   }

   public static boolean hasEnchantment(ItemStack itemStack, ResourceKey<Enchantment> registryKey) {
      if (itemStack != null && !itemStack.isEmpty()) {
         ItemEnchantments orDefault = itemStack.getOrDefault(DataComponents.ENCHANTMENTS, ItemEnchantments.EMPTY);

         for (Holder registryEntry : orDefault.keySet()) {
            if (registryEntry.is(registryKey)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public AnchorBreaker.BreakStatus tickBreakTarget(BlockPos next, boolean hunterBodyFlag) {
      LocalPlayer player = this.client.player;
      if (player != null && this.client.level != null && next != null) {
         BlockState blockState = this.client.level.getBlockState(next);
         if (blockState.isAir() || !blockState.getFluidState().isEmpty() && blockState.getCollisionShape(this.client.level, next).isEmpty()) {
            if (next.equals(this.targetBlock)) {
               this.targetBlock = null;
            }

            return AnchorBreaker.BreakStatus.GONE;
         } else {
            if (!next.equals(this.targetBlock)) {
               if (this.targetBlock != null && this.client.gameMode != null) {
                  this.client.gameMode.stopDestroyBlock();
               }

               this.targetBlock = next;
            }

            this.targetedThisTick = true;
            Vec3 eyePos = this.hunterBody.getVisibleAimPoint(next, 4.5);
            if (eyePos == null) {
               return AnchorBreaker.BreakStatus.NO_SIGHT;
            } else {
               this.hunterBody.aimAt(eyePos, 1);
               int value = this.selectToolSlot(blockState, hunterBodyFlag);
               if (value == -2) {
                  return AnchorBreaker.BreakStatus.WAIT_TOOL;
               } else if (value < 0) {
                  return AnchorBreaker.BreakStatus.NO_TOOL;
               } else {
                  this.toolSlotIndex = value;
                  if (!this.hunterBody.isSlotSelectedAndSettled(value)) {
                     this.hunterBody.selectHotbarSlot(value);
                     return AnchorBreaker.BreakStatus.WAIT_TOOL;
                  } else {
                     return AnchorBreaker.BreakStatus.WORKING;
                  }
               }
            }
         }
      } else {
         return AnchorBreaker.BreakStatus.NO_SIGHT;
      }
   }

   public void endTick() {
      this.targetedThisTick = false;
      this.breakRequested = false;
      if (this.swapInProgress && !ExtUtils.isAction()) {
         this.swapInProgress = false;
      }
   }

   int selectToolSlot(BlockState state, boolean damageableDamageFlag) {
      LocalPlayer player = this.client.player;
      Inventory inventory = player.getInventory();
      boolean of = state.is(Blocks.RESPAWN_ANCHOR);
      boolean of2 = state.is(Blocks.ENDER_CHEST);
      if (damageableDamageFlag) {
         int stack = findHotbarSlot(inventory, this::isSilkTouchPickaxeUsable);
         if (stack >= 0) {
            return stack;
         } else {
            return this.trySwapFromInventory(inventory, this::isSilkTouchPickaxeUsable) ? -2 : -1;
         }
      } else if (!of && !of2) {
         float[] floats = new float[9];
         boolean[] booleans = new boolean[9];

         for (int i = 0; i < 9; i++) {
            ItemStack stack2 = inventory.getItem(i);
            boolean damageableDamageFlag2 = stack2.isDamageableItem() && stack2.getMaxDamage() - stack2.getDamageValue() < 25;
            floats[i] = damageableDamageFlag2 ? 1.0F : stack2.getDestroySpeed(state);
            booleans[i] = !damageableDamageFlag2 && stack2.isCorrectToolForDrops(state);
         }

         int damageableDamage = ToolBreakerUtils.selectBestToolIndex(floats, booleans, inventory.getSelectedSlot());
         if (damageableDamage < 0 || damageableDamage > 8) {
            damageableDamage = inventory.getSelectedSlot();
         }

         ItemStack stack3 = inventory.getItem(damageableDamage);
         if (stack3.isDamageableItem() && stack3.getMaxDamage() - stack3.getDamageValue() < 25) {
            for (int j = 0; j < 9; j++) {
               if (!inventory.getItem(j).isDamageableItem()) {
                  return j;
               }
            }
         }

         return damageableDamage;
      } else {
         int damageableDamage2 = -1;
         float damageableDamageValue = 0.0F;

         for (int k = 0; k < 9; k++) {
            ItemStack stack4 = inventory.getItem(k);
            if (isUsableMiningPickaxe(stack4) && stack4.isCorrectToolForDrops(state)) {
               float damageableDamageLimit = stack4.getDestroySpeed(state) - (hasEnchantment(stack4, Enchantments.SILK_TOUCH) ? 0.01F : 0.0F);
               if (damageableDamageLimit > damageableDamageValue) {
                  damageableDamageValue = damageableDamageLimit;
                  damageableDamage2 = k;
               }
            }
         }

         if (damageableDamage2 >= 0) {
            return damageableDamage2;
         } else {
            return this.trySwapFromInventory(inventory, stx -> isUsableMiningPickaxe(stx) && stx.isCorrectToolForDrops(state)) ? -2 : -1;
         }
      }
   }

   public static enum BreakStatus {
      WORKING,
      GONE,
      NO_TOOL,
      NO_SIGHT,
      WAIT_TOOL;
   }
}

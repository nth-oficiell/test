package com.matrix.client.categories.donutsmp;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.InventorySelectedUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.gui.screens.inventory.CraftingScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;

/**
 * AutoCraft - compacts bones into bone blocks at a crafting table.
 *
 * <p>Bones are the DonutSMP currency that spawners drop, and nine of them craft one bone block (the
 * vanilla 3x3 recipe): one slot instead of nine. This module looks at a crafting table, right-clicks
 * it, moves bone stacks into the 3x3 grid (shift-click fills one item per slot), shift-clicks the
 * result, closes the table and waits Delay before the next block. It does nothing when there is no
 * table in front of you (the module never guesses a table location) or fewer than nine bones, and a
 * stack bigger than nine keeps its extra bones in the inventory.
 */
public class AutoCraft extends Module {
   private static final int BONES_PER_BLOCK = 9;
   private final IntegerSetting delaySetting = new IntegerSetting(
      "Delay", "Milliseconds between two crafting table actions.", 300, 100, 2000
   );
   private final BooleanSetting notifications = new BooleanSetting(
      "Notifications", "One chat line when it cannot find a table to compact its bones at.", true
   );
   private long nextActionTimeMs;
   private int waitTicks;
   private boolean openedTable;
   private boolean warnedNoTable;
   private int openAttempts;

   public AutoCraft() {
      super("AutoCraft", IconsPngType.DONUTSMP);
      this.addSettings(new ConfigSetting[]{this.delaySetting, this.notifications});
   }

   @Override
   protected void onEnable() {
      this.nextActionTimeMs = 0L;
      this.waitTicks = 0;
      this.openedTable = false;
      this.warnedNoTable = false;
      this.openAttempts = 0;
   }

   @Override
   protected void onDisable() {
      if (this.openedTable) {
         this.closeTable();
      }
   }

   @Override
   public void onReset() {
      if (mc.player == null || mc.gameMode == null || mc.level == null) {
         return;
      }

      if (mc.screen instanceof CraftingScreen && mc.player != null
         && mc.player.containerMenu instanceof CraftingMenu handler) {
         this.openAttempts = 0;
         if (this.waitTicks > 0) {
            this.waitTicks--;
            return;
         }
         if (System.currentTimeMillis() < this.nextActionTimeMs) {
            return;
         }
         if (this.countBones() < BONES_PER_BLOCK) {
            this.closeTable();
            this.nextActionTimeMs = System.currentTimeMillis() + this.delaySetting.getValue();
            return;
         }
         this.fillGrid(handler);
         this.takeResult(handler);
         this.closeTable();
         this.nextActionTimeMs = System.currentTimeMillis() + this.delaySetting.getValue();
         return;
      }

      if (mc.screen != null || System.currentTimeMillis() < this.nextActionTimeMs) {
         return;
      }
      if (this.countBones() < BONES_PER_BLOCK) {
         return;
      }
      if (!(mc.hitResult instanceof BlockHitResult hit) || hit.getType() != Type.BLOCK
         || !mc.level.getBlockState(hit.getBlockPos()).is(Blocks.CRAFTING_TABLE)) {
         if (!this.warnedNoTable && this.notifications.isEnabled()) {
            this.warnedNoTable = true;
            this.notifyPlayer("look at a crafting table to compact your bones.");
         }
         return;
      }
      if (this.openAttempts >= 3) {
         if (!this.warnedNoTable) {
            this.warnedNoTable = true;
            this.notifyPlayer("the crafting table did not open, turning off.");
         }
         this.setEnabled(false);
         return;
      }
      if (!this.ensureSafeHand()) {
         return;
      }
      mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
      this.openAttempts++;
      mc.player.swing(InteractionHand.MAIN_HAND);
      this.openedTable = true;
      this.waitTicks = 4;
      // No second use-item before the screen opens: vanilla's use-item cooldown is a few ticks.
      this.nextActionTimeMs = System.currentTimeMillis() + this.delaySetting.getValue();
   }

   /** Shift-clicking a stack into the 3x3 grid puts one item in each empty slot. */
   private void fillGrid(CraftingMenu handler) {
      for (int i = 10; i < handler.slots.size(); i++) {
         ItemStack stack = handler.getSlot(i).getItem();
         if (stack.is(Items.BONE)) {
            mc.gameMode.handleContainerInput(handler.containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
         }
      }
   }

   private void takeResult(CraftingMenu handler) {
      ItemStack result = handler.getSlot(0).getItem();
      if (!result.isEmpty() && result.is(Items.BONE_BLOCK)) {
         mc.gameMode.handleContainerInput(handler.containerId, 0, 0, ContainerInput.QUICK_MOVE, mc.player);
      }
   }

   private int countBones() {
      if (mc.player == null) {
         return 0;
      }

      int bones = 0;
      for (int i = 0; i < mc.player.getInventory().getContainerSize(); i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.is(Items.BONE)) {
            bones += stack.getCount();
         }
      }

      return bones;
   }

   /** Right-clicking a table with a block or a spawn egg would place it: hold an empty slot. */
   private boolean ensureSafeHand() {
      ItemStack held = mc.player.getMainHandItem();
      if (!this.isUnsafeToPlace(held)) {
         return true;
      }

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (!this.isUnsafeToPlace(stack)) {
            InventorySelectedUtils.handleSelectedSlot(i);
            return true;
         }
      }

      return false;
   }

   private boolean isUnsafeToPlace(ItemStack stack) {
      return !stack.isEmpty() && (stack.getItem() instanceof BlockItem || stack.getItem() instanceof SpawnEggItem);
   }

   private void closeTable() {
      if (mc.player != null && mc.screen instanceof CraftingScreen
         && mc.player.containerMenu != mc.player.inventoryMenu) {
         mc.player.closeContainer();
      }
      this.openedTable = false;
   }

   private void notifyPlayer(String text) {
      if (mc.player != null) {
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[AutoCraft]\u00a7r " + text), false);
      }
   }
}

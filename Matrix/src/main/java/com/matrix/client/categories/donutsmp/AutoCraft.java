package com.matrix.client.categories.donutsmp;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.InventorySelectedUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.screen.ingame.CraftingScreen;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.item.SpawnEggItem;
import net.minecraft.screen.CraftingScreenHandler;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult.Type;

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
      if (mc.player == null || mc.interactionManager == null || mc.world == null) {
         return;
      }

      if (mc.currentScreen instanceof CraftingScreen && mc.player != null
         && mc.player.currentScreenHandler instanceof CraftingScreenHandler handler) {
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

      if (mc.currentScreen != null || System.currentTimeMillis() < this.nextActionTimeMs) {
         return;
      }
      if (this.countBones() < BONES_PER_BLOCK) {
         return;
      }
      if (!(mc.crosshairTarget instanceof BlockHitResult hit) || hit.getType() != Type.BLOCK
         || !mc.world.getBlockState(hit.getBlockPos()).isOf(Blocks.CRAFTING_TABLE)) {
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
      mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      this.openAttempts++;
      mc.player.swingHand(Hand.MAIN_HAND);
      this.openedTable = true;
      this.waitTicks = 4;
      // No second use-item before the screen opens: vanilla's use-item cooldown is a few ticks.
      this.nextActionTimeMs = System.currentTimeMillis() + this.delaySetting.getValue();
   }

   /** Shift-clicking a stack into the 3x3 grid puts one item in each empty slot. */
   private void fillGrid(CraftingScreenHandler handler) {
      for (int i = 10; i < handler.slots.size(); i++) {
         ItemStack stack = handler.getSlot(i).getStack();
         if (stack.isOf(Items.BONE)) {
            mc.interactionManager.clickSlot(handler.syncId, i, 0, SlotActionType.QUICK_MOVE, mc.player);
         }
      }
   }

   private void takeResult(CraftingScreenHandler handler) {
      ItemStack result = handler.getSlot(0).getStack();
      if (!result.isEmpty() && result.isOf(Items.BONE_BLOCK)) {
         mc.interactionManager.clickSlot(handler.syncId, 0, 0, SlotActionType.QUICK_MOVE, mc.player);
      }
   }

   private int countBones() {
      if (mc.player == null) {
         return 0;
      }

      int bones = 0;
      for (int i = 0; i < mc.player.getInventory().size(); i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.isOf(Items.BONE)) {
            bones += stack.getCount();
         }
      }

      return bones;
   }

   /** Right-clicking a table with a block or a spawn egg would place it: hold an empty slot. */
   private boolean ensureSafeHand() {
      ItemStack held = mc.player.getMainHandStack();
      if (!this.isUnsafeToPlace(held)) {
         return true;
      }

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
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
      if (mc.player != null && mc.currentScreen instanceof CraftingScreen
         && mc.player.currentScreenHandler != mc.player.playerScreenHandler) {
         mc.player.closeHandledScreen();
      }
      this.openedTable = false;
   }

   private void notifyPlayer(String text) {
      if (mc.player != null) {
         mc.player.sendMessage(Text.literal("\u00a7b[AutoCraft]\u00a7r " + text), false);
      }
   }
}

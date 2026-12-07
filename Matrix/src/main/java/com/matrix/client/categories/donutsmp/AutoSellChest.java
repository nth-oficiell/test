package com.matrix.client.categories.donutsmp;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.utils.SellChestFlow.Action;
import com.matrix.client.utils.SellChestFlow.Phase;
import com.matrix.client.utils.SellChestFlow.Screen;
import com.matrix.client.utils.SellChestFlow.View;
import com.matrix.client.utils.SellMenu.Cell;
import com.matrix.client.gui.DisabledEnabled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.SellChestFlow;
import com.matrix.client.utils.SellMenu;
import com.matrix.client.categories.settings.Notifications;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.categories.donutsmp.AutoSell;
import com.matrix.client.utils.BlockHitResolver;
import com.matrix.client.utils.ExtUtils;
import com.matrix.client.utils.IconsPngType;

public class AutoSellChest extends Module {
   private int actionStartTick;
   private Level targetWorld;
   private Runnable pendingAction;
   private Vec3 startPlayerPos;
   private Connection connection;
   private int tickCount;
   private boolean actionExecuted;
   private SellChestFlow sellChestFlow;
   private BlockPos chestPos;
   private final IntegerSetting clickDelaySetting = new IntegerSetting(
      "Click Delay", "Ticks between item moves. Higher is slower but gentler on the server.", 2, 1, 10
   );
   private final boolean[] preexistingSlotFlags = new boolean[36];
   private int depositSlotCursor;

   private boolean hasPlayerMoved() {
      LocalPlayer player = mc.player;
      if (this.startPlayerPos == null) {
         return false;
      } else if (mc.level != this.targetWorld) {
         return true;
      } else {
         Vec3 entityPos = player.position();
         double deltaX = entityPos.x - this.startPlayerPos.x;
         double deltaZ = entityPos.z - this.startPlayerPos.z;
         return Math.sqrt(deltaX * deltaX + deltaZ * deltaZ) > 0.75 || Math.abs(entityPos.y - this.startPlayerPos.y) > 1.0;
      }
   }

   @Override
   protected void onDisable() {
      this.cancelPendingAction();
      this.sellChestFlow = null;
      this.connection = null;
   }

   private void closeOpenContainer() {
      LocalPlayer player = mc.player;
      if (player != null && mc.screen instanceof AbstractContainerScreen && player.containerMenu != player.inventoryMenu) {
         player.closeContainer();
      }
   }

   private void queueDepositClick() {
      LocalPlayer player = mc.player;
      if (player.containerMenu instanceof ChestMenu genericContainerScreenHandle) {
         int rowsSlotsValue = Math.min(genericContainerScreenHandle.getRowCount() * 9, genericContainerScreenHandle.slots.size());
         int rowsSlotsLimit = genericContainerScreenHandle.slots.size() - rowsSlotsValue;

         for (int i = 0; i < rowsSlotsLimit; i++) {
            int rowsSlotsValue2 = rowsSlotsValue + Math.floorMod(this.depositSlotCursor + i, rowsSlotsLimit);
            if (this.isNewInventoryItemSlot(genericContainerScreenHandle.getSlot(rowsSlotsValue2), player)) {
               this.depositSlotCursor = rowsSlotsValue2 - rowsSlotsValue + 1;
               int syncId = genericContainerScreenHandle.containerId;
               this.scheduleAction(() -> {
                  LocalPlayer var4x = mc.player;
                  if (var4x != null && mc.gameMode != null && var4x.containerMenu == genericContainerScreenHandle && genericContainerScreenHandle.containerId == syncId) {
                     if (rowsSlotsValue2 < genericContainerScreenHandle.slots.size() && this.isNewInventoryItemSlot(genericContainerScreenHandle.getSlot(rowsSlotsValue2), var4x)) {
                        mc.gameMode.handleContainerInput(syncId, rowsSlotsValue2, 0, ContainerInput.QUICK_MOVE, var4x);
                     }
                  }
               });
               return;
            }
         }
      }
   }

   private void cancelPendingAction() {
      if (this.pendingAction != null) {
         ExtUtils.canActionFlag(this.pendingAction);
      }

      this.pendingAction = null;
      this.actionExecuted = false;
   }

   private BlockHitResult getTargetedChestHit() {
      LocalPlayer player = mc.player;
      if (player != null && mc.level != null && !player.isShiftKeyDown()) {
         if (mc.hitResult instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK) {
            Block block = mc.level.getBlockState(blockHitResult.getBlockPos()).getBlock();
            if (!(block instanceof ChestBlock) && !(block instanceof BarrelBlock)) {
               return null;
            } else if (player.getEyePosition().distanceTo(blockHitResult.getLocation()) > 4.5) {
               return null;
            } else {
               return this.chestPos != null && !this.chestPos.equals(blockHitResult.getBlockPos()) ? null : blockHitResult;
            }
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   @Override
   protected void onEnable() {
      this.sellChestFlow = null;
      this.chestPos = null;
      this.startPlayerPos = null;
      this.targetWorld = null;
      this.pendingAction = null;
      this.actionExecuted = false;
      this.depositSlotCursor = 0;
      this.tickCount = 0;
      if (mc != null) {
         if (mc.player != null
            && mc.level != null
            && mc.gameMode != null
            && mc.getConnection() != null) {
            Module iliIiiliiiii = ModuleRegistry.getModule(AutoSell.class);
            if (iliIiiliiiii != null && iliIiiliiiii.isEnabled()) {
               mc.schedule(() -> this.finishFlow("Turn off AutoSell first - both would use /sell.", false));
            } else {
               Inventory inventory = mc.player.getInventory();
               int autoSellCounter = 0;

               for (int i = 0; i < 36; i++) {
                  this.preexistingSlotFlags[i] = !inventory.getItem(i).isEmpty();
                  if (this.preexistingSlotFlags[i]) {
                     autoSellCounter++;
                  }
               }

               this.connection = mc.getConnection().getConnection();
               this.sellChestFlow = new SellChestFlow(this.clickDelaySetting.getValue());
            }
         } else {
            mc.schedule(() -> this.finishFlow(null, false));
         }
      }
   }

   public AutoSellChest() {
      super("Auto Sell Chest", IconsPngType.DONUTSMP);
      this.addSettings(new ConfigSetting[]{this.clickDelaySetting});
   }

   private void finishFlow(String flowSellText, boolean flowSellFlag) {
      this.cancelPendingAction();
      this.sellChestFlow = null;
      if (this.isEnabled()) {
         try (AutoCloseable disabledEnabled = DisabledEnabled.getInstance().getDisabledEnabled()) {
            this.setEnabled(false);
         } catch (Exception e) {
            this.sellChestFlow = null;
         }
      }

      if (flowSellText != null) {
         this.sendStatusMessage(flowSellText, flowSellFlag);
      }
   }

   private void sendStatusMessage(String sellChestText, boolean sellChestFlag) {
      if (!Notifications.isInstanceBase()) {
         if (mc.player != null) {
            com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a77[Auto Sell Chest]\u00a7r " + sellChestText), false);
         }
      } else {
         DisabledEnabled.getInstance().handleDisabledEnabled("Auto Sell Chest", sellChestText, sellChestFlag);
      }
   }

   private void scheduleAction(Runnable runnable) {
      this.cancelPendingAction();
      Runnable sellChestAction = new Runnable() {
         @Override
         public void run() {
            if (AutoSellChest.this.pendingAction == this) {
               AutoSellChest.this.actionExecuted = true;
            }

            runnable.run();
         }
      };
      this.pendingAction = sellChestAction;
      this.actionStartTick = this.tickCount;
      ExtUtils.handleExt(sellChestAction, false);
   }

   private void performFlowAction(Action action) {
      switch (action.kind()) {
         case OPEN_CHEST:
            this.rememberTargetChest();
            break;
         case TAKE:
            this.queueTakeClick();
            break;
         case CLOSE:
            this.closeOpenContainer();
            break;
         case SELL_COMMAND:
            mc.getConnection().sendCommand("sell");
            break;
         case DEPOSIT:
            this.queueDepositClick();
            break;
         case CLICK_SELL:
            this.queueSellButtonClick();
            break;
         case DONE:
            if (action.close()) {
               this.closeOpenContainer();
            }

            this.finishFlow(action.text(), true);
            break;
         case FAIL:
            if (action.close()) {
               this.closeOpenContainer();
            }

            this.finishFlow(action.text(), false);
      }
   }

   @Override
   protected void onReset() {
      if (this.sellChestFlow != null
         && mc.player != null
         && mc.level != null
         && mc.gameMode != null
         && mc.getConnection() != null) {
         if (mc.getConnection().getConnection() != this.connection) {
            this.finishFlow("You left the server - Auto Sell Chest stopped.", false);
         } else {
            this.tickCount++;
            if (this.actionExecuted) {
               this.pendingAction = null;
               this.actionExecuted = false;
            }

            if (this.pendingAction != null && this.tickCount - this.actionStartTick > 20) {
               this.cancelPendingAction();
            }

            Phase phase = this.sellChestFlow.getPhase();
            Action sellChest = this.sellChestFlow.nextAction(this.buildFlowView());
            this.performFlowAction(sellChest);
         }
      }
   }

   private void queueSellButtonClick() {
      LocalPlayer player = mc.player;
      if (player.containerMenu instanceof ChestMenu genericContainerScreenHandle) {
         int sellPane = SellMenu.findSellButtonIndex(getContainerCells(genericContainerScreenHandle));
         if (sellPane >= 0) {
            int syncId = genericContainerScreenHandle.containerId;
            this.scheduleAction(() -> {
               LocalPlayer var3x = mc.player;
               if (var3x != null && mc.gameMode != null && var3x.containerMenu == genericContainerScreenHandle && genericContainerScreenHandle.containerId == syncId) {
                  mc.gameMode.handleContainerInput(syncId, sellPane, 0, ContainerInput.PICKUP, var3x);
               }
            });
         }
      }
   }

   private void rememberTargetChest() {
      LocalPlayer player = mc.player;
      BlockHitResult crosshairTarget = this.getTargetedChestHit();
      if (crosshairTarget != null) {
         if (this.chestPos == null) {
            this.chestPos = crosshairTarget.getBlockPos();
            this.startPlayerPos = player.position();
            this.targetWorld = mc.level;
         }

         BlockHitResolver.interactWithBlock(crosshairTarget);
      }
   }

   private View buildFlowView() {
      LocalPlayer player = mc.player;
      Screen screen = Screen.NONE;
      int screenSellCounter = 0;
      int screenSellTotal = 0;
      boolean screenSellFlag = false;
      boolean emptyCellBesides2 = false;
      boolean screenSellFlag3 = false;
      if (mc.screen != null) {
         if (mc.screen instanceof ContainerScreen && player.containerMenu instanceof ChestMenu genericContainerScreenHandle) {
            screen = Screen.CONTAINER;
            int screenSellLimit = Math.min(genericContainerScreenHandle.getRowCount() * 9, genericContainerScreenHandle.slots.size());

            for (int i = 0; i < screenSellLimit; i++) {
               ItemStack stack = genericContainerScreenHandle.getSlot(i).getItem();
               if (!stack.isEmpty()) {
                  screenSellCounter++;
                  screenSellTotal += stack.getCount();
               }
            }

            var stainedPane = getContainerCells(genericContainerScreenHandle);
            int sellPane = SellMenu.findSellButtonIndex(stainedPane);
            screenSellFlag = SellMenu.isSellMenu(mc.screen.getTitle().getString(), stainedPane);
            screenSellFlag3 = sellPane >= 0;
            emptyCellBesides2 = SellMenu.hasEmptyCellBesides(stainedPane, sellPane);
         } else {
            screen = Screen.OTHER;
         }
      }

      Inventory inventory = player.getInventory();
      boolean screenSellFlag4 = false;
      int screenSellCounter2 = 0;
      int screenSellTotal2 = 0;

      for (int j = 0; j < 36; j++) {
         ItemStack stack2 = inventory.getItem(j);
         if (stack2.isEmpty()) {
            screenSellFlag4 = true;
         } else if (!this.preexistingSlotFlags[j]) {
            screenSellCounter2++;
            screenSellTotal2 += stack2.getCount();
         }
      }

      boolean screenSellFlag5 = !player.isAlive() || mc.screen instanceof DeathScreen;
      return new View(
         this.tickCount,
         screen,
         screenSellFlag,
         this.hasPlayerMoved(),
         screenSellFlag5,
         this.getTargetedChestHit() != null,
         screenSellCounter,
         screenSellTotal,
         screenSellFlag4,
         screenSellCounter2,
         screenSellTotal2,
         emptyCellBesides2,
         screenSellFlag3,
         this.pendingAction != null
      );
   }

   private boolean isNewInventoryItemSlot(Slot slot2, LocalPlayer player) {
      if (slot2 != null && slot2.container == player.getInventory()) {
         int index = slot2.getContainerSlot();
         return index >= 0 && index < 36 && !this.preexistingSlotFlags[index] && !slot2.getItem().isEmpty();
      } else {
         return false;
      }
   }

   private void queueTakeClick() {
      LocalPlayer player = mc.player;
      if (player.containerMenu instanceof ChestMenu genericContainerScreenHandle) {
         int rowsSlotLimit = Math.min(genericContainerScreenHandle.getRowCount() * 9, genericContainerScreenHandle.slots.size());

         for (int i = 0; i < rowsSlotLimit; i++) {
            if (!genericContainerScreenHandle.getSlot(i).getItem().isEmpty()) {
               int syncId = genericContainerScreenHandle.containerId;
               int rowsSlotValue = i;
               this.scheduleAction(() -> {
                  LocalPlayer var3x = mc.player;
                  if (var3x != null && mc.gameMode != null && var3x.containerMenu == genericContainerScreenHandle && genericContainerScreenHandle.containerId == syncId) {
                     if (rowsSlotValue < genericContainerScreenHandle.slots.size() && !genericContainerScreenHandle.getSlot(rowsSlotValue).getItem().isEmpty()) {
                        mc.gameMode.handleContainerInput(syncId, rowsSlotValue, 0, ContainerInput.QUICK_MOVE, var3x);
                     }
                  }
               });
               return;
            }
         }
      }
   }

   private static List<Cell> getContainerCells(ChestMenu genericContainerScreenHandle) {
      int stainedPaneLimit = Math.min(genericContainerScreenHandle.getRowCount() * 9, genericContainerScreenHandle.slots.size());
      var arrayList = new ArrayList(stainedPaneLimit);

      for (int i = 0; i < stainedPaneLimit; i++) {
         ItemStack stack = genericContainerScreenHandle.getSlot(i).getItem();
         if (stack.isEmpty()) {
            arrayList.add(Cell.INSTANCE);
         } else {
            boolean stainedPaneFlag = stack.is(Items.LIME_STAINED_GLASS_PANE) || stack.is(Items.GREEN_STAINED_GLASS_PANE);
            arrayList.add(new Cell(false, stack.getHoverName().getString(), stainedPaneFlag));
         }
      }

      return arrayList;
   }
}

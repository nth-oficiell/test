package com.matrix.client.categories.donutsmp;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.ItemList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class AutoSell extends Module {
   private final EnumSetting modeSetting = new EnumSetting("Mode", "Whether to whitelist or blacklist the selected items.", "Whitelist", "Whitelist", "Blacklist");
   private final ItemList itemList = new ItemList("Items", "Items to sell.", List.of(Items.SEA_PICKLE));
   private int sell;
   private boolean nudgeDirectionFlag;
   private int soldStackCount;
   private final IntegerSetting delaySetting = new IntegerSetting("Delay", "Delay in ticks between menu actions.", 1, 0, 20);
   private final BooleanSetting antiAfkEnabled = new BooleanSetting(
      "Anti-AFK", "Nudge your view now and then so the server doesn't kick you while idling in the Sell menu.", true
   );
   private final BooleanSetting notifications;
   private long lastNudgeTimeMs;
   private final IntegerSetting antiAfkInterval = new IntegerSetting("Anti-AFK Interval", "Seconds of inactivity before an anti-AFK view nudge.", 25, 5, 120);

   @Override
   public void onEnable() {
      this.sell = 20;
      this.soldStackCount = 0;
      this.lastNudgeTimeMs = System.currentTimeMillis();
   }

   private int findSellButtonSlot(AbstractContainerMenu screenHandler, int sellStainedLimit) {
      int sellStained = -1;

      for (int i = 0; i < sellStainedLimit; i++) {
         ItemStack stack = screenHandler.getSlot(i).getItem();
         if (!stack.isEmpty()) {
            String lowerCase = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
            if (lowerCase.contains("sell")) {
               return i;
            }

            Item item = stack.getItem();
            if (item == Items.LIME_STAINED_GLASS_PANE || item == Items.GREEN_STAINED_GLASS_PANE) {
               sellStained = i;
            }
         }
      }

      return sellStained;
   }

   private boolean isSellMenuOpen(AbstractContainerMenu screenHandler) {
      return mc.screen != null && mc.screen.getTitle().getString().toLowerCase(Locale.ROOT).contains("sell")
         ? true
         : this.findSellButtonSlot(screenHandler, Math.max(0, screenHandler.slots.size() - 36)) >= 0;
   }

   private void applyAntiAfkNudge() {
      if (this.antiAfkEnabled.isEnabled() && mc.player != null) {
         long timeMillis = System.currentTimeMillis();
         if (timeMillis - this.lastNudgeTimeMs >= this.antiAfkInterval.getValue() * 1000L) {
            float yawPlayerValue = this.nudgeDirectionFlag ? 8.0F : -8.0F;
            this.nudgeDirectionFlag = !this.nudgeDirectionFlag;
            mc.player.setYRot(mc.player.getYRot() + yawPlayerValue);
            this.lastNudgeTimeMs = timeMillis;
         }
      }
   }

   private void sellMatchingItems(AbstractContainerMenu screenHandler) {
      int slotsSize = screenHandler.slots.size();
      int sellSlotValue = Math.max(0, slotsSize - 36);
      int sellStained = this.findSellButtonSlot(screenHandler, sellSlotValue);
      if (this.hasEmptyMenuSlot(screenHandler, sellSlotValue, sellStained)) {
         for (int i = sellSlotValue; i < slotsSize; i++) {
            ItemStack stack = screenHandler.getSlot(i).getItem();
            if (!stack.isEmpty() && this.isItemAllowed(stack.getItem())) {
               mc.gameMode.handleContainerInput(screenHandler.containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
               this.soldStackCount++;
               this.sell = this.delaySetting.getValue();
               this.resetNudgeTimer();
               return;
            }
         }
      }

      if (sellStained >= 0) {
         if (this.soldStackCount > 0) {
            mc.gameMode.handleContainerInput(screenHandler.containerId, sellStained, 0, ContainerInput.PICKUP, mc.player);
            if (this.notifications.isEnabled()) {
               com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[AutoSell]\u00a7r sold " + this.soldStackCount + " stack(s)."), false);
            }

            this.soldStackCount = 0;
            this.sell = this.delaySetting.getValue();
            this.resetNudgeTimer();
         }
      } else {
         if (!this.hasEmptyMenuSlot(screenHandler, sellSlotValue, -1)) {
            mc.player.closeContainer();
            this.sell = 20;
         }
      }
   }

   @Override
   public void onDisable() {
      this.soldStackCount = 0;
   }

   public AutoSell() {
      super("AutoSell", IconsPngType.DONUTSMP);
      this.notifications = new BooleanSetting("Notifications", "Chat feedback when a batch is sold.", true);
      this.addSettings(new ConfigSetting[]{this.modeSetting, this.itemList, this.delaySetting, this.antiAfkEnabled, this.antiAfkInterval, this.notifications});
   }

   private void resetNudgeTimer() {
      this.lastNudgeTimeMs = System.currentTimeMillis();
   }

   private boolean hasEmptyMenuSlot(AbstractContainerMenu screenHandler, int slotStackLimit, int slotStackValue) {
      for (int i = 0; i < slotStackLimit; i++) {
         if (i != slotStackValue && screenHandler.getSlot(i).getItem().isEmpty()) {
            return true;
         }
      }

      return false;
   }

   @Override
   public void onReset() {
      if (mc.player != null && mc.gameMode != null) {
         if (mc.screen == null || mc.screen instanceof AbstractContainerScreen) {
            this.applyAntiAfkNudge();
            if (this.sell > 0) {
               this.sell--;
            } else {
               AbstractContainerMenu currentScreenHandler = mc.player.containerMenu;
               boolean iIiFlag = currentScreenHandler instanceof ChestMenu && this.isSellMenuOpen(currentScreenHandler);
               if (iIiFlag) {
                  this.sellMatchingItems(currentScreenHandler);
               } else if (!(currentScreenHandler instanceof ChestMenu)) {
                  mc.player.connection.sendCommand("sell");
                  this.sell = 20;
               }
            }
         }
      }
   }

   private boolean isItemAllowed(Item up) {
      boolean equals = this.modeSetting.getCurrentOption().equals("Whitelist");
      return equals ? this.itemList.isContains(up) : !this.itemList.isContains(up);
   }
}

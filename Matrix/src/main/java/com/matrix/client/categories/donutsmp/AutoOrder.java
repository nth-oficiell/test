package com.matrix.client.categories.donutsmp;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.StringBase;
import com.matrix.client.utils.IconsPngType;
import java.util.Locale;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * AutoOrder - sells your items into a live DonutSMP order instead of the server base price.
 *
 * <p>DonutSMP routes a sale made through /sell into a higher-paying compatible order when one
 * exists (June 2026 update). This module first searches the orders with {@code /order <item>}: if no
 * live order for the configured item is shown, nothing is sold; if one is shown, it closes the menu
 * and opens {@code /sell}, moves every matching stack into the sell menu (QUICK_MOVE) and clicks the
 * sell button, so the server fills the best compatible order. It only sees an order when its row
 * shows the item name (the orders menu is a server GUI this module cannot vary): if the rows do not
 * name the item, nothing is sold. AutoSell and AutoOrder would fight over the same menu, so run only
 * one of them.
 */
public class AutoOrder extends Module {
   private static final int STATE_IDLE = 0;
   private static final int STATE_WAIT_ORDERS = 1;
   private static final int STATE_SELL = 2;
   private static final int STATE_WAIT_SELL = 3;

   private final StringBase itemSetting = new StringBase(
      "Item", "Item name searched with /order (e.g. bone); an order row must show this name, or nothing is sold.", "bone"
   );
   private final IntegerSetting delaySetting = new IntegerSetting(
      "Delay", "Milliseconds between the order search, the /sell menu and the next cycle.", 400, 100, 2000
   );
   private final IntegerSetting searchIntervalSetting = new IntegerSetting(
      "Search Every", "Seconds between two /order searches when no order exists (no chat spam).", 30, 5, 300
   );
   private final BooleanSetting notifications = new BooleanSetting(
      "Notifications", "Chat feedback when an order is found, missing, or sold into.", true
   );
   private int state = STATE_IDLE;
   private long nextActionMs;
   private long stateEnteredMs;
   private boolean warnedNoItem;
   private boolean warnedNoOrder;

   public AutoOrder() {
      super("AutoOrder", IconsPngType.DONUTSMP);
      this.addSettings(new ConfigSetting[]{this.itemSetting, this.delaySetting, this.searchIntervalSetting, this.notifications});
   }

   @Override
   protected void onEnable() {
      this.state = STATE_IDLE;
      this.nextActionMs = 0L;
      this.stateEnteredMs = System.currentTimeMillis();
      this.warnedNoItem = false;
      this.warnedNoOrder = false;
   }

   @Override
   protected void onDisable() {
      this.closeMenu();
      this.state = STATE_IDLE;
   }

   @Override
   public void onReset() {
      if (mc.player == null || mc.gameMode == null || mc.getConnection() == null) {
         return;
      }

      long now = System.currentTimeMillis();
      if (now < this.nextActionMs) {
         return;
      }

      switch (this.state) {
         case STATE_IDLE -> this.beginSearch(now);
         case STATE_WAIT_ORDERS -> this.checkOrders(now);
         case STATE_SELL -> this.openSell(now);
         case STATE_WAIT_SELL -> this.fillSell(now);
         default -> this.setState(STATE_IDLE, now, 0L);
      }
   }

   private void beginSearch(long now) {
      if (mc.screen != null) {
         return;
      }

      String item = this.currentItem();
      if (item.isEmpty()) {
         if (!this.warnedNoItem) {
            this.warnedNoItem = true;
            this.notifyPlayer("configure an item name first.");
         }
         return;
      }

      this.sendCommand("order " + item);
      this.setState(STATE_WAIT_ORDERS, now, 0L);
   }

   private void checkOrders(long now) {
      if (!(mc.screen instanceof AbstractContainerScreen) || !(mc.player.containerMenu instanceof ChestMenu handler)) {
         if (now - this.stateEnteredMs > 3000L) {
            this.closeMenu();
            if (!this.warnedNoOrder && this.notifications.isEnabled()) {
               this.warnedNoOrder = true;
               this.notifyPlayer("the /order menu did not open as a chest menu, nothing sold - it searches again every " + this.searchIntervalSetting.getValue() + "s.");
            }
            this.setState(STATE_IDLE, now, this.searchIntervalSetting.getValue() * 1000L);
         }
         return;
      }

      String title = mc.screen.getTitle().getString().toLowerCase(Locale.ROOT);
      if (!title.contains("order")) {
         this.closeMenu();
         if (!this.warnedNoOrder && this.notifications.isEnabled()) {
            this.warnedNoOrder = true;
            this.notifyPlayer("opened a menu that is not the orders page, nothing sold - it searches again every " + this.searchIntervalSetting.getValue() + "s.");
         }
         this.setState(STATE_IDLE, now, this.searchIntervalSetting.getValue() * 1000L);
         return;
      }

      boolean found = this.findOrderSlot(handler) >= 0;
      this.closeMenu();
      if (!found) {
         if (!this.warnedNoOrder && this.notifications.isEnabled()) {
            this.warnedNoOrder = true;
            this.notifyPlayer("no live order for " + this.currentItem() + " right now, nothing sold - it searches again every " + this.searchIntervalSetting.getValue() + "s.");
         }
         this.setState(STATE_IDLE, now, this.searchIntervalSetting.getValue() * 1000L);
         return;
      }

      if (this.notifications.isEnabled()) {
         this.notifyPlayer("order found for " + this.currentItem() + ", opening /sell.");
      }
      this.setState(STATE_SELL, now, 0L);
   }

   private void openSell(long now) {
      if (mc.screen != null) {
         return;
      }

      this.sendCommand("sell");
      this.setState(STATE_WAIT_SELL, now, 400L);
   }

   private void fillSell(long now) {
      if (!(mc.screen instanceof AbstractContainerScreen) || !(mc.player.containerMenu instanceof ChestMenu handler)) {
         if (now - this.stateEnteredMs > 3000L) {
            this.setState(STATE_IDLE, now, 1000L);
         }
         return;
      }

      int moved = this.sellMatching(handler);
      this.closeMenu();
      if (moved > 0 && this.notifications.isEnabled()) {
         this.notifyPlayer("put " + moved + " stack(s) into the sell menu - the server routes them into the best compatible order.");
      }
      this.warnedNoOrder = false;
      this.setState(STATE_IDLE, now, this.searchIntervalSetting.getValue() * 1000L);
   }

   /** The orders menu shows a row per live order: its item name is the requested item. */
   private int findOrderSlot(AbstractContainerMenu handler) {
      int containerSlots = Math.max(0, handler.slots.size() - 36);
      for (int i = 0; i < containerSlots; i++) {
         ItemStack stack = handler.getSlot(i).getItem();
         if (!stack.isEmpty() && this.matchesItem(stack)) {
            return i;
         }
      }

      return -1;
   }

   /** Moves matching stacks into the sell menu, then clicks its sell button (AutoSell does the rest). */
   private int sellMatching(AbstractContainerMenu handler) {
      int slots = handler.slots.size();
      int containerSlots = Math.max(0, slots - 36);
      int moved = 0;
      for (int i = containerSlots; i < slots; i++) {
         ItemStack stack = handler.getSlot(i).getItem();
         if (!stack.isEmpty() && this.matchesItem(stack)) {
            mc.gameMode.handleContainerInput(handler.containerId, i, 0, ContainerInput.QUICK_MOVE, mc.player);
            moved++;
         }
      }

      int sellButton = this.findSellButton(handler, containerSlots);
      if (sellButton >= 0 && moved > 0) {
         mc.gameMode.handleContainerInput(handler.containerId, sellButton, 0, ContainerInput.PICKUP, mc.player);
      }

      return moved;
   }

   private int findSellButton(AbstractContainerMenu handler, int containerSlots) {
      int stained = -1;
      for (int i = 0; i < containerSlots; i++) {
         ItemStack stack = handler.getSlot(i).getItem();
         if (!stack.isEmpty()) {
            if (stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains("sell")) {
               return i;
            }
            if (stack.is(net.minecraft.world.item.Items.LIME_STAINED_GLASS_PANE)
               || stack.is(net.minecraft.world.item.Items.GREEN_STAINED_GLASS_PANE)) {
               stained = i;
            }
         }
      }

      return stained;
   }

   private boolean matchesItem(ItemStack stack) {
      String item = this.currentItem().toLowerCase(Locale.ROOT);
      if (item.isEmpty()) {
         return false;
      }

      String name = stack.getHoverName().getString().toLowerCase(Locale.ROOT);
      return name.contains(item) || stack.getItem().toString().toLowerCase(Locale.ROOT).contains(item);
   }

   private String currentItem() {
      String text = this.itemSetting.getCurrentText();
      return text == null ? "" : text.trim();
   }

   private void setState(int state, long now, long cooldownMs) {
      this.state = state;
      this.stateEnteredMs = now;
      this.nextActionMs = now + Math.max(0L, cooldownMs);
   }

   private void sendCommand(String command) {
      if (mc.player != null && mc.player.connection != null) {
         mc.player.connection.sendCommand(command.startsWith("/") ? command.substring(1) : command);
      }
   }

   private void closeMenu() {
      if (mc.player != null && mc.screen instanceof AbstractContainerScreen
         && mc.player.containerMenu != mc.player.inventoryMenu) {
         mc.player.closeContainer();
      }
   }

   private void notifyPlayer(String text) {
      if (mc.player != null) {
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[AutoOrder]\u00a7r " + text), false);
      }
   }
}

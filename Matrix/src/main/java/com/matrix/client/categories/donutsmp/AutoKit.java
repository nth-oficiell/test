package com.matrix.client.categories.donutsmp;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.StringBase;
import com.matrix.client.utils.IconsPngType;
import java.util.List;
import java.util.Locale;
import java.util.regex.Pattern;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;

/**
 * AutoKit - buys your gear back after a respawn, through the DonutSMP Quick Buy menu.
 *
 * <p>DonutSMP has no /kit command: after a death your inventory is dropped, your money is not, and
 * the Quick Buy menu ({@code /shop}) is where a listing can be clicked to buy it. This module waits
 * Delay after a respawn, opens /shop and clicks the slot whose name matches the configured Item.
 *
 * <p>Guard: it only clicks when the open menu really is the Quick Buy - a chest-style menu whose
 * title is the configured Menu Title (default Shop, spacing and case ignored) or the built-in
 * Quick Buy / QuickBuy (the game strips colour codes). Any other menu (a chest, a spawner, an
 * auction, another plugin GUI, a /shop that changed layout) is left unclicked and open, because it
 * may be yours and an item named like the listing could be bought there. The guard only lives in
 * the 3 s window after /shop: a menu opened later is never clicked. The refusal message shows the
 * title it saw, so you can tell a renamed /shop from another menu, and the Menu Title setting
 * fixes a renamed /shop without a rebuild. On the first refusal it retries once: once you close
 * that menu within 17 s it opens /shop again; a second refusal stops it until the next respawn.
 * The guard also requires the chest-style container handler this client uses for /shop GUI menus:
 * a custom /shop screen would be refused, and no setting would fix that. A wrong chest titled
 * exactly like the Quick Buy still passes - the guard cannot tell two menus with the same title
 * apart, so keep the title specific.
 * The listing match stays a case-insensitive substring, the title match is exact. It is honest about
 * the cost: the listing costs your money, the server refuses the click when you cannot afford it,
 * and an empty Item does nothing.
 */
public class AutoKit extends Module {
   private static final int STATE_IDLE = 0;
   private static final int STATE_WAIT_SHOP = 1;
   private static final List<String> BUILT_IN_TITLES = List.of("quick buy", "quickbuy");
   private static final long SHOP_WINDOW_MS = 3000L;
   private static final Pattern WHITESPACE = Pattern.compile("\\s+");

   private final StringBase itemSetting = new StringBase(
      "Item", "Listing name clicked in /shop (Quick Buy) after a respawn; only a chest menu titled the Menu Title (default Shop) or Quick Buy is clicked, and it costs money.", ""
   );
   private final StringBase menuTitleSetting = new StringBase(
      "Menu Title", "Exact title the /shop Quick Buy uses (spacing and case ignored); Quick Buy and QuickBuy are always accepted too.", "Shop"
   );
   private final IntegerSetting delaySetting = new IntegerSetting(
      "Delay", "Milliseconds to wait after the respawn before opening /shop.", 500, 0, 5000
   );
   private final BooleanSetting notifications = new BooleanSetting(
      "Notifications", "Chat feedback when the listing is bought, missing, or when the menu is not the Quick Buy.", true
   );
   private boolean wasDead;
   private long openAtMs;
   private long stateEnteredMs;
   private int state = STATE_IDLE;
   private boolean warnedOnce;
   private boolean retriedWrongMenu;
   private long retryDeadlineMs;

   public AutoKit() {
      super("AutoKit", IconsPngType.DONUTSMP);
      this.addSettings(new ConfigSetting[]{this.itemSetting, this.menuTitleSetting, this.delaySetting, this.notifications});
   }

   @Override
   protected void onEnable() {
      this.wasDead = mc.player != null && mc.player.isDeadOrDying();
      this.openAtMs = 0L;
      this.state = STATE_IDLE;
      this.stateEnteredMs = System.currentTimeMillis();
      this.warnedOnce = false;
      this.retriedWrongMenu = false;
      this.retryDeadlineMs = 0L;
   }

   @Override
   protected void onDisable() {
      this.state = STATE_IDLE;
      this.openAtMs = 0L;
   }

   @Override
   public void onReset() {
      if (mc.player == null || mc.gameMode == null) {
         return;
      }

      long now = System.currentTimeMillis();
      boolean dead = mc.player.isDeadOrDying() || mc.screen instanceof DeathScreen;
      if (this.wasDead && !dead) {
         this.openAtMs = now + this.delaySetting.getValue();
         this.state = STATE_IDLE;
      }
      this.wasDead = dead;
      if (dead) {
         this.state = STATE_IDLE;
         this.openAtMs = 0L;
         return;
      }

      String item = this.currentItem();
      if (item.isEmpty()) {
         if (!this.warnedOnce && this.notifications.isEnabled()) {
            this.warnedOnce = true;
            this.notifyPlayer("configure the Quick Buy listing to rebuy after a respawn.");
         }
         return;
      }

      if (this.state == STATE_IDLE) {
         if (this.openAtMs <= 0L || now < this.openAtMs || mc.screen != null) {
            return;
         }
         if (this.retryDeadlineMs > 0L && now > this.retryDeadlineMs) {
            this.openAtMs = 0L;
            this.retryDeadlineMs = 0L;
            return;
         }
         this.sendCommand("shop");
         this.openAtMs = 0L;
         this.retryDeadlineMs = 0L;
         this.state = STATE_WAIT_SHOP;
         this.stateEnteredMs = now;
         return;
      }

      if (mc.screen == null) {
         if (now - this.stateEnteredMs > SHOP_WINDOW_MS) {
            this.state = STATE_IDLE;
         }
         return;
      }

      if (!this.looksLikeQuickBuy()) {
         // Never click a menu that only looks similar: an item named like the listing could be
         // bought there. The screen is left open, it may be one the user opened.
         String title = mc.screen.getTitle().getString();
         if (!this.retriedWrongMenu) {
            this.retriedWrongMenu = true;
            this.openAtMs = now + 2000L;
            this.retryDeadlineMs = this.openAtMs + 15000L;
            if (this.notifications.isEnabled()) {
               this.notifyPlayer("the menu that opened does not look like the /shop Quick Buy (title: \""
                  + title + "\"), nothing bought; close it and AutoKit opens /shop once more.");
            }
         } else {
            this.retryDeadlineMs = 0L;
            if (this.notifications.isEnabled()) {
               this.notifyPlayer("still not the /shop Quick Buy (title: \"" + title
                  + "\"), nothing bought; AutoKit stops until the next respawn.");
            }
         }
         this.state = STATE_IDLE;
         return;
      }

      AbstractContainerMenu handler = mc.player.containerMenu;
      int slot = this.findListingSlot(handler, item);
      if (slot >= 0) {
         mc.gameMode.handleContainerInput(handler.containerId, slot, 0, ContainerInput.PICKUP, mc.player);
         if (this.notifications.isEnabled()) {
            this.notifyPlayer("clicked the Quick Buy listing " + item + " - the server confirms the purchase if you can afford it.");
         }
      } else if (this.notifications.isEnabled()) {
         this.notifyPlayer("no Quick Buy listing named " + item + " (or you cannot afford it).");
      }
      this.closeMenu();
      this.state = STATE_IDLE;
   }

   /**
    * Only a chest menu whose title is the configured Menu Title, or the built-in Quick Buy or
    * QuickBuy, is the Quick Buy.
    *
    * <p>Precondition: a screen is open and mc.player is not null (onReset checks both before it).
    */
   private boolean looksLikeQuickBuy() {
      if (!(mc.screen instanceof AbstractContainerScreen)
         || !(mc.player.containerMenu instanceof ChestMenu)) {
         return false;
      }

      String title = normaliseTitle(mc.screen.getTitle().getString());
      return title.equals(normaliseTitle(this.menuTitleSetting.getCurrentText()))
         || BUILT_IN_TITLES.contains(title);
   }

   /** Trimmed, lower-cased title with single spaces, so "Quick  Buy" is "quick buy". */
   private static String normaliseTitle(String title) {
      if (title == null) {
         return "";
      }
      return WHITESPACE.matcher(title.trim().toLowerCase(Locale.ROOT)).replaceAll(" ");
   }

   private int findListingSlot(AbstractContainerMenu handler, String item) {
      int containerSlots = Math.max(0, handler.slots.size() - 36);
      String wanted = item.toLowerCase(Locale.ROOT);
      for (int i = 0; i < containerSlots; i++) {
         ItemStack stack = handler.getSlot(i).getItem();
         if (!stack.isEmpty() && stack.getHoverName().getString().toLowerCase(Locale.ROOT).contains(wanted)) {
            return i;
         }
      }

      return -1;
   }

   private String currentItem() {
      String text = this.itemSetting.getCurrentText();
      return text == null ? "" : text.trim();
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
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[AutoKit]\u00a7r " + text), false);
      }
   }
}

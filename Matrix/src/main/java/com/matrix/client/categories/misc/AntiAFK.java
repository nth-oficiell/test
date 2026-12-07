package com.matrix.client.categories.misc;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.network.chat.Component;

/**
 * AntiAFK - keeps the client moving while you idle, independent of the Sell menu.
 *
 * <p>AutoSell only nudges its view while its menu is used; nothing nudges in normal play, and
 * DonutSMP has an AFK area ({@code /afk lobby}). This module rotates the view (Mode Rotate), taps
 * the jump key (Mode Jump) or both (Mode Both) after Interval seconds without movement keys. It
 * cannot know the server's AFK check, and some anticheats flag automatic movement, so it is a nudge,
 * not a guarantee.
 */
public class AntiAFK extends Module {
   private final EnumSetting modeSetting = new EnumSetting(
      "Mode", "Rotate turns the view, Jump taps the jump key, Both does both.", "Rotate", "Rotate", "Jump", "Both"
   );
   private final IntegerSetting intervalSetting = new IntegerSetting(
      "Interval", "Seconds without movement input before a nudge.", 25, 5, 120
   );
   private final BooleanSetting notifications = new BooleanSetting(
      "Notifications", "One chat line the first time it nudges.", false
   );
   private long lastNudgeMs;
   private long jumpReleaseMs;
   private boolean jumpPressed;
   private boolean nudgeFlag;
   private boolean warned;

   public AntiAFK() {
      super("AntiAFK", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.modeSetting, this.intervalSetting, this.notifications});
   }

   @Override
   protected void onEnable() {
      this.lastNudgeMs = System.currentTimeMillis();
      this.jumpReleaseMs = 0L;
      this.jumpPressed = false;
      this.nudgeFlag = false;
      this.warned = false;
   }

   @Override
   protected void onDisable() {
      this.releaseJump();
      this.lastNudgeMs = 0L;
   }

   @Override
   public void onReset() {
      if (mc.player == null || mc.screen != null) {
         return;
      }

      long now = System.currentTimeMillis();
      if (this.jumpPressed && now >= this.jumpReleaseMs) {
         this.releaseJump();
      }

      boolean idling = !mc.options.keyUp.isDown()
         && !mc.options.keyDown.isDown()
         && !mc.options.keyLeft.isDown()
         && !mc.options.keyRight.isDown()
         && !mc.options.keyJump.isDown();
      if (!idling) {
         this.lastNudgeMs = now;
         return;
      }
      if (now - this.lastNudgeMs < this.intervalSetting.getValue() * 1000L) {
         return;
      }
      this.lastNudgeMs = now;

      String mode = this.modeSetting.getCurrentOption();
      if ("Rotate".equals(mode) || "Both".equals(mode)) {
         this.nudgeFlag = !this.nudgeFlag;
         mc.player.setYRot(mc.player.getYRot() + (this.nudgeFlag ? 8.0F : -8.0F));
      }
      if ("Jump".equals(mode) || "Both".equals(mode)) {
         mc.options.keyJump.setDown(true);
         this.jumpPressed = true;
         this.jumpReleaseMs = now + 100L;
      }
      if (!this.warned && this.notifications.isEnabled()) {
         this.warned = true;
         this.notifyPlayer("nudging the view while you idle - some anticheats flag automatic movement.");
      }
   }

   private void releaseJump() {
      // Only release the key this module pressed: a held jump key belongs to the player.
      if (!this.jumpPressed) {
         return;
      }
      if (mc.options != null) {
         mc.options.keyJump.setDown(false);
      }
      this.jumpPressed = false;
      this.jumpReleaseMs = 0L;
   }

   private void notifyPlayer(String text) {
      if (mc.player != null) {
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[AntiAFK]\u00a7r " + text), false);
      }
   }
}

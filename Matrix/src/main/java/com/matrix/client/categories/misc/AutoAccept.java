package com.matrix.client.categories.misc;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.utils.AutoVanish;
import com.matrix.client.utils.IconsPngType;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;

/**
 * AutoAccept - answers an incoming teleport request with {@code /tpaccept <player>}.
 *
 * <p>DonutSMP asks "&lt;player&gt; has requested to teleport to you" and answers with
 * {@code /tpaccept <player>}. This module reads that chat line, waits Delay and accepts it. It does
 * not guess: a line it does not recognise is ignored, no /duel exists on DonutSMP, and the server's
 * own {@code /tpauto} (which accepts everything) stays the broader option.
 */
public class AutoAccept extends Module {
   private static final Pattern REQUEST = Pattern.compile(
      "(?i)([A-Za-z0-9_]{2,16}) (?:has requested to teleport to you|has requested teleportation to you|wants to teleport to you)"
   );

   private final IntegerSetting delaySetting = new IntegerSetting(
      "Delay", "Milliseconds before /tpaccept answers a request.", 300, 0, 3000
   );
   private final BooleanSetting notifications = new BooleanSetting(
      "Notifications", "Chat line when a teleport request is accepted.", false
   );
   private volatile String pendingName;
   private volatile long acceptAtMs;

   public AutoAccept() {
      super("AutoAccept", IconsPngType.SOCIALS);
      this.addSettings(new ConfigSetting[]{this.delaySetting, this.notifications});
   }

   @Override
   protected void onEnable() {
      this.pendingName = null;
   }

   @Override
   protected void onDisable() {
      this.pendingName = null;
   }

   @Override
   protected void onPacketReceive(AutoVanish event) {
      if (event == null || event.packet == null || !(event.packet instanceof ClientboundSystemChatPacket message) || message.content() == null) {
         return;
      }

      String text = message.content().getString();
      // A clickable [Accept] suffix may follow the line, so the pattern is a prefix, not the line.
      Matcher matcher = REQUEST.matcher(text == null ? "" : text);
      if (matcher.find()) {
         this.pendingName = matcher.group(1);
         this.acceptAtMs = System.currentTimeMillis() + this.delaySetting.getValue();
      }
   }

   @Override
   public void onReset() {
      if (this.pendingName == null || mc.player == null || mc.player.connection == null) {
         return;
      }
      if (System.currentTimeMillis() < this.acceptAtMs) {
         return;
      }

      String name = this.pendingName;
      this.pendingName = null;
      mc.player.connection.sendCommand("tpaccept " + name);
      if (this.notifications.isEnabled()) {
         this.notifyPlayer("accepted the teleport request from " + name + ".");
      }
   }

   private void notifyPlayer(String text) {
      if (mc.player != null) {
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[AutoAccept]\u00a7r " + text), false);
      }
   }
}

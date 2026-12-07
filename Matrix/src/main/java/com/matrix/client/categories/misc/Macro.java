package com.matrix.client.categories.misc;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.StringBase;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.network.chat.Component;

/**
 * Macro - turns a key press into one chat command.
 *
 * <p>Bind the module to a key: pressing it enables the module, which sends the configured Command
 * after Delay (so the client is in the world when the command runs) and turns itself off again.
 * DonutSMP chat commands are used without the leading /, so it is stripped. One command per press,
 * and nothing is sent while the module is off.
 */
public class Macro extends Module {
   private final StringBase commandSetting = new StringBase(
      "Command", "Command sent once per key press (a leading / is optional).", "/sellall"
   );
   private final IntegerSetting delaySetting = new IntegerSetting(
      "Delay", "Milliseconds between the key press and the command.", 150, 0, 2000
   );
   private final BooleanSetting notifications = new BooleanSetting(
      "Notifications", "Chat line after the command ran.", true
   );
   private boolean scheduled;
   private long runAtMs;

   public Macro() {
      super("Macro", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.commandSetting, this.delaySetting, this.notifications});
   }

   @Override
   protected void onEnable() {
      this.scheduled = true;
      this.runAtMs = System.currentTimeMillis() + this.delaySetting.getValue();
   }

   @Override
   protected void onDisable() {
      this.scheduled = false;
   }

   @Override
   public void onReset() {
      if (!this.scheduled || System.currentTimeMillis() < this.runAtMs) {
         return;
      }

      this.scheduled = false;
      String command = this.commandSetting.getCurrentText() == null ? "" : this.commandSetting.getCurrentText().trim();
      while (command.startsWith("/")) {
         command = command.substring(1).trim();
      }
      if (!command.isEmpty() && mc.player != null && mc.player.connection != null) {
         mc.player.connection.sendCommand(command);
         if (this.notifications.isEnabled()) {
            this.notifyPlayer("ran /" + command);
         }
      }
      this.setEnabled(false);
   }

   private void notifyPlayer(String text) {
      if (mc.player != null) {
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a7b[Macro]\u00a7r " + text), false);
      }
   }
}

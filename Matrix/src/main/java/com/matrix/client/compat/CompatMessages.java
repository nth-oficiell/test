package com.matrix.client.compat;

import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;

/** 26.x moved the two chat entry points off Player; keep one call site shape for both. */
public final class CompatMessages {
   private CompatMessages() {
   }

   public static void send(Player player, Component message, boolean overlay) {
      if (overlay) {
         player.sendOverlayMessage(message);
      } else {
         player.sendSystemMessage(message);
      }
   }
}

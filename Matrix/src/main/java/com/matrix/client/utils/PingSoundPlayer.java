package com.matrix.client.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

public final class PingSoundPlayer {
   private static final Minecraft CLIENT = Minecraft.getInstance();
   public static final SoundEvent PING_SOUND_EVENT = SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("matrixclient", "pingsound"));

   public static void noOpUpdate() {
   }

   public static boolean isPingSoundPending() {
      return false;
   }

   public static void playPingSound() {
      if (CLIENT.player != null) {
         CLIENT.player.playSound(PING_SOUND_EVENT, 1.0F, 1.0F);
      }
   }
}

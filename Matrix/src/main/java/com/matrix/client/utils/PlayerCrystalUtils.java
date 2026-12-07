package com.matrix.client.utils;

import net.minecraft.network.protocol.game.ServerboundInteractPacket;

/** Experimental 26.1.2 build: the packet handler API is gone, so attack detection is disabled. */
public final class PlayerCrystalUtils {
   public static boolean canHandleFlag(ServerboundInteractPacket packet) {
      return false;
   }

   private PlayerCrystalUtils() {
   }

   public static int getEntityId(ServerboundInteractPacket packet) {
      return packet.entityId();
   }
}

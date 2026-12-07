package com.matrix.client.utils;

import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;

/** 26.x splits attacks into their own packet; interact packets are no longer attacks. */
public final class PlayerCrystalUtils {
   public static boolean canHandleFlag(ServerboundAttackPacket packet) {
      return true;
   }

   public static int getEntityId(ServerboundAttackPacket packet) {
      return packet.entityId();
   }

   public static boolean canHandleFlag(ServerboundInteractPacket packet) {
      return false;
   }

   public static int getEntityId(ServerboundInteractPacket packet) {
      return packet.entityId();
   }

   private PlayerCrystalUtils() {
   }
}

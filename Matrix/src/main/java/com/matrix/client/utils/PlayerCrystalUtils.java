package com.matrix.client.utils;

import com.matrix.client.mixins.AccessorPlayerInteractEntityC2SPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket.Handler;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.Vec3;

public final class PlayerCrystalUtils {
   public static boolean canHandleFlag(ServerboundInteractPacket playerInteractEntityC2SPacke) {
      PlayerCrystalUtils.AttackProbe attackProbe = new PlayerCrystalUtils.AttackProbe();
      playerInteractEntityC2SPacke.dispatch(attackProbe);
      return attackProbe.attackActive;
   }

   private PlayerCrystalUtils() {
   }

   public static int getEntityId(ServerboundInteractPacket playerInteractEntityC2SPacke) {
      return ((AccessorPlayerInteractEntityC2SPacket)playerInteractEntityC2SPacke).getEntityId();
   }

   private static final class AttackProbe implements Handler {
      boolean attackActive;

      @Override
      public void onInteraction(InteractionHand hand) {
      }

      @Override
      public void onAttack() {
         this.attackActive = true;
      }

      @Override
      public void onInteraction(InteractionHand hand, Vec3 vec) {
      }
   }
}

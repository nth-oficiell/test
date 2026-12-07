package com.matrix.client.utils;

import com.matrix.client.utils.PlayerCrystalUtils;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundClientTickEndPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket.Action;
import net.minecraft.network.protocol.game.ServerboundPlayerInputPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.entity.player.Input;
import com.matrix.client.utils.OutboundPacketKind;

public final class OutboundPacketClassifier {
   public static OutboundPacketKind classifyPacket(Packet<?> packet) {
      if (packet == null) {
         return OutboundPacketKind.OTHER;
      } else if (packet instanceof ServerboundMovePlayerPacket playerMoveC2SPacket) {
         return playerMoveC2SPacket.hasRotation() ? OutboundPacketKind.MOVE_LOOK : OutboundPacketKind.MOVE;
      } else if (packet instanceof ServerboundClientTickEndPacket) {
         return OutboundPacketKind.TICK_END;
      } else if (packet instanceof ServerboundPlayerInputPacket) {
         return OutboundPacketKind.INPUT;
      } else if (packet instanceof ServerboundAttackPacket) {
         return OutboundPacketKind.ATTACK;
      } else if (packet instanceof ServerboundInteractPacket) {
         return OutboundPacketKind.INTERACT_ENTITY;
      } else if (packet instanceof ServerboundUseItemOnPacket) {
         return OutboundPacketKind.INTERACT_BLOCK;
      } else if (packet instanceof ServerboundUseItemPacket) {
         return OutboundPacketKind.USE_ITEM;
      } else if (packet instanceof ServerboundPlayerActionPacket playerActionC2SPacket) {
         return classifyPlayerAction(playerActionC2SPacket.getAction());
      } else if (packet instanceof ServerboundSetCarriedItemPacket) {
         return OutboundPacketKind.SLOT;
      } else if (packet instanceof ServerboundSwingPacket) {
         return OutboundPacketKind.SWING;
      } else if (packet instanceof ServerboundPlayerCommandPacket clientCommandC2SPacket) {
         return classifyClientCommand(clientCommandC2SPacket.getAction());
      } else if (packet instanceof ServerboundContainerClickPacket) {
         return OutboundPacketKind.CLICK_SLOT;
      } else if (packet instanceof ServerboundContainerClosePacket) {
         return OutboundPacketKind.CLOSE_SCREEN;
      } else {
         return packet instanceof ServerboundAcceptTeleportationPacket ? OutboundPacketKind.TELEPORT_CONFIRM : OutboundPacketKind.OTHER;
      }
   }

   private OutboundPacketClassifier() {
   }

   public static float[] getMoveLookAngles(Packet<?> packet) {
      return packet instanceof ServerboundMovePlayerPacket playerMoveC2SPacket && playerMoveC2SPacket.hasRotation() ? new float[]{playerMoveC2SPacket.getYRot(0.0F), playerMoveC2SPacket.getXRot(0.0F)} : null;
   }

   public static int getSelectedSlot(Packet<?> packet) {
      return packet instanceof ServerboundSetCarriedItemPacket updateSelectedSlotC2SPacket ? updateSelectedSlotC2SPacket.getSlot() : -1;
   }

   private static OutboundPacketKind classifyClientCommand(Action mode) {
      if (mode == Action.START_SPRINTING) {
         return OutboundPacketKind.SPRINT_START;
      } else {
         return mode == Action.STOP_SPRINTING ? OutboundPacketKind.SPRINT_STOP : OutboundPacketKind.OTHER;
      }
   }

   private static OutboundPacketKind classifyPlayerAction(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action action) {
      if (action == null) {
         return OutboundPacketKind.OTHER;
      } else {
         return switch (action) {
            case SWAP_ITEM_WITH_OFFHAND -> OutboundPacketKind.SWAP_OFFHAND;
            case RELEASE_USE_ITEM -> OutboundPacketKind.RELEASE_USE;
            case DROP_ITEM, DROP_ALL_ITEMS -> OutboundPacketKind.DROP;
            case START_DESTROY_BLOCK, STOP_DESTROY_BLOCK, ABORT_DESTROY_BLOCK -> OutboundPacketKind.DIG;
            case STAB -> OutboundPacketKind.ATTACK;
            default -> OutboundPacketKind.OTHER;
         };
      }
   }

   public static Input getInput(Packet<?> packet) {
      return packet instanceof ServerboundPlayerInputPacket playerInputC2SPacket ? playerInputC2SPacket.input() : null;
   }

   public static float[] getUseItemYawPitch(Packet<?> packet) {
      return packet instanceof ServerboundUseItemPacket playerInteractItemC2SPacket ? new float[]{playerInteractItemC2SPacket.getYRot(), playerInteractItemC2SPacket.getXRot()} : null;
   }
}

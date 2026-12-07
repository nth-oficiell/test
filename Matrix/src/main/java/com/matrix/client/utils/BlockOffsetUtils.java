package com.matrix.client.utils;

import com.matrix.client.world.MathClampUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BlockOffsetUtils {
   private static final Minecraft CLIENT = Minecraft.getInstance();

   public static boolean canPlaceAt(BlockPos pos2) {
      if (CLIENT.level == null) {
         return false;
      } else {
         BlockState blockState = CLIENT.level.getBlockState(pos2);
         return !blockState.isAir() && !blockState.canBeReplaced() ? false : findPlacementHit(pos2) != null;
      }
   }

   public static boolean placeBlockAt(Object obj, BlockPos pos2, boolean interactionFlag, boolean eyeFlag, int interactionValue) {
      if (CLIENT.player != null && CLIENT.gameMode != null) {
         BlockHitResult offsetOpposite = findPlacementHit(pos2);
         if (offsetOpposite == null) {
            return false;
         } else {
            if (interactionFlag) {
               MathClampUtils.handleInstanceEye(obj, offsetOpposite.getLocation(), interactionValue, eyeFlag);
            }

            CLIENT.gameMode.useItemOn(CLIENT.player, InteractionHand.MAIN_HAND, offsetOpposite);
            return true;
         }
      } else {
         return false;
      }
   }

   public static BlockHitResult findPlacementHit(BlockPos pos2) {
      if (CLIENT.level == null) {
         return null;
      } else {
         for (Direction direction : Direction.values()) {
            BlockPos offset = pos2.relative(direction);
            BlockState blockState = CLIENT.level.getBlockState(offset);
            if (!blockState.isAir() && !blockState.canBeReplaced()) {
               Direction opposite = direction.getOpposite();
               Vec3 add = Vec3.atCenterOf(offset).add(opposite.getStepX() * 0.5, opposite.getStepY() * 0.5, opposite.getStepZ() * 0.5);
               return new BlockHitResult(add, opposite, offset, false);
            }
         }

         return null;
      }
   }

   private BlockOffsetUtils() {
   }
}

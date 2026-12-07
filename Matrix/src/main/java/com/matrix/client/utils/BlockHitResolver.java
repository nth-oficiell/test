package com.matrix.client.utils;

import com.matrix.client.inventory.BlockEntityUtils;
import com.matrix.client.world.BoxLengthUtils;
import com.matrix.client.world.MathClampUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.InteractionResult.SwingSource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

public final class BlockHitResolver {
   public static BlockHitResult findBlockHitAmongFaces(BlockPos pos, Direction[] directions, Direction direction, double eyeValue, float squaredValue, float amountFloat) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      return player != null && instance.level != null && pos != null && directions != null
         ? BlockEntityUtils.getAmountsSquared(pos, directions, direction, player.getEyePosition(), squaredValue, amountFloat, eyeValue)
         : null;
   }

   public static BlockHitResult findBlockHitOnFace(BlockPos pos, Direction direction, double eyeValue, float multiplySquaredValue, float amountFloat) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      if (player != null && instance.level != null && pos != null) {
         Vec3 eyePos = player.getEyePosition();
         return BlockEntityUtils.getPosBlock(BlockEntityUtils.getMultiplySquared(eyePos, multiplySquaredValue, amountFloat), pos, direction, eyePos, eyeValue);
      } else {
         return null;
      }
   }

   public static InteractionResult interactWithBlock(BlockHitResult blockHitResult) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      if (player != null && instance.gameMode != null && blockHitResult != null) {
         InteractionResult interactBlock = instance.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, blockHitResult);
         if (interactBlock instanceof Success success && success.swingSource() == SwingSource.CLIENT) {
            player.swing(InteractionHand.MAIN_HAND);
         }

         return interactBlock;
      } else {
         return InteractionResult.PASS;
      }
   }

   public static BlockHitResult chooseLessRotationHit(
      BlockHitResult posCenter, Direction[] directions, Direction direction, double posCenterValue, float posValue, float amountFloat, BlockPos pos, float posCenterLimit
   ) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      if (posCenter != null && pos != null && player != null && posCenterLimit > 0.0F) {
         Vec3 eyePos = player.getEyePosition();
         float[] wrapDegrees = MathClampUtils.getWrapDegrees(eyePos, Vec3.atCenterOf(pos));
         BlockHitResult eyeInstance = findBlockHitAmongFaces(posCenter.getBlockPos(), directions, direction, posCenterValue, wrapDegrees[0], wrapDegrees[1]);
         if (eyeInstance == null) {
            return posCenter;
         } else {
            return computeRotationSteps(eyePos, eyeInstance, posValue, amountFloat, posCenterLimit) <= computeRotationSteps(eyePos, posCenter, posValue, amountFloat, posCenterLimit) ? eyeInstance : posCenter;
         }
      } else {
         return posCenter;
      }
   }

   private BlockHitResolver() {
   }

   static double computeRotationSteps(Vec3 vec, BlockHitResult blockHitResult, float posValue, float clamp, float posDivisor) {
      float[] wrapDegrees = MathClampUtils.getWrapDegrees(vec, blockHitResult.getLocation());
      return Math.ceil(BoxLengthUtils.getAmount(posValue, clamp, wrapDegrees[0], wrapDegrees[1]) / posDivisor);
   }

   public static BlockHitResult findNearestRotationHit(BlockPos pos, double posEyeValue, float boxLengthValue, float amountFloat) {
      BlockHitResult eyeInstance = findBlockHitAmongFaces(pos, Direction.values(), null, posEyeValue, boxLengthValue, amountFloat);
      if (eyeInstance != null) {
         return eyeInstance;
      } else {
         Minecraft instance = Minecraft.getInstance();
         LocalPlayer player = instance.player;
         if (player != null && instance.level != null && pos != null) {
            Vec3 eyePos = player.getEyePosition();
            BlockHitResult posEye = null;
            double posEyeLimit = Double.MAX_VALUE;

            for (Direction direction : Direction.values()) {
               BlockHitResult blockHitAmongFaces = findBlockHitAmongFaces(pos, new Direction[]{direction}, null, posEyeValue, boxLengthValue, amountFloat);
               if (blockHitAmongFaces != null) {
                  float[] wrapDegrees = MathClampUtils.getWrapDegrees(eyePos, blockHitAmongFaces.getLocation());
                  double posEyeValue4 = BoxLengthUtils.getAmount(boxLengthValue, amountFloat, wrapDegrees[0], wrapDegrees[1]);
                  if (posEyeValue4 < posEyeLimit) {
                     posEyeLimit = posEyeValue4;
                     posEye = blockHitAmongFaces;
                  }
               }
            }

            return posEye;
         } else {
            return null;
         }
      }
   }
}

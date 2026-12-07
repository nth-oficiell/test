package com.matrix.client.categories.donutsmp;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

public class AutoMine extends Module {
   private float yaw;
   private final BooleanSetting autoBreak;
   private final BooleanSetting avoidlava;
   private final BooleanSetting autoforward;
   private final DoubleSetting pitchSetting;
   private int avoidTicksRemaining;
   private final BooleanSetting lockpitch = new BooleanSetting("LockPitch", "Locks the player's pitch to a fixed value", true);
   private final BooleanSetting lockyaw;
   private final IntegerSetting scanRange;
   private BlockPos miningTarget;
   private Direction avoidDirection;

   private void mineBlockAhead() {
      Direction horizontalDegrees = Direction.fromYRot(this.yaw);
      if (this.miningTarget != null) {
         BlockState blockState = mc.level.getBlockState(this.miningTarget);
         if (this.isBreakableBlock(blockState, this.miningTarget)) {
            mc.gameMode.continueDestroyBlock(this.miningTarget, horizontalDegrees.getOpposite());
            mc.player.swing(InteractionHand.MAIN_HAND);
            return;
         }

         this.miningTarget = null;
      }

      BlockPos offset = mc.player.blockPosition().relative(horizontalDegrees);
      if (this.isBreakableBlock(mc.level.getBlockState(offset), offset)) {
         this.miningTarget = offset;
         mc.gameMode.startDestroyBlock(this.miningTarget, horizontalDegrees.getOpposite());
         mc.player.swing(InteractionHand.MAIN_HAND);
      }
   }

   private boolean isFireOrLava(BlockPos pos2) {
      Block block = mc.level.getBlockState(pos2).getBlock();
      return block == Blocks.LAVA || block == Blocks.FIRE || block == Blocks.SOUL_FIRE;
   }

   private Direction getHazardAheadDirection() {
      BlockPos blockPos = mc.player.blockPosition();
      Direction horizontalDegrees = Direction.fromYRot(this.yaw);
      int horizontalDegreesLimit = this.scanRange.getValue();

      for (int i = 1; i <= horizontalDegreesLimit; i++) {
         BlockPos offset = blockPos.relative(horizontalDegrees, i);

         for (int j = -1; j <= 2; j++) {
            if (this.isFireOrLava(offset.above(j))) {
               return horizontalDegrees;
            }
         }

         Direction rotateYCounterclockwise = horizontalDegrees.getCounterClockWise();
         Direction rotateYClockwise = horizontalDegrees.getClockWise();

         for (int k = -1; k <= 2; k++) {
            if (this.isFireOrLava(offset.relative(rotateYCounterclockwise).above(k))) {
               return horizontalDegrees;
            }

            if (this.isFireOrLava(offset.relative(rotateYClockwise).above(k))) {
               return horizontalDegrees;
            }
         }
      }

      return null;
   }

   @Override
   protected void onEnable() {
      if (mc.player != null) {
         this.yaw = mc.player.getYRot();
      }

      this.avoidTicksRemaining = 0;
      this.avoidDirection = null;
      this.miningTarget = null;
   }

   @Override
   protected void onDisable() {
      if (mc.player != null) {
         mc.options.keyUp.setDown(false);
         mc.options.keyLeft.setDown(false);
         mc.options.keyRight.setDown(false);
         mc.options.keyAttack.setDown(false);
      }

      this.avoidTicksRemaining = 0;
      this.avoidDirection = null;
   }

   private void releaseStrafeKeys() {
      mc.options.keyLeft.setDown(false);
      mc.options.keyRight.setDown(false);
   }

   private int countHazardsOnSide(BlockPos pos, Direction direction) {
      int offsetDegrees = 0;
      Direction horizontalDegrees = Direction.fromYRot(this.yaw);

      for (int i = 0; i <= this.scanRange.getValue(); i++) {
         BlockPos offset = pos.relative(horizontalDegrees, i).relative(direction, 2);

         for (int j = -1; j <= 2; j++) {
            if (this.isFireOrLava(offset.above(j))) {
               offsetDegrees++;
            }
         }
      }

      return offsetDegrees;
   }

   private Direction chooseSaferSide() {
      BlockPos blockPos = mc.player.blockPosition();
      Direction horizontalDegrees = Direction.fromYRot(this.yaw);
      Direction rotateYCounterclockwise = horizontalDegrees.getCounterClockWise();
      Direction rotateYClockwise = horizontalDegrees.getClockWise();
      int offsetDegrees = this.countHazardsOnSide(blockPos, rotateYCounterclockwise);
      int countHazardsOnSide2 = this.countHazardsOnSide(blockPos, rotateYClockwise);
      return offsetDegrees <= countHazardsOnSide2 ? rotateYCounterclockwise : rotateYClockwise;
   }

   public AutoMine() {
      super("AutoMine", IconsPngType.DONUTSMP);
      this.pitchSetting = new DoubleSetting("Pitch", "The pitch angle to lock to", 0.0, -90.0, 90.0, 1.0);
      this.lockyaw = new BooleanSetting("LockYaw", "Locks the player's yaw to the initial direction", true);
      this.autoforward = new BooleanSetting("AutoForward", "Automatically moves the player forward", true);
      this.autoBreak = new BooleanSetting("AutoBreak", "Automatically breaks blocks ahead", true);
      this.avoidlava = new BooleanSetting("AvoidLava", "Detects lava ahead and reroutes around it", true);
      this.scanRange = new IntegerSetting("ScanRange", "How many blocks ahead to scan for dangers", 4, 1, 8);
      this.yaw = 0.0F;
      this.avoidTicksRemaining = 0;
      this.avoidDirection = null;
      this.miningTarget = null;
      this.addSettings(
         new ConfigSetting[]{this.lockpitch, this.pitchSetting, this.lockyaw, this.autoforward, this.autoBreak, this.avoidlava, this.scanRange}
      );
   }

   private boolean isBreakableBlock(BlockState blockState, BlockPos pos2) {
      return !blockState.isAir() && !this.isLiquidBlock(blockState) && blockState.getDestroySpeed(mc.level, pos2) >= 0.0F;
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null && mc.gameMode != null) {
         if (this.lockpitch.isEnabled()) {
            mc.player.setXRot((float)this.pitchSetting.getValue());
         }

         if (this.lockyaw.isEnabled()) {
            mc.player.setYRot(this.yaw);
         }

         if (this.avoidlava.isEnabled()) {
            if (this.avoidTicksRemaining > 0) {
               this.applyAvoidanceMovement();
               return;
            }

            Direction horizontalDegrees = this.getHazardAheadDirection();
            if (horizontalDegrees != null) {
               this.avoidDirection = this.chooseSaferSide();
               this.avoidTicksRemaining = 8;
               this.applyAvoidanceMovement();
               return;
            }
         }

         this.releaseStrafeKeys();
         if (this.autoBreak.isEnabled()) {
            mc.options.keyAttack.setDown(true);
         }

         if (this.autoforward.isEnabled()) {
            mc.options.keyUp.setDown(true);
         }
      }
   }

   private void applyAvoidanceMovement() {
      this.avoidTicksRemaining--;
      if (this.lockpitch.isEnabled()) {
         mc.player.setXRot((float)this.pitchSetting.getValue());
      }

      if (this.lockyaw.isEnabled()) {
         mc.player.setYRot(this.yaw);
      }

      Direction horizontalDegrees = Direction.fromYRot(this.yaw);
      Direction rotateYCounterclockwise = horizontalDegrees.getCounterClockWise();
      if (this.avoidDirection == rotateYCounterclockwise) {
         mc.options.keyLeft.setDown(true);
         mc.options.keyRight.setDown(false);
      } else {
         mc.options.keyRight.setDown(true);
         mc.options.keyLeft.setDown(false);
      }

      if (this.autoforward.isEnabled()) {
         mc.options.keyUp.setDown(true);
      }

      if (this.autoBreak.isEnabled()) {
         mc.options.keyAttack.setDown(true);
      }

      if (this.avoidTicksRemaining <= 0) {
         this.releaseStrafeKeys();
         this.avoidDirection = null;
      }
   }

   private boolean isLiquidBlock(BlockState blockState) {
      Block block = blockState.getBlock();
      return block == Blocks.WATER || block == Blocks.LAVA;
   }
}

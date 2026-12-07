package com.matrix.client.world;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class StateBlockUtilsCenter {
   public static boolean isIn(BlockState state) {
      return state.getFluidState().is(FluidTags.LAVA);
   }

   private StateBlockUtilsCenter() {
   }

   public static boolean canStateFluid(Level world, BlockPos pos) {
      return world.getBlockState(pos).getFluidState().is(FluidTags.WATER);
   }

   public static boolean canDown(Level world, BlockPos pos) {
      return canSquareState(world, pos.below()) && canCollisionShape(world, pos) && canCollisionShape(world, pos.above());
   }

   public static boolean canSquareState(Level world, BlockPos pos) {
      BlockState blockState = world.getBlockState(pos);
      return !isIn(blockState) && blockState.getFluidState().isEmpty() ? Block.isFaceFull(blockState.getCollisionShape(world, pos), Direction.UP) : false;
   }

   public static boolean canHardnessState(Level world, BlockPos pos) {
      BlockState blockState = world.getBlockState(pos);
      return !blockState.isAir() && blockState.getFluidState().isEmpty() ? blockState.getDestroySpeed(world, pos) >= 0.0F : false;
   }

   public static boolean canStateBlock(Level world, BlockPos pos) {
      return isIn(world.getBlockState(pos));
   }

   public static boolean canCollisionShape(Level world, BlockPos pos) {
      BlockState blockState = world.getBlockState(pos);
      return !isIn(blockState) && blockState.getCollisionShape(world, pos).isEmpty();
   }

   public static Vec3 getOffsetCenter(BlockPos pos, Direction direction) {
      return Vec3.atCenterOf(pos).add(direction.getStepX() * 0.5, direction.getStepY() * 0.5, direction.getStepZ() * 0.5);
   }
}

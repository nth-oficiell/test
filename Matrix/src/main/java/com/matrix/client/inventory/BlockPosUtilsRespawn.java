package com.matrix.client.inventory;

import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import com.matrix.client.utils.GlowstoneTimeout;

public final class BlockPosUtilsRespawn {
   public static boolean canHelmetBoots(BlockPos pos2, double helmetBootsValue) {
      AABB expand = new AABB(pos2).inflate(helmetBootsValue);

      for (Entity entity : getInstance().level.getEntities(null, expand)) {
         if (entity instanceof ItemEntity itemEntity) {
            ItemStack stack = itemEntity.getItem();
            if (!stack.isEmpty()) {
               if (stack.is(Items.TNT)) {
                  return true;
               }

               String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
               if (path.contains("helmet") || path.contains("chestplate") || path.contains("leggings") || path.contains("boots") || path.contains("sword")) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   private static double[] getAmounts(Vec3 vec) {
      return new double[]{vec.x, vec.y, vec.z};
   }

   public static boolean canSidePos(BlockHitResult blockHitResult, Vec3 vec, double sidePosValue) {
      return blockHitResult != null && GlowstoneTimeout.canAmounts(getAmounts(vec, blockHitResult.getBlockPos()), getValue(blockHitResult.getDirection()), sidePosValue);
   }

   public static GlowstoneTimeout.CoverPlan getMinMax(BlockPos pos, AABB box, Predicate<BlockPos> predicate, BlockState state) {
      double[] doubles = new double[]{
         box.minX - pos.getX(),
         box.minY - pos.getY(),
         box.minZ - pos.getZ(),
         box.maxX - pos.getX(),
         box.maxY - pos.getY(),
         box.maxZ - pos.getZ()
      };
      int blockPosSize = GlowstoneTimeout.blockPosInts.length;
      boolean[] booleans = new boolean[blockPosSize];
      boolean[] booleans2 = new boolean[blockPosSize];

      for (int i = 0; i < blockPosSize; i++) {
         BlockPos blockPos = getBlockPos(pos, i);
         booleans[i] = !canReplaceableAir(blockPos);
         booleans2[i] = !booleans[i] && canAbsentPlace(blockPos, state) && predicate.test(blockPos);
      }

      return GlowstoneTimeout.getAmounts(doubles, booleans, booleans2);
   }

   public static boolean isRegistryWorld() {
      Minecraft instance = getInstance();
      return instance.level != null && !Level.NETHER.equals(instance.level.dimension());
   }

   public static boolean canAbsentPlace(BlockPos pos2, BlockState blockState) {
      return getInstance().level.isUnobstructed(blockState, pos2, CollisionContext.empty());
   }

   public static double getRangeInteraction() {
      Minecraft instance = getInstance();
      double rangeInteractionBound = instance.player == null ? 4.5 : instance.player.blockInteractionRange();
      return Math.min(4.5, rangeInteractionBound) - 0.1;
   }

   public static boolean canPosBlock(BlockHitResult blockHitResult, Vec3 vec, double posBlockValue) {
      return blockHitResult != null && !canReplaceableAir(blockHitResult.getBlockPos()) && canSidePos(blockHitResult, vec, posBlockValue);
   }

   public static boolean canRespawnGlowstone(ItemStack itemStack) {
      return !itemStack.is(Items.GLOWSTONE) && !itemStack.is(Items.RESPAWN_ANCHOR) && !(itemStack.getItem() instanceof BlockItem);
   }

   public static Vec3 getAxis(Vec3 vec, Direction direction, Random random) {
      double x = (random.nextDouble() * 2.0 - 1.0) * 0.3;
      double z = (random.nextDouble() * 2.0 - 1.0) * 0.3;

      return switch (direction.getAxis()) {
         case X -> vec.add(0.0, x, z);
         case Y -> vec.add(x, 0.0, z);
         case Z -> vec.add(x, z, 0.0);
      };
   }

   public static BlockPos getBlockPos(BlockPos pos, int blockPosValue) {
      int[] blockPosValues = GlowstoneTimeout.blockPosInts[blockPosValue];
      return pos.offset(blockPosValues[0], 0, blockPosValues[1]);
   }

   public static Direction getSouthNorth(BlockPos pos, BlockPos pos2) {
      int deltaX = pos2.getX() - pos.getX();
      int deltaY = pos2.getY() - pos.getY();
      int deltaZ = pos2.getZ() - pos.getZ();
      if (Math.abs(deltaX) >= Math.abs(deltaY) && Math.abs(deltaX) >= Math.abs(deltaZ)) {
         return deltaX > 0 ? Direction.EAST : Direction.WEST;
      } else if (Math.abs(deltaY) >= Math.abs(deltaX) && Math.abs(deltaY) >= Math.abs(deltaZ)) {
         return deltaY > 0 ? Direction.UP : Direction.DOWN;
      } else {
         return deltaZ > 0 ? Direction.SOUTH : Direction.NORTH;
      }
   }

   private static Minecraft getInstance() {
      return Minecraft.getInstance();
   }

   public static int getChargesRespawn(BlockPos pos2) {
      BlockState blockState = getInstance().level.getBlockState(pos2);
      return blockState.is(Blocks.RESPAWN_ANCHOR) ? blockState.getValue(RespawnAnchorBlock.CHARGE) : -1;
   }

   public static boolean canReplaceableAir(BlockPos pos2) {
      BlockState blockState = getInstance().level.getBlockState(pos2);
      return blockState.isAir() || blockState.canBeReplaced();
   }

   private BlockPosUtilsRespawn() {
   }

   public static BlockHitResult getOffsetManhattan(BlockPos pos, BlockPos pos2, Vec3 vec, Vec3 vec2, double offsetManhattanValue, Random random) {
      int glowstoneTimeoutValue = pos2 != null && pos.distManhattan(pos2) == 1 ? getValue(getSouthNorth(pos, pos2)) : -1;
      boolean[] booleans = new boolean[6];

      for (int i = 0; i < 6; i++) {
         booleans[i] = !canReplaceableAir(pos.relative(getUp(i)));
      }

      int blockPosValue = GlowstoneTimeout.getAmounts(booleans, glowstoneTimeoutValue, getAmounts(vec, pos), getAmounts(vec2), offsetManhattanValue);
      if (blockPosValue == -1) {
         return null;
      } else {
         Direction up = getUp(blockPosValue);
         BlockPos offset = pos.relative(up);
         Direction opposite = up.getOpposite();
         Vec3 axis = getAxis(Vec3.atCenterOf(pos).add(up.getStepX() * 0.5, up.getStepY() * 0.5, up.getStepZ() * 0.5), up, random);
         return new BlockHitResult(axis, opposite, offset, false);
      }
   }

   public static int getValue(Direction direction) {
      return switch (direction) {
         case DOWN -> 0;
         case UP -> 1;
         case NORTH -> 2;
         case SOUTH -> 3;
         case WEST -> 4;
         case EAST -> 5;
      };
   }

   private static double[] getAmounts(Vec3 vec, BlockPos pos) {
      return new double[]{vec.x - pos.getX(), vec.y - pos.getY(), vec.z - pos.getZ()};
   }

   public static BlockHitResult getOffsetCenter(BlockPos pos, Vec3 vec, Vec3 vec2, double offsetCenterValue, Random random) {
      int blockPosValue = GlowstoneTimeout.getAmounts(getAmounts(vec, pos), getAmounts(vec2), offsetCenterValue);
      if (blockPosValue == -1) {
         return null;
      } else {
         Direction up = getUp(blockPosValue);
         Vec3 axis = getAxis(Vec3.atCenterOf(pos).add(up.getStepX() * 0.5, up.getStepY() * 0.5, up.getStepZ() * 0.5), up, random);
         return new BlockHitResult(axis, up, pos, false);
      }
   }

   public static Direction getUp(int blockPosValue) {
      return switch (blockPosValue) {
         case 0 -> Direction.DOWN;
         case 1 -> Direction.UP;
         case 2 -> Direction.NORTH;
         case 3 -> Direction.SOUTH;
         case 4 -> Direction.WEST;
         case 5 -> Direction.EAST;
         default -> Direction.UP;
      };
   }
}

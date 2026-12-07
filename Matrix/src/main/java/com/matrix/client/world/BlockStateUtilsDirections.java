package com.matrix.client.world;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class BlockStateUtilsDirections {
   private static final Direction[] directions = new Direction[]{Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};

   public static int getOffsetDirections(Level world, BlockPos pos) {
      if (world != null && pos != null && canEmptyState(world, pos) && canEmptyState(world, pos.above())) {
         int offsetDirections = 0;

         for (Direction direction : directions) {
            BlockPos offset = pos.relative(direction);
            if (!world.getBlockState(offset).is(Blocks.RESPAWN_ANCHOR) && !canEmptyState(world, offset) && (canEmptyState(world, offset.above()) || canEmptyState(world, offset.above(2)))) {
               offsetDirections++;
            }
         }

         return offsetDirections;
      } else {
         return 0;
      }
   }

   private static boolean canEmptyState(Level world, BlockPos pos) {
      BlockState blockState = world.getBlockState(pos);
      return blockState.getCollisionShape(world, pos).isEmpty() && blockState.getFluidState().isEmpty();
   }

   public static List<BlockPos> getStateAbsent(Level world, BlockPos pos) {
      ArrayList arrayList = new ArrayList(4);
      if (world != null && pos != null) {
         BlockState defaultState = Blocks.OBSIDIAN.defaultBlockState();

         for (Direction direction : directions) {
            BlockPos offset = pos.relative(direction);
            BlockState blockState = world.getBlockState(offset);
            if (blockState.canBeReplaced() && world.isUnobstructed(defaultState, offset, CollisionContext.empty())) {
               arrayList.add(offset);
            }
         }

         return arrayList;
      } else {
         return arrayList;
      }
   }

   public static List<BlockStateUtilsDirections.Hole> getDownSides(Level world, BlockPos pos, int downSidesBound, int downSidesLimit) {
      ArrayList arrayList = new ArrayList();
      if (world != null && pos != null && downSidesLimit > 0) {
         int maxCenter = Math.max(0, downSidesBound);
         double downSidesValue = (maxCenter + 0.5) * (maxCenter + 0.5);

         for (int i = -2; i <= 2; i++) {
            for (int j = -maxCenter; j <= maxCenter; j++) {
               for (int k = -maxCenter; k <= maxCenter; k++) {
                  if (!(j * j + k * k + i * i > downSidesValue)) {
                     BlockPos add = pos.offset(j, i, k);
                     if (canBlastResistance(world.getBlockState(add.below())) && canEmptyState(world, add)) {
                        BlockStateUtilsDirections.Hole bedrockState = getBedrockState(world, add);
                        if (bedrockState != null && bedrockState.type() != BlockStateUtilsDirections.Type.NONE && bedrockState.openSides() <= 2) {
                           arrayList.add(bedrockState);
                        }
                     }
                  }
               }
            }
         }

         arrayList.sort(
            Comparator.<BlockStateUtilsDirections.Hole>comparingDouble(hole -> hole.feet().distSqr(pos))
               .thenComparingInt(BlockStateUtilsDirections.Hole::openSides)
         );
         return arrayList.size() > downSidesLimit ? new ArrayList<>(arrayList.subList(0, downSidesLimit)) : arrayList;
      } else {
         return arrayList;
      }
   }

   public static boolean canBlastResistance(BlockState state) {
      return state != null && state.getBlock().getExplosionResistance() >= 600.0F;
   }

   public static BlockStateUtilsDirections.Hole getBedrockState(Level world, BlockPos pos) {
      if (world != null && pos != null) {
         BlockPos down = pos.below();
         BlockState blockState = world.getBlockState(down);
         ArrayList arrayList = new ArrayList(4);

         for (Direction direction : directions) {
            arrayList.add(pos.relative(direction));
         }

         if (canEmptyState(world, pos) && canEmptyState(world, pos.above()) && canBlastResistance(blockState)) {
            boolean of = blockState.is(Blocks.BEDROCK);
            ArrayList arrayList2 = new ArrayList(4);

            for (BlockPos blockPos : (Iterable<net.minecraft.core.BlockPos>) (arrayList)) {
               BlockState blockState2 = world.getBlockState(blockPos);
               if (canBlastResistance(blockState2)) {
                  if (!blockState2.is(Blocks.BEDROCK)) {
                     of = false;
                  }
               } else {
                  arrayList2.add(blockPos);
               }
            }

            int varSize = arrayList2.size();
            BlockStateUtilsDirections.Type type;
            if (varSize == 4) {
               type = BlockStateUtilsDirections.Type.NONE;
            } else if (varSize > 0) {
               type = BlockStateUtilsDirections.Type.PARTIAL;
            } else {
               type = of ? BlockStateUtilsDirections.Type.BEDROCK : BlockStateUtilsDirections.Type.OBSIDIAN;
            }

            return new BlockStateUtilsDirections.Hole(pos, type, varSize, List.copyOf(arrayList2));
         } else {
            return new BlockStateUtilsDirections.Hole(pos, BlockStateUtilsDirections.Type.NONE, 4, arrayList);
         }
      } else {
         return null;
      }
   }

   private BlockStateUtilsDirections() {
   }

   public record Hole(BlockPos feet, BlockStateUtilsDirections.Type type, int openSides, List<BlockPos> openCells) {
   }

   public static enum Type {
      NONE,
      PARTIAL,
      OBSIDIAN,
      BEDROCK;
   }
}

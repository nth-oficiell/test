package com.matrix.client.utils;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import com.matrix.client.utils.BlockPosApi;

public final class CachedBlockWorldView implements BlockPosApi {
   private final Long2ObjectOpenHashMap<BlockState> blockStateCache = new Long2ObjectOpenHashMap();
   private Level world;

   @Override
   public float getBlastResistance(BlockPos pos) {
      return this.getBlockState(pos).getBlock().getExplosionResistance();
   }

   public CachedBlockWorldView bindWorld(Level world) {
      this.world = world;
      this.blockStateCache.clear();
      return this;
   }

   @Override
   public boolean hasFluid(BlockPos pos) {
      return !this.getBlockState(pos).getFluidState().isEmpty();
   }

   @Override
   public int getToolNeeds(BlockPos pos) {
      BlockState blockState = this.getBlockState(pos);
      if (!blockState.is(BlockTags.MINEABLE_WITH_PICKAXE)) {
         return 0;
      } else {
         return !blockState.is(BlockTags.NEEDS_DIAMOND_TOOL) && !blockState.is(BlockTags.NEEDS_IRON_TOOL) ? 1 : 2;
      }
   }

   public void invalidateBlock(BlockPos pos) {
      if (pos != null) {
         this.blockStateCache.remove(pos.asLong());
      }
   }

   @Override
   public boolean isPassable(BlockPos pos) {
      BlockState blockState = this.getBlockState(pos);
      return blockState.isAir() || blockState.getCollisionShape(this.world, pos).isEmpty();
   }

   @Override
   public float getHardnessWorld(BlockPos pos) {
      return this.getBlockState(pos).getDestroySpeed(this.world, pos);
   }

   @Override
   public boolean isBedrockOrObsidian(BlockPos pos) {
      BlockState blockState = this.getBlockState(pos);
      return blockState.is(Blocks.OBSIDIAN) || blockState.is(Blocks.BEDROCK);
   }

   @Override
   public boolean hasSolidTopFace(BlockPos pos) {
      BlockState blockState = this.getBlockState(pos);
      return !blockState.isAir() && blockState.isFaceSturdy(this.world, pos, Direction.UP);
   }

   private BlockState getBlockState(BlockPos pos) {
      if (this.world != null && pos != null) {
         long long2 = pos.asLong();
         BlockState long2objectopenhashmap = (BlockState)this.blockStateCache.get(long2);
         if (long2objectopenhashmap == null) {
            if (this.blockStateCache.size() >= 4096) {
               this.blockStateCache.clear();
            }

            long2objectopenhashmap = this.world.getBlockState(pos);
            this.blockStateCache.put(long2, long2objectopenhashmap);
         }

         return long2objectopenhashmap;
      } else {
         return Blocks.AIR.defaultBlockState();
      }
   }

   @Override
   public boolean isReplaceable(BlockPos pos) {
      return this.getBlockState(pos).canBeReplaced();
   }

   public Level getWorld() {
      return this.world;
   }

   @Override
   public boolean isToolRequired(BlockPos pos) {
      return this.getBlockState(pos).requiresCorrectToolForDrops();
   }
}

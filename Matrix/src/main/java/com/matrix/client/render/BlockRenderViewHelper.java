package com.matrix.client.render;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

final class BlockRenderViewHelper implements BlockAndTintGetter {
   private final Long2ObjectOpenHashMap<BlockState> long2ObjectOpenHashMap;
   private final OpacityColorData maxData;
   private final BlockAndTintGetter world;

   @Override
   public int getMinY() {
      return this.world.getMinY();
   }

   @Override
   public int getBlockTint(BlockPos pos2, ColorResolver colorResolver) {
      return this.world.getBlockTint(pos2, colorResolver);
   }

   BlockRenderViewHelper(BlockAndTintGetter world, Long2ObjectOpenHashMap<BlockState> long2ObjectOpenHashMap, OpacityColorData maxData) {
      this.world = world;
      this.long2ObjectOpenHashMap = long2ObjectOpenHashMap;
      this.maxData = maxData;
   }

   @Override
   public BlockEntity getBlockEntity(BlockPos pos2) {
      return this.world.getBlockEntity(pos2);
   }

   @Override
   public BlockState getBlockState(BlockPos pos2) {
      BlockState long2objectopenhashmap = (BlockState)this.long2ObjectOpenHashMap.get(pos2.asLong());
      return long2objectopenhashmap != null && this.maxData.canPlayerForInt(pos2.getY()) ? long2objectopenhashmap : this.world.getBlockState(pos2);
   }

   @Override
   public LevelLightEngine getLightEngine() {
      return this.world.getLightEngine();
   }

   @Override
   public int getHeight() {
      return this.world.getHeight();
   }

   @Override
   public int getBrightness(LightLayer lightType, BlockPos pos2) {
      return 15;
   }

   @Override
   public int getRawBrightness(BlockPos pos2, int lightLevelValue) {
      return 15;
   }

   @Override
   public float getShade(Direction direction, boolean brightnessFlag) {
      return this.world.getShade(direction, brightnessFlag);
   }

   @Override
   public FluidState getFluidState(BlockPos pos2) {
      return this.getBlockState(pos2).getFluidState();
   }
}

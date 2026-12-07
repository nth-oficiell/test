package com.matrix.client.utils;

import com.matrix.client.utils.ChestTrappedType;
import net.minecraft.core.BlockPos;

public record DimensionPosData(long pos, String dimension, ChestTrappedType type) {
   public BlockPos getLong() {
      return BlockPos.of(this.pos);
   }

   public static DimensionPosData of(BlockPos pos, String dimension, ChestTrappedType type) {
      return new DimensionPosData(pos.asLong(), dimension, type);
   }
}

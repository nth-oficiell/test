package com.matrix.client.utils;

import java.util.Objects;
import java.util.stream.Stream;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResult.Success;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.BlockHitResult;
import ai.auth.Module;

public final class ChunkDidnUtils {
   public static boolean canBlockState(BlockPos pos, Block block) {
      return Module.mc.level.getBlockState(pos).getBlock() == block;
   }

   public static Stream<LevelChunk> getFilter() {
      int filterValue = Math.max(2, Module.mc.options.getEffectiveRenderDistance()) + 3;
      int filterFactor = filterValue * 2 + 1;
      ChunkPos chunkPos = Module.mc.player.chunkPosition();
      ChunkPos chunkPos2 = new ChunkPos(chunkPos.x() - filterValue, chunkPos.z() - filterValue);
      ChunkPos chunkPos3 = new ChunkPos(chunkPos.x() + filterValue, chunkPos.z() + filterValue);
      return Stream.<ChunkPos>iterate(chunkPos2, min -> {
            int var3x = min.x();
            int var4x = min.z();
            if (++var3x > chunkPos3.x()) {
               var3x = chunkPos2.x();
               var4x++;
            }

            if (var4x > chunkPos3.z()) {
               throw new IllegalStateException("Stream limit didn't work.");
            } else {
               return new ChunkPos(var3x, var4x);
            }
         })
         .limit((long)filterFactor * filterFactor)
         .filter(chunkPos4 -> Module.mc.level.hasChunk(chunkPos4.x(), chunkPos4.z()))
         .map(chunkPos5 -> Module.mc.level.getChunk(chunkPos5.x(), chunkPos5.z()))
         .filter(Objects::nonNull);
   }

   public static void handleHandInstance(BlockHitResult blockHitResult, boolean handFlag) {
      InteractionResult interactBlock = Module.mc.gameMode.useItemOn(Module.mc.player, InteractionHand.MAIN_HAND, blockHitResult);
      if (interactBlock instanceof Success && handFlag) {
         Module.mc.player.swing(InteractionHand.MAIN_HAND);
      }
   }
}

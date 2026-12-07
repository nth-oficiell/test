package com.matrix.client.utils;

import com.matrix.client.mixins.AccessorMobSpawnerLogic;
import java.util.HashMap;
import java.util.Map;
import java.util.Map.Entry;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.SpawnData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import com.matrix.client.utils.MinecraftSpiderUtils;
import com.matrix.client.utils.SpawnerTimeUtils;

public final class ChunkBlockUtils {
   private static final Predicate<BlockState> PREDICATE = state -> state.is(Blocks.SPAWNER);

   public static String formatLogicSpawn(BlockEntity blockEntity) {
      if (blockEntity instanceof SpawnerBlockEntity mobSpawnerBlockEntity) {
         try {
            SpawnData matrixgetSpawnEntry = ((AccessorMobSpawnerLogic)mobSpawnerBlockEntity.getSpawner()).matrix$getSpawnEntry();
            if (matrixgetSpawnEntry == null) {
               return null;
            } else {
               CompoundTag entity = matrixgetSpawnEntry.entityToSpawn();
               if (entity == null) {
                  return null;
               } else {
                  String logicSpawnText = entity.getStringOr("id", "");
                  return MinecraftSpiderUtils.getLowerCase(logicSpawnText);
               }
            }
         } catch (Throwable e) {
            return null;
         }
      } else {
         return null;
      }
   }

   private ChunkBlockUtils() {
   }

   public static ChunkBlockUtils.Result getBlockStart(LevelChunk worldChunk, int blockStartBound, int blockStartLimit, ChunkBlockUtils.Result blockStart) {
      blockStart.update();
      LevelChunkSection[] sectionArray = worldChunk.getSections();
      int bottomY = worldChunk.getMinY();
      int startX = worldChunk.getPos().getMinBlockX();
      int startZ = worldChunk.getPos().getMinBlockZ();

      for (int i = 0; i < sectionArray.length; i++) {
         int rocketsBuyBound = bottomY + (i << 4);
         if (rocketsBuyBound <= blockStartLimit && rocketsBuyBound + 15 >= blockStartBound) {
            LevelChunkSection chunkSection = sectionArray[i];
            if (chunkSection != null && !chunkSection.hasOnlyAir() && chunkSection.maybeHas(PREDICATE)) {
               blockStart.iIiCount++;
               int blockStartValue = Math.max(blockStartBound, rocketsBuyBound) - rocketsBuyBound;
               int blockStartLimit2 = Math.min(blockStartLimit, rocketsBuyBound + 15) - rocketsBuyBound;

               for (int j = blockStartValue; j <= blockStartLimit2; j++) {
                  for (int k = 0; k < 16; k++) {
                     for (int m = 0; m < 16; m++) {
                        if (chunkSection.getBlockState(m, j, k).is(Blocks.SPAWNER)) {
                           int x = startX + m;
                           int y = rocketsBuyBound + j;
                           int z = startZ + k;
                           BlockPos blockPos = new BlockPos(x, y, z);
                           blockStart.blockStartStringMap.put(SpawnerTimeUtils.getTime(x, y, z), formatLogicSpawn(worldChunk.getBlockEntity(blockPos)));
                        }
                     }
                  }
               }
            } else {
               blockStart.blockStartCount++;
            }
         }
      }

      for (Entry entry : worldChunk.getBlockEntities().entrySet()) {
         if (entry.getValue() instanceof SpawnerBlockEntity mobSpawnerBlockEntity) {
            blockStart.matchCount++;
            BlockPos blockPos2 = (BlockPos)entry.getKey();
            if (blockPos2.getY() >= blockStartBound && blockPos2.getY() <= blockStartLimit && worldChunk.getBlockState(blockPos2).is(Blocks.SPAWNER)) {
               long obsidianIdleValue = SpawnerTimeUtils.getTime(blockPos2.getX(), blockPos2.getY(), blockPos2.getZ());
               String botCrystalValue = formatLogicSpawn(mobSpawnerBlockEntity);
               if (!blockStart.blockStartStringMap.containsKey(obsidianIdleValue) || botCrystalValue != null && blockStart.blockStartStringMap.get(obsidianIdleValue) == null) {
                  blockStart.blockStartStringMap.put(obsidianIdleValue, botCrystalValue);
               }
            }
         }
      }

      return blockStart;
   }

   public static final class Result {
      public int matchCount;
      public int blockStartCount;
      public final Map<Long, String> blockStartStringMap = new HashMap<>(4);
      public int iIiCount;

      public void update() {
         this.blockStartStringMap.clear();
         this.iIiCount = 0;
         this.blockStartCount = 0;
         this.matchCount = 0;
      }
   }
}

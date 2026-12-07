package com.matrix.client.utils;

import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongIterator;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import com.matrix.client.utils.ChunkScanScheduler;

public final class AnchorScanner {
   private final ChunkScanScheduler hashChunk = new ChunkScanScheduler();
   private final Long2ByteOpenHashMap anchorCharges = new Long2ByteOpenHashMap();
   private final ConcurrentLinkedQueue<Long> pendingBlockUpdates = new ConcurrentLinkedQueue<>();
   private volatile long lastScanTick;
   private final ConcurrentLinkedQueue<Long> pendingChunks = new ConcurrentLinkedQueue<>();
   private int scanRadiusChunks;
   private final AtomicInteger pendingBlockUpdateCount = new AtomicInteger();
   private static final Predicate<BlockState> IS_RESPAWN_ANCHOR = state -> state.is(Blocks.RESPAWN_ANCHOR);

   public void onPacket(Packet<?> packet, long time) {
      if (packet instanceof ClientboundBlockUpdatePacket blockUpdateS2CPacket) {
         BlockState blockState = blockUpdateS2CPacket.getBlockState();
         if (blockState != null && (blockState.is(Blocks.RESPAWN_ANCHOR) || blockState.isAir() || !blockState.getFluidState().isEmpty())) {
            this.queueBlockUpdate(blockUpdateS2CPacket.getPos().asLong());
         }
      } else if (packet instanceof ClientboundSectionBlocksUpdatePacket chunkDeltaUpdateS2CPacket) {
         chunkDeltaUpdateS2CPacket.runUpdates((pos, state) -> {
            if (state != null && (state.is(Blocks.RESPAWN_ANCHOR) || state.isAir())) {
               this.queueBlockUpdate(pos.asLong());
            }
         });
      } else if (packet instanceof ClientboundLevelChunkWithLightPacket chunkDataS2CPacket) {
         this.lastScanTick = time;
         if (this.pendingChunks.size() < 4096) {
            this.pendingChunks.offer(ChunkPos.asLong(chunkDataS2CPacket.getX(), chunkDataS2CPacket.getZ()));
         }
      }
   }

   public void reset() {
      this.hashChunk.clearScannedChunks();
      this.anchorCharges.clear();

      while (this.pendingBlockUpdates.poll() != null) {
         this.pendingBlockUpdateCount.decrementAndGet();
      }

      this.pendingChunks.clear();
   }

   public void removeAnchorAt(BlockPos pos2) {
      if (pos2 != null) {
         this.anchorCharges.remove(pos2.asLong());
      }
   }

   public double getScannedChunkRatio(ClientLevel world, int chunkValue, int chunkValue2) {
      if (world == null) {
         return 0.0;
      } else {
         int chunkCounter = 0;
         int chunkCounter2 = 0;

         for (int i = -this.scanRadiusChunks; i <= this.scanRadiusChunks; i++) {
            for (int j = -this.scanRadiusChunks; j <= this.scanRadiusChunks; j++) {
               int chunkValue3 = chunkValue + i;
               int chunkValue4 = chunkValue2 + j;
               if (world.getChunkSource().getChunkNow(chunkValue3, chunkValue4) != null) {
                  chunkCounter++;
                  if (this.hashChunk.isChunkScanned(ChunkPos.asLong(chunkValue3, chunkValue4))) {
                     chunkCounter2++;
                  }
               }
            }
         }

         return chunkCounter == 0 ? 0.0 : (double)chunkCounter2 / chunkCounter;
      }
   }

   private void scanChunkForAnchors(LevelChunk worldChunk, long packedUnpackValue) {
      int packedX = ChunkPos.getX(packedUnpackValue);
      int packedZ = ChunkPos.getZ(packedUnpackValue);
      LongIterator iterator = this.anchorCharges.keySet().iterator();

      while (iterator.hasNext()) {
         long randomLong = iterator.nextLong();
         if (BlockPos.getX(randomLong) >> 4 == packedX && BlockPos.getZ(randomLong) >> 4 == packedZ) {
            iterator.remove();
         }
      }

      LevelChunkSection[] sectionArray = worldChunk.getSections();
      int bottomY = worldChunk.getMinY();
      int startX = worldChunk.getPos().getMinBlockX();
      int startZ = worldChunk.getPos().getMinBlockZ();

      for (int i = 0; i < sectionArray.length; i++) {
         LevelChunkSection chunkSection = sectionArray[i];
         if (chunkSection != null && !chunkSection.hasOnlyAir() && chunkSection.maybeHas(IS_RESPAWN_ANCHOR)) {
            int packedUnpackValue2 = bottomY + (i << 4);

            for (int j = 0; j < 16; j++) {
               for (int k = 0; k < 16; k++) {
                  for (int m = 0; m < 16; m++) {
                     BlockState blockState = chunkSection.getBlockState(m, j, k);
                     if (blockState.is(Blocks.RESPAWN_ANCHOR)) {
                        this.anchorCharges.put(BlockPos.asLong(startX + m, packedUnpackValue2 + j, startZ + k), (byte)getCharges(blockState));
                     }
                  }
               }
            }
         }
      }
   }

   public Long2ByteMap getAnchorCharges() {
      return this.anchorCharges;
   }

   public static int getCharges(BlockState state) {
      return state != null && state.hasProperty(RespawnAnchorBlock.CHARGE) ? state.getValue(RespawnAnchorBlock.CHARGE) : 0;
   }

   private void queueBlockUpdate(long atomicIntegerValue) {
      if (this.pendingBlockUpdateCount.get() < 4096) {
         this.pendingBlockUpdates.offer(atomicIntegerValue);
         this.pendingBlockUpdateCount.incrementAndGet();
      }
   }

   public AnchorScanner() {
      this.lastScanTick = -2305843009213693952L;
      this.scanRadiusChunks = 6;
   }

   public int getScanRadiusChunks() {
      return this.scanRadiusChunks;
   }

   public int getAnchorCount() {
      return this.anchorCharges.size();
   }

   public long getLastChunkPacketTick() {
      return this.lastScanTick;
   }

   public void updateScan(ClientLevel world, int chunkClampedValue, int chunkClampedValue2) {
      if (world != null) {
         Minecraft instance = Minecraft.getInstance();
         this.scanRadiusChunks = Math.max(2, Math.min(instance.options.getEffectiveRenderDistance(), 12));
         this.hashChunk.removeFarChunks(chunkClampedValue, chunkClampedValue2, this.scanRadiusChunks + 2);
         this.hashChunk.scanChunks(world, chunkClampedValue, chunkClampedValue2, this.scanRadiusChunks, 0L, ChunkScanScheduler.getFpsScaledBudgetNanos(600), this::scanChunkForAnchors);
      }
   }

   public void processPendingUpdates(ClientLevel world) {
      if (world != null) {
         Long long2;
         while ((long2 = this.pendingChunks.poll()) != null) {
            this.hashChunk.forgetChunk(long2);
         }

         int unpackByteCounter = 0;

         Long long3;
         for (MutableBlockPos mutable = new MutableBlockPos(); unpackByteCounter < 512 && (long3 = this.pendingBlockUpdates.poll()) != null; unpackByteCounter++) {
            this.pendingBlockUpdateCount.decrementAndGet();
            long unpackByteValue = long3;
            mutable.set(BlockPos.getX(unpackByteValue), BlockPos.getY(unpackByteValue), BlockPos.getZ(unpackByteValue));
            BlockState blockState = world.getBlockState(mutable);
            if (blockState.is(Blocks.RESPAWN_ANCHOR)) {
               this.anchorCharges.put(unpackByteValue, (byte)getCharges(blockState));
            } else {
               this.anchorCharges.remove(unpackByteValue);
            }
         }
      }
   }
}

package com.matrix.client.utils;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.WallSkullBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SkullBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class ShipLocator {
   private int[] chunkScanOrder;
   private final Map<Long, ShipLocator.Ship> shipsByPos = new LinkedHashMap<>();
   private int lastScanLimit;
   private int scanCursor;

   public ShipLocator() {
      this.chunkScanOrder = new int[0];
      this.lastScanLimit = -1;
   }

   public void update() {
      this.shipsByPos.clear();
      this.scanCursor = 0;
   }

   public void markLooted(Minecraft client, ShipLocator.Ship ship) {
      if (client.level != null) {
         List entitiesByClass = client.level.getEntitiesOfClass(ItemFrame.class, new AABB(ship.blockPos).inflate(1.0), itemFrameEntity -> true);
         ItemFrame itemFrameEntity2 = null;

         for (ItemFrame itemFrameEntity3 : (Iterable<net.minecraft.world.entity.decoration.ItemFrame>) (entitiesByClass)) {
            if (itemFrameEntity2 == null || itemFrameEntity3.blockPosition().distSqr(ship.blockPos) < itemFrameEntity2.blockPosition().distSqr(ship.blockPos)) {
               itemFrameEntity2 = itemFrameEntity3;
            }
         }

         if (itemFrameEntity2 == null) {
            ship.lootedCount++;
         } else {
            ship.lootedCount = 0;
            ship.loot = itemFrameEntity2.getItem().is(Items.ELYTRA) ? ShipLocator.Loot.ELYTRA : ShipLocator.Loot.EMPTY;
         }
      }
   }

   public Collection<ShipLocator.Ship> getShips() {
      return this.shipsByPos.values();
   }

   private static boolean hasBlockBehind(Minecraft client, BlockPos pos, Direction direction) {
      int oppositeOffsetCounter = 0;
      BlockPos offset = pos.relative(direction.getOpposite());

      for (BlockPos blockPos : new BlockPos[]{offset, offset.below(), offset.relative(direction.getOpposite()), pos.below().relative(direction.getOpposite(), 2)}) {
         if (isPurpurOrEndBlock(client.level.getBlockState(blockPos))) {
            oppositeOffsetCounter++;
         }
      }

      return oppositeOffsetCounter >= 2;
   }

   public static boolean isPurpurOrEndBlock(BlockState state) {
      return state.is(Blocks.PURPUR_BLOCK)
         || state.is(Blocks.PURPUR_PILLAR)
         || state.is(Blocks.PURPUR_STAIRS)
         || state.is(Blocks.PURPUR_SLAB)
         || state.is(Blocks.END_STONE_BRICKS)
         || state.is(Blocks.MAGENTA_STAINED_GLASS)
         || state.is(Blocks.OBSIDIAN)
         || state.is(Blocks.END_ROD);
   }

   private void trimShipLimit(int max) {
      this.lastScanLimit = max;
      ArrayList arrayList = new ArrayList();

      for (int i = -max; i <= max; i++) {
         for (int j = -max; j <= max; j++) {
            if (i * i + j * j <= max * max + max) {
               arrayList.add(new int[]{i, j});
            }
         }
      }

      arrayList.sort((obj, obj2) -> Integer.compare(((int[]) obj)[0] * ((int[]) obj)[0] + ((int[]) obj)[1] * ((int[]) obj)[1], ((int[]) obj2)[0] * ((int[]) obj2)[0] + ((int[]) obj2)[1] * ((int[]) obj2)[1]));
      this.chunkScanOrder = new int[arrayList.size() * 2];

      for (int k = 0; k < arrayList.size(); k++) {
         this.chunkScanOrder[2 * k] = ((int[])arrayList.get(k))[0];
         this.chunkScanOrder[2 * k + 1] = ((int[])arrayList.get(k))[1];
      }

      this.scanCursor = 0;
   }

   public ItemFrame findItemFrame(Minecraft client, ShipLocator.Ship ship) {
      if (client.level == null) {
         return null;
      } else {
         List entitiesByClass = client.level.getEntitiesOfClass(ItemFrame.class, new AABB(ship.blockPos).inflate(1.0), itemFrameEntity -> itemFrameEntity.getItem().is(Items.ELYTRA));
         return entitiesByClass.isEmpty() ? null : (ItemFrame)entitiesByClass.get(0);
      }
   }

   public void scanChunkBlocks(Minecraft client, int chunkBlockValue, int chunkBlockLimit) {
      if (client.level != null && client.player != null) {
         if (chunkBlockValue != this.lastScanLimit) {
            this.trimShipLimit(chunkBlockValue);
         }

         int chunkBlockValue2 = client.player.getBlockX() >> 4;
         int chunkBlockValue3 = client.player.getBlockZ() >> 4;
         int chunkBlockLimit2 = this.chunkScanOrder.length / 2;

         for (int i = 0; i < chunkBlockLimit && chunkBlockLimit2 > 0; i++) {
            int chunkBlockValue4 = this.scanCursor++ % chunkBlockLimit2;
            LevelChunk worldChunk = client.level.getChunkSource().getChunkNow(chunkBlockValue2 + this.chunkScanOrder[2 * chunkBlockValue4], chunkBlockValue3 + this.chunkScanOrder[2 * chunkBlockValue4 + 1]);
            if (worldChunk != null) {
               for (BlockEntity blockEntity : worldChunk.getBlockEntities().values()) {
                  if (blockEntity instanceof SkullBlockEntity) {
                     BlockState cachedState = blockEntity.getBlockState();
                     if (cachedState.is(Blocks.DRAGON_WALL_HEAD)) {
                        BlockPos pos = blockEntity.getBlockPos();
                        if (!this.shipsByPos.containsKey(pos.asLong())) {
                           Direction direction = cachedState.getValue(WallSkullBlock.FACING);
                           if (hasBlockBehind(client, pos, direction)) {
                              this.shipsByPos.put(pos.asLong(), new ShipLocator.Ship(pos, direction));
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   public static enum Loot {
      UNKNOWN,
      ELYTRA,
      EMPTY,
      GONE;
   }

   public static final class Ship {
      public int unreachableCount;
      public final Direction opposite;
      public ShipLocator.Loot loot = ShipLocator.Loot.UNKNOWN;
      public final BlockPos blockPos;
      public final BlockPos immutable;
      public final Direction facing;
      public boolean unreachable;
      public final Direction rightDirection;
      public int lootedCount;

      public Vec3 getCenter() {
         return Vec3.atCenterOf(this.getRelativePos(6, 8, 14));
      }

      Ship(BlockPos pos, Direction blockState) {
         this.immutable = pos.immutable();
         this.facing = blockState;
         this.opposite = blockState.getOpposite();
         this.rightDirection = blockState.getClockWise();
         this.blockPos = this.getRelativePos(6, 5, 7);
      }

      public Vec3 getApproachPoint() {
         Vec3 center = Vec3.atCenterOf(this.blockPos);
         return center.subtract(this.opposite.getStepX() * 0.46875, 0.0, this.opposite.getStepZ() * 0.46875);
      }

      public int getY() {
         return this.immutable.getY();
      }

      public BlockPos getRelativePos(int offsetYclockwiseValue, int offsetYclockwiseValue2, int offsetYclockwiseValue3) {
         return this.immutable.relative(this.rightDirection, offsetYclockwiseValue - 6).relative(Direction.UP, offsetYclockwiseValue2 - 8).relative(this.opposite, offsetYclockwiseValue3);
      }
   }
}

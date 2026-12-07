package com.matrix.client.config;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What the world held in every cell before the last "Paste Schematic", so the
 * paste can be reverted. One level only: the next paste replaces the snapshot,
 * because a deeper stack would have to keep every replaced container's contents
 * alive too.
 */
public final class SchematicUndoJournal {
   private final List<BlockPos> positions = new ArrayList<>();
   private final List<BlockState> previousStates = new ArrayList<>();
   private String dimension = "";
   private String schematic = "";
   private int originX;
   private int originY;
   private int originZ;
   private long capturedAtMs;

   public void capture(
      String dimension,
      String schematic,
      int originX,
      int originY,
      int originZ,
      List<BlockPos> cells,
      Function<BlockPos, BlockState> lookup
   ) {
      this.positions.clear();
      this.previousStates.clear();
      if (cells != null && lookup != null) {
         for (BlockPos pos : cells) {
            if (pos == null) {
               continue;
            }
            BlockState state = lookup.apply(pos);
            if (state == null) {
               continue;
            }
            this.positions.add(pos);
            this.previousStates.add(state);
         }
      }
      this.dimension = dimension == null ? "" : dimension;
      this.schematic = schematic == null ? "" : schematic;
      this.originX = originX;
      this.originY = originY;
      this.originZ = originZ;
      this.capturedAtMs = System.currentTimeMillis();
   }

   public boolean isEmpty() {
      return this.positions.isEmpty() || this.previousStates.isEmpty();
   }

   public List<BlockPos> positions() {
      return List.copyOf(this.positions);
   }

   public List<BlockState> states() {
      return List.copyOf(this.previousStates);
   }

   public String dimension() {
      return this.dimension;
   }

   public int originX() {
      return this.originX;
   }

   public int originY() {
      return this.originY;
   }

   public int originZ() {
      return this.originZ;
   }

   public int size() {
      return Math.min(this.positions.size(), this.previousStates.size());
   }

   public long capturedAtMs() {
      return this.capturedAtMs;
   }

   public String describe() {
      String text = this.schematic.isBlank() ? "the last paste" : "'" + this.schematic + "'";
      return "at " + this.originX + "," + this.originY + "," + this.originZ + " (" + text + ")";
   }

   public void clear() {
      this.positions.clear();
      this.previousStates.clear();
      this.dimension = "";
      this.schematic = "";
   }
}

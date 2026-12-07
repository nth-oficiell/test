package com.matrix.client.render;

import com.matrix.client.utils.RebuildFms;
import java.util.List;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Experimental 26.1.2 build: schematic ghost rendering is disabled. */
public final class HashOpenSchem implements AutoCloseable {
   public boolean canFmsRebuild(Object opacityColorData, Vec3 camera, List<BlockPos> positions, List<BlockState> states, int bound, SubmitNodeCollector collector, float tickProgress) {
      return false;
   }

   public void updateHashOpen() {
   }

   public void handle(int x, int y, int z) {
   }

   public void handleHashOpen(List<BlockPos> positions, List<BlockState> states, List<int[]> values) {
   }

   public void updateClearTransforms() {
   }

   public RebuildFms getRebuildFms() {
      return null;
   }

   public void handle(List<BlockPos> positions, List<BlockState> states) {
   }

   @Override
   public void close() {
   }
}

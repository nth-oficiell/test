package com.matrix.client.utils;

import net.minecraft.client.multiplayer.ClientLevel;

/** Experimental 26.1.2 build: the block wave overlay is disabled. */
public class BlockWaveRenderer {
   public boolean isEmpty() {
      return true;
   }

   public ClientLevel getWorld() {
      return null;
   }

   public void updateClearDeque() {
   }

   public void handleDequeFlag(ClientLevel world, long time, double speed, double bound) {
   }

   public void handleAmountFlag(Object matrices, net.minecraft.world.phys.Vec3 camera, float value, double height, double speed, double max, boolean crest, int color, boolean rainbow, float phase) {
   }

   public boolean canStatesFloor(ClientLevel world, double x, double y, double z, double coverage, int bound, double limit, long time) {
      return false;
   }
}

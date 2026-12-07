package com.matrix.client.compat;

import com.mojang.blaze3d.buffers.GpuBufferSlice;
import org.joml.Matrix4f;

/** Minimal stand-in for the removed 1.21 projection buffer helper. */
public final class PerspectiveProjectionMatrixBuffer implements AutoCloseable {
   public PerspectiveProjectionMatrixBuffer(String name) {
   }

   public GpuBufferSlice getBuffer(Matrix4f matrix) {
      return null;
   }

   @Override
   public void close() {
   }
}

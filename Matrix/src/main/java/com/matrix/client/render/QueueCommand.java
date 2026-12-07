package com.matrix.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import org.joml.Matrix4f;

public class QueueCommand {
   public SubmitNodeCollector commandQueue;
   public final Matrix4f projectionMatrix;
   public final PoseStack matrices;
   public final float tickProgress;

   public QueueCommand(PoseStack matrices, Matrix4f matrix4f2, float tickProgress) {
      this.matrices = matrices;
      this.projectionMatrix = matrix4f2;
      this.tickProgress = tickProgress;
   }
}

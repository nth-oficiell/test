package com.matrix.client.gui;

import com.matrix.client.render.DynMappableUtils;
import com.matrix.client.render.DynMappableUtils.Vertices;
import com.matrix.client.render.MatrixWindowUtils;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.buffers.GpuBufferSlice;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.CommandEncoder;
import com.mojang.blaze3d.systems.GpuDevice;
import com.mojang.blaze3d.systems.RenderPass;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.systems.RenderSystem.AutoStorageIndexBuffer;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.MeshData.DrawState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.nio.ByteBuffer;
import java.util.EnumMap;
import java.util.Map;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import ai.auth.Module;

public final class VertexGuiUtils {
   private static BufferBuilder bufferBuilder;
   private static Mode triangles;
   private static final Map<Mode, RenderPipeline> PIPELINE_CACHE = new EnumMap<>(Mode.class);
   private static BufferBuilder begin;
   private static int batchDepth;
   private static final Matrix4f MATRIX4F = new Matrix4f();

   public static void updateBufferBuilder() {
      if (batchDepth > 0) {
         if (--batchDepth <= 0) {
            BufferBuilder bufferBuilder2 = bufferBuilder;
            bufferBuilder = null;
            if (bufferBuilder2 != null && begin == bufferBuilder2) {
               updateBufferClose();
            }
         }
      }
   }

   public static void handleVertexColor(VertexConsumer vertices, float vertexColorValue, float configsLikeValue, float customFlameFactor, float vertexColorValue4, int panelOverlay) {
      Matrix4f positionMatrix = getPositionMatrix();
      vertices.addVertex(positionMatrix, vertexColorValue, configsLikeValue, 0.0F).setColor(panelOverlay);
      vertices.addVertex(positionMatrix, vertexColorValue, vertexColorValue4, 0.0F).setColor(panelOverlay);
      vertices.addVertex(positionMatrix, customFlameFactor, vertexColorValue4, 0.0F).setColor(panelOverlay);
      vertices.addVertex(positionMatrix, customFlameFactor, configsLikeValue, 0.0F).setColor(panelOverlay);
   }

   public static VertexConsumer getBeginBuffer(Mode drawMode) {
      if (bufferBuilder != null) {
         BufferBuilder bufferBuilder2 = bufferBuilder;
         bufferBuilder = null;
         if (begin == bufferBuilder2) {
            updateBufferClose();
         }
      }

      begin = Tesselator.getInstance().begin(drawMode, DefaultVertexFormat.POSITION_COLOR);
      triangles = drawMode;
      return begin;
   }

   public static VertexConsumer getBufferBuilder() {
      if (bufferBuilder == null || begin != bufferBuilder) {
         getBeginBuffer(Mode.TRIANGLES);
         bufferBuilder = begin;
      }

      return bufferBuilder;
   }

   private static RenderPipeline getIfAbsent(Mode drawMode) {
      return PIPELINE_CACHE.computeIfAbsent(
         drawMode,
         drawMode2 -> {
            RenderPipeline build = RenderPipeline.builder()
               .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/gui_color_" + drawMode2.name().toLowerCase()))
               .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_gui_color"))
               .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_gui_color"))
               .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, drawMode2)
               .withUniform("MatrixGui", UniformType.UNIFORM_BUFFER)
               .withBlend(BlendFunction.TRANSLUCENT)
               .withCull(false)
               .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
               .withDepthWrite(false)
               .build();
            RenderPipelines.register(build);
            return build;
         }
      );
   }

   public static VertexConsumer getQuads() {
      return getBeginBuffer(Mode.QUADS);
   }

   public static void update() {
      batchDepth++;
   }

   public static void handleVertexColor(VertexConsumer vertices, float vertexColorValue, float vertexColorValue2, float vertexColorValue3, float vertexColorValue4, float vertexColorValue5, float vertexColorValue6, float vertexColorValue7, float vertexColorValue8, int vertexColorValue9) {
      Matrix4f positionMatrix = getPositionMatrix();
      vertices.addVertex(positionMatrix, vertexColorValue, vertexColorValue2, 0.0F).setColor(vertexColorValue9);
      vertices.addVertex(positionMatrix, vertexColorValue3, vertexColorValue4, 0.0F).setColor(vertexColorValue9);
      vertices.addVertex(positionMatrix, vertexColorValue5, vertexColorValue6, 0.0F).setColor(vertexColorValue9);
      vertices.addVertex(positionMatrix, vertexColorValue7, vertexColorValue8, 0.0F).setColor(vertexColorValue9);
   }

   public static void updateTriangleFan() {
      getIfAbsent(Mode.TRIANGLE_FAN);
      getIfAbsent(Mode.TRIANGLE_STRIP);
      getIfAbsent(Mode.QUADS);
      getIfAbsent(Mode.TRIANGLES);
   }

   public static boolean isFlag() {
      return batchDepth > 0;
   }

   public static void updateBufferClose() {
      if (begin != null) {
         MeshData endNullable = begin.build();
         Mode drawMode = triangles;
         begin = null;
         triangles = null;
         if (endNullable != null) {
            GpuDevice device = RenderSystem.getDevice();
            ByteBuffer order = DynMappableUtils.getOrder(16);
            order.putFloat(0, (float)Module.mc.getWindow().getWidth() / Module.mc.getWindow().getGuiScale());
            order.putFloat(4, (float)Module.mc.getWindow().getHeight() / Module.mc.getWindow().getGuiScale());
            MeshData builtBuffer = endNullable;

            try {
               DrawState drawParameters = builtBuffer.drawState();
               Vertices mappableRing = DynMappableUtils.getMappableRing(builtBuffer.vertexBuffer(), DefaultVertexFormat.POSITION_COLOR.getVertexSize());
               GpuBufferSlice slice = DynMappableUtils.getSlice(order);
               AutoStorageIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(drawMode);
               GpuBuffer indexBuffer = sequentialBuffer.getBuffer(drawParameters.indexCount());
               RenderTarget framebuffer = Module.mc.getMainRenderTarget();
               CommandEncoder commandEncoder = device.createCommandEncoder();

               try (RenderPass renderPass = commandEncoder.createRenderPass(
                     () -> "matrix_gui_color", framebuffer.getColorTextureView(), OptionalInt.empty(), framebuffer.getDepthTextureView(), OptionalDouble.empty()
                  )) {
                  DynMappableUtils.samplerMatrixCount++;
                  renderPass.setPipeline(getIfAbsent(drawMode));
                  MatrixWindowUtils.handleDequeScissor(renderPass);
                  renderPass.setUniform("MatrixGui", slice);
                  renderPass.setVertexBuffer(0, mappableRing.buffer());
                  renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.type());
                  renderPass.drawIndexed(mappableRing.baseVertex(), 0, drawParameters.indexCount(), 1);
               }
            } catch (Throwable e) {
               if (endNullable != null) {
                  try {
                     builtBuffer.close();
                  } catch (Throwable e2) {
                     e.addSuppressed(e2);
                  }
               }

               throw e;
            }

            if (endNullable != null) {
               endNullable.close();
            }
         }
      }
   }

   private VertexGuiUtils() {
   }

   public static void handle(float vertexGuiValue, float configsLikeValue, float customFlameFactor, float vertexGuiValue4, int panelOverlay) {
      VertexConsumer quads = getQuads();
      handleVertexColor(quads, vertexGuiValue, configsLikeValue, customFlameFactor, vertexGuiValue4, panelOverlay);
      updateBufferClose();
   }

   private static Matrix4f getPositionMatrix() {
      PoseStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
      return matrixStack == null ? MATRIX4F : matrixStack.last().pose();
   }
}

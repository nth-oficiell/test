package com.matrix.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.LinkedHashMap;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;

public final class VertexBuilderUtils {
   private static final ByteBufferBuilder BUFFER_ALLOCATOR = new ByteBufferBuilder(2097152);
   public static final RenderPipeline vertexBuilderRenderPipeline = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/esp_filled"))
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, Mode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static double z;
   private static double y;
   public static final RenderPipeline build = RenderPipeline.builder(RenderPipelines.LINES_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/esp_lines"))
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static boolean vertexBuilderActive;
   public static final RenderPipeline renderPipeline = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/filled_depth"))
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, Mode.QUADS)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline PARTICLE_GLOW_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/particle_glow"))
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, Mode.TRIANGLES)
      .withBlend(BlendFunction.ADDITIVE)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline PARTICLE_GLOW_DEPTH_PIPELINE = RenderPipeline.builder(RenderPipelines.DEBUG_FILLED_SNIPPET)
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/particle_glow_depth"))
      .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, Mode.TRIANGLES)
      .withBlend(BlendFunction.ADDITIVE)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static final RenderType bufferRenderLayer = RenderType.create("matrix_esp_filled", RenderSetup.builder(VertexBuilderUtils.vertexBuilderRenderPipeline).createRenderSetup());
   private static final RenderType immediateRenderLayer = RenderType.create("matrix_esp_lines", RenderSetup.builder(build).createRenderSetup());
   private static final RenderType renderLayer = RenderType.create("matrix_filled_depth", RenderSetup.builder(VertexBuilderUtils.renderPipeline).createRenderSetup());
   private static final RenderType vertexBuilderRenderLayer = RenderType.create("matrix_particle_glow", RenderSetup.builder(PARTICLE_GLOW_PIPELINE).createRenderSetup());
   private static final RenderType PARTICLE_GLOW_DEPTH_LAYER = RenderType.create("matrix_particle_glow_depth", RenderSetup.builder(VertexBuilderUtils.PARTICLE_GLOW_DEPTH_PIPELINE).createRenderSetup());
   private static final BufferSource IMMEDIATE = getImmediate();
   private static double x;
   private static int particleMatrixValue = 0;
   private static final Matrix4f MATRIX4F = new Matrix4f();
   private static final Vector3f VECTOR3F = new Vector3f(0.0F, 0.0F, -1.0F);

   public static float getAmount(double vertexBuilderValue) {
      return (float)(vertexBuilderValue - y);
   }

   private static void handleVertexColor(
      VertexConsumer vertices,
      Matrix4f matrix,
      float vertexColorValue,
      float deltaY,
      float amountForDouble,
      float vertexColorValue4,
      float f2,
      float vertexColorValue6,
      float vertexColorValue7,
      float vertexColorValue8,
      float vertexColorValue9,
      float amountX,
      float vertexColorValue11,
      float vertexColorValue12,
      int vertexColorValue13
   ) {
      handleParticleMatrix(4);
      vertices.addVertex(matrix, vertexColorValue, deltaY, amountForDouble).setColor(vertexColorValue13);
      vertices.addVertex(matrix, vertexColorValue4, f2, vertexColorValue6).setColor(vertexColorValue13);
      vertices.addVertex(matrix, vertexColorValue7, vertexColorValue8, vertexColorValue9).setColor(vertexColorValue13);
      vertices.addVertex(matrix, amountX, vertexColorValue11, vertexColorValue12).setColor(vertexColorValue13);
   }

   public static void updateRegisterBuild() {
      if (!vertexBuilderActive) {
         vertexBuilderActive = true;
         RenderPipelines.register(vertexBuilderRenderPipeline);
         RenderPipelines.register(build);
         RenderPipelines.register(renderPipeline);
         RenderPipelines.register(PARTICLE_GLOW_PIPELINE);
         RenderPipelines.register(PARTICLE_GLOW_DEPTH_PIPELINE);
      }
   }

   static void handleNormalLine(
      VertexConsumer vertices, Matrix4f matrix4f, float normalLineValue, float normalLineValue2, float normalLineValue3, int valueInt, float normalLineValue5, float normalLineValue6, float normalLineValue7, int normalLineValue8, float blockOverlayValue
   ) {
      float normalLineFactor = normalLineValue5 - normalLineValue;
      float normalLineFactor2 = normalLineValue6 - normalLineValue2;
      float normalLineFactor3 = normalLineValue7 - normalLineValue3;
      float normalLineLimit = normalLineFactor * normalLineFactor + normalLineFactor2 * normalLineFactor2 + normalLineFactor3 * normalLineFactor3;
      if (normalLineLimit > 1.0E-9F) {
         float normalLineValue10 = (float)(1.0 / Math.sqrt(normalLineLimit));
         normalLineFactor *= normalLineValue10;
         normalLineFactor2 *= normalLineValue10;
         normalLineFactor3 *= normalLineValue10;
      }

      handleParticleMatrix(2);
      vertices.addVertex(matrix4f, normalLineValue, normalLineValue2, normalLineValue3).setColor(valueInt).setNormal(normalLineFactor, normalLineFactor2, normalLineFactor3).setLineWidth(blockOverlayValue);
      vertices.addVertex(matrix4f, normalLineValue5, normalLineValue6, normalLineValue7).setColor(normalLineValue8).setNormal(normalLineFactor, normalLineFactor2, normalLineFactor3).setLineWidth(blockOverlayValue);
   }

   public static void handleCameraMatrix(PoseStack matrixStack) {
      MATRIX4F.set(matrixStack.last().pose());
      Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
      Vec3 cameraPos = camera.position();
      x = cameraPos.x;
      y = cameraPos.y;
      z = cameraPos.z;
      VECTOR3F.set(0.0F, 0.0F, -1.0F).rotate(camera.rotation());
      VectorDotUtils.handleVectorRotate(camera);
   }

   public static void updateDrawImmediate() {
      IMMEDIATE.endBatch();
   }

   public static void handle(Matrix4f matrix4f, float vertexBuilderValue, float vertexBuilderValue2, float vertexBuilderValue3, float normalLineValue, float vertexBuilderValue5, float vertexBuilderValue6, int vertexBuilderValue7, int valueInt, float blockOverlayValue) {
      handleNormalLine(getBufferVertexConsumer(), matrix4f, vertexBuilderValue, vertexBuilderValue2, vertexBuilderValue3, vertexBuilderValue7, normalLineValue, vertexBuilderValue5, vertexBuilderValue6, valueInt, blockOverlayValue);
   }

   public static void handle(Matrix4f matrix4f, float vertexBuilderValue, float f2, float amountForDouble, float normalLineValue, float f5, float f6, int n2, float blockOverlayValue) {
      VertexConsumer buffer = getBufferVertexConsumer();
      handleNormalLine(buffer, matrix4f, vertexBuilderValue, f2, amountForDouble, n2, normalLineValue, f2, amountForDouble, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, normalLineValue, f2, amountForDouble, n2, normalLineValue, f2, f6, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, normalLineValue, f2, f6, n2, vertexBuilderValue, f2, f6, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, vertexBuilderValue, f2, f6, n2, vertexBuilderValue, f2, amountForDouble, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, vertexBuilderValue, f5, amountForDouble, n2, normalLineValue, f5, amountForDouble, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, normalLineValue, f5, amountForDouble, n2, normalLineValue, f5, f6, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, normalLineValue, f5, f6, n2, vertexBuilderValue, f5, f6, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, vertexBuilderValue, f5, f6, n2, vertexBuilderValue, f5, amountForDouble, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, vertexBuilderValue, f2, amountForDouble, n2, vertexBuilderValue, f5, amountForDouble, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, normalLineValue, f2, amountForDouble, n2, normalLineValue, f5, amountForDouble, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, normalLineValue, f2, f6, n2, normalLineValue, f5, f6, n2, blockOverlayValue);
      handleNormalLine(buffer, matrix4f, vertexBuilderValue, f2, f6, n2, vertexBuilderValue, f5, f6, n2, blockOverlayValue);
   }

   public static float getAmountForDouble(double vertexBuilderValue) {
      return (float)(vertexBuilderValue - z);
   }

   public static VertexConsumer getBuffer() {
      return IMMEDIATE.getBuffer(renderLayer);
   }

   private VertexBuilderUtils() {
   }

   public static VertexConsumer getBufferIMMEDIATE() {
      return IMMEDIATE.getBuffer(bufferRenderLayer);
   }

   static void handleParticleMatrix(int particleMatrixValue2) {
      particleMatrixValue += particleMatrixValue2;
   }

   public static VertexConsumer getBufferVertexConsumer() {
      return IMMEDIATE.getBuffer(immediateRenderLayer);
   }

   public static void handleVertexColor(
      VertexConsumer vertices,
      Matrix4f matrix,
      float vertexColorValue,
      float vertexColorValue2,
      float vertexColorValue3,
      int valueInt,
      float amountX,
      float deltaY,
      float vertexColorValue7,
      int vertexColorValue8,
      float vertexColorValue9,
      float vertexColorValue10,
      float amountForDouble,
      int vertexColorValue12,
      float vertexColorValue13,
      float vertexColorValue14,
      float vertexColorValue15,
      int vertexColorValue16
   ) {
      handleParticleMatrix(4);
      vertices.addVertex(matrix, vertexColorValue, vertexColorValue2, vertexColorValue3).setColor(valueInt);
      vertices.addVertex(matrix, amountX, deltaY, vertexColorValue7).setColor(vertexColorValue8);
      vertices.addVertex(matrix, vertexColorValue9, vertexColorValue10, amountForDouble).setColor(vertexColorValue12);
      vertices.addVertex(matrix, vertexColorValue13, vertexColorValue14, vertexColorValue15).setColor(vertexColorValue16);
   }

   public static float getAmountX(double vertexBuilderValue) {
      return (float)(vertexBuilderValue - x);
   }

   public static boolean canVector(double vectorValue, double destinationAmount, double destinationZ, float height) {
      double vectorValue5 = (vectorValue - x) * VECTOR3F.x + (destinationAmount - y) * VECTOR3F.y + (destinationZ - z) * VECTOR3F.z;
      return vectorValue5 < -height;
   }

   public static void handleForMatrix4fFloat(Matrix4f matrix4f, float vertexBuilderValue, float vertexBuilderValue2, float amountForDouble, float amountX, float deltaY, float vertexBuilderValue6, int playerValue, float z22) {
      handleNormalLine(getBufferVertexConsumer(), matrix4f, vertexBuilderValue, vertexBuilderValue2, amountForDouble, playerValue, amountX, deltaY, vertexBuilderValue6, playerValue, z22);
   }

   private static BufferSource getImmediate() {
      LinkedHashMap linkedHashMap = new LinkedHashMap();
      linkedHashMap.put(bufferRenderLayer, new ByteBufferBuilder(1048576));
      linkedHashMap.put(renderLayer, new ByteBufferBuilder(262144));
      linkedHashMap.put(vertexBuilderRenderLayer, new ByteBufferBuilder(262144));
      linkedHashMap.put(PARTICLE_GLOW_DEPTH_LAYER, new ByteBufferBuilder(262144));
      linkedHashMap.put(immediateRenderLayer, new ByteBufferBuilder(1048576));
      return MultiBufferSource.immediateWithBuffers(linkedHashMap, BUFFER_ALLOCATOR);
   }

   private static int getValue(float vertexBuilderValue, float vertexBuilderValue2, float vertexBuilderValue3, float susChunkValue) {
      return (int)(susChunkValue * 255.0F) << 24 | (int)(vertexBuilderValue * 255.0F) << 16 | (int)(vertexBuilderValue2 * 255.0F) << 8 | (int)(vertexBuilderValue3 * 255.0F);
   }

   public static VertexConsumer getBuffer4() {
      return IMMEDIATE.getBuffer(vertexBuilderRenderLayer);
   }

   public static void handle(Matrix4f matrix4f, Vec3 vec, Vec3 vec2, int vertexBuilderValue, float z22) {
      handleForMatrix4fFloat(matrix4f, (float)vec.x, (float)vec.y, (float)vec.z, (float)vec2.x, (float)vec2.y, (float)vec2.z, vertexBuilderValue, z22);
   }

   public static VertexConsumer getBuffer5() {
      return IMMEDIATE.getBuffer(PARTICLE_GLOW_DEPTH_LAYER);
   }

   public static void handle(
      Matrix4f matrix, float vertexBuilderValue, float vertexBuilderValue2, float vertexBuilderValue3, float vertexBuilderValue4, float vertexBuilderValue5, float vertexBuilderValue6, float vertexBuilderValue7, float deltaY, float vertexBuilderValue9, float amountX, float vertexBuilderValue11, float amountForDouble, int vertexBuilderValue13
   ) {
      handleVertexColor(getBufferIMMEDIATE(), matrix, vertexBuilderValue, vertexBuilderValue2, vertexBuilderValue3, vertexBuilderValue4, vertexBuilderValue5, vertexBuilderValue6, vertexBuilderValue7, deltaY, vertexBuilderValue9, amountX, vertexBuilderValue11, amountForDouble, vertexBuilderValue13);
   }

   public static Matrix4f getMatrix() {
      return MATRIX4F;
   }

   public static void handleVertexColor(
      VertexConsumer vertices, Matrix4f matrix, float vertexColorValue, float vertexColorValue2, float vc2, int valueForIntFloat, float vertexColorValue5, float vertexColorValue6, float vertexColorValue7, int vertexColorValue8, float vertexColorValue9, float vertexColorValue10, float vertexColorValue11, int vertexColorValue12
   ) {
      handleParticleMatrix(3);
      vertices.addVertex(matrix, vertexColorValue, vertexColorValue2, vc2).setColor(valueForIntFloat);
      vertices.addVertex(matrix, vertexColorValue5, vertexColorValue6, vertexColorValue7).setColor(vertexColorValue8);
      vertices.addVertex(matrix, vertexColorValue9, vertexColorValue10, vertexColorValue11).setColor(vertexColorValue12);
   }

   public static void handle(Matrix4f matrix, float vertexBuilderValue, float f2, float amountForDouble, float vertexColorValue, float f5, float f6, float vertexBuilderValue7, float vertexBuilderValue8, float vertexBuilderValue9, float susChunkValue) {
      VertexConsumer buffer = getBufferIMMEDIATE();
      int vertexBuilderValue11 = getValue(vertexBuilderValue7, vertexBuilderValue8, vertexBuilderValue9, susChunkValue);
      handleVertexColor(buffer, matrix, vertexBuilderValue, f2, amountForDouble, vertexColorValue, f2, amountForDouble, vertexColorValue, f2, f6, vertexBuilderValue, f2, f6, vertexBuilderValue11);
      handleVertexColor(buffer, matrix, vertexBuilderValue, f5, amountForDouble, vertexBuilderValue, f5, f6, vertexColorValue, f5, f6, vertexColorValue, f5, amountForDouble, vertexBuilderValue11);
      handleVertexColor(buffer, matrix, vertexBuilderValue, f2, amountForDouble, vertexBuilderValue, f5, amountForDouble, vertexColorValue, f5, amountForDouble, vertexColorValue, f2, amountForDouble, vertexBuilderValue11);
      handleVertexColor(buffer, matrix, vertexBuilderValue, f2, f6, vertexColorValue, f2, f6, vertexColorValue, f5, f6, vertexBuilderValue, f5, f6, vertexBuilderValue11);
      handleVertexColor(buffer, matrix, vertexBuilderValue, f2, amountForDouble, vertexBuilderValue, f2, f6, vertexBuilderValue, f5, f6, vertexBuilderValue, f5, amountForDouble, vertexBuilderValue11);
      handleVertexColor(buffer, matrix, vertexColorValue, f2, amountForDouble, vertexColorValue, f5, amountForDouble, vertexColorValue, f5, f6, vertexColorValue, f2, f6, vertexBuilderValue11);
   }
}

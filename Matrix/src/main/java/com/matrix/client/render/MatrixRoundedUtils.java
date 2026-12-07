package com.matrix.client.render;

import com.matrix.client.mixins.AccessorGlCommandEncoder;
import com.matrix.client.render.DynMappableUtils.Vertices;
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
import com.mojang.blaze3d.textures.AddressMode;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuSampler;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.MeshData.DrawState;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat.IndexType;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.nio.ByteBuffer;
import java.util.Collection;
import java.util.OptionalDouble;
import java.util.OptionalInt;
import java.util.function.Supplier;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4f;
import ai.auth.Module;

public final class MatrixRoundedUtils {
   private static boolean matrixRoundedActive;
   private static GpuSampler sampler;
   public static final RenderPipeline buildValid = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/ambient"))
      .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_ambient"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_ambient"))
      .withVertexFormat(DefaultVertexFormat.POSITION, Mode.QUADS)
      .withUniform("MatrixAmbient", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT_PREMULTIPLIED_ALPHA)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline buildCrosshairFramebuffer = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/crosshair"))
      .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_crosshair"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_crosshair"))
      .withVertexFormat(DefaultVertexFormat.POSITION, Mode.QUADS)
      .withUniform("MatrixCrosshair", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static float matrixRoundedBoundRectRounded;
   private static GpuTextureView attachmentView;
   private static float boundScale;
   public static final RenderPipeline buildRectRounded = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/rounded_rect"))
      .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/rounded_rect"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/rounded_rect"))
      .withVertexFormat(DefaultVertexFormat.POSITION, Mode.QUADS)
      .withUniform("MatrixRoundedRect", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static int indexCount;
   private static float matrixRoundedBound2RectRounded;
   public static final RenderPipeline rectRoundedRenderPipeline = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/rounded_rect_glow"))
      .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/rounded_rect_glow"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/rounded_rect_glow"))
      .withVertexFormat(DefaultVertexFormat.POSITION, Mode.QUADS)
      .withUniform("MatrixRoundedRectGlow", UniformType.UNIFORM_BUFFER)
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline build = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/textured"))
      .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_textured"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_textured"))
      .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
      .withUniform("MatrixTextured", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   public static final RenderPipeline buildTextureColor = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/textured_rounded"))
      .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_textured_rounded"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_textured_rounded"))
      .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
      .withUniform("MatrixRoundedTex", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static int pendingScissorCount;
   private static GpuTextureView attachmentView4SamplerView;
   private static GpuSampler samplerSamplerLinear;
   public static final RenderPipeline buildMsdfMatrix = RenderPipeline.builder()
      .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/msdf_text"))
      .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_msdf_text"))
      .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_msdf_text"))
      .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
      .withUniform("MatrixMsdf", UniformType.UNIFORM_BUFFER)
      .withSampler("Sampler0")
      .withBlend(BlendFunction.TRANSLUCENT)
      .withCull(false)
      .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
      .withDepthWrite(false)
      .build();
   private static int bufferCloseCount;
   private static float boundOffset;
   public static float scaledWidth = 0.0F;
   private static float rectRoundedAmount;
   public static float scaledHeight = 0.0F;
   public static float panelOverlayAmount = 1.0F;
   private static boolean samplerViewActive;
   private static final MatrixRoundedUtils.Pending[] msdfGpuTextureHelpers = new MatrixRoundedUtils.Pending[512];
   private static final MatrixRoundedUtils.ScissorProbe SCISSOR_PROBE = new MatrixRoundedUtils.ScissorProbe();
   private static final Supplier<String> SUPPLIER = () -> "matrix_batch";

   public static boolean canFlag(Matrix4f matrix) {
      float matrixRoundedValue = 1.0E-5F;
      return Math.abs(matrix.m01()) <= 1.0E-5F
         && Math.abs(matrix.m10()) <= 1.0E-5F
         && Math.abs(matrix.m03()) <= 1.0E-5F
         && Math.abs(matrix.m13()) <= 1.0E-5F
         && Math.abs(matrix.m33() - 1.0F) <= 1.0E-5F
         && matrix.m00() > 1.0E-5F
         && matrix.m11() > 1.0E-5F;
   }

   public static int getPanelOverlay(int panelOverlayValue) {
      int panelOverlayFactor = panelOverlayValue >>> 24 & 0xFF;
      int panelOverlayBound = Math.round(panelOverlayFactor * panelOverlayAmount);
      return Math.max(0, Math.min(255, panelOverlayBound)) << 24 | panelOverlayValue & 16777215;
   }

   public static void handleTextureColor(
      Matrix4f matrix4f, float textureColorValue, float randomValue, float textureColorValue3, float textureColorValue4, float textureColorValue5, float textureColorValue6, float textureColorValue7, float textureColorValue8, GpuTextureView gpuTextureView, float matrixLicenseLimit, float textureColorLimit
   ) {
      if (gpuTextureView != null) {
         ByteBuffer framebufferWindow = getFramebufferWindow(matrix4f, textureColorValue, randomValue, textureColorValue3, textureColorValue4, matrixLicenseLimit);
         float textureColorValue10 = panelOverlayAmount * (textureColorLimit < 0.0F ? 0.0F : (textureColorLimit > 1.0F ? 1.0F : textureColorLimit));
         BufferBuilder begin = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
         begin.addVertex(matrix4f, textureColorValue, textureColorValue4, 0.0F).setUv(textureColorValue5, textureColorValue8).setColor(1.0F, 1.0F, 1.0F, textureColorValue10);
         begin.addVertex(matrix4f, textureColorValue3, textureColorValue4, 0.0F).setUv(textureColorValue7, textureColorValue8).setColor(1.0F, 1.0F, 1.0F, textureColorValue10);
         begin.addVertex(matrix4f, textureColorValue3, randomValue, 0.0F).setUv(textureColorValue7, textureColorValue6).setColor(1.0F, 1.0F, 1.0F, textureColorValue10);
         begin.addVertex(matrix4f, textureColorValue, randomValue, 0.0F).setUv(textureColorValue5, textureColorValue6).setColor(1.0F, 1.0F, 1.0F, textureColorValue10);
         handleBufferClose(begin.buildOrThrow(), buildTextureColor, "matrix_frost", "MatrixRoundedTex", framebufferWindow, gpuTextureView, getSamplerLinear());
      }
   }

   public static void updateRenderThread() {
      if (pendingScissorCount != 0 && !samplerViewActive && RenderSystem.isOnRenderThread()) {
         if (!(RenderSystem.getDevice().createCommandEncoder() instanceof AccessorGlCommandEncoder accessorGlCommandEncoder && accessorGlCommandEncoder.matrixRenderPassOpen())) {
            updateSamplerView();
         }
      }
   }

   public static void handleCrosshairFramebuffer(
      Matrix4f matrix4f,
      float crosshairFramebufferValue,
      float matrixStackValue,
      float peekPositionLimit,
      float crosshairFramebufferValue4,
      int crosshairFramebufferValue5,
      int halfBboxValue,
      float crosshairFramebufferValue7,
      float crosshairFramebufferValue8,
      float crosshairFramebufferValue9,
      float crosshairFramebufferValue10,
      float crosshairFramebufferValue11,
      float crosshairFramebufferValue12,
      float crosshairFramebufferValue13,
      float crosshairFramebufferValue14,
      float crosshairFramebufferValue15,
      float crosshairFramebufferValue16,
      float crosshairFramebufferValue17,
      float crosshairFramebufferValue18,
      float panelSamplerValue,
      float crosshairFramebufferValue20,
      float crosshairFramebufferValue21,
      float crosshairFramebufferValue22,
      float crosshairFramebufferValue23,
      float crosshairFramebufferValue24
   ) {
      ByteBuffer order = DynMappableUtils.getOrder(96);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getWidth());
      order.putFloat(12, Module.mc.getWindow().getHeight());
      order.putFloat(16, crosshairFramebufferValue7);
      order.putFloat(20, crosshairFramebufferValue8);
      order.putFloat(24, crosshairFramebufferValue9);
      order.putFloat(28, crosshairFramebufferValue10);
      order.putFloat(32, crosshairFramebufferValue17);
      order.putFloat(36, crosshairFramebufferValue18);
      order.putFloat(40, panelSamplerValue);
      order.putFloat(44, crosshairFramebufferValue20);
      order.putFloat(48, crosshairFramebufferValue21);
      order.putFloat(52, crosshairFramebufferValue22);
      order.putFloat(56, crosshairFramebufferValue23);
      order.putFloat(60, crosshairFramebufferValue24);
      order.putFloat(64, crosshairFramebufferValue11);
      order.putFloat(68, crosshairFramebufferValue12);
      order.putFloat(72, crosshairFramebufferValue15);
      order.putFloat(76, crosshairFramebufferValue13);
      order.putFloat(80, crosshairFramebufferValue14);
      order.putFloat(84, crosshairFramebufferValue16);
      order.putInt(88, crosshairFramebufferValue5);
      order.putInt(92, halfBboxValue);
      handleVertexShader(buildCrosshairFramebuffer, "MatrixCrosshair", order, matrix4f, crosshairFramebufferValue, matrixStackValue, peekPositionLimit, crosshairFramebufferValue4);
   }

   public static void handle(
      Matrix4f matrix4f,
      float matrixRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float matrixRoundedValue4,
      float rectRoundedFactor,
      float matrixRoundedValue6,
      float matrixRoundedValue7,
      float matrixRoundedValue8,
      float matrixRoundedValue9,
      float matrixRoundedValue10,
      float panelSamplerValue,
      float matrixRoundedValue12,
      float matrixRoundedValue13
   ) {
      handleRectRounded(matrix4f, matrixRoundedValue, matrixStackValue, peekPositionLimit, matrixRoundedValue4, rectRoundedFactor, matrixRoundedValue6, matrixRoundedValue7, matrixRoundedValue8, matrixRoundedValue9, 0.0F, matrixRoundedValue10, panelSamplerValue, matrixRoundedValue12, matrixRoundedValue13);
   }

   public static void handleRectRounded(
      Matrix4f matrix,
      float rectRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float rectRoundedValue4,
      float rectRoundedFactor,
      float rectRoundedFactor2,
      float rectRoundedValue5,
      float rectRoundedValue6,
      float rectRoundedValue7,
      float rectRoundedValue8,
      float rectRoundedValue9,
      float panelSamplerValue,
      float rectRoundedValue11,
      float rectRoundedValue12
   ) {
      if (canAmountMin(matrix)) {
         rectRoundedFactor = rectRoundedFactor * matrixRoundedBoundRectRounded + rectRoundedAmount;
         rectRoundedFactor2 = rectRoundedFactor2 * matrixRoundedBound2RectRounded + boundOffset;
         rectRoundedValue5 *= matrixRoundedBoundRectRounded;
         rectRoundedValue6 *= matrixRoundedBound2RectRounded;
         rectRoundedValue7 *= boundScale;
         rectRoundedValue8 *= boundScale;
      }

      ByteBuffer order = DynMappableUtils.getOrder(64);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getWidth());
      order.putFloat(12, Module.mc.getWindow().getHeight());
      order.putFloat(16, rectRoundedFactor);
      order.putFloat(20, rectRoundedFactor2);
      order.putFloat(24, rectRoundedValue5);
      order.putFloat(28, rectRoundedValue6);
      order.putFloat(32, rectRoundedValue7);
      order.putFloat(36, rectRoundedValue8);
      order.putFloat(48, rectRoundedValue9);
      order.putFloat(52, panelSamplerValue);
      order.putFloat(56, rectRoundedValue11);
      order.putFloat(60, rectRoundedValue12);
      handleVertexShader(buildRectRounded, "MatrixRoundedRect", order, matrix, rectRoundedValue, matrixStackValue, peekPositionLimit, rectRoundedValue4);
   }

   public static float getPanelOverlay(float panelOverlayLimit) {
      float panelOverlayAmount2 = panelOverlayAmount;
      float panelOverlayFactor = panelOverlayLimit < 0.0F ? 0.0F : (panelOverlayLimit > 1.0F ? 1.0F : panelOverlayLimit);
      panelOverlayAmount = panelOverlayAmount2 * panelOverlayFactor;
      return panelOverlayAmount2;
   }

   public static float getFramebufferHeight() {
      return getHeightWindow() / Module.mc.getWindow().getHeight();
   }

   public static void updateRegisterBuild() {
      if (!matrixRoundedActive) {
         matrixRoundedActive = true;
         RenderPipelines.register(buildRectRounded);
         RenderPipelines.register(rectRoundedRenderPipeline);
         RenderPipelines.register(build);
         RenderPipelines.register(buildTextureColor);
         RenderPipelines.register(buildMsdfMatrix);
         RenderPipelines.register(buildCrosshairFramebuffer);
      }
   }

   private static void handleVertexShader(RenderPipeline renderPipeline, String vertexShaderText, ByteBuffer byteBuffer, Matrix4f matrix4f, float vertexShaderValue, float matrixStackValue, float peekPositionLimit, float vertexShaderValue4) {
      BufferBuilder begin = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION);
      begin.addVertex(matrix4f, vertexShaderValue, matrixStackValue, 0.0F);
      begin.addVertex(matrix4f, vertexShaderValue, vertexShaderValue4, 0.0F);
      begin.addVertex(matrix4f, peekPositionLimit, vertexShaderValue4, 0.0F);
      begin.addVertex(matrix4f, peekPositionLimit, matrixStackValue, 0.0F);
      handleBufferClose(begin.buildOrThrow(), renderPipeline, "matrix_shader", vertexShaderText, byteBuffer, null, null);
   }

   private static void handleMsdfMatrix(MeshData builtBuffer, GpuTextureView gpuTextureView) {
      ByteBuffer order = DynMappableUtils.getOrder(16);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      handleBufferClose(builtBuffer, buildMsdfMatrix, "matrix_msdf_text", "MatrixMsdf", order, gpuTextureView, getSamplerLinear());
   }

   public static void handleTextureView(MeshData builtBuffer, Identifier id) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      handleMsdfMatrix(builtBuffer, texture.getTextureView());
   }

   public static void handleTextureTextured(MeshData builtBuffer, Identifier id) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      handleTexturedMatrix(builtBuffer, texture.getTextureView(), build, "matrix_textured");
   }

   public static void handlePanelOverlay(float panelOverlay) {
      panelOverlayAmount = panelOverlay;
   }

   private static ByteBuffer getFramebufferWindow(Matrix4f matrix, float framebufferWindowValue, float randomValue, float framebufferWindowValue3, float framebufferWindowValue4, float matrixLicenseLimit) {
      float framebufferHeight = getFramebufferHeight();
      float framebufferWindowFactor = framebufferWindowValue / framebufferHeight;
      float panelSamplerValue = randomValue / framebufferHeight;
      float framebufferWindowValue6 = (framebufferWindowValue3 - framebufferWindowValue) / framebufferHeight;
      float framebufferWindowValue7 = (framebufferWindowValue4 - randomValue) / framebufferHeight;
      float framebufferWindowValue8 = matrixLicenseLimit / framebufferHeight;
      if (canAmountMin(matrix)) {
         framebufferWindowFactor = framebufferWindowFactor * matrixRoundedBoundRectRounded + rectRoundedAmount;
         panelSamplerValue = panelSamplerValue * matrixRoundedBound2RectRounded + boundOffset;
         framebufferWindowValue6 *= matrixRoundedBoundRectRounded;
         framebufferWindowValue7 *= matrixRoundedBound2RectRounded;
         framebufferWindowValue8 *= boundScale;
      }

      ByteBuffer order = DynMappableUtils.getOrder(48);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getWidth());
      order.putFloat(12, Module.mc.getWindow().getHeight());
      order.putFloat(16, framebufferWindowFactor);
      order.putFloat(20, panelSamplerValue);
      order.putFloat(24, framebufferWindowValue6);
      order.putFloat(28, framebufferWindowValue7);
      order.putFloat(32, framebufferWindowValue8);
      return order;
   }

   public static boolean isValid() {
      return RenderSystem.getDevice().precompilePipeline(buildValid).isValid();
   }

   private static boolean canSamplerAttachment(
      RenderPipeline renderPipeline, String samplerText, GpuBufferSlice gpuBufferSlice, Vertices vertices, int indexCount2, GpuTextureView textureView, GpuSampler gpuSampler
   ) {
      if (textureView == null && !renderPipeline.getSamplers().isEmpty()) {
         return false;
      } else {
         RenderTarget framebuffer = Module.mc.getMainRenderTarget();
         GpuTextureView colorAttachmentView = framebuffer.getColorTextureView();
         GpuTextureView depthAttachmentView = framebuffer.getDepthTextureView();
         if (colorAttachmentView != null && !colorAttachmentView.isClosed() && (depthAttachmentView == null || !depthAttachmentView.isClosed())) {
            if (pendingScissorCount > 0 && (pendingScissorCount == 512 || colorAttachmentView != attachmentView || depthAttachmentView != attachmentView4SamplerView)) {
               updateSamplerView();
            }

            attachmentView = colorAttachmentView;
            attachmentView4SamplerView = depthAttachmentView;
            MatrixRoundedUtils.Pending pending = msdfGpuTextureHelpers[pendingScissorCount];
            if (pending == null) {
               pending = msdfGpuTextureHelpers[pendingScissorCount] = new MatrixRoundedUtils.Pending();
            }

            pending.renderPipeline = renderPipeline;
            pending.samplerText = samplerText;
            pending.gpuBufferSlice = gpuBufferSlice;
            pending.gpuBuffer = vertices.buffer();
            pending.baseVertex = vertices.baseVertex();
            pending.indexCount = indexCount2;
            pending.textureView = textureView;
            pending.gpuSampler = gpuSampler;
            SCISSOR_PROBE.scissorActive = false;
            MatrixWindowUtils.handleDequeScissor(SCISSOR_PROBE);
            pending.samplerAttachmentActive = SCISSOR_PROBE.scissorActive;
            pending.scissorX = SCISSOR_PROBE.scissorValue;
            pending.samplerValue = SCISSOR_PROBE.scissorProbeValue;
            pending.samplerAttachmentValue = SCISSOR_PROBE.scissorWidth;
            pending.samplerViewValue = SCISSOR_PROBE.samplerAttachmentValue;
            RenderSystem.getSequentialBuffer(Mode.QUADS).getBuffer(indexCount2);
            if (indexCount2 > MatrixRoundedUtils.indexCount) {
               MatrixRoundedUtils.indexCount = indexCount2;
            }

            pendingScissorCount++;
            DynMappableUtils.samplerMatrixCount++;
            return true;
         } else {
            return false;
         }
      }
   }

   public static void handleRectRounded(
      Matrix4f matrix,
      float rectRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float rectRoundedValue4,
      float rectRoundedFactor,
      float panelSamplerValue,
      float rectRoundedValue5,
      float rectRoundedValue6,
      float rectRoundedValue7,
      float rectRoundedValue8,
      float rectRoundedValue9,
      float rectRoundedValue10,
      float rectRoundedValue11,
      float rectRoundedValue12,
      float rectRoundedValue13,
      boolean rectRoundedFlag,
      float rectRoundedFactor3,
      float rectRoundedFactor4,
      float rectRoundedValue14,
      float rectRoundedValue15,
      float rectRoundedValue16,
      float rectRoundedValue17
   ) {
      if (canAmountMin(matrix)) {
         rectRoundedFactor = rectRoundedFactor * matrixRoundedBoundRectRounded + rectRoundedAmount;
         panelSamplerValue = panelSamplerValue * matrixRoundedBound2RectRounded + boundOffset;
         rectRoundedValue5 *= matrixRoundedBoundRectRounded;
         rectRoundedValue6 *= matrixRoundedBound2RectRounded;
         rectRoundedValue7 *= boundScale;
         rectRoundedValue12 *= boundScale;
         rectRoundedFactor3 = rectRoundedFactor3 * matrixRoundedBoundRectRounded + rectRoundedAmount;
         rectRoundedFactor4 = rectRoundedFactor4 * matrixRoundedBound2RectRounded + boundOffset;
         rectRoundedValue14 *= matrixRoundedBoundRectRounded;
         rectRoundedValue15 *= matrixRoundedBound2RectRounded;
         rectRoundedValue16 *= boundScale;
         rectRoundedValue17 *= boundScale;
      }

      ByteBuffer order = DynMappableUtils.getOrder(112);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      order.putFloat(8, Module.mc.getWindow().getWidth());
      order.putFloat(12, Module.mc.getWindow().getHeight());
      order.putFloat(16, rectRoundedFactor);
      order.putFloat(20, panelSamplerValue);
      order.putFloat(24, rectRoundedValue5);
      order.putFloat(28, rectRoundedValue6);
      order.putFloat(32, rectRoundedValue7);
      order.putFloat(36, rectRoundedValue12);
      order.putFloat(48, rectRoundedValue8);
      order.putFloat(52, rectRoundedValue9);
      order.putFloat(56, rectRoundedValue10);
      order.putFloat(60, rectRoundedValue11);
      order.putFloat(64, rectRoundedValue13);
      order.putInt(68, rectRoundedFlag ? 1 : 0);
      order.putFloat(80, rectRoundedFactor3);
      order.putFloat(84, rectRoundedFactor4);
      order.putFloat(88, rectRoundedValue14);
      order.putFloat(92, rectRoundedValue15);
      order.putFloat(96, rectRoundedValue16);
      order.putFloat(100, rectRoundedValue17);
      handleVertexShader(rectRoundedRenderPipeline, "MatrixRoundedRectGlow", order, matrix, rectRoundedValue, matrixStackValue, peekPositionLimit, rectRoundedValue4);
   }

   public static void update() {
      bufferCloseCount++;
   }

   public static void handleTextureColor(
      Matrix4f matrix4f, float textureColorValue, float roundOffset, float textureColorValue3, float textureColorValue4, float peekPositionValue, float textureColorValue6, float textureColorValue7, float textureColorValue8, Identifier id, float textureColorValue9, float textureColorValue10, float textureColorValue11, float textureColorValue12
   ) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      GpuTextureView glTextureView = texture.getTextureView();
      ByteBuffer order = DynMappableUtils.getOrder(16);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      BufferBuilder begin = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      begin.addVertex(matrix4f, textureColorValue, textureColorValue4, 0.0F).setUv(peekPositionValue, textureColorValue8).setColor(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      begin.addVertex(matrix4f, textureColorValue3, textureColorValue4, 0.0F).setUv(textureColorValue7, textureColorValue8).setColor(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      begin.addVertex(matrix4f, textureColorValue3, roundOffset, 0.0F).setUv(textureColorValue7, textureColorValue6).setColor(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      begin.addVertex(matrix4f, textureColorValue, roundOffset, 0.0F).setUv(peekPositionValue, textureColorValue6).setColor(textureColorValue9, textureColorValue10, textureColorValue11, textureColorValue12);
      handleTexturedMatrix(begin.buildOrThrow(), glTextureView, build, "matrix_textured");
   }

   private static float getWidthWindow() {
      return scaledWidth > 0.0F
         ? scaledWidth
         : (float)Module.mc.getWindow().getWidth() / Module.mc.getWindow().getGuiScale();
   }

   private MatrixRoundedUtils() {
   }

   public static void handleTextureRounded(
      Matrix4f matrix4f, float textureRoundedValue, float randomValue, float textureRoundedValue3, float textureRoundedValue4, float textureRoundedValue5, float textureRoundedValue6, float textureRoundedValue7, float textureRoundedValue8, Identifier id, float matrixLicenseLimit
   ) {
      AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
      GpuTextureView glTextureView = texture.getTextureView();
      ByteBuffer framebufferWindow = getFramebufferWindow(matrix4f, textureRoundedValue, randomValue, textureRoundedValue3, textureRoundedValue4, matrixLicenseLimit);
      float panelOverlayAmount2 = panelOverlayAmount;
      BufferBuilder begin = Tesselator.getInstance().begin(Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
      begin.addVertex(matrix4f, textureRoundedValue, textureRoundedValue4, 0.0F).setUv(textureRoundedValue5, textureRoundedValue8).setColor(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      begin.addVertex(matrix4f, textureRoundedValue3, textureRoundedValue4, 0.0F).setUv(textureRoundedValue7, textureRoundedValue8).setColor(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      begin.addVertex(matrix4f, textureRoundedValue3, randomValue, 0.0F).setUv(textureRoundedValue7, textureRoundedValue6).setColor(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      begin.addVertex(matrix4f, textureRoundedValue, randomValue, 0.0F).setUv(textureRoundedValue5, textureRoundedValue6).setColor(1.0F, 1.0F, 1.0F, panelOverlayAmount2);
      handleBufferClose(begin.buildOrThrow(), buildTextureColor, "matrix_textured_rounded", "MatrixRoundedTex", framebufferWindow, glTextureView, getSamplerNearest());
   }

   private static float getHeightWindow() {
      return scaledHeight > 0.0F
         ? scaledHeight
         : (float)Module.mc.getWindow().getHeight() / Module.mc.getWindow().getGuiScale();
   }

   public static void updateBufferCloseCount() {
      if (bufferCloseCount > 0 && --bufferCloseCount == 0) {
         updateSamplerView();
      }
   }

   public static void handle(float matrixRoundedValue, Runnable runnable) {
      float panelOverlay = getPanelOverlay(matrixRoundedValue);

      try {
         runnable.run();
      } finally {
         handlePanelOverlay(panelOverlay);
      }
   }

   private static GpuSampler getSamplerNearest() {
      if (sampler == null) {
         sampler = RenderSystem.getDevice()
            .createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.NEAREST, FilterMode.NEAREST, 1, OptionalDouble.empty());
      }

      return sampler;
   }

   public static void handle(
      Matrix4f matrix4f,
      float matrixRoundedValue,
      float matrixStackValue,
      float peekPositionLimit,
      float matrixRoundedValue4,
      float rectRoundedFactor,
      float matrixRoundedValue6,
      float matrixRoundedValue7,
      float matrixRoundedValue8,
      float panelSamplerValue,
      float matrixRoundedValue10,
      float matrixRoundedValue11,
      float matrixRoundedValue12,
      float matrixRoundedValue13,
      float matrixRoundedValue14,
      float matrixRoundedValue15,
      boolean matrixRoundedFlag
   ) {
      handleRectRounded(matrix4f, matrixRoundedValue, matrixStackValue, peekPositionLimit, matrixRoundedValue4, rectRoundedFactor, matrixRoundedValue6, matrixRoundedValue7, matrixRoundedValue8, panelSamplerValue, matrixRoundedValue10, matrixRoundedValue11, matrixRoundedValue12, matrixRoundedValue13, matrixRoundedValue14, matrixRoundedValue15, matrixRoundedFlag, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F, 0.0F);
   }

   public static float getPanelOverlay() {
      return panelOverlayAmount;
   }

   public static void handleThreadRender(boolean threadRenderFlag) {
      if (pendingScissorCount != 0 && !samplerViewActive && !threadRenderFlag && RenderSystem.isOnRenderThread()) {
         updateSamplerView();
      }
   }

   private static void handleBufferClose(
      MeshData builtBuffer, RenderPipeline renderPipeline, String bufferCloseText, String samplerText, ByteBuffer byteBuffer, GpuTextureView gpuTextureView, GpuSampler gpuSampler
   ) {
      MeshData builtBuffer2 = builtBuffer;

      label70: {
         try {
            DrawState drawParameters = builtBuffer2.drawState();
            Vertices mappableRing = DynMappableUtils.getMappableRing(builtBuffer2.vertexBuffer(), renderPipeline.getVertexFormat().getVertexSize());
            GpuBufferSlice slice = DynMappableUtils.getSlice(byteBuffer);
            if (bufferCloseCount > 0 && canSamplerAttachment(renderPipeline, samplerText, slice, mappableRing, drawParameters.indexCount(), gpuTextureView, gpuSampler)) {
               break label70;
            }

            AutoStorageIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(Mode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getBuffer(drawParameters.indexCount());
            RenderTarget framebuffer = Module.mc.getMainRenderTarget();
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

            try (RenderPass renderPass = commandEncoder.createRenderPass(
                  () -> bufferCloseText, framebuffer.getColorTextureView(), OptionalInt.empty(), framebuffer.getDepthTextureView(), OptionalDouble.empty()
               )) {
               DynMappableUtils.samplerMatrixCount++;
               renderPass.setPipeline(renderPipeline);
               MatrixWindowUtils.handleDequeScissor(renderPass);
               renderPass.setUniform(samplerText, slice);
               if (gpuTextureView != null) {
                  renderPass.bindTexture("Sampler0", gpuTextureView, gpuSampler);
               }

               renderPass.setVertexBuffer(0, mappableRing.buffer());
               renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.type());
               renderPass.drawIndexed(mappableRing.baseVertex(), 0, drawParameters.indexCount(), 1);
            }
         } catch (Throwable e) {
            if (builtBuffer != null) {
               try {
                  builtBuffer2.close();
               } catch (Throwable e2) {
                  e.addSuppressed(e2);
               }
            }

            throw e;
         }

         if (builtBuffer != null) {
            builtBuffer.close();
         }

         return;
      }

      if (builtBuffer != null) {
         builtBuffer.close();
      }
   }

   public static void handleAmbientFramebuffer(
      Matrix4f matrix, float ambientFramebufferFactor, float matrixStackValue, float introsoundFactor, float hashHuntBound, float wrapDegreesBound, float ambientFramebufferFactor6, float ambientFramebufferLimit, float[] ambientFramebufferValues, float[] ambientFramebufferValues2, int ambientFramebufferBound
   ) {
      if (!(introsoundFactor <= 0.0F) && !(hashHuntBound <= 0.0F) && !(ambientFramebufferLimit <= 0.0F)) {
         float ambientFramebufferFactor7 = 1.0F / getFramebufferHeight();
         boolean amountMin = canAmountMin(matrix);
         float ambientFramebufferFactor8 = amountMin ? matrixRoundedBoundRectRounded : 1.0F;
         float ambientFramebufferFactor9 = amountMin ? matrixRoundedBound2RectRounded : 1.0F;
         float ambientFramebufferFactor10 = amountMin ? boundScale : 1.0F;
         float ambientFramebufferValue = amountMin ? rectRoundedAmount : 0.0F;
         float ambientFramebufferValue2 = amountMin ? boundOffset : 0.0F;
         int max2 = Math.max(0, Math.min(6, ambientFramebufferBound));
         ByteBuffer order = DynMappableUtils.getOrder(240);
         order.putFloat(0, getWidthWindow());
         order.putFloat(4, getHeightWindow());
         order.putFloat(8, Module.mc.getWindow().getWidth());
         order.putFloat(12, Module.mc.getWindow().getHeight());
         order.putFloat(16, ambientFramebufferFactor * ambientFramebufferFactor7 * ambientFramebufferFactor8 + ambientFramebufferValue);
         order.putFloat(20, matrixStackValue * ambientFramebufferFactor7 * ambientFramebufferFactor9 + ambientFramebufferValue2);
         order.putFloat(24, introsoundFactor * ambientFramebufferFactor7 * ambientFramebufferFactor8);
         order.putFloat(28, hashHuntBound * ambientFramebufferFactor7 * ambientFramebufferFactor9);
         order.putFloat(32, wrapDegreesBound * ambientFramebufferFactor7 * ambientFramebufferFactor10);
         order.putFloat(36, ambientFramebufferFactor6 * ambientFramebufferFactor7 * ambientFramebufferFactor10);
         order.putFloat(40, ambientFramebufferLimit > 1.0F ? 1.0F : ambientFramebufferLimit);
         order.putFloat(44, 1.0F);

         for (int i = 0; i < 6; i++) {
            int ambientFramebufferValue3 = 48 + i * 16;
            int ambientFramebufferValue4 = 144 + i * 16;
            boolean ambientFramebufferFlag = i < max2;
            order.putFloat(ambientFramebufferValue3, ambientFramebufferFlag ? ambientFramebufferValues[i * 4] * ambientFramebufferFactor7 * ambientFramebufferFactor8 + ambientFramebufferValue : 0.0F);
            order.putFloat(ambientFramebufferValue3 + 4, ambientFramebufferFlag ? ambientFramebufferValues[i * 4 + 1] * ambientFramebufferFactor7 * ambientFramebufferFactor9 + ambientFramebufferValue2 : 0.0F);
            order.putFloat(ambientFramebufferValue3 + 8, ambientFramebufferFlag ? Math.max(1.0F, ambientFramebufferValues[i * 4 + 2] * ambientFramebufferFactor7 * ambientFramebufferFactor10) : 1.0F);
            order.putFloat(ambientFramebufferValue3 + 12, ambientFramebufferFlag ? ambientFramebufferValues[i * 4 + 3] : 0.0F);
            order.putFloat(ambientFramebufferValue4, ambientFramebufferFlag ? ambientFramebufferValues2[i * 3] : 0.0F);
            order.putFloat(ambientFramebufferValue4 + 4, ambientFramebufferFlag ? ambientFramebufferValues2[i * 3 + 1] : 0.0F);
            order.putFloat(ambientFramebufferValue4 + 8, ambientFramebufferFlag ? ambientFramebufferValues2[i * 3 + 2] : 0.0F);
            order.putFloat(ambientFramebufferValue4 + 12, 1.0F);
         }

         handleVertexShader(buildValid, "MatrixAmbient", order, matrix, ambientFramebufferFactor, matrixStackValue, ambientFramebufferFactor + introsoundFactor, matrixStackValue + hashHuntBound);
      }
   }

   private static GpuSampler getSamplerLinear() {
      if (samplerSamplerLinear == null) {
         samplerSamplerLinear = RenderSystem.getDevice()
            .createSampler(AddressMode.CLAMP_TO_EDGE, AddressMode.CLAMP_TO_EDGE, FilterMode.LINEAR, FilterMode.LINEAR, 1, OptionalDouble.empty());
      }

      return samplerSamplerLinear;
   }

   private static boolean canAmountMin(Matrix4f matrix) {
      float matrixRoundedBound = matrix.m00();
      float m11 = matrix.m11();
      float matrixRoundedFactor = matrix.m30();
      float m31 = matrix.m31();
      if (matrixRoundedBound == 1.0F && m11 == 1.0F && matrixRoundedFactor == 0.0F && m31 == 0.0F) {
         return false;
      } else if (!canFlag(matrix)) {
         return false;
      } else {
         float matrixRoundedFactor3 = 1.0F / getFramebufferHeight();
         rectRoundedAmount = matrixRoundedFactor * matrixRoundedFactor3;
         boundOffset = m31 * matrixRoundedFactor3;
         matrixRoundedBoundRectRounded = matrixRoundedBound;
         matrixRoundedBound2RectRounded = m11;
         boundScale = Math.min(matrixRoundedBound, m11);
         return true;
      }
   }

   public static void handleBufferTexture(GpuBuffer gpuBuffer, int bufferTextureLimit, Identifier id) {
      if (gpuBuffer != null && bufferTextureLimit > 0) {
         updateSamplerView();
         AbstractTexture texture = Module.mc.getTextureManager().getTexture(id);
         GpuTextureView glTextureView = texture.getTextureView();
         GpuDevice device = RenderSystem.getDevice();
         ByteBuffer order = DynMappableUtils.getOrder(16);
         order.putFloat(0, getWidthWindow());
         order.putFloat(4, getHeightWindow());
         GpuBufferSlice slice = DynMappableUtils.getSlice(order);
         AutoStorageIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(Mode.QUADS);
         GpuBuffer indexBuffer = sequentialBuffer.getBuffer(bufferTextureLimit);
         RenderTarget framebuffer = Module.mc.getMainRenderTarget();
         CommandEncoder commandEncoder = device.createCommandEncoder();

         try (RenderPass renderPass = commandEncoder.createRenderPass(
               () -> "matrix_textured_cached", framebuffer.getColorTextureView(), OptionalInt.empty(), framebuffer.getDepthTextureView(), OptionalDouble.empty()
            )) {
            DynMappableUtils.samplerMatrixCount++;
            renderPass.setPipeline(build);
            MatrixWindowUtils.handleDequeScissor(renderPass);
            renderPass.setUniform("MatrixTextured", slice);
            renderPass.bindTexture("Sampler0", glTextureView, getSamplerLinear());
            renderPass.setVertexBuffer(0, gpuBuffer);
            renderPass.setIndexBuffer(indexBuffer, sequentialBuffer.type());
            renderPass.drawIndexed(0, 0, bufferTextureLimit, 1);
         }
      }
   }

   public static void updateSamplerView() {
      if (pendingScissorCount != 0 && !samplerViewActive) {
         samplerViewActive = true;
         boolean samplerViewFlag = false ;

         try {
            samplerViewFlag = true;
            AutoStorageIndexBuffer sequentialBuffer = RenderSystem.getSequentialBuffer(Mode.QUADS);
            GpuBuffer indexBuffer = sequentialBuffer.getBuffer(indexCount);
            IndexType indexType = sequentialBuffer.type();
            CommandEncoder commandEncoder = RenderSystem.getDevice().createCommandEncoder();

            try (RenderPass renderPass = commandEncoder.createRenderPass(SUPPLIER, attachmentView, OptionalInt.empty(), attachmentView4SamplerView, OptionalDouble.empty())) {
               RenderPipeline renderPipeline = null;

               for (int i = 0; i < pendingScissorCount; i++) {
                  MatrixRoundedUtils.Pending pending = msdfGpuTextureHelpers[i];
                  if (pending.renderPipeline != renderPipeline) {
                     renderPass.setPipeline(pending.renderPipeline);
                     renderPipeline = pending.renderPipeline;
                  }

                  if (pending.samplerAttachmentActive) {
                     renderPass.enableScissor(pending.scissorX, pending.samplerValue, pending.samplerAttachmentValue, pending.samplerViewValue);
                  } else {
                     renderPass.disableScissor();
                  }

                  renderPass.setUniform(pending.samplerText, pending.gpuBufferSlice);
                  if (pending.textureView != null) {
                     renderPass.bindTexture("Sampler0", pending.textureView, pending.gpuSampler);
                  }

                  renderPass.setVertexBuffer(0, pending.gpuBuffer);
                  renderPass.setIndexBuffer(indexBuffer, indexType);
                  renderPass.drawIndexed(pending.baseVertex, 0, pending.indexCount, 1);
               }
            }
         } finally {
            if (samplerViewFlag) {
               for (int j = 0; j < pendingScissorCount; j++) {
                  msdfGpuTextureHelpers[j].updateGpuSampler();
               }

               pendingScissorCount = 0;
               indexCount = 0;
               attachmentView = null;
               attachmentView4SamplerView = null;
               samplerViewActive = false;
            }
         }

         for (int k = 0; k < pendingScissorCount; k++) {
            msdfGpuTextureHelpers[k].updateGpuSampler();
         }

         pendingScissorCount = 0;
         indexCount = 0;
         attachmentView = null;
         attachmentView4SamplerView = null;
         samplerViewActive = false;
      }
   }

   private static void handleTexturedMatrix(MeshData builtBuffer, GpuTextureView gpuTextureView, RenderPipeline renderPipeline, String texturedMatrixText) {
      ByteBuffer order = DynMappableUtils.getOrder(16);
      order.putFloat(0, getWidthWindow());
      order.putFloat(4, getHeightWindow());
      handleBufferClose(builtBuffer, renderPipeline, texturedMatrixText, "MatrixTextured", order, gpuTextureView, getSamplerLinear());
   }

   private static final class Pending {
      GpuSampler gpuSampler;
      String samplerText;
      int samplerValue;
      int scissorX;
      int samplerAttachmentValue;
      int baseVertex;
      RenderPipeline renderPipeline;
      GpuTextureView textureView;
      GpuBuffer gpuBuffer;
      boolean samplerAttachmentActive;
      int indexCount;
      int samplerViewValue;
      GpuBufferSlice gpuBufferSlice;

      void updateGpuSampler() {
         this.renderPipeline = null;
         this.samplerText = null;
         this.gpuBufferSlice = null;
         this.gpuBuffer = null;
         this.textureView = null;
         this.gpuSampler = null;
      }
   }

   private static final class ScissorProbe implements RenderPass {
      int scissorWidth;
      int scissorValue;
      int samplerAttachmentValue;
      boolean scissorActive;
      int scissorProbeValue;

      @Override
      public void pushDebugGroup(Supplier<String> supplier) {
      }

      @Override
      public void drawIndexed(int indexedValue, int indexedValue2, int indexedValue3, int indexedValue4) {
      }

      @Override
      public void close() {
      }

      @Override
      public void setVertexBuffer(int vertexBufferValue, GpuBuffer gpuBuffer) {
      }

      @Override
      public void draw(int scissorProbeValue, int scissorProbeValue2) {
      }

      @Override
      public void setIndexBuffer(GpuBuffer gpuBuffer, IndexType indexType) {
      }

      @Override
      public void enableScissor(int value, int value2, int value3, int value4) {
         this.scissorActive = true;
         this.scissorValue = value;
         this.scissorProbeValue = value2;
         this.scissorWidth = value3;
         this.samplerAttachmentValue = value4;
      }

      @Override
      public void disableScissor() {
         this.scissorActive = false;
      }

      @Override
      public void setUniform(String uniformText, GpuBuffer gpuBuffer) {
      }

      @Override
      public void popDebugGroup() {
      }

      @Override
      public void bindTexture(String bindTextureText, GpuTextureView gpuTextureView, GpuSampler gpuSampler) {
      }

      @Override
      public void setUniform(String uniformText, GpuBufferSlice gpuBufferSlice) {
      }

      @Override
      public void setPipeline(RenderPipeline renderPipeline) {
      }

      @Override
      public <T> void drawMultipleIndexed(
         Collection<Draw<T>> collection, GpuBuffer gpuBuffer, IndexType indexType, Collection<String> collection2, T t
      ) {
      }
   }
}

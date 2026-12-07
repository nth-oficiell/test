package com.matrix.client.render;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;

public final class FramebufferSimpleUtils {
   private static boolean beginCompositeFlag;
   private static RenderTarget framebuffer;
   private static TextureTarget simpleFramebuffer;
   private static boolean auxGuiFlag;
   private static TextureTarget resizeTexture;

   static boolean isFramebufferSimple() {
      if (beginCompositeFlag && framebuffer == resizeTexture) {
         simpleFramebuffer = getResizeTexture(simpleFramebuffer, "matrix_gui3d_aux", resizeTexture.width, resizeTexture.height);
         if (!auxGuiFlag) {
            RenderSystem.getDevice()
               .createCommandEncoder()
               .clearColorAndDepthTextures(simpleFramebuffer.getColorTexture(), 0, simpleFramebuffer.getDepthTexture(), 1.0);
            auxGuiFlag = true;
         }

         framebuffer = simpleFramebuffer;
         return true;
      } else {
         return false;
      }
   }

   private FramebufferSimpleUtils() {
   }

   public static void updateFramebufferSimple() {
      if (!beginCompositeFlag && !ClampMatrixUtils.isFramePanelsActive()) {
         try {
            if (!ClampMatrixUtils.isFramePanels()) {
               return;
            }

            Minecraft instance = Minecraft.getInstance();
            RenderTarget framebuffer2 = instance.getMainRenderTarget();
            int textureWidth = framebuffer2.width;
            int textureHeight = framebuffer2.height;
            if (textureWidth <= 0 || textureHeight <= 0 || framebuffer2.getColorTexture() == null) {
               return;
            }

            if (textureWidth != instance.getWindow().getWidth() || textureHeight != instance.getWindow().getHeight()) {
               return;
            }

            resizeTexture = getResizeTexture(resizeTexture, "matrix_gui3d", textureWidth, textureHeight);
            RenderSystem.getDevice()
               .createCommandEncoder()
               .clearColorAndDepthTextures(resizeTexture.getColorTexture(), 0, resizeTexture.getDepthTexture(), 1.0);
            auxGuiFlag = false;
            ClampMatrixUtils.updateFlagContext();
            framebuffer = resizeTexture;
            beginCompositeFlag = true;
         } catch (Throwable e) {
            ClampMatrixUtils.handleFrameClamp("begin", e);
         }
      }
   }

   public static RenderTarget getFramebuffer() {
      return framebuffer;
   }

   private static TextureTarget getResizeTexture(TextureTarget resizeTexture, String resizeTextureText, int resizeTextureValue, int textureHeight) {
      if (resizeTexture == null) {
         return new TextureTarget(resizeTextureText, resizeTextureValue, textureHeight, true);
      } else {
         if (resizeTexture.width != resizeTextureValue || resizeTexture.height != textureHeight) {
            resizeTexture.resize(resizeTextureValue, textureHeight);
         }

         return resizeTexture;
      }
   }

   public static void updateCompositeBegin() {
      beginCompositeFlag = false;
      framebuffer = null;
   }

   public static void updateSimpleFramebuffer() {
      if (!beginCompositeFlag) {
         if (resizeTexture != null) {
            resizeTexture.destroyBuffers();
            resizeTexture = null;
         }

         if (simpleFramebuffer != null) {
            simpleFramebuffer.destroyBuffers();
            simpleFramebuffer = null;
         }
      }
   }

   public static boolean isCompositeBegin() {
      return beginCompositeFlag;
   }

   static void updateFramebufferSimpleBeginCompositeFlag() {
      if (beginCompositeFlag && framebuffer == simpleFramebuffer) {
         framebuffer = resizeTexture;
      }
   }

   public static void updateCompositeFramebuffer() {
      if (beginCompositeFlag) {
         beginCompositeFlag = false;
         framebuffer = null;

         try {
            ClampMatrixUtils.handleAmountMatrix(resizeTexture, auxGuiFlag ? simpleFramebuffer : null);
         } catch (Throwable e) {
            ClampMatrixUtils.handleFrameClamp("composite", e);
         }
      }
   }
}

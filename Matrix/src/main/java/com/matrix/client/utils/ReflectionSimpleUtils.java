package com.matrix.client.utils;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.GpuTextureView;
import com.matrix.client.categories.visuals.CustomSky;

public final class ReflectionSimpleUtils {
   private static boolean reflectionSkyFlag;
   private static boolean reflectionSkyActive;
   private static TextureTarget simpleFramebuffer;
   private static long reflectionSkyTime;

   private ReflectionSimpleUtils() {
   }

   public static boolean canReflectionSky(long transformsDynamicValue) {
      if (reflectionSkyActive) {
         return false;
      } else {
         CustomSky customSky = CustomSky.getCustomSky();
         if (customSky == null) {
            return false;
         } else {
            try {
               if (simpleFramebuffer == null) {
                  simpleFramebuffer = new TextureTarget("matrix_sky_reflection", 512, 512, false);
                  reflectionSkyFlag = false;
               }

               if (!reflectionSkyFlag || transformsDynamicValue - reflectionSkyTime >= 33000000L) {
                  RenderSystem.getDevice().createCommandEncoder().clearColorTexture(simpleFramebuffer.getColorTexture(), -16777216);
                  reflectionSkyFlag = customSky.canWorldPlayer(simpleFramebuffer.getColorTextureView(), 512);
                  reflectionSkyTime = transformsDynamicValue;
               }

               return reflectionSkyFlag;
            } catch (Throwable e) {
               reflectionSkyActive = true;
               updateSimpleFramebuffer();
               return false;
            }
         }
      }
   }

   public static GpuTextureView getAttachmentView() {
      return simpleFramebuffer == null ? null : simpleFramebuffer.getColorTextureView();
   }

   public static void updateSimpleFramebuffer() {
      if (simpleFramebuffer != null) {
         simpleFramebuffer.destroyBuffers();
         simpleFramebuffer = null;
      }

      reflectionSkyFlag = false;
   }

   public static RenderTarget getReflectionSimple() {
      return reflectionSkyFlag ? simpleFramebuffer : null;
   }
}

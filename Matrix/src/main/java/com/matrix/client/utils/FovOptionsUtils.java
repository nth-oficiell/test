package com.matrix.client.utils;

import net.minecraft.client.Minecraft;

public final class FovOptionsUtils {
   private static volatile float cachedFov = -1.0F;

   public static float getValue() {
      float cachedValue = cachedFov;
      if (cachedValue > 0.0F) {
         return cachedValue;
      } else {
         Minecraft instance = Minecraft.getInstance();
         return instance != null && instance.options != null && instance.options.fov() != null ? instance.options.fov().get().floatValue() : 70.0F;
      }
   }

   private FovOptionsUtils() {
   }

   public static void handleAmount(float newFov) {
      if (newFov > 0.0F && Float.isFinite(newFov)) {
         cachedFov = newFov;
      }
   }
}

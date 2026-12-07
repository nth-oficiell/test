package com.matrix.client.world;

import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

public final class MathClampUtils {
   private static boolean clampActive;
   private static final Minecraft mathClampMinecraftClient = Minecraft.getInstance();
   private static boolean mathClampActive;
   private static boolean wrapDegreesActive;
   private static float clamp;
   private static float yaw;
   private static int overridePriority = Integer.MIN_VALUE;
   private static boolean equals;
   private static float wrapDegrees;
   private static boolean clampApplied;
   private static boolean wrapAimActive;
   private static boolean rotationOverrideActive;
   private static float pitchClamp;
   private static boolean clampSettled;

   public static Vec3 getCosSin(float cosSinValue, float eyeProduct) {
      float angle = -cosSinValue * (float) (Math.PI / 180.0) - (float) Math.PI;
      float angle2 = -eyeProduct * (float) (Math.PI / 180.0);
      float cos = Mth.cos(angle);
      float sin = Mth.sin(angle);
      float cos2 = -Mth.cos(angle2);
      float sin2 = Mth.sin(angle2);
      return new Vec3(sin * cos2, sin2, cos * cos2);
   }

   public static void updateFlag() {
      rotationOverrideActive = false;
      clampApplied = false;
      clampActive = false;
      clampSettled = false;
      mathClampActive = false;
      overridePriority = Integer.MIN_VALUE;
   }

   public static void handleWrapDegrees(Object obj, float degrees, float f2, int eyeValue, boolean flag, boolean equals2, boolean flag2) {
      if (mathClampMinecraftClient.player != null) {
         if (!rotationOverrideActive || eyeValue >= overridePriority) {
            rotationOverrideActive = true;
            overridePriority = eyeValue;
            wrapDegrees = Mth.wrapDegrees(degrees);
            clamp = Mth.clamp(f2, -90.0F, 90.0F);
            wrapDegreesActive = flag;
            equals = equals2;
            wrapAimActive = flag2;
         }
      }
   }

   public static boolean isFlag() {
      return mathClampActive;
   }

   public static boolean isClampSettled() {
      return clampSettled;
   }

   public static boolean isClampApplied() {
      return clampApplied;
   }

   public static void handleInstanceEye(Object obj, Vec3 vec, int eyeValue, boolean eyeFlag, boolean eyeFlag2, boolean eyeFlag3) {
      if (mathClampMinecraftClient.player != null) {
         float[] wrapDegrees = getWrapDegrees(mathClampMinecraftClient.player.getEyePosition(), vec);
         handleWrapDegrees(obj, wrapDegrees[0], wrapDegrees[1], eyeValue, eyeFlag, eyeFlag2, eyeFlag3);
      }
   }

   public static void updateFlagClamp() {
      if (mathClampMinecraftClient.player != null && mathClampMinecraftClient.getConnection() != null) {
         float yaw2 = mathClampMinecraftClient.player.getYRot();
         float pitch = mathClampMinecraftClient.player.getXRot();
         float sensitivityMouse = ClampMath.getSensitivityMouse();
         float clampValue = 25.0F;
         if (sensitivityMouse > 0.0F && Float.isFinite(sensitivityMouse)) {
            clampValue = (float)(Math.floor(clampValue / sensitivityMouse) * sensitivityMouse);
         }

         boolean clampFlag = !rotationOverrideActive && clampActive && (Math.abs(Mth.wrapDegrees(yaw - yaw2)) > clampValue || Math.abs(pitchClamp - pitch) > clampValue);
         if (!rotationOverrideActive && !clampFlag) {
            clampApplied = false;
            clampActive = false;
            clampSettled = false;
            mathClampActive = false;
            yaw = mathClampMinecraftClient.player.getYRot();
            pitchClamp = mathClampMinecraftClient.player.getXRot();
         } else {
            boolean clampFlag2 = (!rotationOverrideActive || wrapDegreesActive) && clampActive;
            float clampValue2 = clampFlag2 ? yaw2 + Mth.wrapDegrees(yaw - yaw2) : yaw2;
            float clampValue3 = clampFlag2 ? pitchClamp : pitch;
            float planValuesItem = Mth.wrapDegrees((rotationOverrideActive ? wrapDegrees : yaw2) - clampValue2);
            if (Math.abs(planValuesItem) > clampValue) {
               planValuesItem = Math.copySign(clampValue, planValuesItem);
            }

            float copySign4 = (rotationOverrideActive ? Mth.clamp(clamp, -90.0F, 90.0F) : pitch) - clampValue3;
            if (Math.abs(copySign4) > clampValue) {
               copySign4 = Math.copySign(clampValue, copySign4);
            }

            yaw = clampValue2 + planValuesItem;
            pitchClamp = Mth.clamp(clampValue3 + copySign4, -90.0F, 90.0F);
            clampApplied = true;
            if (!rotationOverrideActive) {
               mathClampActive = false;
            } else {
               clampActive = wrapDegreesActive;
               clampSettled = wrapDegreesActive && equals;
               mathClampActive = wrapAimActive;
               if (!wrapDegreesActive) {
                  mathClampMinecraftClient.player.setYRot(yaw);
                  mathClampMinecraftClient.player.setXRot(pitchClamp);
               }
            }
         }

         rotationOverrideActive = false;
         overridePriority = Integer.MIN_VALUE;
      } else {
         updateFlag();
      }
   }

   public static void handle(Object obj, float mathClampValue, float f2, int eyeValue, boolean mathClampFlag, boolean mathClampFlag2) {
      handleWrapDegrees(obj, mathClampValue, f2, eyeValue, mathClampFlag, mathClampFlag2, false);
   }

   public static boolean isClampActive() {
      return clampActive;
   }

   public static float[] getWrapDegrees(Vec3 vec, Vec3 vec2) {
      double deltaX = vec2.x - vec.x;
      double deltaY = vec2.y - vec.y;
      double deltaZ = vec2.z - vec.z;
      double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float degrees = (float)Math.toDegrees(Math.atan2(-deltaX, deltaZ));
      float degrees2 = (float)Math.toDegrees(Math.atan2(-deltaY, distance));
      return new float[]{Mth.wrapDegrees(degrees), Mth.clamp(degrees2, -90.0F, 90.0F)};
   }

   public static float getYaw() {
      return yaw;
   }

   public static float getClamp() {
      return pitchClamp;
   }

   public static void handle(Object obj, float mathClampValue, float f2, int eyeValue, boolean mathClampFlag) {
      handleWrapDegrees(obj, mathClampValue, f2, eyeValue, mathClampFlag, false, false);
   }

   private MathClampUtils() {
   }

   public static void handleInstanceEye(Object obj, Vec3 vec, int eyeValue, boolean eyeFlag) {
      if (mathClampMinecraftClient.player != null) {
         float[] wrapDegrees = getWrapDegrees(mathClampMinecraftClient.player.getEyePosition(), vec);
         handle(obj, wrapDegrees[0], wrapDegrees[1], eyeValue, eyeFlag);
      }
   }
}

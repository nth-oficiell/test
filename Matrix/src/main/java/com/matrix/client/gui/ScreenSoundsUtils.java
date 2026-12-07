package com.matrix.client.gui;

import net.minecraft.client.Minecraft;

public final class ScreenSoundsUtils {
   public static boolean isNoScreenOpen() {
      Minecraft instance = getInstance();
      return instance == null ? false : instance.screen == null;
   }

   private static Minecraft getInstance() {
      return Minecraft.getInstance();
   }

   private ScreenSoundsUtils() {
   }

   public static boolean isScreenGuiApiOpen() {
      Minecraft instance = getInstance();
      return instance != null && instance.screen instanceof ScreenGuiApi;
   }

   public static boolean isGuiClickApiOpen() {
      Minecraft instance = getInstance();
      return instance != null && instance.screen instanceof GuiClickApi;
   }
}

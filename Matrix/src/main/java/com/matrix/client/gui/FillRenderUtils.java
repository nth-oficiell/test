package com.matrix.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public class FillRenderUtils {
   public static void renderFill(GuiGraphicsExtractor context, int startX, int startY, int endX, int endY, int unused, int color) {
      context.fill(startX, startY, endX, endY, color);
   }
}

package com.matrix.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public interface RotateQuaternionfApi {
   boolean canQuaternionfRotate(double mouseX, double mouseY, int boxX, int boxY, int boxWidth, int boxHeight, int mouseButton);

   void updateQuaternionfRotate();

   void renderQuaternionfRotate(GuiGraphicsExtractor context, int x, int y, int width, int height);

   void handleQuaternionfRotate(double mouseX, double mouseY);
}

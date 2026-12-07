package com.matrix.client.gui;

import net.minecraft.client.gui.GuiGraphicsExtractor;

public class TickProgress {
   public final GuiGraphicsExtractor drawContext;
   public final float tickProgress;

   public TickProgress(GuiGraphicsExtractor drawContext2, float tickProgress) {
      this.drawContext = drawContext2;
      this.tickProgress = tickProgress;
   }
}

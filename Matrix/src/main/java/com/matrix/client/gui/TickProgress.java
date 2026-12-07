package com.matrix.client.gui;

import net.minecraft.client.gui.GuiGraphics;

public class TickProgress {
   public final GuiGraphics drawContext;
   public final float tickProgress;

   public TickProgress(GuiGraphics drawContext2, float tickProgress) {
      this.drawContext = drawContext2;
      this.tickProgress = tickProgress;
   }
}

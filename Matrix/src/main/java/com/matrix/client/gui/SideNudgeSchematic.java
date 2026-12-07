package com.matrix.client.gui;

import com.matrix.client.categories.bots.AutoBuilder;
import net.minecraft.client.Minecraft;

/** Experimental 26.1.2 build: opens the schematic preview placeholder. */
public final class SideNudgeSchematic {
   private SideNudgeSchematic() {
   }

   public static void handleScreenInstance(AutoBuilder builder) {
      Minecraft minecraft = Minecraft.getInstance();
      if (builder != null && builder.schematicBuilder != null) {
         minecraft.setScreen(new PreviewSchematic(minecraft.screen, builder.schematicBuilder));
      }
   }
}

package com.matrix.client.gui;

import com.matrix.client.config.SchematicLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Experimental 26.1.2 build: the 3D schematic preview is disabled. */
public class PreviewSchematic extends Screen {
   private final Screen parent;
   private final SchematicLoader schematicLoader;

   public PreviewSchematic(Screen parent, SchematicLoader schematicLoader) {
      super(Component.literal("Schematic preview"));
      this.parent = parent;
      this.schematicLoader = schematicLoader;
   }

   @Override
   protected void init() {
   }

   @Override
   public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
      super.extractRenderState(context, mouseX, mouseY, delta);
      context.centeredText(this.font, Component.literal("Schematic preview is unavailable in this 26.1.2 build"), this.width / 2, this.height / 2, 0xFFFFFF);
   }

   @Override
   public void onClose() {
      if (this.minecraft != null) {
         this.minecraft.setScreen(this.parent);
      }
   }

   public SchematicLoader getSchematicLoader() {
      return this.schematicLoader;
   }

   public static String formatTextString(String text) {
      return text;
   }
}

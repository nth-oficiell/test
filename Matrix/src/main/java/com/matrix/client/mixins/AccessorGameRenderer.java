package com.matrix.client.mixins;

import net.minecraft.client.gui.render.GuiRenderer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.fog.FogRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({GameRenderer.class})
public interface AccessorGameRenderer {
   @Accessor("guiRenderer")
   GuiRenderer matrixGuiRenderer();

   @Accessor("fogRenderer")
   FogRenderer matrixFogRenderer();
}

package com.matrix.client.config;

import com.matrix.client.gui.MatrixPeekUtilsRender;
import com.matrix.client.render.MatrixPeekUtilsIdentifier;
import com.matrix.client.render.MatrixRoundedUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import java.awt.Color;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

public final class MenuBackgrounds {
   private static final Identifier TEXTURE = Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/menu_background.png");

   private MenuBackgrounds() {
   }

   public static boolean canReplace() {
      return Minecraft.getInstance().level == null;
   }

   public static void draw(GuiGraphicsExtractor context, float alpha) {
      PoseStack matrixStack = MatrixPeekUtilsRender.getMatrixStack();
      float scaledWindowWidth = context.guiWidth();
      float scaledWindowHeight = context.guiHeight();
      float panelOverlay = MatrixRoundedUtils.getPanelOverlay();
      MatrixRoundedUtils.handlePanelOverlay(panelOverlay * Mth.clamp(alpha, 0.0F, 1.0F));
      MatrixPeekUtilsIdentifier.handle(0.0F, 0.0F, scaledWindowWidth, scaledWindowHeight, TEXTURE, Color.WHITE, matrixStack);
      MatrixRoundedUtils.handlePanelOverlay(panelOverlay);
   }
}

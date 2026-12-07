package com.matrix.client.inventory;

import com.matrix.client.render.MatrixRoundedUtils;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.item.ItemStack;

public final class DrawMatricesUtils {

   public static void renderMatricesMatrix(GuiGraphicsExtractor context, ItemStack itemStack, int matricesMatrixValue, int floorCtx, int matricesMatrixValue3) {
      float panelOverlay = MatrixRoundedUtils.getPanelOverlay();
      if (panelOverlay >= 0.999F) {
         context.item(itemStack, (int)matricesMatrixValue, (int)floorCtx);
      } else if (!(panelOverlay < 0.55F)) {
         float matricesMatrixValue4 = (panelOverlay - 0.55F) / 0.45F;
         float matricesMatrixValue5 = 0.8F + 0.19999999F * matricesMatrixValue4;
         float matricesMatrixValue6 = matricesMatrixValue + matricesMatrixValue3 / 2.0F;
         float matricesMatrixValue7 = floorCtx + matricesMatrixValue3 / 2.0F;
         context.pose().pushMatrix();

         try {
            context.pose().translate(matricesMatrixValue6, matricesMatrixValue7);
            context.pose().scale(matricesMatrixValue5, matricesMatrixValue5);
            context.pose().translate(-matricesMatrixValue6, -matricesMatrixValue7);
            context.item(itemStack, (int)matricesMatrixValue, (int)floorCtx);
         } finally {
            context.pose().popMatrix();
         }
      }
   }

   public static void renderFill(GuiGraphicsExtractor context, int x12, int y12, int x22, int y22, int matricesValue) {
      int panelOverlay = MatrixRoundedUtils.getPanelOverlay(matricesValue);
      if (panelOverlay >>> 24 != 0) {
         context.fill(x12, y12, x22, y22, panelOverlay);
      }
   }

   public static void renderGradientFill(GuiGraphicsExtractor context, int x12, int y12, int x22, int y22, int gradientFillValue, int panelOverlayValue) {
      int panelOverlay = MatrixRoundedUtils.getPanelOverlay(gradientFillValue);
      int panelOverlay2 = MatrixRoundedUtils.getPanelOverlay(panelOverlayValue);
      if (panelOverlay >>> 24 != 0 || panelOverlay2 >>> 24 != 0) {
         context.fillGradient(x12, y12, x22, y22, panelOverlay, panelOverlay2);
      }
   }

   public static void render(GuiGraphicsExtractor context, ItemStack itemStack, int matricesValue, int floorCtx) {
      renderMatricesMatrix(context, itemStack, matricesValue, floorCtx, 16);
   }

   private DrawMatricesUtils() {
   }
}

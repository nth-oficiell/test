package com.matrix.client.gui;

import com.matrix.client.render.CardMatrixUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Small themed HUD card, same panel/accent language as the Elytra Finder card. */
public final class HudCard {
   public static final int TEXT = 0xFFF2F7FA;
   public static final int MUTED = 0xFF9C8F8F;
   public static final int READY = 0xFF3BE07A;
   public static final int WARN = 0xFFE0B13B;
   public static final int BAD = 0xFFE0574B;
   private static final int DIVIDER = 0x2EFFFFFF;

   private HudCard() {
   }

   public static void panel(GuiGraphicsExtractor context, int x, int y, int width, int height, int accent) {
      context.fill(x, y, x + width, y + height, CardMatrixUtils.getValue());
      context.fill(x + 1, y, x + width - 1, y + 2, accent);
      context.fill(x, y + height - 1, x + width, y + height, 0x66000000);
   }

   public static void header(GuiGraphicsExtractor context, int x, int y, int width, String title, String status, int statusColor) {
      Font font = Minecraft.getInstance().font;
      context.text(font, title, x + 7, y + 6, MUTED, false);
      int statusWidth = font.width(status);
      context.text(font, status, x + width - 7 - statusWidth, y + 6, statusColor, false);
      context.fill(x + 7, y + 16, x + width - 7, y + 17, DIVIDER);
   }

   public static void label(GuiGraphicsExtractor context, int x, int y, String text) {
      context.text(Minecraft.getInstance().font, text, x, y, MUTED, false);
   }

   public static void value(GuiGraphicsExtractor context, int x, int y, String text, int color) {
      context.text(Minecraft.getInstance().font, text, x, y, color, false);
   }

   public static void valueRight(GuiGraphicsExtractor context, int right, int y, String text, int color) {
      Font font = Minecraft.getInstance().font;
      context.text(font, text, right - font.width(text), y, color, false);
   }

   public static void bar(GuiGraphicsExtractor context, int x, int y, int width, float progress, int color) {
      float clamped = Math.max(0.0F, Math.min(1.0F, progress));
      context.fill(x, y, x + width, y + 2, 0x66201616);
      context.fill(x, y, x + Math.round(width * clamped), y + 2, color);
   }

   public static String trim(String text, int maxWidth) {
      Font font = Minecraft.getInstance().font;
      if (font.width(text) <= maxWidth) {
         return text;
      }

      String ellipsis = "...";
      int budget = maxWidth - font.width(ellipsis);
      StringBuilder builder = new StringBuilder();
      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (font.width(builder.toString() + c) > budget) {
            break;
         }

         builder.append(c);
      }

      return builder + ellipsis;
   }

   public static int textWidth(String text) {
      return Minecraft.getInstance().font.width(text);
   }
}

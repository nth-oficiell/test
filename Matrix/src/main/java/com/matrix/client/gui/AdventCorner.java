package com.matrix.client.gui;

import java.time.LocalDate;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/**
 * The little advent calendar pinned to the bottom-right corner of the ClickGUI window,
 * beside the winter corner. It mirrors the 24 doors of {@link AdventCalendarScreen} in
 * miniature: earlier doors are red, opened doors turn green, today's door pulses gold,
 * and a click anywhere on the card opens the full calendar.
 */
public final class AdventCorner {
   private static final int DOORS = 24;
   private static final int COLUMNS = 6;
   private static final int CELL = 11;
   private static final int GAP = 2;
   private static final int PAD = 7;
   private static final int HEADER = 12;
   public static final int WIDTH = COLUMNS * CELL + (COLUMNS - 1) * GAP + PAD * 2;
   public static final int HEIGHT = 4 * CELL + 3 * GAP + PAD * 2 + HEADER;
   private static final int MARGIN = 7;
   /** Keeps the card clear of the corner arc that lifts Santa's house. */
   private static final int BOTTOM_LIFT = 58;
   private static final int CARD = 0xE6160B0B;
   private static final int CARD_HOVER = 0xF01D0E0E;
   private static final int GOLD = 0xFFF2C14E;
   private static final int SNOW = 0xFFF2F7FA;
   private static final int RED = 0xFFB01818;
   private static final int RED_HOVER = 0xFFD42A2A;
   private static final int GREEN = 0xFF147A3C;
   private static final int LOCKED = 0xFF3B1616;
   private static float reveal;
   private static long lastNanos;

   private AdventCorner() {
   }

   public static boolean isVisible() {
      return AdventCalendarScreen.isAdventSeason();
   }

   private static int cardX(int screenWidth) {
      return (screenWidth - 620) / 2 + 620 - WIDTH - MARGIN;
   }

   private static int cardY(int screenHeight) {
      return (screenHeight - 360) / 2 + 360 - HEIGHT - MARGIN - BOTTOM_LIFT;
   }

   public static boolean contains(double mouseX, double mouseY, int screenWidth, int screenHeight) {
      if (!isVisible()) {
         return false;
      }

      int x = cardX(screenWidth);
      int y = cardY(screenHeight);
      return mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
   }

   /** Opens the full calendar when the click lands on the card. */
   public static boolean click(double mouseX, double mouseY, int screenWidth, int screenHeight) {
      if (!contains(mouseX, mouseY, screenWidth, screenHeight)) {
         return false;
      }

      MinecraftClient.getInstance().setScreen(new AdventCalendarScreen());
      return true;
   }

   public static void render(DrawContext context, int screenWidth, int screenHeight, double mouseX, double mouseY) {
      if (!isVisible()) {
         reveal = 0.0F;
         lastNanos = 0L;
         return;
      }

      long now = System.nanoTime();
      float delta = lastNanos == 0L ? 0.016F : Math.min(0.05F, (now - lastNanos) / 1.0E9F);
      lastNanos = now;
      reveal = reveal + (1.0F - reveal) * (1.0F - (float)Math.exp(-7.0F * delta));
      if (reveal > 0.999F) {
         reveal = 1.0F;
      }

      int slide = Math.round((1.0F - reveal) * 14.0F);
      int x = cardX(screenWidth) + slide;
      int y = cardY(screenHeight);
      boolean hovered = mouseX >= x && mouseX < x + WIDTH && mouseY >= y && mouseY < y + HEIGHT;
      context.fill(x, y, x + WIDTH, y + HEIGHT, hovered ? CARD_HOVER : CARD);
      context.fill(x, y, x + WIDTH, y + 1, GOLD);
      context.fill(x, y + HEIGHT - 1, x + WIDTH, y + HEIGHT, GREEN);

      String title = "ADVENT";
      String year = Integer.toString(LocalDate.now().getYear());
      context.drawText(MinecraftClient.getInstance().textRenderer, title, x + PAD, y + 4, hovered ? GOLD : SNOW, false);
      context.drawText(
         MinecraftClient.getInstance().textRenderer,
         year,
         x + WIDTH - PAD - MinecraftClient.getInstance().textRenderer.getWidth(year),
         y + 4,
         hovered ? GOLD : 0xFF9C8F8F,
         false
      );

      LocalDate today = LocalDate.now();
      int gridX = x + PAD;
      int gridY = y + HEADER + PAD - 3;
      int pulse = (int)(22.0F + 18.0F * (0.5F + 0.5F * (float)Math.sin(now / 2.4E8)));

      for (int day = 1; day <= DOORS; day++) {
         int column = (day - 1) % COLUMNS;
         int row = (day - 1) / COLUMNS;
         int cellX = gridX + column * (CELL + GAP);
         int cellY = gridY + row * (CELL + GAP);
         boolean unlocked = AdventCalendarScreen.isDoorUnlocked(day);
         boolean open = unlocked && AdventCalendarScreen.isDoorOpen(day);
         boolean isToday = today.getMonthValue() == 12 && today.getDayOfMonth() == day;
         int fill = open ? GREEN : !unlocked ? LOCKED : hovered ? RED_HOVER : RED;

         if (isToday) {
            context.fill(cellX - 1, cellY - 1, cellX + CELL + 1, cellY + CELL + 1, (pulse & 255) << 24 | GOLD & 16777215);
         }

         context.fill(cellX, cellY, cellX + CELL, cellY + CELL, fill);
         context.fill(cellX, cellY, cellX + CELL, cellY + 1, open || isToday ? GOLD : SNOW);
      }
   }
}

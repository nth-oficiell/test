package com.matrix.client.gui;

import com.matrix.client.config.MenuBackgrounds;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.Click;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.input.KeyInput;
import net.minecraft.text.Text;

/**
 * Christmas advent calendar: 24 doors, the door of the day (and every earlier
 * December day) can be opened once. Opened doors are saved per year in
 * config/matrixclient/advent.txt, and each door shows a small gift.
 */
public class AdventCalendarScreen extends Screen {
   private static final int DAYS = 24;
   private static final int COLUMNS = 6;
   private static final int CELL = 36;
   private static final int GAP = 6;
   private static final int PANEL_WIDTH = 320;
   private static final int PANEL_HEIGHT = 264;
   private static final int RED = 0xFFB01818;
   private static final int RED_HOVER = 0xFFD42A2A;
   private static final int GREEN = 0xFF147A3C;
   private static final int LOCKED = 0xFF3B1616;
   private static final int GOLD = 0xFFF2C14E;
   private static final int SNOW = 0xFFF2F7FA;
   private static final int BODY = 0xFFE8E4DA;
   private static final Path SAVE = FabricLoader.getInstance().getConfigDir().resolve("matrixclient").resolve("advent.txt");
   private static final Set<Integer> OPENED_CACHE = new HashSet<>();
   private static long openedCacheStamp = Long.MIN_VALUE;
   private static final String[] GIFTS = new String[]{
      "Un bonnet de pere noel pour ton skin",
      "Une canne a sucre (bon appetit)",
      "De la neige dans le ClickGUI",
      "Un cadeau de plus sous le sapin",
      "Ho ho ho !",
      "Un bonhomme de neige garde ton builder",
      "Du givre sur ton epee",
      "Une coupe de chocolat chaud",
      "Merry Crispmas !",
      "Un renne qui farm les sus chunks",
      "Une guirlande sur ton HUD",
      "Un sapin de 24 blocs",
      "Des chaussettes de noel pour ton inventaire",
      "Un lutin qui trie ta config",
      "Une boule de neige parfaite",
      "Un traineau pour le Nether",
      "Du pain d'epices en stack de 64",
      "Une cloche qui sonne au spawn",
      "Un flocon geant au-dessus de ta base",
      "Un calendrier de plus en plus beau",
      "Une brique de lait de renne",
      "Un feu de cheminee dans la GUI",
      "Le silence, la neige et un bon build",
      "Joyeux noel et bonne annee de builds !"
   };

   private final Set<Integer> opened = new LinkedHashSet<>();
   private final int year;
   private String message = "";

   public AdventCalendarScreen() {
      super(Text.literal("Advent Calendar"));
      this.year = LocalDate.now().getYear();
      this.load();
   }

   @Override
   public boolean shouldCloseOnEsc() {
      return true;
   }

   @Override
   public void render(DrawContext context, int mouseX, int mouseY, float delta) {
      MenuBackgrounds.draw(context, 1.0F);
      int panelX = (this.width - PANEL_WIDTH) / 2;
      int panelY = (this.height - PANEL_HEIGHT) / 2;
      context.fill(0, 0, this.width, this.height, 0x66000000);
      context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, 0xE6140A0A);
      context.fill(panelX, panelY, panelX + PANEL_WIDTH, panelY + 2, GOLD);
      context.fill(panelX, panelY + PANEL_HEIGHT - 2, panelX + PANEL_WIDTH, panelY + PANEL_HEIGHT, GREEN);

      String title = "Advent Calendar";
      context.drawText(this.textRenderer, title, this.width / 2 - this.textRenderer.getWidth(title) / 2, panelY + 12, GOLD, false);
      String subtitle = "December " + this.year + " - one door a day";
      context.drawText(this.textRenderer, subtitle, this.width / 2 - this.textRenderer.getWidth(subtitle) / 2, panelY + 28, BODY, false);

      int gridWidth = COLUMNS * CELL + (COLUMNS - 1) * GAP;
      int gridX = (this.width - gridWidth) / 2;
      int gridY = panelY + 50;

      for (int day = 1; day <= DAYS; day++) {
         int column = (day - 1) % COLUMNS;
         int row = (day - 1) / COLUMNS;
         int x = gridX + column * (CELL + GAP);
         int y = gridY + row * (CELL + GAP);
         boolean unlocked = this.isUnlocked(day);
         boolean isOpen = this.opened.contains(day);
         boolean hovered = mouseX >= x && mouseX < x + CELL && mouseY >= y && mouseY < y + CELL;
         int fill = isOpen ? GREEN : !unlocked ? LOCKED : hovered ? RED_HOVER : RED;
         context.fill(x, y, x + CELL, y + CELL, fill);
         context.fill(x, y, x + CELL, y + 3, isOpen ? GOLD : SNOW);
         String label = Integer.toString(day);
         context.drawText(
            this.textRenderer,
            label,
            x + CELL / 2 - this.textRenderer.getWidth(label) / 2,
            y + CELL / 2 - 4,
            isOpen ? GOLD : unlocked ? SNOW : 0xFF8A6A6A,
            false
         );
      }

      int textY = gridY + 4 * CELL + 3 * GAP + 10;
      String hint = this.message.isEmpty()
         ? (this.isDecember() ? "Click today's door (or an earlier one)" : "Doors open on December 1")
         : this.message;
      context.drawText(this.textRenderer, hint, this.width / 2 - this.textRenderer.getWidth(hint) / 2, textY, BODY, false);
   }

   @Override
   public boolean mouseClicked(Click click, boolean doubled) {
      int mouseX = (int)click.x();
      int mouseY = (int)click.y();
      int panelY = (this.height - PANEL_HEIGHT) / 2;
      int gridWidth = COLUMNS * CELL + (COLUMNS - 1) * GAP;
      int gridX = (this.width - gridWidth) / 2;
      int gridY = panelY + 50;

      for (int day = 1; day <= DAYS; day++) {
         int column = (day - 1) % COLUMNS;
         int row = (day - 1) / COLUMNS;
         int x = gridX + column * (CELL + GAP);
         int y = gridY + row * (CELL + GAP);
         if (mouseX < x || mouseX >= x + CELL || mouseY < y || mouseY >= y + CELL) {
            continue;
         }

         if (!this.isUnlocked(day)) {
            this.message = "Door " + day + " opens on December " + day;
            return true;
         }

         if (!this.opened.add(day)) {
            this.message = "Door " + day + " is already open";
            return true;
         }

         this.save();
         this.message = "Day " + day + ": " + GIFTS[(day - 1) % GIFTS.length];
         if (this.client != null && this.client.player != null) {
            this.client.player.sendMessage(Text.literal("\u00a7c[Advent]\u00a7r Day " + day + " - " + this.message), false);
         }

         return true;
      }

      return super.mouseClicked(click, doubled);
   }

   @Override
   public boolean keyPressed(KeyInput keyInput) {
      if (keyInput.key() == 256) {
         this.close();
         return true;
      }

      return super.keyPressed(keyInput);
   }

   private boolean isDecember() {
      return LocalDate.now().getMonthValue() == 12;
   }

   private boolean isUnlocked(int day) {
      LocalDate today = LocalDate.now();
      return today.getMonthValue() == 12 && today.getDayOfMonth() >= day;
   }

   /** December 1 to January 2, the window the client already treats as Christmas. */
   public static boolean isAdventSeason() {
      LocalDate today = LocalDate.now();
      return today.getMonthValue() == 12 || today.getMonthValue() == 1 && today.getDayOfMonth() <= 2;
   }

   public static boolean isDoorUnlocked(int day) {
      LocalDate today = LocalDate.now();
      return today.getMonthValue() == 12 && today.getDayOfMonth() >= day;
   }

   public static boolean isDoorOpen(int day) {
      long stamp;

      try {
         stamp = Files.exists(SAVE) ? Files.getLastModifiedTime(SAVE).toMillis() : 0L;
      } catch (Exception e) {
         stamp = 0L;
      }

      synchronized (OPENED_CACHE) {
         if (stamp != openedCacheStamp) {
            openedCacheStamp = stamp;
            OPENED_CACHE.clear();
            readOpened(OPENED_CACHE);
         }

         return OPENED_CACHE.contains(day);
      }
   }

   private void load() {
      readOpened(this.opened);
   }

   private static void readOpened(Set<Integer> target) {
      try {
         if (!Files.exists(SAVE)) {
            return;
         }

         List<String> lines = Files.readAllLines(SAVE);
         if (lines.isEmpty() || Integer.parseInt(lines.get(0).trim()) != LocalDate.now().getYear()) {
            return;
         }

         for (int i = 1; i < lines.size(); i++) {
            try {
               int day = Integer.parseInt(lines.get(i).trim());
               if (day >= 1 && day <= DAYS) {
                  target.add(day);
               }
            } catch (NumberFormatException e) {
            }
         }
      } catch (Exception e) {
      }
   }

   private void save() {
      try {
         Files.createDirectories(SAVE.getParent());
         List<String> lines = new ArrayList<>();
         lines.add(Integer.toString(this.year));
         for (int day : new HashSet<>(this.opened)) {
            lines.add(Integer.toString(day));
         }

         Files.write(SAVE, lines);
      } catch (IOException e) {
      }
   }
}

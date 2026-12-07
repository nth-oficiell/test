package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;

/**
 * Scores the current kit out of 100 (armor, weapon, bow, totems, heals, pearls) and shows
 * the two upgrades that would give the most points.
 */
public class LoadoutScore extends Module {
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Loadout card in the top-left corner", true);
   private final BooleanSetting tips = new BooleanSetting("Tips", "Show the two best upgrades", true);
   private int score;
   private String tipA = "";
   private String tipB = "";
   private int ticks;

   public LoadoutScore() {
      super("Loadout Score", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.hud, this.tips});
   }

   @Override
   protected void onReset() {
      if (mc.player == null || this.ticks++ % 10 != 0) {
         return;
      }

      List<String> advice = new ArrayList<>();
      int armor = this.armorScore(advice);
      int weapon = this.weaponScore(advice);
      int bow = this.bowScore(advice);
      int totems = this.totemScore(advice);
      int heals = this.healScore(advice);
      int pearls = this.pearlScore(advice);
      this.score = Math.min(100, armor + weapon + bow + totems + heals + pearls);
      this.tipA = advice.isEmpty() ? "" : advice.get(0);
      this.tipB = advice.size() > 1 ? advice.get(1) : "";
   }

   private int armorScore(List<String> advice) {
      EquipmentSlot[] slots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
      String[] names = new String[]{"helmet", "chestplate", "leggings", "boots"};
      int total = 0;

      for (int i = 0; i < slots.length; i++) {
         ItemStack stack = mc.player.getItemBySlot(slots[i]);
         String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
         int tier = materialTier(path);
         int points = tier + (stack.isEnchanted() ? 2 : 0);
         total += points;
         if (tier < 8) {
            advice.add("Upgrade your " + names[i] + " (+" + (8 - tier) + ")");
         } else if (!stack.isEnchanted()) {
            advice.add("Enchant your " + names[i] + " (+2)");
         }
      }

      return total;
   }

   private int weaponScore(List<String> advice) {
      ItemStack stack = mc.player.getMainHandItem();
      String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      int points = path.endsWith("_sword") ? materialTier(path) + 8 : path.endsWith("_axe") ? materialTier(path) + 4 : 0;
      if (points > 0 && stack.isEnchanted()) {
         points += 2;
      }

      if (points < 14) {
         advice.add("Bring a netherite sword (+" + (14 - points) + ")");
      }

      return points;
   }

   private int bowScore(List<String> advice) {
      for (int slot = 0; slot < 36; slot++) {
         String path = BuiltInRegistries.ITEM.getKey(mc.player.getInventory().getItem(slot).getItem()).getPath();
         if (path.equals("bow") || path.equals("crossbow")) {
            return 6;
         }
      }

      return 0;
   }

   private int totemScore(List<String> advice) {
      int count = 0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("totem_of_undying")) {
            count += stack.getCount();
         }
      }

      int points = Math.min(12, count * 3);
      if (count < 2) {
         advice.add("Carry 2 totems (+" + (6 - points) + ")");
      }

      return points;
   }

   private int healScore(List<String> advice) {
      int points = 0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
         if (path.equals("golden_apple")) {
            points += Math.min(6, stack.getCount() * 2);
         } else if (path.equals("enchanted_golden_apple")) {
            points += 6;
         }
      }

      points = Math.min(8, points);
      if (points == 0) {
         advice.add("Add golden apples (+6)");
      }

      return points;
   }

   private int pearlScore(List<String> advice) {
      int count = 0;

      for (int slot = 0; slot < 36; slot++) {
         ItemStack stack = mc.player.getInventory().getItem(slot);
         if (BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath().equals("ender_pearl")) {
            count += stack.getCount();
         }
      }

      int points = Math.min(4, count);
      if (count < 4) {
         advice.add("Grab " + (4 - count) + " more pearls (+" + (4 - points) + ")");
      }

      return points;
   }

   private static int materialTier(String path) {
      if (path.startsWith("netherite_")) {
         return 8;
      } else if (path.startsWith("diamond_")) {
         return 6;
      } else if (path.startsWith("iron_")) {
         return 4;
      } else if (path.startsWith("chainmail_") || path.startsWith("turtle_")) {
         return 3;
      } else if (path.startsWith("golden_") || path.startsWith("stone_")) {
         return 2;
      } else {
         return path.startsWith("wooden_") || path.startsWith("leather_") ? 1 : 0;
      }
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || mc.player == null) {
         return;
      }

      GuiGraphics context = tickProgress.drawContext;
      int width = 148;
      int height = this.tips.isEnabled() ? 66 : 42;
      int x = 6;
      int y = 6;
      int accent = 0xFFF2C14E;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, accent);
      context.drawString(mc.font, "LOADOUT", x + 6, y + 5, accent, false);
      String value = this.score + "/100";
      context.drawString(mc.font, value, x + width - 6 - mc.font.width(value), y + 5, 0xFFF2F7FA, false);
      int barWidth = width - 12;
      context.fill(x + 6, y + 17, x + 6 + barWidth, y + 20, 0xFF2A1A1A);
      context.fill(x + 6, y + 17, x + 6 + Math.round(barWidth * this.score / 100.0F), y + 20, accent);
      if (this.tips.isEnabled()) {
         if (!this.tipA.isEmpty()) {
            context.drawString(mc.font, this.tipA, x + 6, y + 28, 0xFFD8D2C8, false);
         }

         if (!this.tipB.isEmpty()) {
            context.drawString(mc.font, this.tipB, x + 6, y + 40, 0xFFA39A8E, false);
         }
      }
   }
}

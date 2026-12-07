package com.matrix.client.categories.misc;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.KillTracker;
import ai.auth.Module;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;

/**
 * A session card for long farm runs: time, kills, deaths, distance walked and the valuable
 * drops picked up since the session started. Everything is read from client state, and the
 * card resets when you change world.
 */
public class FarmReport extends Module {
   private static final Set<String> LOOT = Set.of(
      "diamond",
      "emerald",
      "gold_ingot",
      "iron_ingot",
      "netherite_scrap",
      "ancient_debris",
      "netherite_ingot",
      "diamond_block",
      "coal",
      "redstone",
      "lapis_lazuli",
      "quartz",
      "copper_ingot"
   );
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Farm card in the bottom-left corner", true);
   private final Map<String, Integer> lastCounts = new HashMap<>();
   private long startMs;
   private int killsBase;
   private int deaths;
   private double distance;
   private double lastX = Double.NaN;
   private double lastZ;
   private boolean wasDead;
   private int loot;
   private int ticks;
   private Object world;

   public FarmReport() {
      super("Farm Report", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.hud});
   }

   @Override
   protected void onEnable() {
      this.world = null;
   }

   @Override
   protected void onReset() {
      KillTracker.update();
      if (mc.player == null || mc.level == null) {
         return;
      }

      if (this.world != mc.level) {
         this.world = mc.level;
         this.startMs = System.currentTimeMillis();
         this.killsBase = KillTracker.getTotal();
         this.deaths = 0;
         this.distance = 0.0;
         this.loot = 0;
         this.lastX = Double.NaN;
         this.wasDead = false;
         this.ticks = 0;
         this.lastCounts.clear();
      }

      double x = mc.player.getX();
      double z = mc.player.getZ();
      if (!Double.isNaN(this.lastX)) {
         double dx = x - this.lastX;
         double dz = z - this.lastZ;
         double step = Math.sqrt(dx * dx + dz * dz);
         if (step < 10.0) {
            this.distance += step;
         }
      }

      this.lastX = x;
      this.lastZ = z;
      boolean dead = mc.player.isDeadOrDying() || mc.player.getHealth() <= 0.0F;
      if (dead && !this.wasDead) {
         this.deaths++;
      }

      this.wasDead = dead;
      if (this.ticks++ % 20 == 0) {
         this.scanLoot();
      }
   }

   private void scanLoot() {
      Map<String, Integer> counts = new HashMap<>();

      for (int slot = 0; slot < 36; slot++) {
         this.addLoot(counts, mc.player.getInventory().getItem(slot));
      }

      this.addLoot(counts, mc.player.getOffhandItem());

      for (Map.Entry<String, Integer> entry : counts.entrySet()) {
         int delta = entry.getValue() - this.lastCounts.getOrDefault(entry.getKey(), 0);
         if (delta > 0) {
            this.loot += delta;
         }
      }

      this.lastCounts.clear();
      this.lastCounts.putAll(counts);
   }

   private void addLoot(Map<String, Integer> counts, ItemStack stack) {
      if (stack.isEmpty()) {
         return;
      }

      String path = BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath();
      if (LOOT.contains(path)) {
         counts.merge(path, stack.getCount(), Integer::sum);
      }
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || mc.player == null) {
         return;
      }

      GuiGraphicsExtractor context = tickProgress.drawContext;
      int width = 176;
      int height = 62;
      int x = 6;
      int y = mc.getWindow().getGuiScaledHeight() - height - 6;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFF147A3C);
      context.text(mc.font, "FARM", x + 6, y + 5, 0xFF7CD992, false);
      long seconds = Math.max(0L, (System.currentTimeMillis() - this.startMs) / 1000L);
      String time = seconds < 3600L
         ? seconds / 60L + "m " + String.format("%02d", seconds % 60L) + "s"
         : seconds / 3600L + "h " + String.format("%02d", seconds % 3600L / 60L) + "m";
      String walked = this.distance < 1000.0 ? Math.round(this.distance) + "m" : String.format("%.1fk", this.distance / 1000.0);
      this.cell(context, x + 6, y + 18, "Time", time);
      this.cell(context, x + 94, y + 18, "Walked", walked);
      this.cell(context, x + 6, y + 31, "Kills", Integer.toString(KillTracker.getTotal() - this.killsBase));
      this.cell(context, x + 94, y + 31, "Deaths", Integer.toString(this.deaths));
      this.cell(context, x + 6, y + 44, "Loot", Integer.toString(this.loot));
   }

   private void cell(GuiGraphicsExtractor context, int x, int y, String label, String value) {
      context.text(mc.font, label, x, y, 0xFFA39A8E, false);
      context.text(mc.font, value, x + 42, y, 0xFFF2F7FA, false);
   }
}

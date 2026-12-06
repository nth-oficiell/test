package com.matrix.client.categories.misc;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.PlayerListEntry;

/**
 * Sixty seconds of latency, one bar per second, with tick stalls marked at the bottom of the
 * graph: you can tell your lag from the server's at a glance.
 */
public class LagGraph extends Module {
   private static final int SAMPLES = 60;
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Graph in the bottom-right corner", true);
   private final List<Integer> pings = new ArrayList<>();
   private final List<Integer> stalls = new ArrayList<>();
   private long lastTick;
   private long lastSample;
   private int stallAccum;
   private int stallTotal;

   public LagGraph() {
      super("Lag Graph", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.hud});
   }

   @Override
   protected void onEnable() {
      this.pings.clear();
      this.stalls.clear();
      this.lastTick = 0L;
      this.lastSample = 0L;
      this.stallAccum = 0;
      this.stallTotal = 0;
   }

   @Override
   protected void onReset() {
      if (mc.player == null) {
         return;
      }

      long now = System.nanoTime();
      if (this.lastTick != 0L && (now - this.lastTick) / 1000000L > 120L) {
         this.stallAccum++;
         this.stallTotal++;
      }

      this.lastTick = now;
      long millis = System.currentTimeMillis();
      if (this.lastSample == 0L) {
         this.lastSample = millis;
      }

      if (millis - this.lastSample >= 1000L) {
         this.lastSample = millis;
         this.pings.add(this.ping());
         this.stalls.add(this.stallAccum);
         this.stallAccum = 0;
         while (this.pings.size() > SAMPLES) {
            this.pings.remove(0);
            this.stalls.remove(0);
         }
      }
   }

   private int ping() {
      if (mc.getNetworkHandler() == null || mc.player == null) {
         return 0;
      }

      PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
      return entry == null ? 0 : Math.max(0, entry.getLatency());
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || mc.player == null || this.pings.isEmpty()) {
         return;
      }

      DrawContext context = tickProgress.drawContext;
      int width = 150;
      int height = 54;
      int x = mc.getWindow().getScaledWidth() - width - 6;
      int y = mc.getWindow().getScaledHeight() - height - 6;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFF8B7CF6);
      int ping = this.pings.get(this.pings.size() - 1);
      context.drawText(mc.textRenderer, "LAG", x + 6, y + 5, 0xFF8B7CF6, false);
      String value = ping + "ms · " + this.stallTotal + " stalls";
      context.drawText(mc.textRenderer, value, x + width - 6 - mc.textRenderer.getWidth(value), y + 5, 0xFF9AA3AD, false);

      int graphY = y + 20;
      int graphHeight = 22;
      int step = 2;

      for (int i = 0; i < this.pings.size(); i++) {
         int sample = this.pings.get(i);
         int barX = x + 6 + i * step;
         int barHeight = Math.min(graphHeight, Math.max(1, sample / 12));
         int color = sample < 80 ? 0xFF3BE07A : sample < 160 ? 0xFFE0B13B : 0xFFE0574B;
         context.fill(barX, graphY + graphHeight - barHeight, barX + 1, graphY + graphHeight, color);
      }

      for (int i = 0; i < this.stalls.size(); i++) {
         if (this.stalls.get(i) > 0) {
            int barX = x + 6 + i * step;
            context.fill(barX, graphY + graphHeight + 2, barX + 1, graphY + graphHeight + 5, 0xFFE0574B);
         }
      }

      context.drawText(mc.textRenderer, "60s", x + 6, y + height - 11, 0xFF6E6862, false);
   }
}

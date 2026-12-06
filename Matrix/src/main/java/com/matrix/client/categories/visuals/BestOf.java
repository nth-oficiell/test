package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.KillTracker;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.gui.DrawContext;

/**
 * Keeps the five best moments of the session: every kill is scored (combo, low health),
 * and the card shows the top five with their time in the session.
 */
public class BestOf extends Module {
   private static final int MAX = 5;
   private static final long COMBO_WINDOW_MS = 3000L;
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Top moments card in the top-right corner", true);
   private final List<Moment> moments = new ArrayList<>();
   private long sessionStart;
   private long lastSeen;
   private long lastKill;
   private long comboStart;
   private int combo;

   public BestOf() {
      super("Best Of", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.hud});
   }

   @Override
   protected void onEnable() {
      this.moments.clear();
      this.sessionStart = System.currentTimeMillis();
      this.lastSeen = this.sessionStart;
      this.lastKill = 0L;
      this.combo = 0;
   }

   @Override
   protected void onReset() {
      KillTracker.update();
      if (mc.player == null) {
         return;
      }

      long now = System.currentTimeMillis();
      int newKills = 0;

      for (KillTracker.Kill kill : KillTracker.getKills()) {
         if (kill.ms > this.lastSeen) {
            newKills++;
         }
      }

      if (newKills > 0) {
         this.lastSeen = now;
         if (now - this.lastKill <= COMBO_WINDOW_MS) {
            this.combo += newKills;
         } else {
            this.combo = newKills;
            this.comboStart = now;
         }

         this.lastKill = now;
         boolean low = mc.player.getHealth() <= 6.0F;
         int score = 10 * newKills + 6 * Math.max(0, this.combo - 1) + (low ? 10 : 0);
         String label = (this.combo > 1 ? "KILL x" + this.combo : "KILL") + (low ? " · LOW HP" : "");
         this.remember(new Moment(now, this.comboStart, score, label));
      } else if (now - this.lastKill > COMBO_WINDOW_MS) {
         this.combo = 0;
      }
   }

   private void remember(Moment moment) {
      this.moments.add(moment);
      this.moments.sort(Comparator.comparingInt(value -> -value.score));
      while (this.moments.size() > MAX) {
         this.moments.remove(this.moments.size() - 1);
      }
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || this.moments.isEmpty() || mc.player == null) {
         return;
      }

      DrawContext context = tickProgress.drawContext;
      int width = 196;
      int height = 14 + this.moments.size() * 11;
      int x = mc.getWindow().getScaledWidth() - width - 6;
      int y = 6;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFFF2C14E);
      context.drawText(mc.textRenderer, "BEST OF", x + 6, y + 5, 0xFFF2C14E, false);

      for (int i = 0; i < this.moments.size(); i++) {
         Moment moment = this.moments.get(i);
         int rowY = y + 16 + i * 11;
         String rank = Integer.toString(i + 1);
         context.drawText(mc.textRenderer, rank, x + 6, rowY, 0xFF9C8F8F, false);
         context.drawText(mc.textRenderer, format(moment.at - this.sessionStart), x + 18, rowY, 0xFFA39A8E, false);
         context.drawText(mc.textRenderer, moment.label, x + 56, rowY, 0xFFF2F7FA, false);
         String score = Integer.toString(moment.score);
         context.drawText(
            mc.textRenderer, score, x + width - 6 - mc.textRenderer.getWidth(score), rowY, 0xFF7CD992, false
         );
      }
   }

   private static String format(long millis) {
      long seconds = Math.max(0L, millis / 1000L);
      return seconds < 3600L
         ? seconds / 60L + "m " + String.format("%02d", seconds % 60L)
         : seconds / 3600L + "h " + String.format("%02d", seconds % 3600L / 60L);
   }

   private static final class Moment {
      private final long ms;
      private final long at;
      private final int score;
      private final String label;

      Moment(long ms, long at, int score, String label) {
         this.ms = ms;
         this.at = at;
         this.score = score;
         this.label = label;
      }
   }
}

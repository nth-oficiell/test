package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ColorSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.KillTracker;
import ai.auth.Module;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.particle.DustParticleEffect;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.sound.SoundEvents;
import net.minecraft.util.math.random.Random;

/**
 * A signature burst on every kill, with a combo counter that climbs while the kills
 * keep coming. Kills are attributed by {@link KillTracker} from the damage packets the
 * client already reads, so nothing extra is sent to the server.
 */
public class KillEffects extends Module {
   private final BooleanSetting burst = new BooleanSetting("Burst", "A dust burst where the kill landed", true);
   private final BooleanSetting sound = new BooleanSetting("Sound", "A chime that rises with the combo", true);
   private final BooleanSetting comboHud = new BooleanSetting("Combo", "Show the kill combo in the middle of the screen", true);
   private final ColorSetting color = new ColorSetting("Color", "Burst and combo colour", -872114);
   private final DoubleSetting comboTime = new DoubleSetting("Combo Time", "Seconds before the combo resets", 4.0, 1.0, 10.0, 0.5);
   private int combo;
   private long comboUntil;
   private long lastKill;
   private long lastSeen;

   public KillEffects() {
      super("Kill Effects", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.burst, this.sound, this.comboHud, this.color, this.comboTime});
   }

   @Override
   protected void onEnable() {
      this.combo = 0;
      this.lastSeen = System.currentTimeMillis();
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         this.combo = 0;
         return;
      }

      KillTracker.update();
      long now = System.currentTimeMillis();

      for (KillTracker.Kill kill : KillTracker.getKills()) {
         if (kill.ms > this.lastSeen) {
            this.reward(kill.x, kill.y, kill.z);
         }
      }

      this.lastSeen = now;
      if (this.combo > 0 && now > this.comboUntil) {
         this.combo = 0;
      }
   }

   private void reward(double x, double y, double z) {
      long now = System.currentTimeMillis();
      long window = (long)(this.comboTime.getValue() * 1000.0);
      this.combo = now - this.lastKill <= window ? this.combo + 1 : 1;
      this.lastKill = now;
      this.comboUntil = now + window;

      if (this.burst.isEnabled() && mc.world != null && mc.player != null) {
         Random random = mc.player.getRandom();
         int rgb = this.color.getColor() & 16777215;

         for (int i = 0; i < 26; i++) {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double radius = 0.2 + random.nextDouble() * 0.7;
            mc.world.addParticleClient(
               new DustParticleEffect(rgb, 1.4F),
               x + Math.cos(angle) * radius,
               y + 0.9 + random.nextDouble() * 0.6,
               z + Math.sin(angle) * radius,
               Math.cos(angle) * 0.18,
               0.12 + random.nextDouble() * 0.3,
               Math.sin(angle) * 0.18
            );
         }

         for (int i = 0; i < 6; i++) {
            mc.world.addParticleClient(
               ParticleTypes.CRIT,
               x + (random.nextDouble() - 0.5) * 0.8,
               y + 1.0 + random.nextDouble() * 0.5,
               z + (random.nextDouble() - 0.5) * 0.8,
               0.0,
               0.08 + random.nextDouble() * 0.12,
               0.0
            );
         }
      }

      if (this.sound.isEnabled() && mc.player != null) {
         mc.player.playSound(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.55F, Math.min(2.0F, 0.9F + this.combo * 0.07F));
      }
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.comboHud.isEnabled() || this.combo <= 0 || mc.player == null) {
         return;
      }

      long remaining = this.comboUntil - System.currentTimeMillis();
      if (remaining <= 0L) {
         return;
      }

      float fade = Math.min(1.0F, remaining / 450.0F);
      DrawContext context = tickProgress.drawContext;
      int screenWidth = mc.getWindow().getScaledWidth();
      int screenHeight = mc.getWindow().getScaledHeight();
      String label = this.combo > 1 ? "KILL x" + this.combo : "KILL";
      int textWidth = mc.textRenderer.getWidth(label);
      int centerX = screenWidth / 2;
      int centerY = screenHeight / 2 - 52;
      int alpha = (int)(fade * 235.0F);
      int accent = (alpha << 24) | this.color.getColor() & 16777215;
      context.fill(centerX - textWidth / 2 - 10, centerY - 4, centerX + textWidth / 2 + 10, centerY + 18, accent);
      context.fill(
         centerX - textWidth / 2 - 8, centerY - 2, centerX + textWidth / 2 + 8, centerY + 16, (alpha << 24) | 1118481
      );
      context.drawText(
         mc.textRenderer,
         label,
         centerX - textWidth / 2,
         centerY + 2,
         (Math.min(255, alpha + 20) << 24) | 15913550,
         true
      );
   }
}

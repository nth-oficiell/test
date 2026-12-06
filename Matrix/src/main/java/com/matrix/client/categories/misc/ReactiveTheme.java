package com.matrix.client.categories.misc;

import com.matrix.client.categories.theme.ThemeCustomizer;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;

/**
 * Drives the client accent from the world: warm gold by day, indigo at night, and a
 * drift toward red as health drops. The user's own accent comes back when it is turned off.
 */
public class ReactiveTheme extends Module {
   private final BooleanSetting dayNight = new BooleanSetting("Day / Night", "Warm gold by day, indigo at night", true);
   private final BooleanSetting healthTint = new BooleanSetting("Health Tint", "Drift toward red when your health drops", true);
   private final DoubleSetting speed = new DoubleSetting("Speed", "How fast the accent follows the world", 0.4, 0.05, 1.0, 0.05);
   private int current;
   private int previous;
   private boolean stored;
   private int ticks;

   public ReactiveTheme() {
      super("Reactive Theme", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.dayNight, this.healthTint, this.speed});
   }

   @Override
   protected void onEnable() {
      ThemeCustomizer theme = ThemeCustomizer.singleton;
      if (theme != null) {
         this.previous = theme.main.getColor();
         this.current = this.previous;
         this.stored = true;
      }
   }

   @Override
   protected void onDisable() {
      ThemeCustomizer theme = ThemeCustomizer.singleton;
      if (theme != null && this.stored) {
         theme.main.setColor(this.previous);
      }

      this.stored = false;
   }

   @Override
   protected void onReset() {
      ThemeCustomizer theme = ThemeCustomizer.singleton;
      if (theme == null || this.ticks++ % 4 != 0) {
         return;
      }

      if (!this.stored) {
         this.previous = theme.main.getColor();
         this.current = this.previous;
         this.stored = true;
      }

      this.current = lerpColor(this.current, this.targetColor(), (float)this.speed.getValue() * 0.35F);
      if (colorDistance(this.current, theme.main.getColor()) >= 3) {
         theme.main.setColor(this.current);
      }
   }

   private int targetColor() {
      float hue = 0.11F;
      if (this.dayNight.isEnabled() && mc.world != null && mc.world.getTimeOfDay() % 24000L >= 13000L) {
         hue = 0.64F;
      }

      float lightness = 0.58F;
      if (this.healthTint.isEnabled() && mc.player != null) {
         float health = mc.player.getHealth() / Math.max(1.0F, mc.player.getMaxHealth());
         float low = Math.max(0.0F, 1.0F - health * 1.7F);
         if (low > 0.0F) {
            hue = mixHue(hue, 0.0F, low);
         }

         if (mc.player.hurtTime > 0) {
            lightness = Math.min(0.85F, lightness + 0.2F);
         }
      }

      return hslToRgb(hue, 0.7F, lightness);
   }

   private static float mixHue(float from, float to, float amount) {
      float delta = to - from;
      if (delta > 0.5F) {
         delta -= 1.0F;
      } else if (delta < -0.5F) {
         delta += 1.0F;
      }

      float result = from + delta * amount;
      return result - (float)Math.floor(result);
   }

   private static int lerpColor(int from, int to, float amount) {
      int a = lerpChannel(from >> 24 & 255, to >> 24 & 255, amount);
      int r = lerpChannel(from >> 16 & 255, to >> 16 & 255, amount);
      int g = lerpChannel(from >> 8 & 255, to >> 8 & 255, amount);
      int b = lerpChannel(from & 255, to & 255, amount);
      return a << 24 | r << 16 | g << 8 | b;
   }

   private static int lerpChannel(int from, int to, float amount) {
      return Math.max(0, Math.min(255, Math.round(from + (to - from) * amount)));
   }

   private static int colorDistance(int first, int second) {
      return Math.max(
         Math.abs((first >> 16 & 255) - (second >> 16 & 255)),
         Math.max(Math.abs((first >> 8 & 255) - (second >> 8 & 255)), Math.abs((first & 255) - (second & 255)))
      );
   }

   private static int hslToRgb(float hue, float saturation, float lightness) {
      hue = hue - (float)Math.floor(hue);
      float q = lightness < 0.5F ? lightness * (1.0F + saturation) : lightness + saturation - lightness * saturation;
      float p = 2.0F * lightness - q;
      float r = hueToChannel(p, q, hue + 1.0F / 3.0F);
      float g = hueToChannel(p, q, hue);
      float b = hueToChannel(p, q, hue - 1.0F / 3.0F);
      return 0xFF000000 | clamp255(r) << 16 | clamp255(g) << 8 | clamp255(b);
   }

   private static float hueToChannel(float p, float q, float t) {
      t = t - (float)Math.floor(t);
      if (t < 1.0F / 6.0F) {
         return p + (q - p) * 6.0F * t;
      } else if (t < 0.5F) {
         return q;
      } else {
         return t < 2.0F / 3.0F ? p + (q - p) * (2.0F / 3.0F - t) * 6.0F : p;
      }
   }

   private static int clamp255(float value) {
      return Math.max(0, Math.min(255, Math.round(value * 255.0F)));
   }
}

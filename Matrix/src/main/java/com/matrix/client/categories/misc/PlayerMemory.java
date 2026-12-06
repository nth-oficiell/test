package com.matrix.client.categories.misc;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.math.Vec3d;

/**
 * Remembers where you last saw other players: name, dimension, position and how long ago.
 * The card keeps the six most recent sightings, so you know who was farming where.
 */
public class PlayerMemory extends Module {
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Last-seen card on the left", true);
   private final DoubleSetting range = new DoubleSetting("Range", "Blocks within which a sighting is recorded", 96.0, 16.0, 256.0, 8.0);
   private final DoubleSetting forget = new DoubleSetting("Forget After", "Minutes before a sighting is dropped", 10.0, 1.0, 60.0, 1.0);
   private final Map<String, Seen> seen = new HashMap<>();
   private int counter;

   public PlayerMemory() {
      super("Player Memory", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.hud, this.range, this.forget});
   }

   @Override
   protected void onDisable() {
      this.seen.clear();
      this.counter = 0;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         return;
      }

      long now = System.currentTimeMillis();
      long lifetime = (long)(this.forget.getValue() * 60000.0);
      this.seen.values().removeIf(value -> now - value.ms > lifetime);
      if (++this.counter < 20) {
         return;
      }

      this.counter = 0;
      String dimension = mc.world.getRegistryKey().getValue().toString();
      double max = this.range.getValue() * this.range.getValue();

      for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
         if (player == mc.player || !player.isAlive()) {
            continue;
         }

         if (player.squaredDistanceTo(mc.player) > max) {
            continue;
         }

         this.seen.put(
            player.getName().getString(), new Seen(player.getX(), player.getY(), player.getZ(), dimension, now)
         );
      }
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || this.seen.isEmpty() || mc.player == null) {
         return;
      }

      long now = System.currentTimeMillis();
      String dimension = mc.world == null ? "" : mc.world.getRegistryKey().getValue().toString();
      List<Map.Entry<String, Seen>> rows = this.seen.entrySet().stream()
         .sorted(Comparator.comparingLong(value -> -value.getValue().ms))
         .limit(6L)
         .toList();
      DrawContext context = tickProgress.drawContext;
      int width = 186;
      int height = 16 + rows.size() * 11;
      int x = 6;
      int y = 210;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFF8B7CF6);
      context.drawText(mc.textRenderer, "LAST SEEN", x + 6, y + 5, 0xFF8B7CF6, false);
      String count = rows.size() + "×";
      context.drawText(mc.textRenderer, count, x + width - 6 - mc.textRenderer.getWidth(count), y + 5, 0xFF9C8F8F, false);

      for (int i = 0; i < rows.size(); i++) {
         Map.Entry<String, Seen> entry = rows.get(i);
         Seen value = entry.getValue();
         int rowY = y + 16 + i * 11;
         String name = entry.getKey();
         if (name.length() > 12) {
            name = name.substring(0, 12);
         }

         context.drawText(mc.textRenderer, name, x + 6, rowY, 0xFFF2F7FA, false);
         String ago = ago(now - value.ms);
         context.drawText(mc.textRenderer, ago, x + 96, rowY, 0xFF9C8F8F, false);
         String distance = value.dimension.equals(dimension)
            ? Math.round(mc.player.getEntityPos().distanceTo(new Vec3d(value.x, value.y, value.z))) + "m"
            : "other dim";
         context.drawText(
            mc.textRenderer, distance, x + width - 6 - mc.textRenderer.getWidth(distance), rowY, 0xFFA39A8E, false
         );
      }
   }

   private static String ago(long millis) {
      long seconds = millis / 1000L;
      return seconds < 60L ? seconds + "s" : seconds < 3600L ? seconds / 60L + "m" : seconds / 3600L + "h";
   }

   private static final class Seen {
      private final double x;
      private final double y;
      private final double z;
      private final String dimension;
      private final long ms;

      Seen(double x, double y, double z, String dimension, long ms) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.dimension = dimension;
         this.ms = ms;
      }
   }
}

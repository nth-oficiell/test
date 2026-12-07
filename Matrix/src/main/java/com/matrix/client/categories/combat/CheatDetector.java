package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.Entity;
import net.minecraft.text.Text;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

/**
 * Watches the players around you for cheat-looking behaviour: impossible yaw snaps, hits from
 * beyond reach, and hits while not facing you. Each player gets a confidence score.
 *
 * These are heuristics on client-visible data, not proof: high ping and packet loss look like
 * reach, and a fast flick looks like a snap.
 */
public class CheatDetector extends Module {
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Suspect card on the right", true);
   private final BooleanSetting chat = new BooleanSetting("Chat Warning", "Warn once when a player crosses 60", true);
   private final DoubleSetting reachLimit = new DoubleSetting("Reach Limit", "Hits from further than this are suspicious", 3.6, 3.0, 6.0, 0.1);
   private final Map<String, Data> data = new HashMap<>();
   private Object lastWorld;

   public CheatDetector() {
      super("Cheat Detector", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.hud, this.chat, this.reachLimit});
   }

   @Override
   protected void onDisable() {
      this.data.clear();
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         return;
      }

      if (this.lastWorld != mc.world) {
         this.lastWorld = mc.world;
         this.data.clear();
      }

      for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
         if (player == mc.player) {
            continue;
         }

         if (player.squaredDistanceTo(mc.player) > 1600.0) {
            continue;
         }

         Data value = this.data.computeIfAbsent(player.getName().getString(), name -> new Data());
         float delta = Math.abs(MathHelper.wrapDegrees(player.getYaw() - value.lastYaw));
         if (delta > 55.0F) {
            value.snaps++;
         }

         value.lastYaw = player.getYaw();
         value.ticks++;
      }

      this.checkIncomingHit();
      this.data.values().removeIf(value -> value.hits == 0 && value.ticks > 2400);
   }

   private void checkIncomingHit() {
      if (mc.player.hurtTime != 10) {
         return;
      }

      Entity attacker = mc.player.getAttacker();
      if (!(attacker instanceof AbstractClientPlayerEntity player) || player == mc.player) {
         return;
      }

      Data value = this.data.computeIfAbsent(player.getName().getString(), name -> new Data());
      value.hits++;
      Vec3d eye = mc.player.getEntityPos();
      double distance = eye.distanceTo(player.getEntityPos());
      if (distance > value.maxDistance) {
         value.maxDistance = distance;
      }

      if (distance > this.reachLimit.getValue()) {
         value.reach++;
      }

      Vec3d toMe = eye.subtract(player.getEntityPos()).normalize();
      double dot = player.getRotationVec(1.0F).normalize().dotProduct(toMe);
      if (dot < 0.5) {
         value.noLook++;
      }

      int score = this.score(value);
      if (score >= 60 && !value.warned && this.chat.isEnabled()) {
         value.warned = true;
         mc.inGameHud
            .getChatHud()
            .addMessage(Text.literal("§8[§cCheat Detector§8] §7" + player.getName().getString() + " §c" + score + "% §7suspect · " + this.reasons(value)));
      }
   }

   private int score(Data value) {
      int snaps = value.ticks == 0 ? 0 : value.snaps * 1200 / value.ticks;
      return Math.min(100, value.reach * 30 + value.noLook * 12 + Math.min(35, snaps / 3));
   }

   private String reasons(Data value) {
      StringBuilder builder = new StringBuilder();
      if (value.reach > 0) {
         builder.append("reach ").append(String.format("%.1f", value.maxDistance));
      }

      if (value.noLook > 0) {
         builder.append(builder.length() == 0 ? "" : " · ").append("no aim");
      }

      if (value.snaps > 0) {
         builder.append(builder.length() == 0 ? "" : " · ").append("snaps");
      }

      return builder.length() == 0 ? "activity" : builder.toString();
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || this.data.isEmpty() || mc.player == null) {
         return;
      }

      List<Map.Entry<String, Data>> rows = new ArrayList<>();
      for (Map.Entry<String, Data> entry : this.data.entrySet()) {
         if (this.score(entry.getValue()) >= 25) {
            rows.add(entry);
         }
      }

      if (rows.isEmpty()) {
         return;
      }

      rows.sort(Comparator.comparingInt(entry -> -this.score(entry.getValue())));
      int count = Math.min(5, rows.size());
      DrawContext context = tickProgress.drawContext;
      int width = 210;
      int height = 16 + count * 11;
      int x = mc.getWindow().getScaledWidth() - width - 6;
      int y = 170;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFFE0574B);
      context.drawText(mc.textRenderer, "SUSPECTS", x + 6, y + 5, 0xFFE0574B, false);

      for (int i = 0; i < count; i++) {
         Map.Entry<String, Data> entry = rows.get(i);
         String name = entry.getKey();
         if (name.length() > 11) {
            name = name.substring(0, 11);
         }

         int rowY = y + 16 + i * 11;
         context.drawText(mc.textRenderer, name, x + 6, rowY, 0xFFF2F7FA, false);
         String percent = this.score(entry.getValue()) + "%";
         context.drawText(mc.textRenderer, percent, x + 86, rowY, 0xFFE0574B, false);
         context.drawText(mc.textRenderer, this.reasons(entry.getValue()), x + 116, rowY, 0xFF9C8F8F, false);
      }
   }

   private static final class Data {
      private float lastYaw;
      private int snaps;
      private int ticks;
      private int hits;
      private int reach;
      private int noLook;
      private double maxDistance;
      private boolean warned;
   }
}

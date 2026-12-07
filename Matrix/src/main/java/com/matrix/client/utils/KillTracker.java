package com.matrix.client.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;

/**
 * Attributes kills to the local player using the damage packets the client already reads
 * ({@link EntityDamageUtils}), so no extra packet is ever sent. One update per game tick,
 * shared by every module that needs it.
 */
public final class KillTracker {
   private static final int DAMAGE_WINDOW_TICKS = 80;
   private static final int KILL_WINDOW_TICKS = 40;
   private static final long KEEP_MS = 10000L;
   private static final Map<Integer, double[]> MARKS = new HashMap<>();
   private static final List<Kill> KILLS = new ArrayList<>();
   private static long lastTick = Long.MIN_VALUE;
   private static Object lastWorld;
   private static int total;

   private KillTracker() {
   }

   public static void update() {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player == null || mc.level == null) {
         MARKS.clear();
         return;
      }

      if (mc.level != lastWorld) {
         lastWorld = mc.level;
         MARKS.clear();
         KILLS.clear();
         lastTick = Long.MIN_VALUE;
      }

      long tick = mc.level.getGameTime();
      if (tick == lastTick) {
         return;
      }

      lastTick = tick;
      AABB box = mc.player.getBoundingBox().inflate(32.0);

      for (LivingEntity living : mc.level.getEntitiesOfClass(LivingEntity.class, box, entity -> entity != mc.player)) {
         if (EntityDamageUtils.getMin(living.getId()) <= DAMAGE_WINDOW_TICKS) {
            double[] mark = MARKS.get(living.getId());
            if (mark == null) {
               mark = new double[4];
               MARKS.put(living.getId(), mark);
            }

            mark[0] = living.getX();
            mark[1] = living.getY();
            mark[2] = living.getZ();
            mark[3] = tick;
         }
      }

      Iterator<Map.Entry<Integer, double[]>> iterator = MARKS.entrySet().iterator();

      while (iterator.hasNext()) {
         Map.Entry<Integer, double[]> entry = iterator.next();
         Entity entity = mc.level.getEntity(entry.getKey());
         boolean unloaded = entity == null;
         boolean dead = entity != null
            && (entity.isRemoved() || entity instanceof LivingEntity living && (living.isDeadOrDying() || living.getHealth() <= 0.0F));
         if (unloaded || dead) {
            iterator.remove();
            double[] mark = entry.getValue();
            // A player who left the chunk is not a kill; only a death we actually saw counts.
            if (!unloaded && tick - (long)mark[3] <= KILL_WINDOW_TICKS) {
               KILLS.add(new Kill(mark[0], mark[1], mark[2], System.currentTimeMillis()));
               total++;
            }
         }
      }

      long now = System.currentTimeMillis();
      KILLS.removeIf(kill -> now - kill.ms > KEEP_MS);
   }

   /** Every kill still kept for effects (last ten seconds), oldest first. */
   public static List<Kill> getKills() {
      return KILLS;
   }

   public static int getTotal() {
      return total;
   }

   public static void reset() {
      MARKS.clear();
      KILLS.clear();
      total = 0;
      lastTick = Long.MIN_VALUE;
      lastWorld = null;
   }

   public static final class Kill {
      public final double x;
      public final double y;
      public final double z;
      public final long ms;

      Kill(double x, double y, double z, long ms) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.ms = ms;
      }
   }
}

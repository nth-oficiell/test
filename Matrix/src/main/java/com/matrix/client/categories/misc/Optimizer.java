package com.matrix.client.categories.misc;

import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.KeybindSetting;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.utils.IconsPngType;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import net.minecraft.client.render.Camera;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;

/**
 * Client performance module. Every setting here is consumed by a hot path:
 * the scan budget by {@link com.matrix.client.utils.ChunkScanScheduler}, the particle
 * cap by {@code MixinParticleManager}, the culling distances by the entity and block
 * entity render managers, and the profiler by {@link ai.auth.ModuleRegistry}.
 */
public class Optimizer extends Module {
   private static final double SMOOTHING = 0.05D;
   private static volatile Optimizer instance;

   private static double tickAverageMs;
   private static double render3DAverageMs;
   private static double render2DAverageMs;
   private static double tickPeakMs;
   private static double render3DPeakMs;
   private static double render2DPeakMs;
   private static long tickSamples;
   private static long render3DSamples;
   private static long render2DSamples;
   private static int culledEntities;
   private static int culledBlockEntities;

   private static int particleTick = Integer.MIN_VALUE;
   private static int particleCount;
   private static int viewAngleCache = -1;
   private static double viewCosCache = 0.0D;
   private static final long SESSION_START_MS = System.currentTimeMillis();
   private static long lowFpsSinceMs;
   private static long lastLowFpsReportMs;
   private static int lowFpsReports;
   private static float peakFrameRate;

   private final BooleanSetting entityCull;
   private final IntegerSetting entityCullDistance;
   private final BooleanSetting cullPlayers;
   private final BooleanSetting viewCull;
   private final IntegerSetting viewAngle;
   private final BooleanSetting blockEntityCull;
   private final IntegerSetting blockEntityCullDistance;
   private final BooleanSetting scanBudgetEnabled;
   private final IntegerSetting scanBudgetPercent;
   private final BooleanSetting particleCapEnabled;
   private final IntegerSetting particleCap;
   private final BooleanSetting profiler;
   private final KeybindSetting diagnosisKeybind;
   private final ButtonBase diagnosisButton;

   public Optimizer() {
      super("Optimizer", IconsPngType.MISC);
      this.entityCull = new BooleanSetting(
         "Entity Cull", "Stops drawing distant mobs, items, armor stands and boats. Players are kept.", true
      );
      this.entityCullDistance = new IntegerSetting("Entity Distance", "Entities further than this are not rendered, in blocks.", 64, 16, 160, 8);
      this.cullPlayers = new BooleanSetting("Cull Players", "Also culls distant players. Off keeps every player visible.", false);
      this.viewCull = new BooleanSetting(
         "View Cull", "Only renders what you actually see: everything behind or outside your view cone is not drawn.", true
      );
      this.viewAngle = new IntegerSetting(
         "View Angle", "Half angle of the view cone, in degrees. Lower culls more but may pop at screen edges.", 60, 30, 150, 5
      );
      this.blockEntityCull = new BooleanSetting(
         "Block Entity Cull", "Stops drawing distant chests, signs, banners and skulls.", true
      );
      this.blockEntityCullDistance = new IntegerSetting(
         "Block Entity Distance", "Block entities further than this are not rendered, in blocks.", 48, 8, 96, 8
      );
      this.scanBudgetEnabled = new BooleanSetting(
         "Chunk Scan Budget", "Scales the shared time budget the chunk scanners may spend per tick.", true
      );
      this.scanBudgetPercent = new IntegerSetting("Scan Budget", "Percentage of the default chunk scan budget.", 100, 25, 200, 5);
      this.particleCapEnabled = new BooleanSetting(
         "Particle Cap", "Drops particles once the per-tick limit is reached to smooth particle spikes.", false
      );
      this.particleCap = new IntegerSetting("Particles / Tick", "Maximum particles spawned per tick while Particle Cap is enabled.", 1500, 100, 10000, 100);
      this.profiler = new BooleanSetting(
         "Profiler", "Measures tick and render dispatch times. The summary is printed in chat when the module is disabled.", true
      );
      this.diagnosisKeybind = FpsDiagnosis.createKeybind();
      this.diagnosisButton = new ButtonBase(
         "Run FPS Diagnostic",
         "Turns every module off for 4 s, then back on, and prints both frame rates, the ping and the server TPS - that tells whether the drop is your client or the server.",
         "Run",
         FpsDiagnosis::start
      );
      this.addSettings(
         new ConfigSetting[]{
            this.entityCull,
            this.entityCullDistance,
            this.cullPlayers,
            this.viewCull,
            this.viewAngle,
            this.blockEntityCull,
            this.blockEntityCullDistance,
            this.scanBudgetEnabled,
            this.scanBudgetPercent,
            this.particleCapEnabled,
            this.particleCap,
            this.profiler,
            this.diagnosisKeybind,
            this.diagnosisButton
         }
      );
      instance = this;
   }

   /** The keybind that starts the client-vs-server FPS test, read by FpsDiagnosis each frame. */
   public static KeybindSetting getDiagnosisKeybind() {
      Optimizer optimizer = instance;
      return optimizer != null ? optimizer.diagnosisKeybind : null;
   }

   public static int getScanBudgetPercent() {
      Optimizer optimizer = instance;
      if (optimizer == null || !optimizer.isEnabled() || !optimizer.scanBudgetEnabled.isEnabled()) {
         return 100;
      }
      return optimizer.scanBudgetPercent.getValue();
   }

   public static boolean isProfiling() {
      Optimizer optimizer = instance;
      return optimizer != null && optimizer.isEnabled() && optimizer.profiler.isEnabled();
   }

   /** True when the Profiler setting is on, even if the module itself is disabled. */
   public static boolean isDiagnostics() {
      Optimizer optimizer = instance;
      return optimizer != null && optimizer.profiler.isEnabled();
   }

   /**
    * Called from {@code EntityRenderManager.shouldRender} with the entity offset from the camera
    * in world axes, so this stays allocation free on a path that runs for every entity every frame.
    */
   public static boolean shouldCullEntity(Entity entity, double offsetX, double offsetY, double offsetZ) {
      Optimizer optimizer = instance;
      if (optimizer == null || !optimizer.isEnabled()) {
         return false;
      }
      double distSq = offsetX * offsetX + offsetY * offsetY + offsetZ * offsetZ;
      // With Cull Players off a player is never skipped, not even outside the view cone.
      boolean playerKept = entity instanceof PlayerEntity && !optimizer.cullPlayers.isEnabled();
      if (!playerKept && optimizer.isOutsideView(offsetX, offsetY, offsetZ, distSq, 16.0D)) {
         culledEntities++;
         return true;
      }
      if (playerKept || !optimizer.entityCull.isEnabled()) {
         return false;
      }
      double limit = optimizer.entityCullDistance.getValue();
      if (distSq <= limit * limit) {
         return false;
      }
      culledEntities++;
      return true;
   }

   /** Called from {@code BlockEntityRenderManager.render} for every block entity of the frame. */
   public static boolean shouldCullBlockEntity(BlockPos pos, Vec3d cameraPos) {
      Optimizer optimizer = instance;
      if (optimizer == null || !optimizer.isEnabled()) {
         return false;
      }
      if (pos == null || cameraPos == null) {
         return false;
      }
      double dx = pos.getX() + 0.5D - cameraPos.x;
      double dy = pos.getY() + 0.5D - cameraPos.y;
      double dz = pos.getZ() + 0.5D - cameraPos.z;
      double distSq = dx * dx + dy * dy + dz * dz;
      if (optimizer.isOutsideView(dx, dy, dz, distSq, 25.0D)) {
         culledBlockEntities++;
         return true;
      }
      if (!optimizer.blockEntityCull.isEnabled()) {
         return false;
      }
      double limit = optimizer.blockEntityCullDistance.getValue();
      if (distSq <= limit * limit) {
         return false;
      }
      culledBlockEntities++;
      return true;
   }

   private boolean isOutsideView(double dx, double dy, double dz, double distSq, double nearSq) {
      if (!this.viewCull.isEnabled() || distSq <= nearSq) {
         return false;
      }
      if (mc == null || mc.gameRenderer == null) {
         return false;
      }
      // The camera caches its own forward vector: (0, 0, -1) rotated by the camera rotation.
      var look = mc.gameRenderer.getCamera().getHorizontalPlane();
      if (look == null) {
         return false;
      }
      double dot = (dx * (double)look.x() + dy * (double)look.y() + dz * (double)look.z()) / Math.sqrt(distSq);
      return dot < viewCos(this.viewAngle.getValue());
   }

   private static double viewCos(int angle) {
      if (angle != viewAngleCache) {
         viewAngleCache = angle;
         viewCosCache = Math.cos(Math.toRadians(angle));
      }
      return viewCosCache;
   }

   public static boolean shouldDropParticle() {
      Optimizer optimizer = instance;
      if (optimizer == null || !optimizer.isEnabled() || !optimizer.particleCapEnabled.isEnabled()) {
         return false;
      }
      if (mc == null || mc.inGameHud == null) {
         return false;
      }
      int tick = mc.inGameHud.getTicks();
      if (tick != particleTick) {
         particleTick = tick;
         particleCount = 0;
      }
      return ++particleCount > optimizer.particleCap.getValue();
   }

   public static void recordTick(long nanos) {
      tickSamples++;
      tickAverageMs = blend(tickAverageMs, nanos);
      tickPeakMs = Math.max(tickPeakMs, nanos / 1_000_000.0D);
   }

   public static void recordRender3D(long nanos) {
      render3DSamples++;
      render3DAverageMs = blend(render3DAverageMs, nanos);
      render3DPeakMs = Math.max(render3DPeakMs, nanos / 1_000_000.0D);
   }

   public static void recordRender2D(long nanos) {
      render2DSamples++;
      render2DAverageMs = blend(render2DAverageMs, nanos);
      render2DPeakMs = Math.max(render2DPeakMs, nanos / 1_000_000.0D);
   }

   private static double blend(double average, long nanos) {
      double millis = nanos / 1_000_000.0D;
      return average == 0.0D ? millis : average + (millis - average) * SMOOTHING;
   }

   public static String summary() {
      if (tickSamples == 0L && render3DSamples == 0L && render2DSamples == 0L) {
         return "no samples yet";
      }
      return String.format(
         Locale.ROOT,
         "tick %.2f/%.2f ms - render3D %.2f/%.2f ms - render2D %.2f/%.2f ms (avg/peak) - culled %d entities / %d block entities",
         tickAverageMs,
         tickPeakMs,
         render3DAverageMs,
         render3DPeakMs,
         render2DAverageMs,
         render2DPeakMs,
         culledEntities,
         culledBlockEntities
      );
   }

   private static void resetStats() {
      lowFpsSinceMs = 0L;
      lastLowFpsReportMs = 0L;
      lowFpsReports = 0;
      peakFrameRate = 0.0F;
      tickAverageMs = 0.0D;
      render3DAverageMs = 0.0D;
      render2DAverageMs = 0.0D;
      tickPeakMs = 0.0D;
      render3DPeakMs = 0.0D;
      render2DPeakMs = 0.0D;
      tickSamples = 0L;
      render3DSamples = 0L;
      render2DSamples = 0L;
      culledEntities = 0;
      culledBlockEntities = 0;
   }

   /** Performance culling is the whole point of the client: it is on out of the box. */
   @Override
   public boolean isEnabledByDefault() {
      return true;
   }

   /**
    * Schema 3 migration: existing configs were saved with Optimizer disabled and every cull
    * off, so the new defaults would never reach the players who need them. Applied once, then
    * the file is written as schema 3 and the config is the only source of truth again.
    */
   @Override
   public void applyPerformanceDefaults() {
      this.setEnabled(true);
      this.entityCull.handle(true);
      this.entityCullDistance.handleMax(64);
      this.cullPlayers.handle(false);
      this.viewCull.handle(true);
      this.viewAngle.handleMax(60);
      this.blockEntityCull.handle(true);
      this.blockEntityCullDistance.handleMax(48);
      this.scanBudgetEnabled.handle(true);
      this.scanBudgetPercent.handleMax(100);
   }

   @Override
   protected void onEnable() {
      resetStats();
   }

   @Override
   protected void onDisable() {
      // Turning the module off prints what was measured, so the report can be asked again
      // after the three automatic ones; onEnable resets the counters.
      if (isDiagnostics()) {
         report(summary());
         reportTopModules();
      }
   }

   private static void report(String line) {
      MinecraftClient client = mc;
      if (client != null && client.player != null) {
         client.player.sendMessage(Text.literal("\u00a7b[Optimizer]\u00a7r " + line), false);
      }
   }

   private static void reportTopModules() {
      String top = ModuleRegistry.profileTopSummary();
      if (!top.isEmpty()) {
         report("modules les plus lourds : " + top);
      }
   }

   /**
    * Watches the frame rate and, when it stays low, says in chat which modules cost the most
    * milliseconds. That is the only way to answer "my FPS died and I don't know why": the
    * averages alone tell you a phase is slow, never which module is responsible.
    *
    * <p>The report is capped (3 per session, one per 90 s) and turns off with the Profiler
    * setting, so it cannot become chat spam. Disabling and re-enabling the module resets the
    * cap and prints the current summary, which is how to ask for it again later.
    */
   public static void watchFrameRate(float fps) {
      if (!isDiagnostics() || !(fps > 0.0F)) {
         return;
      }
      MinecraftClient client = mc;
      if (client == null || client.world == null || client.player == null || !client.isWindowFocused()) {
         lowFpsSinceMs = 0L;
         return;
      }
      // The game throttles itself when minimised, AFK or out of the level: those frames say
      // nothing about what the modules cost and must never spend a report.
      InactivityFpsLimiter limiter = client.getInactivityFpsLimiter();
      if (limiter != null && limiter.getLimitReason() != InactivityFpsLimiter.LimitReason.NONE) {
         lowFpsSinceMs = 0L;
         return;
      }
      if (fps > peakFrameRate) {
         peakFrameRate = fps;
      }
      // The absolute floor catches a dead client; the peak ratio catches "it used to run
      // fine" and only fires below 60 FPS, so a 240 Hz session does not call 120 FPS broken.
      boolean low = fps < 35.0F || peakFrameRate >= 90.0F && fps < Math.min(60.0F, peakFrameRate * 0.6F);
      if (lowFpsReports >= 3 || !low) {
         lowFpsSinceMs = 0L;
         return;
      }
      // Blame the modules only when one of them really costs a millisecond or more.
      boolean costly = ModuleRegistry.profileTopCost() >= 1.0D;
      long now = System.currentTimeMillis();
      // Startup loads terrain, packs and shaders well under 35 FPS: never report that noise.
      if (now - SESSION_START_MS < 60000L) {
         lowFpsSinceMs = 0L;
         return;
      }
      if (lowFpsSinceMs == 0L) {
         lowFpsSinceMs = now;
         return;
      }
      if (now - lowFpsSinceMs < 12000L || now - lastLowFpsReportMs < 90000L) {
         return;
      }
      lowFpsSinceMs = now;
      lastLowFpsReportMs = now;
      lowFpsReports++;
      report("FPS " + Math.round(fps) + " (pic " + Math.round(peakFrameRate) + ")");
      if (costly) {
         reportTopModules();
      } else {
         // Silence here would read as "nothing is wrong", so say where the drop actually is.
         report("aucun module au-dessus de 1 ms : la chute est ailleurs (GPU, shaders, serveur, FPS limiter)");
      }
      if (tickSamples > 0L) {
         report(summary());
      }
   }
}

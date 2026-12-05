package com.matrix.client.categories.misc;

import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.config.DetectorPayloads;
import com.matrix.client.config.KeybindSetting;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;

/**
 * Client or server? Runs a real A/B test instead of guessing: it turns every enabled module
 * off, measures the frame rate for four seconds, turns them back on, measures again, and
 * compares both numbers with the ping and the server TPS.
 *
 * <p>That is the only way to answer "my FPS died and I don't know why": if the frame rate
 * with the modules off is the same as with them on, the modules are innocent and the drop is in
 * the game, the GPU or the server; if it collapses only with the modules on, the report names
 * which modules cost the most.
 *
 * <p>Started from the Optimizer settings ("Run FPS Diagnostic") or with its keybind. It only
 * runs in a world, with the window focused, and it restores every module state it changed.
 */
public final class FpsDiagnosis {
   private static final long PHASE_MS = 4000L;

   private static boolean running;
   private static boolean modulesOff = true;
   private static long phaseStartMs;
   private static float phaseFpsSum;
   private static int phaseFrames;
   private static float fpsOff;
   private static float fpsOn;
   private static final List<Module> disabledModules = new ArrayList<>();
   private static boolean lastKeyDown;

   private FpsDiagnosis() {
   }

   public static KeybindSetting createKeybind() {
      return new KeybindSetting("FPS Diagnostic Key", "Runs the client-vs-server FPS test (see Run FPS Diagnostic).");
   }

   /** Starts the A/B test: every enabled module is turned off, then back on, and both are timed. */
   public static void start() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (running || client.player == null || client.world == null) {
         return;
      }
      if (!client.isWindowFocused()) {
         say("focalise la fenêtre du jeu pour lancer le diagnostic");
         return;
      }

      disabledModules.clear();
      for (Module module : ModuleRegistry.getModules()) {
         if (module.isEnabled()) {
            disabledModules.add(module);
         }
      }

      // The Optimizer stays on: it draws nothing itself, and turning it off would hide the test.
      for (Module module : disabledModules) {
         if (!(module instanceof Optimizer)) {
            module.setEnabled(false);
         }
      }

      DetectorPayloads.requestStats();
      running = true;
      modulesOff = true;
      phaseStartMs = System.currentTimeMillis();
      phaseFpsSum = 0.0F;
      phaseFrames = 0;
      say("diagnostic FPS : "
         + Math.max(1, disabledModules.size() - 1)
         + " module(s) coupés pendant 4 s, puis rallumés 4 s");
   }

   /** True while the A/B test runs, for the settings button label. */
   public static boolean isRunning() {
      return running;
   }

   /** Samples the frame rate and the keybind; called once per rendered frame. */
   public static void onFrame(float fps) {
      MinecraftClient client = MinecraftClient.getInstance();
      KeybindSetting keybind = Optimizer.getDiagnosisKeybind();
      if (keybind != null && keybind.isBound()) {
         Window window = client.getWindow();
         boolean down = window != null && InputUtil.isKeyPressed(window, keybind.getKeyCode());
         if (down && !lastKeyDown) {
            start();
         }

         lastKeyDown = down;
      }

      if (!running) {
         return;
      }

      if (client.player == null || client.world == null || !client.isWindowFocused()) {
         finish(false);
         return;
      }

      if (fps > 0.0F) {
         phaseFpsSum += fps;
         phaseFrames++;
      }

      if (System.currentTimeMillis() - phaseStartMs < PHASE_MS) {
         return;
      }

      float average = phaseFrames > 0 ? phaseFpsSum / phaseFrames : 0.0F;
      if (modulesOff) {
         fpsOff = average;
         for (Module module : disabledModules) {
            module.setEnabled(true);
         }

         DetectorPayloads.requestStats();
         modulesOff = false;
         phaseStartMs = System.currentTimeMillis();
         phaseFpsSum = 0.0F;
         phaseFrames = 0;
         say("diagnostic FPS : modules rallumés, seconde mesure");
      } else {
         fpsOn = average;
         running = false;
         report();
      }
   }

   private static void finish(boolean report) {
      if (report) {
         report();
      }

      running = false;
      for (Module module : disabledModules) {
         if (!module.isEnabled() && !(module instanceof Optimizer)) {
            module.setEnabled(true);
         }
      }

      disabledModules.clear();
   }

   private static void report() {
      String tps = DetectorPayloads.serverTps() < 0.0F
         ? "indisponible (plugin MatrixDetector absent)"
         : String.format(Locale.ROOT, "%.1f (%.0f ms/tick)", DetectorPayloads.serverTps(), DetectorPayloads.serverMspt());
      String verdict;
      boolean detected = DetectorPayloads.serverTps() >= 0.0F;
      if (fpsOff <= 0.0F || fpsOn <= 0.0F) {
         verdict = "mesure interrompue (écran hors du monde ou fenêtre non focalisée)";
      } else {
         float loss = (fpsOff - fpsOn) / fpsOff * 100.0F;
         if (loss < 10.0F) {
            verdict = "la chute ne vient pas des modules du client (les deux mesures se valent)";
         } else if (fpsOn < 60.0F && fpsOff < 60.0F) {
            verdict = "le client est lent meme sans modules : GPU, limiteur ou jeu lui-meme";
         } else {
            verdict = "ce sont les modules du client (perte de " + Math.round(loss) + " %)";
         }

         if (loss < 10.0F && detected && DetectorPayloads.serverTps() < 15.0F) {
            verdict = "le serveur est en retard (TPS " + String.format(Locale.ROOT, "%.1f", DetectorPayloads.serverTps()) + ")";
         } else if (loss < 10.0F && ping() > 150) {
            verdict = "latence reseau elevee (ping " + ping() + " ms)";
         }
      }

      say(String.format(
         Locale.ROOT,
         "FPS modules coupés %.0f / modules actifs %.0f | perte %.0f %% | ping %d ms | TPS serveur %s",
         fpsOff,
         fpsOn,
         fpsOff > 0.0F ? (fpsOff - fpsOn) / fpsOff * 100.0F : 0.0F,
         ping(),
         tps
      ));
      say(verdict);
      if (fpsOff > 0.0F && (fpsOff - fpsOn) / fpsOff >= 0.10F) {
         String top = ModuleRegistry.profileTopSummary();
         if (!top.isEmpty()) {
            say("modules les plus lourds : " + top);
         } else {
            say("active Profiler pour nommer les modules les plus lourds");
         }
      }
   }

   private static int ping() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.getNetworkHandler() == null) {
         return -1;
      }
      var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
      return entry != null ? entry.getLatency() : -1;
   }

   private static void say(String line) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player != null) {
         client.player.sendMessage(Text.literal("\u00a7b[Matrix]\u00a7r " + line), false);
      }
   }

}

package com.matrix.client.categories.misc;

import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.config.DetectorPayloads;
import com.matrix.client.config.KeybindSetting;
import com.matrix.client.config.ModuleConfigAutosave;
import com.matrix.client.utils.FpsHistory;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.option.InactivityFpsLimiter;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import net.minecraft.text.Text;

/**
 * Client or server? Runs a real A/B test instead of guessing: it turns every enabled module
 * off, measures the frame rate for four seconds, turns them back on, measures again, and compares
 * both numbers with the ping and the server TPS.
 *
 * <p>That is the only way to answer "my FPS died and I don't know why": if the frame rate with
 * the modules off is the same as with them on, the modules are innocent and the drop is in the
 * game, the GPU or the server; if it collapses only with the modules on, the report names which
 * modules cost the most.
 *
 * <p>Started from the Optimizer settings ("Run FPS Diagnostic") or with its keybind. It closes
 * the menu so both phases measure the game, refuses to measure frames the game throttles itself
 * (AFK limiter, window not focused), resets the short window at each phase so one phase cannot
 * leak into the other, never lets the config be saved with the modules turned off, and restores
 * every module it changed even if the test is interrupted.
 */
public final class FpsDiagnosis {
   private static final long PHASE_MS = 4000L;
   private static final String[] NO_SIDE_EFFECTS = {"Auto Builder", "UpdateChecker"};

   private static boolean running;
   private static boolean modulesOff;
   private static long phaseStartMs;
   private static float phaseFpsSum;
   private static int phaseFrames;
   private static float fpsOff;
   private static float fpsOn;
   private static boolean lastKeyDown;
   private static final List<Module> disabledModules = new ArrayList<>();

   private FpsDiagnosis() {
   }

   static KeybindSetting createKeybind() {
      return new KeybindSetting("FPS Diagnostic Key", "Runs the client-vs-server FPS test (see Run FPS Diagnostic).");
   }

   /**
    * Starts the A/B test: every enabled module is turned off, then back on, and both phases are
    * timed. Pressing the keybind again or calling this while it runs stops it and restores.
    */
   public static void start() {
      if (running) {
         finish("annule, modules restaures");
         return;
      }

      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || client.world == null || client.getNetworkHandler() == null) {
         say("le diagnostic a besoin d'etre en jeu (solo ou multi)");
         return;
      }

      if (!client.isWindowFocused()) {
         say("focalise la fenetre du jeu pour lancer le diagnostic");
         return;
      }

      InactivityFpsLimiter limiter = client.getInactivityFpsLimiter();
      if (limiter != null && limiter.getLimitReason() != InactivityFpsLimiter.LimitReason.NONE) {
         say("le jeu bride ses FPS (AFK/menu) : bouge la souris puis relance le diagnostic");
         return;
      }

      disabledModules.clear();
      for (Module module : ModuleRegistry.getModules()) {
         if (module.isEnabled() && !hasSideEffects(module) && !(module instanceof Optimizer)) {
            disabledModules.add(module);
         }
      }

      if (disabledModules.isEmpty()) {
         say("aucun module actif a couper, rien a mesurer");
         return;
      }

      // Save the real state first: everything after this must never reach modules.json.
      ModuleConfigAutosave.saveNow();
      ModuleConfigAutosave.setSuspended(true);
      try {
         for (Module module : disabledModules) {
            module.setEnabled(false);
         }

         client.setScreen(null);
      } catch (Throwable e) {
         restore();
         say("le diagnostic n'a pas pu couper les modules : " + e);
         return;
      }

      DetectorPayloads.requestStats();
      FpsHistory.resetShort();
      running = true;
      modulesOff = true;
      phaseStartMs = System.currentTimeMillis();
      phaseFpsSum = 0.0F;
      phaseFrames = 0;
      say("diagnostic FPS : " + disabledModules.size() + " module(s) coupés 4 s, puis rallumés 4 s");
   }

   /** Samples a frame; called once per rendered frame with the last 800 ms average. */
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

      InactivityFpsLimiter limiter = client.getInactivityFpsLimiter();
      if (client.player == null
         || client.world == null
         || client.currentScreen != null
         || !client.isWindowFocused()
         || limiter != null && limiter.getLimitReason() != InactivityFpsLimiter.LimitReason.NONE) {
         finish("mesure interrompue (menu, AFK ou fenetre non focalisee), modules restaures");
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
         try {
            for (Module module : disabledModules) {
               module.setEnabled(true);
            }
         } catch (Throwable e) {
            restore();
            say("le diagnostic n'a pas pu rallumer un module, modules restaures : " + e);
            return;
         }

         DetectorPayloads.requestStats();
         FpsHistory.resetShort();
         modulesOff = false;
         phaseStartMs = System.currentTimeMillis();
         phaseFpsSum = 0.0F;
         phaseFrames = 0;
         say("diagnostic FPS : modules rallumés, seconde mesure");
      } else {
         fpsOn = average;
         try {
            report();
         } finally {
            restore();
         }
      }
   }

   private static boolean hasSideEffects(Module module) {
      String name = module.getName();
      for (String candidate : NO_SIDE_EFFECTS) {
         if (candidate.equalsIgnoreCase(name)) {
            return true;
         }
      }

      return false;
   }

   private static void finish(String reason) {
      say("diagnostic FPS : " + reason);
      restore();
   }

   private static void restore() {
      running = false;
      for (Module module : disabledModules) {
         try {
            if (!module.isEnabled()) {
               module.setEnabled(true);
            }
         } catch (Throwable e) {
            // One module that refuses to come back must not leave the others off.
         }
      }

      disabledModules.clear();
      ModuleConfigAutosave.setSuspended(false);
      ModuleConfigAutosave.updateFlag2();
   }

   private static void report() {
      String tps;
      boolean hasTps = DetectorPayloads.serverTps() >= 0.0F;
      if (hasTps) {
         tps = String.format(Locale.ROOT, "%.1f (%.0f ms/tick)", DetectorPayloads.serverTps(), DetectorPayloads.serverMspt());
      } else {
         tps = "indisponible (plugin Paper 2.6.0 ou mod Fabric absent, ou client banni a la connexion)";
      }

      float loss = fpsOff > 0.0F ? (fpsOff - fpsOn) / fpsOff * 100.0F : 0.0F;
      String verdict;
      if (fpsOff <= 0.0F || fpsOn <= 0.0F) {
         verdict = "mesure incomplete : relance le diagnostic";
      } else if (loss < 10.0F) {
         verdict = "la chute ne vient pas des modules du client (les deux mesures se valent)";
      } else if (Math.max(fpsOff, fpsOn) < 60.0F) {
         verdict = "le client est lent meme sans modules : GPU, limiteur ou jeu lui-meme";
      } else {
         verdict = "ce sont les modules du client (perte de " + Math.round(loss) + " %)";
      }

      if (loss < 10.0F && hasTps && DetectorPayloads.serverTps() < 15.0F) {
         verdict = "le serveur est en retard (TPS " + String.format(Locale.ROOT, "%.1f", DetectorPayloads.serverTps()) + ")";
      } else if (loss < 10.0F && ping() > 150) {
         verdict = "latence reseau elevee (ping " + ping() + " ms)";
      }

      say(String.format(
         Locale.ROOT,
         "FPS modules coupés %.0f / modules actifs %.0f | perte %.0f %% | ping %d ms | TPS serveur %s",
         fpsOff,
         fpsOn,
         loss,
         ping(),
         tps
      ));
      say(verdict);
      if (loss >= 10.0F) {
         String top = ModuleRegistry.profileTopSummary();
         say(top.isEmpty() ? "active Profiler pour nommer les modules les plus lourds" : "modules les plus lourds : " + top);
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

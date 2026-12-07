package com.matrix.client.categories.misc;

import ai.auth.ModuleRegistry;
import com.matrix.client.config.DetectorPayloads;
import com.matrix.client.config.KeybindSetting;
import com.matrix.client.utils.FpsHistory;
import com.mojang.blaze3d.platform.FramerateLimitTracker;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.Window;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/**
 * Client or server? Runs a real A/B test instead of guessing: it skips every module for four
 * seconds, measures the frame rate, dispatches them again, measures again, and compares both
 * numbers with the ping and the server TPS.
 *
 * <p>That is the only way to answer "my FPS died and I don't know why": if the frame rate with
 * the modules skipped is the same as with them running, the modules are innocent and the drop is
 * in the game, the GPU or the server; if it collapses only when they run, the report names which
 * modules cost the most.
 *
 * <p>The modules are <b>never turned off</b>: their dispatch is skipped in ModuleRegistry, so no
 * onEnable/onDisable runs (no build session reset, no update check, no saved config with every
 * module disabled) and a crash during the test cannot leave the client stripped. It closes the menu
 * so both phases measure the game, refuses to measure frames the game throttles itself (AFK
 * limiter, unfocused window), resets the short window at each phase, and is cancelled by its
 * keybind.
 */
public final class FpsDiagnosis {
   private static final long PHASE_MS = 4000L;

   private static boolean running;
   private static boolean modulesOff;
   private static boolean lastKeyDown;
   private static long phaseStartMs;
   private static float phaseFpsSum;
   private static int phaseFrames;
   private static float fpsOff;
   private static float fpsOn;

   private FpsDiagnosis() {
   }

   static KeybindSetting createKeybind() {
      return new KeybindSetting("FPS Diagnostic Key", "Runs the client-vs-server FPS test (see Run FPS Diagnostic).");
   }

   /**
    * Starts the A/B test: the module dispatch is skipped for four seconds, then restored for four
    * seconds. Pressing the keybind again or calling this while it runs stops it and restores.
    */
   public static void start() {
      if (running) {
         finish("annule, modules restaures");
         return;
      }

      Minecraft client = Minecraft.getInstance();
      if (client.player == null || client.level == null || client.getConnection() == null) {
         say("le diagnostic a besoin d'etre en jeu (solo ou multi)");
         return;
      }

      if (!client.isWindowActive()) {
         say("focalise la fenetre du jeu pour lancer le diagnostic");
         return;
      }

      FramerateLimitTracker limiter = client.getFramerateLimitTracker();
      if (limiter != null && limiter.getThrottleReason() != FramerateLimitTracker.FramerateThrottleReason.NONE) {
         say("le jeu bride ses FPS (AFK/menu) : bouge la souris puis relance le diagnostic");
         return;
      }

      try {
         client.setScreen(null);
      } catch (Throwable e) {
         // A screen that refuses to close aborts the test on the next frame.
      }

      ModuleRegistry.setDiagnosticSkip(true);
      DetectorPayloads.requestStats();
      FpsHistory.resetShort();
      running = true;
      modulesOff = true;
      phaseStartMs = System.currentTimeMillis();
      phaseFpsSum = 0.0F;
      phaseFrames = 0;
      fpsOff = 0.0F;
      fpsOn = 0.0F;
      say("diagnostic FPS : modules ignorés 4 s, puis actifs 4 s");
   }

   /** Samples a frame; called once per rendered frame with the last 800 ms average. */
   public static void onFrame(float fps) {
      Minecraft client = Minecraft.getInstance();
      KeybindSetting keybind = Optimizer.getDiagnosisKeybind();
      if (keybind != null && keybind.isBound()) {
         Window window = client.getWindow();
         boolean down = window != null && InputConstants.isKeyDown(window, keybind.getKeyCode());
         if (down && !lastKeyDown) {
            start();
         }

         lastKeyDown = down;
      }

      if (!running) {
         return;
      }

      FramerateLimitTracker limiter = client.getFramerateLimitTracker();
      if (client.player == null
         || client.level == null
         || client.screen != null
         || !client.isWindowActive()
         || limiter != null && limiter.getThrottleReason() != FramerateLimitTracker.FramerateThrottleReason.NONE) {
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
         ModuleRegistry.setDiagnosticSkip(false);
         DetectorPayloads.requestStats();
         FpsHistory.resetShort();
         modulesOff = false;
         phaseStartMs = System.currentTimeMillis();
         phaseFpsSum = 0.0F;
         phaseFrames = 0;
         say("diagnostic FPS : modules actifs, seconde mesure");
      } else {
         fpsOn = average;
         try {
            report();
         } finally {
            restore();
         }
      }
   }

   private static void finish(String reason) {
      say("diagnostic FPS : " + reason);
      restore();
   }

   private static void restore() {
      running = false;
      ModuleRegistry.setDiagnosticSkip(false);
   }

   private static void report() {
      String tps;
      boolean hasTps = DetectorPayloads.serverTps() >= 0.0F;
      if (hasTps) {
         tps = String.format(Locale.ROOT, "%.1f (%.0f ms/tick)", DetectorPayloads.serverTps(), DetectorPayloads.serverMspt());
      } else {
         tps = "indisponible (plugin Paper 2.6.0 ou mod Fabric absent, ou client banni a la connexion)";
      }

      int ping = ping();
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
      } else if (loss < 10.0F && ping > 150) {
         verdict = "latence reseau elevee (ping " + ping + " ms)";
      }

      say(String.format(
         Locale.ROOT,
         "FPS modules ignorés %.0f / modules actifs %.0f | perte %.0f %% | ping %d ms | TPS serveur %s",
         fpsOff,
         fpsOn,
         loss,
         ping,
         tps
      ));
      say(verdict);
      if (loss >= 10.0F) {
         String top = ModuleRegistry.profileTopSummary();
         say(top.isEmpty() ? "active Profiler pour nommer les modules les plus lourds" : "modules les plus lourds : " + top);
      }
   }

   private static int ping() {
      Minecraft client = Minecraft.getInstance();
      if (client.player == null || client.getConnection() == null) {
         return -1;
      }

      var entry = client.getConnection().getPlayerInfo(client.player.getUUID());
      return entry != null ? entry.getLatency() : -1;
   }

   private static void say(String line) {
      Minecraft client = Minecraft.getInstance();
      if (client.player != null) {
         com.matrix.client.compat.CompatMessages.send(client.player, Component.literal("\u00a7b[Matrix]\u00a7r " + line), false);
      }
   }
}

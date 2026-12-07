package com.matrix.client.utils;

import com.matrix.client.categories.movement.Freecam;
import com.matrix.client.utils.ConnectionTimeUtils;
import com.matrix.client.utils.BotRunSupervisor;
import com.matrix.client.utils.ServerTpsEstimator;
import com.matrix.client.utils.UserOverrideTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import com.matrix.client.utils.CrystalBotModuleMonitor;
import com.matrix.client.utils.TrackFlick;

public final class BotProbeFactory {

   private BotProbeFactory() {
   }

   public static BotRunSupervisor.Probe buildBotProbe(long vehicleCreativeValue, long entityBudgetValue, ServerTpsEstimator playerTime, UserOverrideTracker playerFlag, CrystalBotModuleMonitor botCrystal, TrackFlick trackFlick) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      boolean vehicleCreativeFlag = player != null && player.isAlive() && !player.isDeadOrDying() && !(instance.screen instanceof DeathScreen);
      return new BotRunSupervisor.Probe(
         vehicleCreativeValue,
         entityBudgetValue,
         instance.getConnection(),
         instance.level,
         player,
         vehicleCreativeFlag,
         isScreenOrOverlayOpen(instance.screen, instance.getOverlay()),
         Freecam.isInstanceFlag(),
         ConnectionTimeUtils.getTime(),
         ConnectionTimeUtils.Outbound.isFlag(),
         ConnectionTimeUtils.Inbound.isFlag(),
         playerTime != null && playerTime.isTimeStale(vehicleCreativeValue),
         playerTime == null ? 20.0 : playerTime.getEstimatedTps(),
         playerFlag != null && playerFlag.isUserOverriding(vehicleCreativeValue),
         botCrystal != null && botCrystal.isYieldingModuleActive(),
         botCrystal == null ? null : botCrystal.getConflictingModuleName(),
         botCrystal == null ? null : botCrystal.getBlockingModulesText(),
         player != null && player.isCreative(),
         player != null && player.isSpectator(),
         player != null && player.isPassenger(),
         trackFlick == null ? 0 : trackFlick.getCommitMismatchStreak()
      );
   }

   public static boolean isScreenOrOverlayOpen(Screen screen, Overlay overlay) {
      return screen != null || overlay != null;
   }
}

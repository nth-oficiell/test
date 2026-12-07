package com.matrix.client.categories.donutsmp;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.utils.RelogPlan.Verdict;
import com.matrix.client.gui.DisabledEnabled;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.gui.screens.ConnectScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.multiplayer.resolver.ServerAddress;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import com.matrix.client.utils.RelogPlan;
import com.matrix.client.categories.settings.Notifications;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class Relog extends Module {
   private static long lastRelogStartMillis;
   private Connection connection;
   private long relogStartMillis;
   private Relog.Phase phase;
   private int attemptGeneration;
   private final IntegerSetting waitSeconds = new IntegerSetting(
      "Wait", "Seconds to wait before joining again. 0 joins right away; raise it if the server says you joined too fast.", 0, 0, 10
   );
   private ServerData serverInfo;

   public Relog() {
      super("Relog Method", IconsPngType.DONUTSMP);
      this.phase = Relog.Phase.IDLE;
      this.addSettings(new ConfigSetting[]{this.waitSeconds});
   }

   @Override
   protected void onDisable() {
      this.attemptGeneration++;
      this.phase = Relog.Phase.IDLE;
      this.serverInfo = null;
      this.connection = null;
   }

   private void finishRelog(String phaseIdleText, boolean phaseIdleFlag) {
      this.phase = Relog.Phase.IDLE;
      if (this.isEnabled()) {
         try (AutoCloseable disabledEnabled = DisabledEnabled.getInstance().getDisabledEnabled()) {
            this.setEnabled(false);
         } catch (Exception e) {
            this.phase = Relog.Phase.IDLE;
         }
      }

      if (phaseIdleText != null) {
         this.sendRelogMessage(phaseIdleText, phaseIdleFlag);
      }
   }

   private void sendRelogMessage(String relogMessageText, boolean relogMessageFlag) {
      if (!Notifications.isInstanceBase()) {
         if (mc.player != null) {
            com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a77[Relog]\u00a7r " + relogMessageText), false);
         }
      } else {
         DisabledEnabled.getInstance().handleDisabledEnabled("Relog Method", relogMessageText, relogMessageFlag);
      }
   }

   @Override
   protected void onReset() {
      if (this.phase == Relog.Phase.JOINING && mc.player != null && mc.getConnection() != null) {
         if (mc.getConnection().getConnection() != this.connection) {
            ServerData currentServerEntry = mc.getCurrentServer();
            long elapsedMillis = System.currentTimeMillis() - this.relogStartMillis;
            String previousServerAddress = this.serverInfo == null ? null : this.serverInfo.ip;
            if (RelogPlan.isRejoinedSameServer(previousServerAddress, currentServerEntry == null ? null : currentServerEntry.ip, elapsedMillis)) {
               this.finishRelog("Relogged into " + getServerDisplayName(this.serverInfo) + ".", true);
            } else {
               this.finishRelog(null, false);
            }
         }
      }
   }

   private void beginDisconnect(int screenNetworkValue) {
      if (screenNetworkValue == this.attemptGeneration && this.phase == Relog.Phase.LEAVING && this.isEnabled() && this.serverInfo != null) {
         if (mc.level != null
            && mc.getConnection() != null
            && mc.getConnection().getConnection() == this.connection) {
            this.phase = Relog.Phase.JOINING;
            mc.disconnectFromWorld(ClientLevel.DEFAULT_QUIT_MESSAGE);
            JoinMultiplayerScreen screen = mc.screen instanceof JoinMultiplayerScreen multiplayerScreen ? multiplayerScreen : new JoinMultiplayerScreen(new TitleScreen());
            long waitSecondsToMillis = RelogPlan.waitSecondsToMillis(this.waitSeconds.getValue());
            if (waitSecondsToMillis <= 0L) {
               this.reconnectToServer(screenNetworkValue, screen, null);
            } else {
               if (mc.screen != screen) {
                  mc.setScreen(screen);
               }

               Screen currentScreen = mc.screen;
               CompletableFuture.delayedExecutor(waitSecondsToMillis, TimeUnit.MILLISECONDS)
                  .execute(() -> mc.execute(() -> this.reconnectToServer(screenNetworkValue, screen, currentScreen)));
            }
         } else {
            this.finishRelog(null, false);
         }
      }
   }

   private void reconnectToServer(int serverConnectValue, Screen screen, Screen previousScreen) {
      if (serverConnectValue == this.attemptGeneration && this.phase == Relog.Phase.JOINING && this.isEnabled() && this.serverInfo != null) {
         if (mc.level == null && (previousScreen == null || mc.screen == previousScreen)) {
            ConnectScreen.startConnecting(screen, mc, ServerAddress.parseString(this.serverInfo.ip), this.serverInfo, false, null);
         } else {
            this.finishRelog(null, false);
         }
      }
   }

   private static String getServerDisplayName(ServerData serverInfo) {
      if (serverInfo == null) {
         return "the server";
      } else {
         return serverInfo.name != null && !serverInfo.name.isBlank() ? serverInfo.name : serverInfo.ip;
      }
   }

   @Override
   protected void onEnable() {
      if (mc != null) {
         int relogValue = ++this.attemptGeneration;
         this.phase = Relog.Phase.IDLE;
         this.serverInfo = null;
         this.connection = null;
         long currentTimeMillis = System.currentTimeMillis();
         boolean relogFlag = mc.player != null && mc.level != null && mc.getConnection() != null;
         ServerData serverInfo = relogFlag ? mc.getCurrentServer() : null;
         Verdict realmSingleplayer = RelogPlan.checkRelogAllowed(
            relogFlag, mc.isLocalServer(), serverInfo == null ? null : serverInfo.ip, serverInfo != null && serverInfo.isRealm(), currentTimeMillis, lastRelogStartMillis
         );
         if (realmSingleplayer != Verdict.GO) {
            String formatHappenedRelog = RelogPlan.getVerdictMessage(realmSingleplayer);
            mc.schedule(() -> {
               if (relogValue == this.attemptGeneration) {
                  this.finishRelog(formatHappenedRelog, false);
               }
            });
         } else {
            lastRelogStartMillis = currentTimeMillis;
            this.serverInfo = serverInfo;
            this.connection = mc.getConnection().getConnection();
            this.relogStartMillis = currentTimeMillis;
            this.phase = Relog.Phase.LEAVING;
            mc.schedule(() -> this.beginDisconnect(relogValue));
         }
      }
   }

   private static enum Phase {
      IDLE,
      LEAVING,
      JOINING;
   }
}

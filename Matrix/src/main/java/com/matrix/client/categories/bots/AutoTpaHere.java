package com.matrix.client.categories.bots;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.FriendNameStore;
import com.matrix.client.config.StringBase;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.ScissorTgtHandler.Snapshot;
import com.matrix.client.utils.TpaFlow.Action;
import com.matrix.client.utils.TpaFlow.Input;
import com.matrix.client.utils.TpaFlow.Settings;
import com.matrix.client.utils.TpaFlow.Spot;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Predicate;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.events.ContainerEventHandler;
import net.minecraft.client.gui.components.events.GuiEventListener;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.dialog.DialogScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.level.Level;
import com.matrix.client.utils.TpaReplies;
import com.matrix.client.utils.AutoVanish;
import ai.auth.Module;
import com.matrix.client.utils.TpaStatusCard;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.ScissorTgtHandler;
import com.matrix.client.utils.TpaFlow;
import com.matrix.client.utils.TpaPicker;

public class AutoTpaHere extends Module implements ScissorTgtHandler {
   private Connection connection;
   private String lastTpaTarget;
   private Screen activeConfirmScreen;
   private final IntegerSetting playerCooldown;
   private final IntegerSetting waitAfterDeath;
   private volatile Snapshot menuSnapshot;
   private long confirmScreenSeenMs;
   private static final ConcurrentLinkedQueue<String> RECENT_MESSAGES = new ConcurrentLinkedQueue<>();
   public static final String YOU_LEFT_SERVER = "You left the server";
   private String lastSkipPlayersText;
   private final TpaFlow tpaFlow;
   private static volatile AutoTpaHere instance;
   private final IntegerSetting requestInterval;
   private Set<String> skippedNames;
   private final StringBase homeName = new StringBase("Home Name", "The home you set inside the trap with /sethome. Leave it empty to use plain /home.", "");
   private final TpaStatusCard tpaStatusCard;
   private final BooleanSetting ignoreFriends;
   private boolean confirmPressed;
   private long lastTpaSentMs;
   private final StringBase skipPlayers;
   private Level lastWorld;
   private final BooleanSetting waitForAccept;
   private volatile boolean serverTeleported;

   private static boolean pressConfirmButton(Screen screen) {
      var arrayList = new ArrayList();
      collectChildren(screen, arrayList, 0);
      AbstractButton pressableWidget = null;

      for (GuiEventListener element : (Iterable<net.minecraft.client.gui.components.events.GuiEventListener>) (arrayList)) {
         if (element instanceof AbstractButton pressableWidget2 && pressableWidget2.active && pressableWidget2.visible) {
            String cancelConfirmText = TpaReplies.normalizeSmallCaps(pressableWidget2.getMessage().getString());
            if (cancelConfirmText.contains("confirm") && !cancelConfirmText.contains("cancel")) {
               if (pressableWidget != null && pressableWidget != pressableWidget2) {
                  return false;
               }

               pressableWidget = pressableWidget2;
            }
         }
      }

      return pressableWidget != null && pressableWidget.keyPressed(new KeyEvent(257, 0, 0));
   }

   private static Collection<String> getOnlinePlayerNames(ClientPacketListener clientPlayNetworkHandler) {
      var arrayList = new ArrayList();

      for (PlayerInfo playerListEntry : clientPlayNetworkHandler.getOnlinePlayers()) {
         if (playerListEntry != null && playerListEntry.getProfile() != null) {
            arrayList.add(playerListEntry.getProfile().name());
         }
      }

      return arrayList;
   }

   public static void recordOverlayMessage(String concurrentQueueText) {
      if (instance != null && concurrentQueueText != null && !concurrentQueueText.isBlank()) {
         while (RECENT_MESSAGES.size() >= 32) {
            RECENT_MESSAGES.poll();
         }

         RECENT_MESSAGES.offer(concurrentQueueText);
      }
   }

   public void renderStatusCard(GuiGraphicsExtractor context) {
      if (context != null && mc.player != null) {
         this.tpaStatusCard.renderStatusCard(context, this.menuSnapshot, this.tpaFlow.getDiedOnceCount(), this.tpaFlow.getValue());
      }
   }

   @Override
   public Snapshot getStatusSnapshot() {
      return this.isEnabled() ? this.menuSnapshot : Snapshot.INSTANCE;
   }

   private void sendTpaCommand(String tpahereChatText) {
      ClientPacketListener networkHandler = mc.getConnection();
      if (networkHandler != null && tpahereChatText != null && !tpahereChatText.isBlank()) {
         networkHandler.sendCommand(tpahereChatText);
         String trim = tpahereChatText.trim();
         if (trim.regionMatches(true, 0, "tpahere ", 0, 8)) {
            this.lastTpaTarget = trim.substring(8).trim();
            this.lastTpaSentMs = System.currentTimeMillis();
         }
      }
   }

   private static void collectChildren(ContainerEventHandler parentElement, List<GuiEventListener> list, int childrenValue) {
      if (childrenValue <= 8) {
         for (GuiEventListener element : parentElement.children()) {
            list.add(element);
            if (element instanceof ContainerEventHandler parentElement2) {
               collectChildren(parentElement2, list, childrenValue + 1);
            }
         }
      }
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (tickProgress != null && mc.screen == null && !mc.options.hideGui && mc.player != null) {
         this.tpaStatusCard.renderStatusCard(tickProgress.drawContext, this.menuSnapshot, this.tpaFlow.getDiedOnceCount(), this.tpaFlow.getValue());
      }
   }

   @Override
   protected void onReset() {
      LocalPlayer player = mc.player;
      ClientPacketListener networkHandler = mc.getConnection();
      if (player != null && networkHandler != null && mc.level != null) {
         Connection connection = networkHandler.getConnection();
         if (this.connection == null) {
            this.connection = connection;
         } else if (this.connection != connection) {
            this.stopWithMessage("You left the server");
            return;
         }

         long currentMillis = System.currentTimeMillis();
         boolean iIiFlag = mc.level != this.lastWorld;
         this.lastWorld = mc.level;
         boolean leftServerFlag = this.serverTeleported;
         this.serverTeleported = false;
         Screen currentScreen = mc.screen;
         boolean iIiFlag2 = player.isDeadOrDying() || player.getHealth() <= 0.0F || currentScreen instanceof DeathScreen;
         boolean iIiFlag3 = currentScreen != null && !(currentScreen instanceof DeathScreen);
         boolean substringScreen = this.updateConfirmDialog(currentScreen, currentMillis);
         boolean iIiFlag4 = !substringScreen && currentScreen instanceof DialogScreen
            || currentScreen instanceof AbstractContainerScreen handledScreen && !(currentScreen instanceof CreativeModeInventoryScreen) && handledScreen.getMenu() != player.inventoryMenu;
         Spot spot = new Spot(mc.level.dimension().identifier().toString(), player.getX(), player.getY(), player.getZ());
         Settings integerBase = this.buildFlowSettings();
         Input input = new Input(
            currentMillis,
            iIiFlag2,
            iIiFlag3,
            iIiFlag4,
            spot,
            leftServerFlag,
            iIiFlag,
            mc.getUser().getName(),
            () -> getOnlinePlayerNames(networkHandler),
            this.getNearbyPlayerNames(player),
            drainRecentMessages()
         );

         Action action;
         try {
            action = this.tpaFlow.getInputTpahere(input, integerBase);
         } catch (RuntimeException e) {
            this.stopWithMessage("Something went wrong, turned off");
            return;
         }

         switch (action.kind()) {
            case COMMAND:
               this.sendTpaCommand(action.text());
               break;
            case RESPAWN:
               player.respawn();
               break;
            case STOP:
               this.stopWithMessage(action.text());
               return;
         }

         this.menuSnapshot = this.tpaFlow.getTrapYour(currentMillis, integerBase);
      }
   }

   private void stopWithMessage(String autoTpaText) {
      AutoCloseable disabledEnabled = DisabledEnabled.getInstance().getDisabledEnabled();

      try {
         this.setEnabled(false);
      } finally {
         try {
            disabledEnabled.close();
         } catch (Exception e) {
         }
      }

      DisabledEnabled.getInstance().handleDisabledEnabled(this.getCategory(), autoTpaText, false);
   }

   private static String getScreenText(Screen screen) {
      StringBuilder stringBuilder = new StringBuilder(screen.getTitle().getString());
      var arrayList = new ArrayList();
      collectChildren(screen, arrayList, 0);

      for (GuiEventListener element : (Iterable<net.minecraft.client.gui.components.events.GuiEventListener>) (arrayList)) {
         if (element instanceof AbstractWidget clickableWidget && !(clickableWidget instanceof AbstractButton)) {
            stringBuilder.append(' ').append(clickableWidget.getMessage().getString());
         }
      }

      return stringBuilder.toString();
   }

   private void resetConfirmState() {
      this.lastTpaTarget = null;
      this.lastTpaSentMs = 0L;
      this.activeConfirmScreen = null;
      this.confirmPressed = false;
   }

   public static boolean isRunning() {
      return instance != null;
   }

   @Override
   protected void onEnable() {
      RECENT_MESSAGES.clear();
      this.connection = null;
      this.serverTeleported = false;
      this.lastWorld = mc.level;
      this.tpaStatusCard.resetAnimationState();
      this.resetConfirmState();
      this.tpaFlow.handleCheckHome(mc.level != null && mc.player != null);
      instance = this;
      this.menuSnapshot = this.tpaFlow.getTrapYour(System.currentTimeMillis(), this.buildFlowSettings());
   }

   private Settings buildFlowSettings() {
      return new Settings(
         this.homeName.getCurrentText(),
         this.requestInterval.getValue(),
         this.playerCooldown.getValue(),
         this.waitAfterDeath.getValue(),
         this.waitForAccept.isEnabled(),
         this.buildSkipPredicate()
      );
   }

   public AutoTpaHere() {
      super("Auto TPA Here", IconsPngType.BOTS);
      this.requestInterval = new IntegerSetting("Request Interval", "Seconds between two /tpahere requests.", 10, 3, 60, 1);
      this.playerCooldown = new IntegerSetting("Player Cooldown", "Minutes before the same player is asked again.", 10, 1, 60, 1);
      this.waitAfterDeath = new IntegerSetting("Wait After Death", "Seconds to wait after you die in the trap before going back with /home.", 15, 5, 60, 1);
      this.waitForAccept = new BooleanSetting(
         "Wait For Accept", "Waits until the last player accepts, says no or the request runs out before asking the next one.", false
      );
      this.ignoreFriends = new BooleanSetting("Ignore Friends", "Never sends a request to players on your friends list.", true);
      this.skipPlayers = new StringBase("Skip Players", "Names that never get a request, separated by commas.", "");
      this.tpaFlow = new TpaFlow(new Random());
      this.tpaStatusCard = new TpaStatusCard();
      this.skippedNames = Set.of();
      this.menuSnapshot = Snapshot.INSTANCE;
      this.addSettings(
         new ConfigSetting[]{
            this.homeName, this.requestInterval, this.playerCooldown, this.waitAfterDeath, this.waitForAccept, this.ignoreFriends, this.skipPlayers
         }
      );
   }

   private Predicate<String> buildSkipPredicate() {
      String text = this.skipPlayers.getCurrentText();
      if (text == null) {
         text = "";
      }

      if (!text.equals(this.lastSkipPlayersText)) {
         var hashSet = new HashSet();

         for (String autoTpaText : text.split("[,\\s]+")) {
            String trim = autoTpaText.trim();
            if (!trim.isEmpty()) {
               hashSet.add(TpaPicker.getLowerCase(trim));
            }
         }

         this.lastSkipPlayersText = text;
         this.skippedNames = Set.copyOf(hashSet);
      }

      var copyOf = this.skippedNames;
      boolean booleanValue = this.ignoreFriends.isEnabled();
      return lowerCaseText -> copyOf.contains(TpaPicker.getLowerCase(lowerCaseText)) || booleanValue && FriendNameStore.containsFriendIgnoreCase(lowerCaseText);
   }

   private boolean updateConfirmDialog(Screen currentScreen, long timeMillis) {
      if (!(currentScreen instanceof DialogScreen)) {
         return false;
      } else if (currentScreen != this.activeConfirmScreen) {
         if (this.lastTpaTarget != null && timeMillis - this.lastTpaSentMs <= 8000L && TpaReplies.isTeleportToYouMessage(getScreenText(currentScreen), this.lastTpaTarget)) {
            this.activeConfirmScreen = currentScreen;
            this.confirmScreenSeenMs = timeMillis;
            this.confirmPressed = false;
            return true;
         } else {
            return false;
         }
      } else {
         if (!this.confirmPressed && timeMillis - this.confirmScreenSeenMs >= 350L && pressConfirmButton(currentScreen)) {
            this.confirmPressed = true;
            this.lastTpaTarget = null;
         }

         return true;
      }
   }

   @Override
   protected void onDisable() {
      instance = null;
      RECENT_MESSAGES.clear();
      this.tpaFlow.updateIdleState();
      this.connection = null;
      this.lastWorld = null;
      this.resetConfirmState();
      this.menuSnapshot = Snapshot.INSTANCE;
   }

   @Override
   protected void onPacketReceive(AutoVanish autoVanish) {
      if (autoVanish.packet instanceof ClientboundPlayerPositionPacket) {
         this.serverTeleported = true;
      } else if (autoVanish.packet instanceof ClientboundSystemChatPacket gameMessageS2CPacket && gameMessageS2CPacket.overlay() && gameMessageS2CPacket.content() != null) {
         recordOverlayMessage(gameMessageS2CPacket.content().getString());
      }
   }

   private static List<String> drainRecentMessages() {
      if (RECENT_MESSAGES.isEmpty()) {
         return List.of();
      } else {
         var arrayList = new ArrayList(RECENT_MESSAGES.size());

         String concurrentQueueText;
         while ((concurrentQueueText = RECENT_MESSAGES.poll()) != null) {
            arrayList.add(concurrentQueueText);
         }

         return arrayList;
      }
   }

   private Collection<String> getNearbyPlayerNames(LocalPlayer player) {
      var arrayList = new ArrayList(2);
      double profilePlayersValue = 36.0;

      for (AbstractClientPlayer abstractClientPlayerEntity : FrameSnapshot.players()) {
         if (abstractClientPlayerEntity != player && !(abstractClientPlayerEntity.distanceToSqr(player) > profilePlayersValue)) {
            arrayList.add(abstractClientPlayerEntity.getGameProfile().name());
         }
      }

      return arrayList;
   }
}

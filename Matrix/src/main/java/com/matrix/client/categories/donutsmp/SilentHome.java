package com.matrix.client.categories.donutsmp;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.config.StringBase;
import com.matrix.client.utils.HomeHop.Action;
import com.matrix.client.utils.HomeHop.Input;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.utils.TpaFlow.Spot;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import com.matrix.client.categories.bots.AutoTpaHere;
import com.matrix.client.utils.HomeHop;
import com.matrix.client.utils.AutoVanish;
import com.matrix.client.categories.settings.Notifications;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.RtpRegions;
import com.matrix.client.categories.bots.AnchorHunter;
import com.matrix.client.categories.bots.RtpBaseAlert;
import com.matrix.client.utils.TpaReplies;
import com.matrix.client.utils.HomeReplies;
import com.matrix.client.utils.ExtUtils;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.TpaFlow;

public class SilentHome extends Module {
   private final EnumSetting regionSetting;
   private Connection connection;
   private final ConcurrentLinkedQueue<String> pendingMessages;
   private HomeHop homeHop;
   private final RtpRegions rtpRegions;
   public static final List<Class<? extends Module>> SILENT_HOME_MODULES = List.of(AnchorHunter.class, AutoTpaHere.class, RtpBaseAlert.class);
   private final BooleanSetting hideMessagesSetting;
   private volatile long suppressUntilMs;
   private final StringBase matrix = new StringBase(
      "Home Name", "The home it sets where you stand and brings you back to. It replaces a home with this name, so don't use your base's home name.", "matrix"
   );
   private int tickCount;
   private final AtomicInteger pendingMessageCount;
   private volatile Set<String> onlinePlayerNames;
   private long stopAtMs;

   private void sendSuppressedCommand(String chatCommandText) {
      ClientPacketListener networkHandler = mc.getConnection();
      if (networkHandler != null && chatCommandText != null && !chatCommandText.isBlank()) {
         this.suppressUntilMs = System.currentTimeMillis() + 2000L;
         networkHandler.sendCommand(chatCommandText);
      }
   }

   private List<String> drainPendingMessages() {
      var arrayList = new ArrayList();

      String atomicConcurrentText;
      while ((atomicConcurrentText = this.pendingMessages.poll()) != null) {
         this.pendingMessageCount.decrementAndGet();
         arrayList.add(atomicConcurrentText);
      }

      return arrayList;
   }

   private String getConflictingModuleName() {
      for (Class silentHomeModulesItem : SILENT_HOME_MODULES) {
         Module iliIiiliiiii = ModuleRegistry.getModule(silentHomeModulesItem);
         if (iliIiiliiiii != null && iliIiiliiiii != this && iliIiiliiiii.isEnabled()) {
            return iliIiiliiiii.getCategory();
         }
      }

      return null;
   }

   private Set<String> getOnlinePlayerNames() {
      var hashSet = new HashSet();
      ClientPacketListener networkHandler = mc.getConnection();
      if (networkHandler == null) {
         return hashSet;
      } else {
         for (PlayerInfo playerListEntry : networkHandler.getOnlinePlayers()) {
            if (playerListEntry != null && playerListEntry.getProfile() != null && playerListEntry.getProfile().name() != null) {
               hashSet.add(playerListEntry.getProfile().name().toLowerCase(Locale.ROOT));
            }
         }

         return hashSet;
      }
   }

   private void notifyStatus(String silentHomeText, boolean silentHomeFlag) {
      if (silentHomeText != null) {
         if (!Notifications.isInstanceBase()) {
            if (mc.player != null) {
               com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a77[Silent Home]\u00a7r " + silentHomeText), false);
            }
         } else {
            DisabledEnabled.getInstance().handleDisabledEnabled("Silent Home", silentHomeText, silentHomeFlag);
         }
      }
   }

   private void closeContainerScreen() {
      LocalPlayer player = mc.player;
      if (player != null && mc.screen instanceof AbstractContainerScreen && player.containerMenu != player.inventoryMenu) {
         player.closeContainer();
      }
   }

   private void queueTextFromPacket(Packet<?> packet) {
      if (packet instanceof ClientboundSystemChatPacket gameMessageS2CPacket) {
         if (gameMessageS2CPacket.content() != null) {
            this.queueMessage(gameMessageS2CPacket.content().getString());
         }
      } else if (packet instanceof ClientboundSetActionBarTextPacket overlayMessageS2CPacket) {
         if (overlayMessageS2CPacket.text() != null) {
            this.queueMessage(overlayMessageS2CPacket.text().getString());
         }
      } else if (packet instanceof ClientboundSetTitleTextPacket titleS2CPacket) {
         if (titleS2CPacket.text() != null) {
            this.queueMessage(titleS2CPacket.text().getString());
         }
      } else if (packet instanceof ClientboundSetSubtitleTextPacket subtitleS2CPacket && subtitleS2CPacket.text() != null) {
         this.queueMessage(subtitleS2CPacket.text().getString());
      }
   }

   private void stopHomeHop(String homeHopText, boolean homeHopFlag) {
      this.homeHop = null;
      this.stopAtMs = 0L;
      if (this.isEnabled()) {
         try (AutoCloseable disabledEnabled = DisabledEnabled.getInstance().getDisabledEnabled()) {
            this.setEnabled(false);
         } catch (Exception e) {
            this.homeHop = null;
         }
      }

      if (homeHopText != null) {
         this.notifyStatus(homeHopText, homeHopFlag);
      }
   }

   public SilentHome() {
      super("Silent Home", IconsPngType.DONUTSMP);
      this.regionSetting = new EnumSetting(
         "Region", "Which /rtp region to use. Random picks a different one each time.", "Random", RtpRegions.RANDOM_REGION_ITEMS.toArray(new String[0])
      );
      this.hideMessagesSetting = new BooleanSetting("Hide Messages", "Hide the chat lines that /sethome, /rtp and /home print while it runs.", true);
      this.pendingMessages = new ConcurrentLinkedQueue<>();
      this.pendingMessageCount = new AtomicInteger();
      this.rtpRegions = new RtpRegions();
      this.onlinePlayerNames = Set.of();
      this.addSettings(new ConfigSetting[]{this.matrix, this.regionSetting, this.hideMessagesSetting});
   }

   @Override
   protected void onDisable() {
      this.homeHop = null;
      this.connection = null;
      this.suppressUntilMs = 0L;
      this.pendingMessages.clear();
      this.pendingMessageCount.set(0);
   }

   private void queueMessage(String atomicIntegerText) {
      if (atomicIntegerText != null && !atomicIntegerText.isBlank() && this.pendingMessageCount.get() < 256) {
         this.pendingMessages.offer(atomicIntegerText);
         this.pendingMessageCount.incrementAndGet();
      }
   }

   @Override
   protected void onEnable() {
      this.pendingMessages.clear();
      this.pendingMessageCount.set(0);
      this.homeHop = null;
      this.connection = null;
      this.stopAtMs = 0L;
      this.tickCount = 0;
      if (mc != null) {
         if (mc.player != null && mc.level != null && mc.getConnection() != null) {
            String formatText = this.getConflictingModuleName();
            if (formatText != null) {
               mc.schedule(() -> this.stopHomeHop("Turn off " + formatText + " first.", false));
            } else {
               String silentHomeText = this.matrix.getCurrentText() == null ? "" : this.matrix.getCurrentText().trim();
               if (!HomeHop.isValidHomeName(silentHomeText)) {
                  mc.schedule(() -> this.stopHomeHop("Home Name can only use letters, numbers, - and _.", false));
               } else {
                  this.homeHop = new HomeHop(silentHomeText, this.regionSetting.getCurrentOption(), this.rtpRegions);
                  this.connection = mc.getConnection().getConnection();
                  this.onlinePlayerNames = this.getOnlinePlayerNames();
                  this.suppressUntilMs = System.currentTimeMillis() + 2000L;
               }
            }
         } else {
            mc.schedule(() -> this.stopHomeHop(null, false));
         }
      }
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null && mc.getConnection() != null) {
         long currentMillis = System.currentTimeMillis();
         if (this.homeHop == null) {
            if (this.stopAtMs > 0L && currentMillis >= this.stopAtMs) {
               this.stopHomeHop(null, false);
            }
         } else if (mc.getConnection().getConnection() != this.connection) {
            this.stopHomeHop("You left the server - Silent Home stopped.", false);
         } else {
            this.tickCount++;
            if (this.tickCount % 20 == 0) {
               this.onlinePlayerNames = this.getOnlinePlayerNames();
            }

            LocalPlayer player = mc.player;
            var atomicConcurrent = this.drainPendingMessages();
            Spot spot = new Spot(mc.level.dimension().identifier().toString(), player.getX(), player.getY(), player.getZ());
            boolean iIiFlag = mc.screen instanceof AbstractContainerScreen && player.containerMenu != player.inventoryMenu;
            boolean iIiFlag2 = !player.isAlive() || mc.screen instanceof DeathScreen;
            var homeHideSet = this.onlinePlayerNames;
            Action homeStopped = this.homeHop
               .advance(
                  new Input(currentMillis, spot, player.onGround() || player.isInWater(), iIiFlag, iIiFlag2, atomicConcurrent, names -> homeHideSet.contains(names.toLowerCase(Locale.ROOT)))
               );
            if (this.homeHop.isActive(currentMillis)) {
               this.suppressUntilMs = currentMillis + 2000L;
            }

            switch (homeStopped.kind()) {
               case COMMAND:
                  this.sendSuppressedCommand(homeStopped.text());
                  break;
               case PICK_REGION:
                  this.clickSlotMatchingName(homeStopped.text());
                  break;
               case FAIL_MENU:
                  this.closeContainerScreen();
                  this.stopHomeHop(homeStopped.text(), false);
                  break;
               case FAIL:
                  this.stopHomeHop(homeStopped.text(), false);
                  break;
               case DONE:
                  this.homeHop = null;
                  this.stopAtMs = currentMillis + 2000L;
                  this.notifyStatus(homeStopped.text(), true);
            }
         }
      }
   }

   private void clickSlotMatchingName(String rowsSlotText) {
      LocalPlayer player = mc.player;
      if (player != null && rowsSlotText != null && player.containerMenu instanceof ChestMenu genericContainerScreenHandle) {
         String lowerCase = rowsSlotText.toLowerCase(Locale.ROOT);
         String replace = lowerCase.replace(" ", "");
         int rowsScaled = genericContainerScreenHandle.getRowCount() * 9;

         for (int i = 0; i < rowsScaled && i < genericContainerScreenHandle.slots.size(); i++) {
            ItemStack stack = genericContainerScreenHandle.getSlot(i).getItem();
            if (!stack.isEmpty()) {
               String normalizeSmallCaps = TpaReplies.normalizeSmallCaps(stack.getHoverName().getString());
               if (normalizeSmallCaps.contains(lowerCase) || normalizeSmallCaps.replace(" ", "").replace("-", "").contains(replace)) {
                  int syncId = genericContainerScreenHandle.containerId;
                  int rowsSlotValue = i;
                  ExtUtils.handleExt(
                     () -> {
                        if (mc.player != null
                           && mc.gameMode != null
                           && mc.player.containerMenu.containerId == syncId) {
                           mc.gameMode.handleContainerInput(syncId, rowsSlotValue, 0, ContainerInput.PICKUP, mc.player);
                        }
                     },
                     false
                  );
                  return;
               }
            }
         }
      }
   }

   @Override
   protected void onPacketReceive(AutoVanish autoVanish) {
      if (autoVanish != null && autoVanish.packet != null) {
         if (!(autoVanish.packet instanceof BundlePacket bundlePacket)) {
            if (autoVanish.packet instanceof ClientboundSystemChatPacket gameMessageS2CPacket && gameMessageS2CPacket.content() != null) {
               String iiIText = gameMessageS2CPacket.content().getString();
               this.queueMessage(iiIText);
               if (!gameMessageS2CPacket.overlay() && this.hideMessagesSetting.isEnabled() && System.currentTimeMillis() <= this.suppressUntilMs) {
                  var homeHideSet = this.onlinePlayerNames;
                  if (HomeReplies.isHomeRelatedMessage(iiIText, iiIText2 -> homeHideSet.contains(iiIText2.toLowerCase(Locale.ROOT)))) {
                     autoVanish.updateFlag();
                  }
               }
            } else {
               this.queueTextFromPacket(autoVanish.packet);
            }
         } else {
            for (Packet packet : (Iterable<net.minecraft.network.protocol.Packet>) (bundlePacket.subPackets())) {
               this.queueTextFromPacket(packet);
            }
         }
      }
   }
}

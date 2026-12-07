package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.gui.AcBanner;
import com.matrix.client.gui.AcBanner.Card;
import com.matrix.client.utils.AcPulse.Change;
import com.matrix.client.utils.AcPulse.State;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundLoginPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.level.Level;
import com.matrix.client.categories.donutsmp.StaffList;
import com.matrix.client.utils.AcPulse;
import com.matrix.client.utils.AutoVanish;
import ai.auth.Module;
import com.matrix.client.utils.MatrixLines;
import com.matrix.client.utils.DonutRegions;
import com.matrix.client.utils.IconsPngType;

public class ACAlert extends Module {
   private boolean anticheatBackFlag;
   private final BooleanSetting booleanBase;
   static final String ANTICHEAT_BACK = "Anticheat Back On";
   private final BooleanSetting chatToo;
   private final BooleanSetting backOnAlert = new BooleanSetting("Back On Alert", "Also pop a toast when the anticheat comes back", true);
   static final String ANTICHEAT = "Anticheat Off";
   private final AcPulse acPulse;
   private final Map<String, State> chatSoundMap;
   static final String ANTICHEAT_ON_LABEL = "Anticheat On";

   public ACAlert() {
      super("ACAlert", IconsPngType.MISC);
      this.booleanBase = new BooleanSetting("Sound", "Play a soft sound with each toast", true);
      this.chatToo = new BooleanSetting("Chat Too", "Also post each message in chat", false);
      this.acPulse = new AcPulse();
      this.chatSoundMap = new HashMap<>();
      this.addSettings(new ConfigSetting[]{this.backOnAlert, this.booleanBase, this.chatToo});
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null && !mc.isLocalServer()) {
         Change atomicInteger = this.acPulse.getAtomicInteger();
         if (atomicInteger != Change.NONE) {
            String formatSmpDonut = this.formatSmpDonut();
            State put = this.chatSoundMap.put(formatSmpDonut, this.acPulse.getState());
            boolean anticheatBackFlag = this.anticheatBackFlag;
            this.anticheatBackFlag = false;
            if (atomicInteger == Change.WENT_OFF) {
               if (put != State.OFF) {
                  this.handlePlayMessage(true, "Anticheat Off", formatSmpDonut, MatrixLines.formatWatchingAct());
               }
            } else if (put == State.OFF) {
               if (this.backOnAlert.isEnabled()) {
                  this.handlePlayMessage(false, "Anticheat Back On", formatSmpDonut, MatrixLines.formatWatchingLegit());
               }
            } else if (anticheatBackFlag) {
               this.handlePlayMessage(false, "Anticheat On", formatSmpDonut, MatrixLines.formatBusinessWatching());
            }
         }
      }
   }

   @Override
   protected void onEnable() {
      this.acPulse.updateAtomic();
      this.chatSoundMap.clear();
      this.anticheatBackFlag = true;
   }

   @Override
   protected void onDisable() {
      AcBanner.updatePollDeque();
   }

   @Override
   protected void onPacketReceive(AutoVanish autoVanish) {
      if (autoVanish.packet instanceof BundlePacket bundlePacket) {
         for (Packet packet : (Iterable<net.minecraft.network.protocol.Packet>) (bundlePacket.subPackets())) {
            this.handlePulse(packet);
         }
      } else {
         this.handlePulse(autoVanish.packet);
      }
   }

   private String formatSmpDonut() {
      ClientLevel world = mc.level;
      boolean donutsmpAddress = StaffList.isDonutsmpAddress();
      String formatSmpDonut = Level.NETHER.equals(world.dimension()) ? "Nether" : (Level.END.equals(world.dimension()) ? "The End" : null);
      if (donutsmpAddress) {
         if (formatSmpDonut != null) {
            return formatSmpDonut;
         } else {
            String formatAsiaTexts = DonutRegions.formatAsiaTexts(mc.player.getX(), mc.player.getZ());
            return formatAsiaTexts == null ? "DonutSMP" : formatAsiaTexts;
         }
      } else {
         ServerData currentServerEntry = mc.getCurrentServer();
         String smpDonutText = currentServerEntry == null ? "this server" : (currentServerEntry.ip != null && !currentServerEntry.ip.isBlank() ? currentServerEntry.ip.trim() : currentServerEntry.name);
         return formatSmpDonut == null ? smpDonutText : smpDonutText + " " + formatSmpDonut;
      }
   }

   private void handlePlayMessage(boolean playMessageFlag, String playMessageText, String playMessageText2, String playMessageText3) {
      AcBanner.handleDequeArray(new Card(playMessageText, playMessageText2, playMessageText3, playMessageFlag));
      if (this.booleanBase.isEnabled()) {
         mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_TOAST_IN, playMessageFlag ? 1.15F : 0.8F, 1.0F));
      }

      if (this.chatToo.isEnabled() && mc.player != null) {
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal((playMessageFlag ? "\u00a7a" : "\u00a7c") + playMessageText + " \u00a77" + playMessageText2 + " \u00a7f" + playMessageText3), false);
      }
   }

   private void handlePulse(Packet<?> packet) {
      if (packet instanceof ClientboundPingPacket) {
         this.acPulse.updateAtomicInteger();
      } else if (packet instanceof ClientboundSetTimePacket) {
         this.acPulse.updateAtomicIntegerAtomicIntegerAtomicBoolean();
      } else if (packet instanceof ClientboundLoginPacket || packet instanceof ClientboundRespawnPacket) {
         this.acPulse.updateAtomic();
      }
   }
}

package com.matrix.client.categories.donutsmp;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.utils.EvidenceAccumulator.Decision;
import com.matrix.client.utils.StaffPresenceTracker.Departure;
import com.matrix.client.gui.DisabledEnabled;
import com.mojang.brigadier.suggestion.Suggestion;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.network.protocol.game.ClientboundCommandSuggestionsPacket;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoUpdatePacket.Action;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.EvidenceAccumulator;
import com.matrix.client.utils.StaffPresenceTracker;
import com.matrix.client.categories.misc.NameProtect;
import com.matrix.client.utils.AutoVanish;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public final class AntiVanish extends Module {
   private volatile List<String> commandTargetableNames;
   private Object lastSeenWorld;
   private final StaffPresenceTracker rosterTimeline = new StaffPresenceTracker();
   private int nextCompletionRequestId;
   private final Map<String, Long> lastReportTimes;
   private final ConcurrentLinkedQueue<AntiVanish.Input> pendingInputs;
   private final EvidenceAccumulator evidenceAccumulator = new EvidenceAccumulator();
   private final Set<Integer> pendingCompletionIds;
   private final Deque<AntiVanish.ChatLine> recentChatLines;
   private int scanTickCounter;

   private static long getTimeMillis() {
      return System.currentTimeMillis();
   }

   private boolean hasRecentLeaveMessageFor(String anyMatchText) {
      if (anyMatchText == null) {
         return false;
      } else {
         String lowerCase = anyMatchText.toLowerCase(Locale.ROOT);
         long timeMillis = getTimeMillis();
         return this.recentChatLines
            .stream()
            .anyMatch(
               line -> timeMillis - line.timeMs < 8000L
                  && line.text.toLowerCase(Locale.ROOT).contains(lowerCase)
                  && (
                     line.text.toLowerCase(Locale.ROOT).contains("left")
                        || line.text.toLowerCase(Locale.ROOT).contains("quit")
                        || line.text.toLowerCase(Locale.ROOT).contains("disconnect")
                  )
            );
      }
   }

   private void checkInvisibleStaffMetadata(int invisibleUuidValue) {
      if (mc.level.getEntity(invisibleUuidValue) instanceof Player playerEntity
         && playerEntity != mc.player
         && playerEntity.isInvisible()
         && playerEntity.distanceToSqr(mc.player) <= 4096.0
         && this.rosterTimeline.isStaff(playerEntity.getUUID())) {
         this.reportVanishEvidence(
            playerEntity.getUUID(),
            this.rosterTimeline.getKnownName(playerEntity.getUUID()),
            com.matrix.client.utils.EvidenceAccumulator.Clue.INVISIBLE_BODY,
            "Invisible state confirmed by metadata"
         );
      }
   }

   private boolean isExplainedByNearbyEntity(Vec3 vec) {
      if (vec != null && !(vec.distanceToSqr(mc.player.position()) > 4096.0)) {
         for (Entity entity : FrameSnapshot.entities()) {
            if (entity != mc.player) {
               if (entity instanceof Player playerEntity && !playerEntity.isInvisible() && entity.position().distanceToSqr(vec) <= 16.0) {
                  return true;
               }

               if (entity instanceof Projectile && entity.position().distanceToSqr(vec) <= 16.0) {
                  return true;
               }
            }
         }

         return false;
      } else {
         return true;
      }
   }

   @Override
   protected void onDisable() {
      this.resetState();
   }

   private void reportVanishEvidence(UUID uuid, String vanishAntiText, com.matrix.client.utils.EvidenceAccumulator.Clue clue, String vanishAntiText2) {
      Decision nearbyText = this.evidenceAccumulator.addEvidence(uuid, vanishAntiText, clue, vanishAntiText2, getTimeMillis());
      if (nearbyText.alert()) {
         String substring = NameProtect.getSubstring(nearbyText.subject());
         String substringText = substring + " - " + nearbyText.detail() + " (confidence " + nearbyText.score() + ")";
         com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a78[\u00a7cAntiVanish\u00a78] \u00a7f" + substringText), false);
         DisabledEnabled.getInstance().handleDisabledEnabled("AntiVanish", substringText, false);
         mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.ELDER_GUARDIAN_CURSE, 1.0F, 1.0F));
      }
   }

   private static boolean isInteractableBlockSound(String leverFenceText) {
      String lowerCase = stripNamespaceToLowerCase(leverFenceText);
      return (
            lowerCase.contains("chest")
               || lowerCase.contains("barrel")
               || lowerCase.contains("shulker_box")
               || lowerCase.contains("door")
               || lowerCase.contains("fence_gate")
               || lowerCase.contains("button")
               || lowerCase.contains("lever")
         )
         && (lowerCase.contains("open") || lowerCase.contains("close") || lowerCase.contains("click") || lowerCase.contains("locked"));
   }

   private UUID getLeftPlayerUuid(Component text2) {
      if (text2 != null
         && text2.getContents() instanceof TranslatableContents translatableTextContent
         && "multiplayer.player.left".equals(translatableTextContent.getKey())
         && translatableTextContent.getArgs().length != 0) {
         Object obj = translatableTextContent.getArgs()[0];
         String multiplayerLeftText = obj instanceof Component text3 ? text3.getString() : String.valueOf(obj);
         return this.rosterTimeline.findIdByName(multiplayerLeftText);
      } else {
         return null;
      }
   }

   private void checkUnexplainedSound(Vec3 vec, String unexplainedSoundText) {
      if (isInteractableBlockSound(unexplainedSoundText) && !this.isExplainedByNearbyEntity(vec)) {
         String formatEntityPos = this.formatRelativePosition(vec);
         this.reportThrottledEvidence(
            "sound:" + formatEntityPos + stripNamespaceToLowerCase(unexplainedSoundText), null, formatEntityPos, com.matrix.client.utils.EvidenceAccumulator.Clue.WORLD_SOUND, "Unexplained interaction sound", 4000L
         );
      }
   }

   private static String stripNamespaceToLowerCase(String lowerCaseText) {
      if (lowerCaseText == null) {
         return "unknown";
      } else {
         int indexOf = lowerCaseText.indexOf(58);
         return (indexOf < 0 ? lowerCaseText : lowerCaseText.substring(indexOf + 1)).toLowerCase(Locale.ROOT);
      }
   }

   private static String getSoundIdString(SoundEvent soundEvent) {
      return soundEvent != null && soundEvent.location() != null ? soundEvent.location().toString() : "";
   }

   private void scanInvisibleStaffNearby() {
      for (Player playerEntity : FrameSnapshot.players()) {
         if (playerEntity != mc.player
            && playerEntity.isInvisible()
            && !(playerEntity.distanceToSqr(mc.player) > 4096.0)
            && this.rosterTimeline.isStaff(playerEntity.getUUID())) {
            this.reportVanishEvidence(
               playerEntity.getUUID(), this.rosterTimeline.getKnownName(playerEntity.getUUID()), com.matrix.client.utils.EvidenceAccumulator.Clue.INVISIBLE_BODY, "Invisible staff body nearby"
            );
         }
      }
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null && mc.getConnection() != null) {
         if (this.lastSeenWorld != null && this.lastSeenWorld != mc.level) {
            this.resetState();
         }

         this.lastSeenWorld = mc.level;
         this.scanTickCounter++;
         this.drainPendingInputs();
         if (this.scanTickCounter % 5 == 0) {
            this.checkRosterDepartures();
            this.scanInvisibleStaffNearby();
         }

         if (this.scanTickCounter % 120 == 0) {
            this.sendNameCompletionRequest();
         }

         this.checkCommandTargetableRoster();
         this.expireOldEntries();
      } else {
         this.resetState();
      }
   }

   private void addChatLine(String dequeText) {
      this.recentChatLines.addLast(new AntiVanish.ChatLine(dequeText, getTimeMillis()));

      while (this.recentChatLines.size() > 48) {
         this.recentChatLines.removeFirst();
      }
   }

   private boolean hasHeatSourceNearby(Vec3 vec, String smokeSmokerText) {
      if (!stripNamespaceToLowerCase(smokeSmokerText).contains("smoke")) {
         return false;
      } else {
         BlockPos floored = BlockPos.containing(vec);

         for (int i = -2; i <= 2; i++) {
            for (int j = -2; j <= 2; j++) {
               for (int k = -2; k <= 2; k++) {
                  Identifier id = BuiltInRegistries.BLOCK.getKey(mc.level.getBlockState(floored.offset(i, j, k)).getBlock());
                  String lowerCase = stripNamespaceToLowerCase(id == null ? "" : id.toString());
                  if (lowerCase.contains("fire") || lowerCase.contains("torch") || lowerCase.contains("furnace") || lowerCase.contains("smoker") || lowerCase.contains("candle")) {
                     return true;
                  }
               }
            }
         }

         return false;
      }
   }

   private void checkSpectatorSwitch(UUID uuid, String spectatorSwitchedText) {
      if (uuid != null && this.rosterTimeline.isStaff(uuid) && GameType.SPECTATOR.getName().equals(spectatorSwitchedText)) {
         this.reportVanishEvidence(uuid, this.rosterTimeline.getKnownName(uuid), com.matrix.client.utils.EvidenceAccumulator.Clue.SPECTATOR_SWITCH, "Staff switched to spectator");
      }
   }

   public List<AntiVanish.HudEntry> getHudEntries() {
      return this.evidenceAccumulator
         .getActiveDecisions(getTimeMillis())
         .stream()
         .limit(4L)
         .map(decision -> new AntiVanish.HudEntry(decision.subject(), decision.detail()))
         .toList();
   }

   private void checkInvisibleStaffSound(int invisibleUuidValue, String invisibleUuidText) {
      if (isInteractableBlockSound(invisibleUuidText)) {
         if (mc.level.getEntity(invisibleUuidValue) instanceof Player playerEntity
            && playerEntity != mc.player
            && playerEntity.isInvisible()
            && this.rosterTimeline.isStaff(playerEntity.getUUID())) {
            this.reportVanishEvidence(
               playerEntity.getUUID(),
               this.rosterTimeline.getKnownName(playerEntity.getUUID()),
               com.matrix.client.utils.EvidenceAccumulator.Clue.ENTITY_SOUND,
               "Interaction sound from invisible staff"
            );
         }
      }
   }

   private void drainPendingInputs() {
      for (int i = 0; i < 384; i++) {
         AntiVanish.Input concurrentlinkedqueue = this.pendingInputs.poll();
         if (concurrentlinkedqueue == null) {
            break;
         }

         switch (concurrentlinkedqueue.kind) {
            case GAME_MODE:
               this.checkSpectatorSwitch(concurrentlinkedqueue.playerId, concurrentlinkedqueue.detail);
               break;
            case ENTITY_METADATA:
               this.checkInvisibleStaffMetadata(concurrentlinkedqueue.entityId);
               break;
            case ENTITY_SOUND:
               this.checkInvisibleStaffSound(concurrentlinkedqueue.entityId, concurrentlinkedqueue.detail);
               break;
            case WORLD_SOUND:
               this.checkUnexplainedSound(concurrentlinkedqueue.getPosition(), concurrentlinkedqueue.detail);
               break;
            case PARTICLE:
               this.checkUnexplainedParticles(concurrentlinkedqueue.getPosition(), concurrentlinkedqueue.detail);
               break;
            case CHAT:
               this.addChatLine(concurrentlinkedqueue.detail);
               break;
            case CONFIRMED_LEAVE:
               this.evidenceAccumulator.removePlayerCase(concurrentlinkedqueue.playerId);
         }
      }

      while (this.pendingInputs.size() > 2048) {
         this.pendingInputs.poll();
      }
   }

   private void checkUnexplainedParticles(Vec3 vec, String unexplainedParticlesText) {
      if (isPlayerLikeParticle(unexplainedParticlesText) && !this.isExplainedByNearbyEntity(vec) && !this.hasHeatSourceNearby(vec, unexplainedParticlesText)) {
         String formatEntityPos = this.formatRelativePosition(vec);
         this.reportThrottledEvidence(
            "particle:" + formatEntityPos + stripNamespaceToLowerCase(unexplainedParticlesText), null, formatEntityPos, com.matrix.client.utils.EvidenceAccumulator.Clue.PARTICLE_TRACE, "Unexplained player-like particles", 4000L
         );
      }
   }

   @Override
   protected void onEnable() {
      this.resetState();
      this.checkRosterDepartures();
   }

   private void checkCommandTargetableRoster() {
      var list = this.commandTargetableNames;
      if (list != null) {
         this.commandTargetableNames = null;
         var profileNetwork = this.rosterTimeline.getOnlinePlayerNames(mc);
         List list2 = list.stream()
            .filter(StaffPresenceTracker::isStaffName)
            .filter(name -> !profileNetwork.contains(name.toLowerCase(Locale.ROOT)))
            .filter(name -> !name.equalsIgnoreCase(mc.player.getName().getString()))
            .filter(name -> !this.hasRecentLeaveMessageFor(name))
            .toList();
         if (list2.size() <= 3) {
            for (String targetableRosterText : (Iterable<java.lang.String>) (list2)) {
               this.reportVanishEvidence(
                  this.rosterTimeline.findIdByName(targetableRosterText), targetableRosterText, com.matrix.client.utils.EvidenceAccumulator.Clue.TARGETABLE_OFF_ROSTER, "Staff is command-targetable but not listed"
               );
            }
         }
      }
   }

   private String formatRelativePosition(Vec3 vec) {
      Vec3 entityPos = mc.player.position();
      double deltaX = vec.x - entityPos.x;
      double deltaY = vec.y - entityPos.y;
      double deltaZ = vec.z - entityPos.z;
      String entityPosText = deltaZ < -1.0 ? "N" : (deltaZ > 1.0 ? "S" : "");
      String entityPosText2 = deltaX < -1.0 ? "W" : (deltaX > 1.0 ? "E" : "");
      return Math.round(Math.sqrt(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ)) + "m " + entityPosText + entityPosText2;
   }

   private void expireOldEntries() {
      long timeMillis = getTimeMillis();

      while (!this.recentChatLines.isEmpty() && timeMillis - this.recentChatLines.peekFirst().timeMs > 8000L) {
         this.recentChatLines.removeFirst();
      }

      this.lastReportTimes.entrySet().removeIf(timestamp -> timeMillis - timestamp.getValue() > 60000L);
      this.evidenceAccumulator.getActiveDecisions(timeMillis);
   }

   private void checkRosterDepartures() {
      long timeMillis = getTimeMillis();

      for (Departure departure : this.rosterTimeline.pollStaffDepartures(mc, timeMillis)) {
         if (!this.hasRecentLeaveMessageFor(departure.name())) {
            this.reportVanishEvidence(departure.id(), departure.name(), com.matrix.client.utils.EvidenceAccumulator.Clue.ROSTER_LOSS, "Roster presence ended");
         } else {
            this.evidenceAccumulator.removePlayerCase(departure.id());
         }
      }
   }

   public AntiVanish() {
      super("AntiVanish", IconsPngType.DONUTSMP);
      this.pendingInputs = new ConcurrentLinkedQueue<>();
      this.pendingCompletionIds = ConcurrentHashMap.newKeySet();
      this.lastReportTimes = new HashMap<>();
      this.recentChatLines = new ArrayDeque<>();
      this.nextCompletionRequestId = 41000;
   }

   private void sendNameCompletionRequest() {
      int msgMinecraftValue = this.nextCompletionRequestId++;
      if (this.nextCompletionRequestId > 49000) {
         this.nextCompletionRequestId = 41000;
      }

      this.pendingCompletionIds.add(msgMinecraftValue);

      while (this.pendingCompletionIds.size() > 6) {
         this.pendingCompletionIds.remove(this.pendingCompletionIds.iterator().next());
      }

      try {
         mc.getConnection().send(new ServerboundCommandSuggestionPacket(msgMinecraftValue, "minecraft:msg "));
      } catch (Throwable e) {
         this.pendingCompletionIds.remove(msgMinecraftValue);
      }
   }

   private void reportThrottledEvidence(String vanishText, UUID uuid, String vanishAntiText, com.matrix.client.utils.EvidenceAccumulator.Clue clue, String vanishText3, long vanishValue) {
      long timeMillis = getTimeMillis();
      if (timeMillis - this.lastReportTimes.getOrDefault(vanishText, 0L) >= vanishValue) {
         this.lastReportTimes.put(vanishText, timeMillis);
         this.reportVanishEvidence(uuid, vanishAntiText, clue, vanishText3);
      }
   }

   private static boolean isPlayerLikeParticle(String indicatorSmokeText) {
      String lowerCase = stripNamespaceToLowerCase(indicatorSmokeText);
      return lowerCase.contains("crit") || lowerCase.contains("enchanted_hit") || lowerCase.contains("damage_indicator") || lowerCase.contains("smoke");
   }

   @Override
   protected void onPacketReceive(AutoVanish autoVanish) {
      var packet = autoVanish.packet;
      if (packet instanceof ClientboundCommandSuggestionsPacket commandSuggestionsS2CPacket && this.pendingCompletionIds.remove(commandSuggestionsS2CPacket.id())) {
         var items = new ArrayList();

         for (Suggestion suggestion : commandSuggestionsS2CPacket.toSuggestions().getList()) {
            String iiIText = suggestion.getText();
            if (iiIText != null && !iiIText.isBlank()) {
               items.add(iiIText.trim());
            }
         }

         this.commandTargetableNames = items;
         autoVanish.updateFlag();
      } else if (packet instanceof ClientboundPlayerInfoUpdatePacket playerListS2CPacket && playerListS2CPacket.actions().contains(Action.UPDATE_GAME_MODE)) {
         playerListS2CPacket.entries()
            .stream()
            .filter(entry -> entry.gameMode() != null)
            .forEach(
               entry -> this.pendingInputs.offer(AntiVanish.Input.forPlayer(AntiVanish.Kind.GAME_MODE, entry.profileId(), entry.gameMode().getName()))
            );
      } else if (packet instanceof ClientboundSetEntityDataPacket entityTrackerUpdateS2CPacket) {
         this.pendingInputs.offer(AntiVanish.Input.forEntity(AntiVanish.Kind.ENTITY_METADATA, entityTrackerUpdateS2CPacket.id(), ""));
      } else if (packet instanceof ClientboundSoundEntityPacket playSoundFromEntityS2CPacket) {
         this.pendingInputs.offer(AntiVanish.Input.forEntity(AntiVanish.Kind.ENTITY_SOUND, playSoundFromEntityS2CPacket.getId(), getSoundIdString(playSoundFromEntityS2CPacket.getSound().value())));
      } else if (packet instanceof ClientboundSoundPacket playSoundS2CPacket) {
         this.pendingInputs
            .offer(AntiVanish.Input.atPosition(AntiVanish.Kind.WORLD_SOUND, playSoundS2CPacket.getX(), playSoundS2CPacket.getY(), playSoundS2CPacket.getZ(), getSoundIdString(playSoundS2CPacket.getSound().value())));
      } else if (packet instanceof ClientboundLevelParticlesPacket particleS2CPacket) {
         Identifier id = BuiltInRegistries.PARTICLE_TYPE.getKey(particleS2CPacket.getParticle().getType());
         this.pendingInputs
            .offer(AntiVanish.Input.atPosition(AntiVanish.Kind.PARTICLE, particleS2CPacket.getX(), particleS2CPacket.getY(), particleS2CPacket.getZ(), id == null ? "" : id.toString()));
      } else if (packet instanceof ClientboundSystemChatPacket gameMessageS2CPacket) {
         String detail = gameMessageS2CPacket.content() == null ? "" : gameMessageS2CPacket.content().getString();
         if (!detail.isBlank()) {
            this.pendingInputs.offer(AntiVanish.Input.ofText(AntiVanish.Kind.CHAT, detail));
         }

         UUID multiplayerLeft = this.getLeftPlayerUuid(gameMessageS2CPacket.content());
         if (multiplayerLeft != null) {
            this.pendingInputs.offer(AntiVanish.Input.forPlayer(AntiVanish.Kind.CONFIRMED_LEAVE, multiplayerLeft, ""));
         }
      }
   }

   private void resetState() {
      this.rosterTimeline.reset();
      this.evidenceAccumulator.clear();
      this.pendingInputs.clear();
      this.pendingCompletionIds.clear();
      this.lastReportTimes.clear();
      this.recentChatLines.clear();
      this.commandTargetableNames = null;
      this.lastSeenWorld = null;
      this.scanTickCounter = 0;
      this.nextCompletionRequestId = 41000;
   }

   private record ChatLine(String text, long timeMs) {
   }

   public record HudEntry(String name, String reason) {
   }

   private record Input(AntiVanish.Kind kind, UUID playerId, int entityId, double x, double y, double z, String detail) {
      static AntiVanish.Input forEntity(AntiVanish.Kind id, int kind, String detail) {
         return new AntiVanish.Input(id, null, kind, 0.0, 0.0, 0.0, detail);
      }

      static AntiVanish.Input forPlayer(AntiVanish.Kind detail, UUID id, String kind) {
         return new AntiVanish.Input(detail, id, -1, 0.0, 0.0, 0.0, kind);
      }

      static AntiVanish.Input atPosition(AntiVanish.Kind detail, double y, double kind, double x, String z) {
         return new AntiVanish.Input(detail, null, -1, y, kind, x, z);
      }

      static AntiVanish.Input ofText(AntiVanish.Kind kind, String detail) {
         return new AntiVanish.Input(kind, null, -1, 0.0, 0.0, 0.0, detail);
      }

      Vec3 getPosition() {
         return new Vec3(this.x, this.y, this.z);
      }
   }

   private static enum Kind {
      GAME_MODE,
      ENTITY_METADATA,
      ENTITY_SOUND,
      WORLD_SOUND,
      PARTICLE,
      CHAT,
      CONFIRMED_LEAVE;
   }
}

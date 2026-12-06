package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.utils.IconsPngType;
import com.mojang.authlib.GameProfile;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.Entity.RemovalReason;

/**
 * Records the last minute of combat around you (positions and rotations of the players you
 * were fighting) and replays it as client-side ghost players, looping so it doubles as a
 * training dummy. Ghosts are never sent to the server.
 */
public class CombatReplay extends Module {
   private static final int MAX_TRACKED = 8;
   private static final double TRACK_RANGE = 48.0;
   private final DoubleSetting recording = new DoubleSetting("Recording", "Seconds kept in the ring buffer", 60.0, 15.0, 120.0, 5.0);
   private final DoubleSetting speed = new DoubleSetting("Playback Speed", "Frames replayed per game tick", 1.0, 1.0, 4.0, 0.5);
   private final BooleanSetting onDeath = new BooleanSetting("On Death", "Freeze and replay the last minute when you die", true);
   private final BooleanSetting loop = new BooleanSetting("Loop", "Restart the replay at the end (training dummy)", true);
   private final BooleanSetting hideFirstPerson = new BooleanSetting("Hide In First Person", "Hide the ghosts while in first person", false);
   private final ButtonBase replay = new ButtonBase("Replay", "Replay the recorded minute", "Play", this::replayRecording);
   private final List<Frame> frames = new ArrayList<>();
   private final List<Frame> clip = new ArrayList<>();
   private final Map<String, OtherClientPlayerEntity> ghosts = new HashMap<>();
   private double cursor;
   private boolean playing;
   private boolean wasDead;
   private Object world;

   public CombatReplay() {
      super("Combat Replay", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.recording, this.speed, this.onDeath, this.loop, this.hideFirstPerson, this.replay});
   }

   @Override
   protected void onEnable() {
      this.world = null;
   }

   @Override
   protected void onDisable() {
      this.stop();
      this.frames.clear();
      this.clip.clear();
      this.world = null;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         this.stop();
         this.frames.clear();
         this.clip.clear();
         return;
      }

      if (this.world != mc.world) {
         this.world = mc.world;
         this.frames.clear();
         this.clip.clear();
         this.stop();
      }

      boolean dead = mc.player.isDead() || mc.player.getHealth() <= 0.0F;

      if (this.playing) {
         this.step();
      } else if (!dead) {
         this.record();
      }

      if (dead && !this.wasDead && this.onDeath.isEnabled() && !this.playing) {
         this.startPlayback(this.frames);
      }

      this.wasDead = dead;
   }

   private void record() {
      int capacity = Math.max(20, (int)(this.recording.getValue() * 20.0));

      while (this.frames.size() >= capacity) {
         this.frames.remove(0);
      }

      List<State> states = new ArrayList<>();
      int tracked = 0;

      for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
         if (player == mc.player || tracked >= MAX_TRACKED) {
            continue;
         }

         if (player.squaredDistanceTo(mc.player) > TRACK_RANGE * TRACK_RANGE) {
            continue;
         }

         states.add(
            new State(
               player.getName().getString(),
               player.getX(),
               player.getY(),
               player.getZ(),
               player.getYaw(),
               player.getPitch(),
               player.isSneaking()
            )
         );
         tracked++;
      }

      this.frames.add(new Frame(states));
   }

   private void replayRecording() {
      if (mc.world == null) {
         return;
      }

      this.startPlayback(this.frames);
   }

   private void startPlayback(List<Frame> source) {
      if (mc.world == null || source.size() < 10) {
         return;
      }

      this.stop();
      this.clip.clear();
      this.clip.addAll(source);
      this.cursor = 0.0;
      this.playing = true;
      this.applyFrame(this.clip.get(0));
   }

   private void step() {
      if (this.clip.isEmpty()) {
         this.stop();
         return;
      }

      this.cursor += Math.max(0.25, this.speed.getValue());
      if (this.cursor >= this.clip.size()) {
         if (!this.loop.isEnabled()) {
            this.stop();
            return;
         }

         this.cursor = 0.0;
      }

      this.applyFrame(this.clip.get((int)Math.min(this.cursor, this.clip.size() - 1)));
   }

   private void applyFrame(Frame frame) {
      if (mc.world == null) {
         return;
      }

      Set<String> present = new HashSet<>();
      boolean hidden = this.hideFirstPerson.isEnabled() && mc.options.getPerspective().isFirstPerson();

      for (State state : frame.states) {
         present.add(state.name);
         OtherClientPlayerEntity ghost = this.ghosts.get(state.name);
         if (ghost == null) {
            ghost = new OtherClientPlayerEntity(mc.world, new GameProfile(UUID.randomUUID(), state.name));
            mc.world.addEntity(ghost);
            this.ghosts.put(state.name, ghost);
         }

         ghost.setPosition(state.x, state.y, state.z);
         ghost.setYaw(state.yaw);
         ghost.setPitch(state.pitch);
         ghost.setHeadYaw(state.yaw);
         ghost.setSneaking(state.sneaking);
         ghost.setInvisible(hidden);
      }

      for (Map.Entry<String, OtherClientPlayerEntity> entry : this.ghosts.entrySet()) {
         if (!present.contains(entry.getKey())) {
            entry.getValue().setInvisible(true);
         }
      }
   }

   private void stop() {
      if (mc.world != null) {
         for (OtherClientPlayerEntity ghost : this.ghosts.values()) {
            mc.world.removeEntity(ghost.getId(), RemovalReason.DISCARDED);
         }
      }

      this.ghosts.clear();
      this.playing = false;
      this.cursor = 0.0;
   }

   private static final class Frame {
      private final List<State> states;

      Frame(List<State> states) {
         this.states = states;
      }
   }

   private static final class State {
      private final String name;
      private final double x;
      private final double y;
      private final double z;
      private final float yaw;
      private final float pitch;
      private final boolean sneaking;

      State(String name, double x, double y, double z, float yaw, float pitch, boolean sneaking) {
         this.name = name;
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.pitch = pitch;
         this.sneaking = sneaking;
      }
   }
}

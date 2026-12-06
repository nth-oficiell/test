package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.utils.IconsPngType;
import com.mojang.authlib.GameProfile;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.client.network.OtherClientPlayerEntity;
import net.minecraft.entity.Entity.RemovalReason;

/**
 * Records the last minute of your own movement and plays it back as a ghost player when
 * you die (or from the Replay button). The ghost is a client-side entity, so nothing is
 * sent to the server and other players never see it.
 */
public class GhostReplay extends Module {
   private final DoubleSetting recording = new DoubleSetting("Recording", "Seconds kept in the ring buffer", 60.0, 10.0, 120.0, 5.0);
   private final DoubleSetting speed = new DoubleSetting("Playback Speed", "Recorded ticks replayed per game tick", 6.0, 1.0, 20.0, 1.0);
   private final BooleanSetting onDeath = new BooleanSetting("Replay On Death", "Play the last minute back when you die", true);
   private final BooleanSetting hideNear = new BooleanSetting("Hide Up Close", "Hide the ghost when it is within two blocks of you", false);
   private final List<Frame> frames = new ArrayList<>();
   private final ButtonBase replay = new ButtonBase("Replay", "Play the recorded minute back as a ghost", "Play", this::startPlayback);
   private OtherClientPlayerEntity ghost;
   private int cursor;
   private boolean wasDead;
   private Object world;

   public GhostReplay() {
      super("Ghost Replay", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.recording, this.speed, this.onDeath, this.hideNear, this.replay});
   }

   @Override
   protected void onEnable() {
      this.world = null;
   }

   @Override
   protected void onDisable() {
      this.removeGhost();
      this.frames.clear();
      this.world = null;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         this.removeGhost();
         this.frames.clear();
         return;
      }

      if (this.world != mc.world) {
         this.world = mc.world;
         this.frames.clear();
         this.removeGhost();
      }

      boolean dead = mc.player.isDead() || mc.player.getHealth() <= 0.0F;

      if (this.ghost != null) {
         this.stepPlayback();
      } else if (!dead) {
         this.record();
      }

      if (dead && !this.wasDead && this.onDeath.isEnabled() && this.ghost == null) {
         this.startPlayback();
      }

      this.wasDead = dead;
      if (this.ghost != null && this.hideNear.isEnabled()) {
         this.ghost.setInvisible(this.ghost.squaredDistanceTo(mc.player) < 4.0);
      }
   }

   private void record() {
      int capacity = Math.max(20, (int)(this.recording.getValue() * 20.0));

      while (this.frames.size() >= capacity) {
         this.frames.remove(0);
      }

      this.frames.add(
         new Frame(
            mc.player.getX(),
            mc.player.getY(),
            mc.player.getZ(),
            mc.player.getYaw(),
            mc.player.getPitch(),
            mc.player.isSneaking()
         )
      );
   }

   private void startPlayback() {
      if (mc.player == null || mc.world == null || this.frames.size() < 10) {
         return;
      }

      this.removeGhost();
      GameProfile profile = new GameProfile(UUID.randomUUID(), mc.getSession().getUsername());
      this.ghost = new OtherClientPlayerEntity(mc.world, profile);
      Frame first = this.frames.get(0);
      this.ghost.setPosition(first.x, first.y, first.z);
      this.ghost.setYaw(first.yaw);
      this.ghost.setPitch(first.pitch);
      this.ghost.setHeadYaw(first.yaw);
      this.ghost.setSneaking(first.sneaking);
      mc.world.addEntity(this.ghost);
      this.cursor = 0;
   }

   private void stepPlayback() {
      this.cursor += Math.max(1, Math.round((float)this.speed.getValue()));
      if (this.cursor >= this.frames.size()) {
         this.removeGhost();
         return;
      }

      Frame frame = this.frames.get(this.cursor);
      this.ghost.setPosition(frame.x, frame.y, frame.z);
      this.ghost.setYaw(frame.yaw);
      this.ghost.setPitch(frame.pitch);
      this.ghost.setHeadYaw(frame.yaw);
      this.ghost.setSneaking(frame.sneaking);
   }

   private void removeGhost() {
      if (this.ghost != null && mc.world != null) {
         mc.world.removeEntity(this.ghost.getId(), RemovalReason.DISCARDED);
      }

      this.ghost = null;
      this.cursor = 0;
   }

   private static final class Frame {
      private final double x;
      private final double y;
      private final double z;
      private final float yaw;
      private final float pitch;
      private final boolean sneaking;

      Frame(double x, double y, double z, float yaw, float pitch, boolean sneaking) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.yaw = yaw;
         this.pitch = pitch;
         this.sneaking = sneaking;
      }
   }
}

package com.matrix.client.categories.misc;

import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.entity.Entity.RemovalReason;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class FakePlayer extends Module {
   private RemotePlayer otherClientPlayerEntity;

   public FakePlayer() {
      super("Fake Player", IconsPngType.MISC);
   }

   @Override
   public void onDisable() {
      if (this.otherClientPlayerEntity != null && mc.level != null) {
         mc.level.removeEntity(this.otherClientPlayerEntity.getId(), RemovalReason.DISCARDED);
         this.otherClientPlayerEntity = null;
      }
   }

   @Override
   public void onEnable() {
      if (mc.level != null && mc.player != null) {
         GameProfile gameProfile = new GameProfile(UUID.randomUUID(), "MatrixClient");
         this.otherClientPlayerEntity = new RemotePlayer(mc.level, gameProfile);
         this.otherClientPlayerEntity.copyPosition(mc.player);
         this.otherClientPlayerEntity.getInventory().replaceWith(mc.player.getInventory());
         mc.level.addEntity(this.otherClientPlayerEntity);
      } else {
         this.setEnabled(false);
      }
   }
}

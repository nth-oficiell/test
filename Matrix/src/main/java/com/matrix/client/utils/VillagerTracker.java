package com.matrix.client.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.TrackedVillager;

public final class VillagerTracker {
   private static final Minecraft CLIENT = Minecraft.getInstance();
   private final Map<UUID, TrackedVillager> trackedVillagers = new HashMap<>();

   public List<TrackedVillager> getAllVillagers() {
      return new ArrayList<>(this.trackedVillagers.values());
   }

   public TrackedVillager getOrCreate(UUID uUID) {
      return this.trackedVillagers.computeIfAbsent(uUID, TrackedVillager::new);
   }

   public int getTrackedCount() {
      return this.trackedVillagers.size();
   }

   public void scanNearbyVillagers(long uuidValue, double uuidFactor) {
      if (CLIENT.level != null && CLIENT.player != null) {
         double uuidValue2 = uuidFactor * uuidFactor;

         for (Entity entity : CLIENT.level.entitiesForRendering()) {
            if (entity instanceof Villager villagerEntity && villagerEntity.isAlive() && !villagerEntity.isRemoved() && !(villagerEntity.distanceToSqr(CLIENT.player) > uuidValue2)) {
               this.trackedVillagers.computeIfAbsent(villagerEntity.getUUID(), TrackedVillager::new).updateFromEntity(villagerEntity, uuidValue);
            }
         }

         this.trackedVillagers.values().removeIf(villagerExperience -> uuidValue - villagerExperience.lastSeenTick > 600L);
      }
   }

   public TrackedVillager findByUuid(UUID uUID) {
      return uUID == null ? null : this.trackedVillagers.get(uUID);
   }

   public List<TrackedVillager> getSortedByDistance() {
      List instanceZero = this.getAllVillagers();
      Vec3 vec3d = CLIENT.player != null ? CLIENT.player.position() : Vec3.ZERO;
      instanceZero.sort((obj, obj2) -> Double.compare(((com.matrix.client.utils.TrackedVillager) obj).entityPos.distanceToSqr(vec3d), ((com.matrix.client.utils.TrackedVillager) obj2).entityPos.distanceToSqr(vec3d)));
      return instanceZero;
   }

   public Villager findVillagerEntity(UUID uUID) {
      if (CLIENT.level != null && uUID != null) {
         TrackedVillager villagerExperience = this.trackedVillagers.get(uUID);
         if (villagerExperience != null && CLIENT.level.getEntity(villagerExperience.entityId) instanceof Villager byId && uUID.equals(byId.getUUID())) {
            return byId;
         } else if (CLIENT.level.getEntity(uUID) instanceof Villager byId2) {
            if (villagerExperience != null) {
               villagerExperience.entityId = byId2.getId();
            }

            return byId2;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   public void clear() {
      this.trackedVillagers.clear();
   }
}

package com.matrix.client.utils;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map.Entry;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Leashable;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.golem.IronGolem;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.boat.AbstractChestBoat;
import net.minecraft.world.entity.vehicle.minecart.AbstractMinecartContainer;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import com.matrix.client.utils.SiteBook;
import com.matrix.client.utils.Clue;

public final class EntitySensor {
   private final Set<UUID> farmLeashedUuidSet = new HashSet<>();

   static void handleHallTrading(List<EntitySensor.Spot> list, SiteBook siteBook, long hallTradingValue) {
      var arrayList = new ArrayList();

      for (EntitySensor.Spot spot : list) {
         if (!canFlag(arrayList, spot, 20)) {
            int hallTradingCounter = 0;
            int hallTradingCounter2 = 0;

            for (EntitySensor.Spot spot2 : list) {
               if (Math.abs(spot2.x - spot.x) <= 10 && Math.abs(spot2.z - spot.z) <= 10 && Math.abs(spot2.y - spot.y) <= 4) {
                  hallTradingCounter++;
                  if (spot2.traded) {
                     hallTradingCounter2++;
                  }
               }
            }

            if (hallTradingCounter >= 4) {
               siteBook.canTimeJoin(
                  Clue.TRADING_HALL,
                  spot.x,
                  spot.y,
                  spot.z,
                  "hall:" + (spot.x >> 4) + "," + (spot.z >> 4),
                  Clue.TRADING_HALL.clueWeight + (hallTradingCounter2 >= 2 ? 5 : 0),
                  hallTradingCounter + " working villagers",
                  hallTradingValue
               );
               arrayList.add(spot);
            }
         }
      }
   }

   private static boolean isShowArms(ArmorStand armorStandEntity) {
      for (EquipmentSlot equipmentSlot : EquipmentSlot.values()) {
         if (equipmentSlot != EquipmentSlot.BODY && equipmentSlot != EquipmentSlot.SADDLE && !armorStandEntity.getItemBySlot(equipmentSlot).isEmpty()) {
            return true;
         }
      }

      return armorStandEntity.showArms();
   }

   public void handleFarmLeashed(ClientLevel clientWorld, LocalPlayer player, SiteBook siteBook, boolean farmLeashedFlag, boolean farmLeashedFlag2, long farmLeashedValue) {
      double x = player.getX();
      double z = player.getZ();
      if (player.getVehicle() != null && this.farmLeashedUuidSet.size() < 64) {
         this.farmLeashedUuidSet.add(player.getVehicle().getUUID());
      }

      double farmLeashedValue2 = 36864.0;
      var arrayList = new ArrayList();
      var arrayList2 = new ArrayList();
      var hashMap = new HashMap<EntityType<?>, List<EntitySensor.Spot>>();

      for (Entity entity : clientWorld.entitiesForRendering()) {
         if (entity != player && entity.isAlive() && !(entity instanceof Player)) {
            double farmLeashedFactor = entity.getX() - x;
            double farmLeashedFactor2 = entity.getZ() - z;
            if (!(farmLeashedFactor * farmLeashedFactor + farmLeashedFactor2 * farmLeashedFactor2 > farmLeashedValue2)) {
               int blockX = entity.getBlockX();
               int blockY = entity.getBlockY();
               int blockZ = entity.getBlockZ();
               if (!this.canPassengerHolder(entity, player)) {
                  String uuidAsString = entity.getStringUUID();
                  boolean farmLeashedFlag3 = !farmLeashedFlag2 || canTopMotion(clientWorld, blockX, blockY, blockZ);
                  if (entity instanceof Villager villagerEntity) {
                     boolean farmLeashedFlag4 = villagerEntity.getVillagerData().level() >= 2;
                     if (farmLeashedFlag3 && canNitwitNone(villagerEntity)) {
                        arrayList.add(new EntitySensor.Spot(blockX, blockY, blockZ, farmLeashedFlag4));
                     }

                     if (farmLeashedFlag4) {
                        siteBook.canFlag(Clue.TRADED_VILLAGER, blockX, blockY, blockZ, "vil:" + uuidAsString, farmLeashedValue);
                     }
                  } else if (entity instanceof IronGolem) {
                     if (farmLeashedFlag3) {
                        arrayList2.add(new EntitySensor.Spot(blockX, blockY, blockZ, false));
                     }
                  } else if (entity instanceof ItemFrame itemFrameEntity) {
                     if (itemFrameEntity.getItem().isEmpty() || farmLeashedFlag && itemFrameEntity.getItem().is(Items.ELYTRA)) {
                        continue;
                     }

                     siteBook.canFlag(Clue.ITEM_FRAME, blockX, blockY, blockZ, "frame:" + uuidAsString, farmLeashedValue);
                  } else if (entity instanceof ArmorStand armorStandEntity) {
                     if (armorStandEntity.isMarker()) {
                        continue;
                     }

                     siteBook.canTimeJoin(Clue.ARMOR_STAND, blockX, blockY, blockZ, "stand:" + uuidAsString, isShowArms(armorStandEntity) ? Clue.ARMOR_STAND.clueWeight : 3, null, farmLeashedValue);
                  } else if (entity instanceof AbstractMinecartContainer && !(entity instanceof MinecartChest) || entity instanceof AbstractChestBoat) {
                     siteBook.canFlag(Clue.STORAGE_CART, blockX, blockY, blockZ, "cart:" + uuidAsString, farmLeashedValue);
                  }

                  if (entity instanceof TamableAnimal tameableEntity && tameableEntity.isTame() || entity instanceof AbstractHorse abstractHorseEntity && abstractHorseEntity.isTamed()) {
                     siteBook.canFlag(Clue.PET, blockX, blockY, blockZ, "pet:" + uuidAsString, farmLeashedValue);
                  } else if (entity instanceof Mob mobEntity && mobEntity.hasCustomName() && !(entity instanceof Villager)) {
                     siteBook.canFlag(Clue.NAMED_MOB, blockX, blockY, blockZ, "name:" + uuidAsString, farmLeashedValue);
                  }

                  if (entity instanceof Leashable leashable && leashable.isLeashed()) {
                     siteBook.canFlag(Clue.LEASHED, blockX, blockY, blockZ, "leash:" + uuidAsString, farmLeashedValue);
                  }

                  if (entity instanceof Animal && !(entity instanceof TamableAnimal)) {
                     hashMap.computeIfAbsent(entity.getType(), entityType -> new ArrayList<>()).add(new EntitySensor.Spot(blockX, blockY, blockZ, false));
                  }
               }
            }
         }
      }

      handleHallTrading(arrayList, siteBook, farmLeashedValue);
      handle(arrayList2, 3, 16, Clue.IRON_FARM, "farm:", siteBook, farmLeashedValue);

      for (Entry entry : hashMap.entrySet()) {
         handle((List<EntitySensor.Spot>)entry.getValue(), 12, 10, Clue.ANIMAL_PEN, "pen:" + EntityType.getKey((EntityType<?>)entry.getKey()) + ":", siteBook, farmLeashedValue);
      }
   }

   static boolean canTopMotion(ClientLevel clientWorld, int topMotionValue, int blockY, int blockZ) {
      int topY = clientWorld.getHeight(Types.MOTION_BLOCKING_NO_LEAVES, topMotionValue, blockZ);
      if (topY <= clientWorld.getMinY()) {
         topY = clientWorld.getHeight(Types.MOTION_BLOCKING, topMotionValue, blockZ);
      }

      return blockY <= 0 && topY - blockY >= 4;
   }

   private static boolean canFlag(List<EntitySensor.Spot> list, EntitySensor.Spot spot, int entitySensorLimit) {
      for (EntitySensor.Spot spot2 : list) {
         if (Math.abs(spot2.x - spot.x) <= entitySensorLimit && Math.abs(spot2.z - spot.z) <= entitySensorLimit) {
            return true;
         }
      }

      return false;
   }

   static void handle(List<EntitySensor.Spot> list, int entitySensorValue, int entitySensorLimit, Clue clue, String entitySensorText, SiteBook siteBook, long farmLeashedValue) {
      if (list.size() >= entitySensorValue) {
         var arrayList = new ArrayList();

         for (EntitySensor.Spot spot : list) {
            if (!canFlag(arrayList, spot, entitySensorLimit * 2)) {
               int entitySensorCounter = 0;

               for (EntitySensor.Spot spot2 : list) {
                  if (Math.abs(spot2.x - spot.x) <= entitySensorLimit && Math.abs(spot2.z - spot.z) <= entitySensorLimit && Math.abs(spot2.y - spot.y) <= entitySensorLimit) {
                     entitySensorCounter++;
                  }
               }

               if (entitySensorCounter >= entitySensorValue) {
                  siteBook.canFlag(clue, spot.x, spot.y, spot.z, entitySensorText + (spot.x >> 4) + "," + (spot.z >> 4), farmLeashedValue);
                  arrayList.add(spot);
               }
            }
         }
      }
   }

   private boolean canPassengerHolder(Entity entity, LocalPlayer player) {
      if (!entity.hasPassenger(player) && player.getVehicle() != entity && !this.farmLeashedUuidSet.contains(entity.getUUID())) {
         return entity instanceof TamableAnimal tameableEntity && tameableEntity.isTame() && tameableEntity.isOwnedBy(player)
            ? true
            : entity instanceof Leashable leashable && leashable.isLeashed() && leashable.getLeashHolder() == player;
      } else {
         return true;
      }
   }

   private static boolean canNitwitNone(Villager villagerEntity) {
      String idAsString = villagerEntity.getVillagerData().profession().getRegisteredName();
      return !idAsString.endsWith(":none") && !idAsString.endsWith(":nitwit");
   }

   public void update() {
      this.farmLeashedUuidSet.clear();
   }

   record Spot(int x, int y, int z, boolean traded) {
   }
}

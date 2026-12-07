package com.matrix.client.entity;

import com.matrix.client.config.FriendNameStore;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Ghast;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.PlayerTeam;
import com.matrix.client.categories.combat.SilentAim;
import com.matrix.client.utils.TextStyleUtils;

public final class EntityPlayerUtilsLiving {
   private static final Minecraft entityPlayerMinecraftClient = Minecraft.getInstance();
   private static final EquipmentSlot[] equipmentSlots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

   public static LivingEntity getLivingEntity(double livingEntityValue, double styleLimit, EntityPlayerUtilsLiving.Options options) {
      LivingEntity livingEntity = null;
      double maxValue = Double.MAX_VALUE;
      double livingEntityLimit = Double.MAX_VALUE;

      for (LivingEntity entity : getInstanceWorld(livingEntityValue, options)) {
         double boundingBox = getBoundingBox(entity);
         if (TextStyleUtils.canFlag(boundingBox, styleLimit)) {
            double minMax = getMinMax(entity);
            if (boundingBox < maxValue - 1.0E-6 || Math.abs(boundingBox - maxValue) <= 1.0E-6 && minMax < livingEntityLimit) {
               livingEntity = entity;
               maxValue = boundingBox;
               livingEntityLimit = minMax;
            }
         }
      }

      return livingEntity;
   }

   public static boolean canScoreboardTeam(Player player) {
      LocalPlayer player2 = entityPlayerMinecraftClient.player;
      return player2 != null && player != null && player != player2 ? TextStyleUtils.canFriendlyEqual(player2.getTeam(), player.getTeam()) : false;
   }

   public static double getMinMax(Entity entity) {
      if (entityPlayerMinecraftClient.player != null && entity != null) {
         Vec3 eyePos = entityPlayerMinecraftClient.player.getEyePosition();
         AABB boundingBox = entity.getBoundingBox();
         return TextStyleUtils.getAmount(eyePos.x, eyePos.y, eyePos.z, boundingBox.minX, boundingBox.minY, boundingBox.minZ, boundingBox.maxX, boundingBox.maxY, boundingBox.maxZ);
      } else {
         return Double.MAX_VALUE;
      }
   }

   public static boolean canFlag(Entity entity) {
      return entity instanceof Enemy || entity instanceof Slime || entity instanceof Ghast || entity instanceof EnderDragon;
   }

   public static double getInstanceEye(Vec3 vec) {
      if (entityPlayerMinecraftClient.player != null && vec != null) {
         Vec3 eyePos = entityPlayerMinecraftClient.player.getEyePosition();
         return TextStyleUtils.getAmount(SilentAim.getYawSilent(), SilentAim.getSilentPitch(), vec.x - eyePos.x, vec.y - eyePos.y, vec.z - eyePos.z);
      } else {
         return 180.0;
      }
   }

   public static double getBoundingBox(Entity entity) {
      return entity == null ? 180.0 : getInstanceEye(entity.getBoundingBox().getCenter());
   }

   public static boolean canSpectatorDead(Entity entity, EntityPlayerUtilsLiving.Options options) {
      if (entity != null && options != null && entityPlayerMinecraftClient.player != null && entity != entityPlayerMinecraftClient.player) {
         if (!(entity instanceof LivingEntity livingEntity && !(entity instanceof ArmorStand))) {
            return false;
         } else if (!livingEntity.isAlive() || livingEntity.isRemoved() || livingEntity.isDeadOrDying() || livingEntity.getHealth() <= 0.0F || entity.isSpectator()) {
            return false;
         } else if (!options.invisibles() && canStackEmpty(livingEntity)) {
            return false;
         } else if (FriendNameStore.canFlag(entity)) {
            return false;
         } else if (!(entity instanceof Player playerEntity)) {
            return canFlag(entity) ? options.mobs() : options.animals();
         } else if (!options.players()) {
            return false;
         } else {
            return !options.bots() && canUuidNetwork(playerEntity) ? false : options.teammates() || !canScoreboardTeam(playerEntity);
         }
      } else {
         return false;
      }
   }

   public static boolean canFlag(Entity entity, double entityPlayerValue) {
      return entity != null && TextStyleUtils.canFlag(getBoundingBox(entity), entityPlayerValue);
   }

   private EntityPlayerUtilsLiving() {
   }

   public static boolean canStackEmpty(LivingEntity entity) {
      if (entity.isInvisible() && entity.getMainHandItem().isEmpty()) {
         for (EquipmentSlot equipmentSlot : equipmentSlots) {
            if (!entity.getItemBySlot(equipmentSlot).isEmpty()) {
               return false;
            }
         }

         return true;
      } else {
         return false;
      }
   }

   private static Integer getColorValue(PlayerTeam team) {
      if (team == null) {
         return null;
      } else {
         ChatFormatting color = team.getColor();
         return color == null ? null : color.getColor();
      }
   }

   public static boolean canSeeBounding(Entity entity) {
      return entityPlayerMinecraftClient.player != null && entity != null ? entityPlayerMinecraftClient.player.hasLineOfSight(entity) || EntityEyeUtils.canInstanceSquared(entity.getBoundingBox().getCenter()) : false;
   }

   public static Integer getScoreboardTeam(Player player) {
      if (player == null) {
         return null;
      } else {
         ClientPacketListener networkHandler = entityPlayerMinecraftClient.getConnection();
         if (networkHandler != null) {
            PlayerInfo playerListEntry = networkHandler.getPlayerInfo(player.getUUID());
            if (playerListEntry != null) {
               Component displayName = playerListEntry.getTabListDisplayName();
               Integer scoreboardTeam = TextStyleUtils.getNumber(displayName, player.getName().getString());
               if (scoreboardTeam != null) {
                  return scoreboardTeam;
               }

               Integer colorValue = getColorValue(playerListEntry.getTeam());
               if (colorValue != null) {
                  return colorValue;
               }
            }
         }

         return getColorValue(player.getTeam());
      }
   }

   public static boolean canUuidNetwork(Player player) {
      if (player == null || player == entityPlayerMinecraftClient.player) {
         return false;
      } else if (TextStyleUtils.canFlag(player.getUUID())) {
         return true;
      } else {
         ClientPacketListener networkHandler = entityPlayerMinecraftClient.getConnection();
         return networkHandler != null && networkHandler.getPlayerInfo(player.getUUID()) == null;
      }
   }

   public static List<LivingEntity> getInstanceWorld(double worldLimit, EntityPlayerUtilsLiving.Options options) {
      ArrayList arrayList = new ArrayList();
      if (entityPlayerMinecraftClient.level != null && entityPlayerMinecraftClient.player != null && options != null) {
         for (Entity entity : !options.mobs() && !options.animals() ? entityPlayerMinecraftClient.level.players() : entityPlayerMinecraftClient.level.entitiesForRendering()) {
            if (canSpectatorDead(entity, options) && getMinMax(entity) <= worldLimit) {
               arrayList.add((LivingEntity)entity);
            }
         }

         return arrayList;
      } else {
         return arrayList;
      }
   }

   public static LivingEntity getLivingEntity(double livingEntityValue, EntityPlayerUtilsLiving.Options options) {
      LivingEntity livingEntity = null;
      double livingEntityLimit = Double.MAX_VALUE;

      for (LivingEntity entity : getInstanceWorld(livingEntityValue, options)) {
         double minMax = getMinMax(entity);
         if (minMax < livingEntityLimit) {
            livingEntity = entity;
            livingEntityLimit = minMax;
         }
      }

      return livingEntity;
   }

   public record Options(boolean players, boolean mobs, boolean animals, boolean invisibles, boolean teammates, boolean bots) {
      public static final EntityPlayerUtilsLiving.Options INSTANCE2 = new EntityPlayerUtilsLiving.Options(true, false, false, false, false, false);
      public static final EntityPlayerUtilsLiving.Options INSTANCE = new EntityPlayerUtilsLiving.Options(true, true, false, false, false, false);

      public EntityPlayerUtilsLiving.Options getInvisiblesAnimals(boolean v) {
         return new EntityPlayerUtilsLiving.Options(v, this.mobs, this.animals, this.invisibles, this.teammates, this.bots);
      }

      public EntityPlayerUtilsLiving.Options getInvisiblesAnimalsForFlag(boolean v) {
         return new EntityPlayerUtilsLiving.Options(this.players, this.mobs, this.animals, this.invisibles, v, this.bots);
      }

      public EntityPlayerUtilsLiving.Options getAnimalsTeammates(boolean v) {
         return new EntityPlayerUtilsLiving.Options(this.players, this.mobs, this.animals, v, this.teammates, this.bots);
      }

      public EntityPlayerUtilsLiving.Options getInvisiblesTeammates(boolean v) {
         return new EntityPlayerUtilsLiving.Options(this.players, this.mobs, v, this.invisibles, this.teammates, this.bots);
      }

      public EntityPlayerUtilsLiving.Options getInvisiblesAnimalsPlayers(boolean v) {
         return new EntityPlayerUtilsLiving.Options(this.players, v, this.animals, this.invisibles, this.teammates, this.bots);
      }

      public EntityPlayerUtilsLiving.Options getInvisiblesAnimalsOptions(boolean v) {
         return new EntityPlayerUtilsLiving.Options(this.players, this.mobs, this.animals, this.invisibles, this.teammates, v);
      }
   }
}

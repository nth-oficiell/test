package com.matrix.client.inventory;

import com.matrix.client.world.MathClampUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.AttackRange;
import net.minecraft.world.item.component.BlocksAttacks;
import net.minecraft.world.item.component.BlocksAttacks.DamageReduction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.categories.combat.SilentAim;
import com.matrix.client.utils.EntityDamageUtils;

public final class EntityPlayerUtilsGliding {
   private static LocalPlayer player;
   private static final Minecraft entityPlayerMinecraftClient = Minecraft.getInstance();
   private static double y = Double.NaN;

   public static void updatePlayer() {
      player = null;
      y = Double.NaN;
   }

   public static int getSpaceInstance(int spaceValue) {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      if (player != null && entityPlayerMinecraftClient.level != null && !player.onGround()) {
         Vec3 velocity = player.getDeltaMovement();
         double[] spaceValues = FlagInventoryUtils.getAmounts(velocity.y, player.getGravity(), spaceValue);
         AABB boundingBox = player.getBoundingBox();
         double spaceValue2 = 0.0;
         double spaceValue3 = 0.0;
         double spaceValue4 = 0.0;

         for (int i = 0; i < spaceValues.length; i++) {
            double spaceFactor = i + 1;
            double spaceValue5 = velocity.x * spaceFactor;
            double spaceValue6 = velocity.z * spaceFactor;
            if (entityPlayerMinecraftClient.level.noCollision(player, boundingBox.move(spaceValue5, spaceValue4, spaceValue6))) {
               spaceValue2 = spaceValue5;
               spaceValue3 = spaceValue6;
            }

            double spaceValue7 = spaceValues[i] - spaceValue4;
            if (spaceValue7 < 0.0) {
               AABB stretch = boundingBox.move(spaceValue2, spaceValue4, spaceValue3).expandTowards(0.0, spaceValue7, 0.0);
               if (!entityPlayerMinecraftClient.level.noCollision(player, stretch) || entityPlayerMinecraftClient.level.containsAnyLiquid(stretch)) {
                  return i;
               }
            }

            spaceValue4 = spaceValues[i];
         }

         return spaceValues.length;
      } else {
         return 0;
      }
   }

   public static boolean canFlag(Entity entity, int entityPlayerValue) {
      return FlagInventoryUtils.canFlag(getSpaceInstance(4), canTargetingMin(entity), entityPlayerValue);
   }

   public static void updateGlidingVehicle() {
      LocalPlayer player2 = entityPlayerMinecraftClient.player;
      if (player2 != player) {
         player = player2;
         y = Double.NaN;
      }

      if (player2 != null) {
         if (player2.onGround() || player2.fallDistance <= 0.0 || player2.isInWater() || player2.isPassenger() || player2.isFallFlying()) {
            y = Double.NaN;
         }
      }
   }

   public static Vec3 getRotationVector() {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      if (MathClampUtils.isClampActive()) {
         return MathClampUtils.getCosSin(MathClampUtils.getYaw(), MathClampUtils.getClamp());
      } else {
         return player == null ? Vec3.ZERO : player.getLookAngle();
      }
   }

   private EntityPlayerUtilsGliding() {
   }

   public static boolean isGlidingGround() {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      if (player != null && !player.onGround()) {
         if (!FlagInventoryUtils.canFlag(getPlayerFall(), player.isFallFlying(), 1.5)) {
            return false;
         } else {
            y = player.getY();
            return true;
         }
      } else {
         return false;
      }
   }

   private static double getReductionsStream(BlocksAttacks blocksAttacksComponent, ResourceKey<DamageType> registryKey) {
      double reductionsStreamBound = -1.0;

      for (DamageReduction damageReduction : blocksAttacksComponent.damageReductions()) {
         if ((!(damageReduction.base() <= 0.0F) || !(damageReduction.factor() <= 0.0F))
            && (!damageReduction.type().isPresent() || !damageReduction.type().get().stream().noneMatch(registryEntry -> registryEntry.is(registryKey)))) {
            reductionsStreamBound = Math.max(reductionsStreamBound, (double)damageReduction.horizontalBlockingAngle());
         }
      }

      return reductionsStreamBound < 0.0 ? Double.NaN : FlagInventoryUtils.getCos(reductionsStreamBound);
   }

   public static boolean canGlidingGround(double glidingGroundValue) {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      return player != null && !player.onGround() ? FlagInventoryUtils.canFlag(getPlayerFall(), player.isFallFlying(), glidingGroundValue) : false;
   }

   public static boolean canVectorRotation(Entity entity, ItemStack stack) {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      if (player == null || entity == null) {
         return false;
      } else {
         return entity == SilentAim.getLockedHitTarget() ? true : canRangeTargeting(player, entity, stack, player.getLookAngle());
      }
   }

   public static boolean canDelayHead(Entity entity, Vec3 vec, ResourceKey<DamageType> registryKey) {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      if (player == null || !(vec != null && entity instanceof LivingEntity livingEntity) || livingEntity == player) {
         return false;
      } else if (!livingEntity.isUsingItem()) {
         return false;
      } else {
         BlocksAttacks activeitem = livingEntity.getUseItem().get(DataComponents.BLOCKS_ATTACKS);
         if (activeitem == null) {
            return false;
         } else {
            double reductionsStream = getReductionsStream(activeitem, registryKey);
            if (Double.isNaN(reductionsStream)) {
               return false;
            } else {
               int delayHeadValue = FlagInventoryUtils.getValue(EntityDamageUtils.getCachedHurtTimeLimit());
               if (!FlagInventoryUtils.canFlag(livingEntity.getTicksUsingItem(), delayHeadValue, activeitem.blockDelayTicks())) {
                  return false;
               } else {
                  Vec3 rotationVector = livingEntity.calculateViewVector(0.0F, livingEntity.getYHeadRot());
                  Vec3 entityPos = livingEntity.position();
                  return FlagInventoryUtils.canFlag(rotationVector.x, rotationVector.z, vec.x - entityPos.x, vec.z - entityPos.z, reductionsStream, 0.2);
               }
            }
         }
      }
   }

   public static boolean canInstancePlayer(Entity entity, ItemStack stack) {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      return player != null && entity != null ? canRangeTargeting(player, entity, stack, getRotationVector()) : false;
   }

   public static boolean canPlayerInstance(Entity entity) {
      return entityPlayerMinecraftClient.player != null && canDelayHead(entity, entityPlayerMinecraftClient.player.position(), DamageTypes.PLAYER_ATTACK);
   }

   public static double getPlayerFall() {
      LocalPlayer player2 = entityPlayerMinecraftClient.player;
      if (player2 == null) {
         return 0.0;
      } else {
         if (player2 != player) {
            player = player2;
            y = Double.NaN;
         }

         return FlagInventoryUtils.getAmount(player2.fallDistance, y, player2.getY());
      }
   }

   public static boolean canTargetingMin(Entity entity) {
      LocalPlayer player = entityPlayerMinecraftClient.player;
      if (player != null && entity != null) {
         Vec3 add = player.getEyePosition().add(player.getDeltaMovement());
         Vec3 vec3d = new Vec3(entity.getX() - entity.xo, entity.getY() - entity.yo, entity.getZ() - entity.zo);
         AABB expand = entity.getBoundingBox().move(vec3d).inflate(entity.getPickRadius());
         Vec3 rotationVector = getRotationVector();
         double targetingValue = FlagInventoryUtils.getAmount(
            add.x, add.y, add.z, rotationVector.x, rotationVector.y, rotationVector.z, expand.minX, expand.minY, expand.minZ, expand.maxX, expand.maxY, expand.maxZ
         );
         return !FlagInventoryUtils.canFlag(targetingValue, player.entityInteractionRange() - 0.25);
      } else {
         return true;
      }
   }

   public static boolean isFlag() {
      return canGlidingGround(1.5);
   }

   private static boolean canRangeTargeting(LocalPlayer player, Entity entity, ItemStack stack, Vec3 vec) {
      Vec3 eyePos = player.getEyePosition();
      AABB expand = entity.getBoundingBox().inflate(entity.getPickRadius());
      double rangeTargetingValue = FlagInventoryUtils.getAmount(
         eyePos.x, eyePos.y, eyePos.z, vec.x, vec.y, vec.z, expand.minX, expand.minY, expand.minZ, expand.maxX, expand.maxY, expand.maxZ
      );
      if (rangeTargetingValue == Double.POSITIVE_INFINITY) {
         return false;
      } else {
         AttackRange attackRangeComponent = stack != null && !stack.isEmpty() ? stack.get(DataComponents.ATTACK_RANGE) : null;
         return attackRangeComponent != null
            ? attackRangeComponent.isInRange(player, eyePos.add(vec.normalize().scale(rangeTargetingValue)))
            : FlagInventoryUtils.canFlag(rangeTargetingValue, player.entityInteractionRange());
      }
   }
}

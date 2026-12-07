package com.matrix.client.entity;

import com.matrix.client.config.FriendNameStore;
import com.matrix.client.world.MathClampUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;

public final class EntityEyeUtils {
   private static final Minecraft entityEyeMinecraftClient = Minecraft.getInstance();

   public static double getWrapDegrees(Vec3 vec, float wrapDegreesValue, float wrapDegreesValue2) {
      if (entityEyeMinecraftClient.player == null) {
         return 180.0;
      } else {
         Vec3 eyePos = entityEyeMinecraftClient.player.getEyePosition();
         float[] wrapDegrees = MathClampUtils.getWrapDegrees(eyePos, vec);
         float wrapDegrees2 = Mth.wrapDegrees(wrapDegrees[0] - wrapDegreesValue);
         float wrapDegreesFactor = wrapDegrees[1] - wrapDegreesValue2;
         return Math.sqrt(wrapDegrees2 * wrapDegrees2 + wrapDegreesFactor * wrapDegreesFactor);
      }
   }

   public static LivingEntity getInstanceEye(double eyeFactor, Predicate<LivingEntity> predicate) {
      if (entityEyeMinecraftClient.level != null && entityEyeMinecraftClient.player != null) {
         Vec3 eyePos = entityEyeMinecraftClient.player.getEyePosition();
         double eyeValue = eyeFactor * eyeFactor;
         LivingEntity instanceEye = null;
         double maxValue = Double.MAX_VALUE;

         for (Entity entity : entityEyeMinecraftClient.level.entitiesForRendering()) {
            if (entity != entityEyeMinecraftClient.player && entity instanceof LivingEntity livingEntity && livingEntity.isAlive()) {
               double squaredDistanceTo = eyePos.distanceToSqr(livingEntity.getX(), livingEntity.getEyeY(), livingEntity.getZ());
               if (!(squaredDistanceTo > eyeValue) && !(squaredDistanceTo >= maxValue) && (predicate == null || predicate.test(livingEntity))) {
                  instanceEye = livingEntity;
                  maxValue = squaredDistanceTo;
               }
            }
         }

         return instanceEye;
      } else {
         return null;
      }
   }

   private EntityEyeUtils() {
   }

   public static boolean canInstanceSquared(Vec3 vec) {
      if (entityEyeMinecraftClient.level != null && entityEyeMinecraftClient.player != null) {
         Vec3 eyePos = entityEyeMinecraftClient.player.getEyePosition();
         BlockHitResult raycast = entityEyeMinecraftClient.level.clip(new ClipContext(eyePos, vec, Block.COLLIDER, Fluid.NONE, entityEyeMinecraftClient.player));
         return raycast.getType() == Type.MISS || eyePos.distanceToSqr(raycast.getLocation()) >= eyePos.distanceToSqr(vec);
      } else {
         return false;
      }
   }

   public static List<Player> getInstanceEye(double eyeFactor) {
      ArrayList arrayList = new ArrayList();
      if (entityEyeMinecraftClient.level != null && entityEyeMinecraftClient.player != null) {
         Vec3 eyePos = entityEyeMinecraftClient.player.getEyePosition();
         double eyeLimit = eyeFactor * eyeFactor;

         for (Player playerEntity : entityEyeMinecraftClient.level.players()) {
            if (playerEntity != entityEyeMinecraftClient.player && playerEntity.isAlive() && !playerEntity.isSpectator()) {
               double squaredDistanceTo = eyePos.distanceToSqr(playerEntity.getX(), playerEntity.getEyeY(), playerEntity.getZ());
               if (squaredDistanceTo <= eyeLimit && !FriendNameStore.canFlag(playerEntity)) {
                  arrayList.add(playerEntity);
               }
            }
         }

         return arrayList;
      } else {
         return arrayList;
      }
   }

   public static Player getNext(double entityEyeFactor) {
      if (entityEyeMinecraftClient.player == null) {
         return null;
      } else if (entityEyeMinecraftClient.level == null) {
         return null;
      } else {
         Vec3 eyePos = entityEyeMinecraftClient.player.getEyePosition();
         double entityEyeLimit = entityEyeFactor * entityEyeFactor;
         Player next = null;
         double maxValue = Double.MAX_VALUE;

         for (Player playerEntity : entityEyeMinecraftClient.level.players()) {
            if (playerEntity != entityEyeMinecraftClient.player && playerEntity.isAlive() && !playerEntity.isSpectator()) {
               double squaredDistanceTo = eyePos.distanceToSqr(playerEntity.getX(), playerEntity.getEyeY(), playerEntity.getZ());
               if (squaredDistanceTo <= entityEyeLimit && (next == null || squaredDistanceTo < maxValue) && !FriendNameStore.canFlag(playerEntity)) {
                  next = playerEntity;
                  maxValue = squaredDistanceTo;
               }
            }
         }

         return next;
      }
   }

   public static double getInstancePlayer(Vec3 vec) {
      return entityEyeMinecraftClient.player == null ? 180.0 : getWrapDegrees(vec, entityEyeMinecraftClient.player.getYRot(), entityEyeMinecraftClient.player.getXRot());
   }
}

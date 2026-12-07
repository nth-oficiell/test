package com.matrix.client.entity;

import com.matrix.client.mixins.AccessorClientWorldPending;
import com.matrix.client.mixins.AccessorPendingUpdate;
import com.matrix.client.mixins.AccessorPendingUpdateManager;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.prediction.BlockStatePredictionHandler;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.matrix.client.utils.ConnectionTimeUtils;
import com.matrix.client.utils.EntityDamageUtils;

public final class FloorMathUtilsBlock {
   private static long expiryTime = Long.MIN_VALUE;
   private static int handledCount;
   private static int floorMathCount;
   private static BlockPos immutable;
   private static float blastRadius;

   public static boolean canEmpty(Level world, BlockPos pos2) {
      if (pos2 == null) {
         return false;
      } else {
         Long2ObjectOpenHashMap byPos = getByPos(world);
         return byPos != null && !byPos.isEmpty() && byPos.containsKey(pos2.asLong());
      }
   }

   public static void handleImmutableAmount(BlockPos pos, float amount2, long time2) {
      immutable = pos == null ? null : pos.immutable();
      blastRadius = amount2;
      expiryTime = time2;
   }

   public static int getValue() {
      return floorMathCount;
   }

   public static boolean canCenterBlast(BlockPos pos2) {
      BlockPos pos = immutable;
      if (pos2 == null || pos == null || ConnectionTimeUtils.getTimeTimeMillis() > expiryTime) {
         return false;
      } else if (pos2.equals(pos)) {
         return true;
      } else {
         ClientLevel world = Minecraft.getInstance().level;
         if (world == null) {
            return false;
         } else {
            BlockState blockState = world.getBlockState(pos2);
            float blastResistance = blockState.getBlock().getExplosionResistance();
            if (!blockState.isAir() && blastResistance < 9.0F) {
               double distanceTo = Vec3.atCenterOf(pos2).distanceTo(Vec3.atCenterOf(pos));
               if (distanceTo <= blastRadius) {
                  return true;
               } else {
                  return !(distanceTo <= getAmount(blastRadius, blastResistance)) ? false : canFloorBlast(world, pos, pos2, blastRadius);
               }
            } else {
               return false;
            }
         }
      }
   }

   private static boolean canFloorBlast(Level world, BlockPos pos, BlockPos pos2, float floorBlastValue) {
      Vec3 center = Vec3.atCenterOf(pos);
      Vec3 subtract = Vec3.atCenterOf(pos2).subtract(center);
      double varLength = subtract.length();
      if (varLength < 1.0E-6) {
         return true;
      } else {
         double floorBlastFactor = subtract.x / varLength;
         double floorBlastFactor2 = subtract.y / varLength;
         double floorBlastFactor3 = subtract.z / varLength;
         double floorBlastTotal = 1.3F * floorBlastValue;
         int floorBlastLimit = (int)Math.ceil(varLength / 0.3F) + 2;
         MutableBlockPos mutable = new MutableBlockPos();

         for (int i = 0; i < floorBlastLimit && floorBlastTotal > 0.0; i++) {
            double floorBlastFactor4 = i * 0.3F;
            mutable.set(Mth.floor(center.x + floorBlastFactor * floorBlastFactor4), Mth.floor(center.y + floorBlastFactor2 * floorBlastFactor4), Mth.floor(center.z + floorBlastFactor3 * floorBlastFactor4));
            if (!mutable.equals(pos)) {
               BlockState blockState = world.getBlockState(mutable);
               if (!blockState.isAir() || !blockState.getFluidState().isEmpty()) {
                  floorBlastTotal -= (Math.max(blockState.getBlock().getExplosionResistance(), blockState.getFluidState().getExplosionResistance()) + 0.3F) * 0.3F;
               }

               if (mutable.equals(pos2)) {
                  return floorBlastTotal > 0.0;
               }
            }

            floorBlastTotal -= 0.225F;
         }

         return false;
      }
   }

   public static boolean canInstanceWorld(BlockPos pos2) {
      return canEmpty(Minecraft.getInstance().level, pos2);
   }

   public static BlockState getStateBlock(Level world, BlockPos pos2) {
      if (world != null && pos2 != null) {
         BlockState serverMatrix = getServerMatrix(world, pos2);
         return serverMatrix == null ? world.getBlockState(pos2) : serverMatrix;
      } else {
         return null;
      }
   }

   public static int getMax(int floorMathBound) {
      int maxPingMs = Math.max(0, floorMathBound);
      return Math.max(1, Math.min(4, 1 + (int)Math.ceil(maxPingMs / 100.0)));
   }

   private static BlockState getServerMatrix(Level world, BlockPos pos2) {
      if (world != null && pos2 != null) {
         Long2ObjectOpenHashMap byPos = getByPos(world);
         Object obj = byPos != null && !byPos.isEmpty() ? byPos.get(pos2.asLong()) : null;
         return obj == null ? null : ((AccessorPendingUpdate)obj).matrixServerState();
      } else {
         return null;
      }
   }

   public static boolean canCollisionShape(Level world, BlockPos pos2) {
      BlockState serverMatrix = getServerMatrix(world, pos2);
      return serverMatrix == null ? false : world.getBlockState(pos2).getCollisionShape(world, pos2).isEmpty() && !serverMatrix.getCollisionShape(world, pos2).isEmpty();
   }

   public static boolean canEmpty(Level world) {
      Long2ObjectOpenHashMap byPos = getByPos(world);
      return byPos != null && !byPos.isEmpty();
   }

   public static double getAmount(float floorMathValue, float blastResistance) {
      return Math.max(0.0, (double)((1.3F * floorMathValue - (blastResistance + 0.3F) * 0.3F) / 0.74999994F));
   }

   public static boolean canUnionOffset(AABB box, AABB box2, Vec3 vec, Vec3 vec2, Vec3 vec3, int unionOffsetBound) {
      if (box != null && box2 != null) {
         Vec3 vec3d = vec == null ? Vec3.ZERO : vec;
         Vec3 vec3d2 = vec2 == null ? vec3d : vec2;
         AABB offset = box2.move(vec3d2.subtract(vec3d));
         AABB box3 = vec3 == null ? offset : offset.move(vec3.scale(Math.max(0, unionOffsetBound)));
         return box2.minmax(offset).minmax(box3).inflate(0.05).intersects(box);
      } else {
         return false;
      }
   }

   public static boolean canFloorMin(LocalPlayer player) {
      if (player == null) {
         return false;
      } else {
         Level entityWorld = player.level();
         Long2ObjectOpenHashMap byPos = getByPos(entityWorld);
         if (byPos != null && !byPos.isEmpty()) {
            AABB boundingBox = player.getBoundingBox();
            int floorBound = Mth.floor(boundingBox.minY + 0.001);
            int maxFloor = Math.max(floorBound, Mth.floor(boundingBox.maxY - 1.0E-7));
            int floorMinX = Mth.floor(boundingBox.minX);
            int max2 = Math.max(floorMinX, Mth.floor(boundingBox.maxX - 1.0E-7));
            int floorMinZ = Mth.floor(boundingBox.minZ);
            int max3 = Math.max(floorMinZ, Mth.floor(boundingBox.maxZ - 1.0E-7));

            for (int i = floorBound; i <= maxFloor; i++) {
               for (int j = floorMinX - 1; j <= max2 + 1; j++) {
                  for (int k = floorMinZ - 1; k <= max3 + 1; k++) {
                     if ((j < floorMinX || j > max2 || k < floorMinZ || k > max3) && byPos.containsKey(BlockPos.asLong(j, i, k))) {
                        return true;
                     }
                  }
               }
            }

            return false;
         } else {
            return false;
         }
      }
   }

   public static boolean canInterpolatorLerped(BlockPos pos, int interpolatorLerpedValue) {
      Minecraft instance = Minecraft.getInstance();
      ClientLevel world = instance.level;
      if (world != null && pos != null) {
         AABB box = new AABB(pos);

         for (Entity entity : world.getEntities(instance.player, box.inflate(4.0), entity2 -> entity2.isAlive() && !entity2.isSpectator() && entity2.blocksBuilding)) {
            Vec3 entityPos = entity.position();
            InterpolationHandler interpolator = entity.getInterpolation();
            Vec3 vec3d = interpolator != null ? interpolator.position() : entityPos;
            Vec3 vec3d2 = new Vec3(entityPos.x - entity.xo, entityPos.y - entity.yo, entityPos.z - entity.zo);
            if (canUnionOffset(box, entity.getBoundingBox(), entityPos, vec3d, vec3d2, interpolatorLerpedValue)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public static boolean canFlag(int floorMathValue, int floorMathLimit) {
      return floorMathLimit > 0 && floorMathValue == 0;
   }

   public static void update() {
      floorMathCount = 0;
      handledCount = 0;
   }

   public static int getValue(Level world) {
      Long2ObjectOpenHashMap byPos = getByPos(world);
      return byPos == null ? 0 : byPos.size();
   }

   public static int getValueInt() {
      return getMax(EntityDamageUtils.getCachedHurtTimeLimit());
   }

   public static boolean canFloorMin(Level world, AABB box) {
      if (box == null) {
         return false;
      } else {
         Long2ObjectOpenHashMap byPos = getByPos(world);
         if (byPos != null && !byPos.isEmpty()) {
            int floorMinX = Mth.floor(box.minX);
            int maxFloor = Math.max(floorMinX, Mth.floor(box.maxX - 1.0E-7));
            int floorMinY = Mth.floor(box.minY);
            int max2 = Math.max(floorMinY, Mth.floor(box.maxY - 1.0E-7));
            int floorMinZ = Mth.floor(box.minZ);
            int max3 = Math.max(floorMinZ, Mth.floor(box.maxZ - 1.0E-7));

            for (int i = floorMinX; i <= maxFloor; i++) {
               for (int j = floorMinY; j <= max2; j++) {
                  for (int k = floorMinZ; k <= max3; k++) {
                     if (byPos.containsKey(BlockPos.asLong(i, j, k))) {
                        return true;
                     }
                  }
               }
            }

            return false;
         } else {
            return false;
         }
      }
   }

   public static boolean canCollisionShapeForWorldBlockPos(Level world, BlockPos pos2) {
      BlockState serverMatrix = getServerMatrix(world, pos2);
      return serverMatrix == null ? false : !world.getBlockState(pos2).getCollisionShape(world, pos2).isEmpty() && serverMatrix.getCollisionShape(world, pos2).isEmpty();
   }

   public static int getHandledCount() {
      return handledCount;
   }

   public static boolean canFloorMinForClientPlayerEntity(LocalPlayer player) {
      if (player == null) {
         return false;
      } else {
         Level entityWorld = player.level();
         Long2ObjectOpenHashMap byPos = getByPos(entityWorld);
         if (byPos != null && !byPos.isEmpty()) {
            AABB boundingBox = player.getBoundingBox();
            int floorValue = Mth.floor(boundingBox.minY - 0.001);
            int floorMinX = Mth.floor(boundingBox.minX);
            int maxFloor = Math.max(floorMinX, Mth.floor(boundingBox.maxX - 1.0E-7));
            int floorMinZ = Mth.floor(boundingBox.minZ);
            int max2 = Math.max(floorMinZ, Mth.floor(boundingBox.maxZ - 1.0E-7));
            CollisionContext of = CollisionContext.of(player);
            MutableBlockPos mutable = new MutableBlockPos();
            int floorCounter = 0;
            int floorMathLimit = 0;
            double negativeInfinity = Double.NEGATIVE_INFINITY;
            double floorLimit = Double.NEGATIVE_INFINITY;

            for (int i = floorMinX; i <= maxFloor; i++) {
               for (int j = floorMinZ; j <= max2; j++) {
                  mutable.set(i, floorValue, j);
                  VoxelShape collisionShape = entityWorld.getBlockState(mutable).getCollisionShape(entityWorld, mutable, of);
                  if (!collisionShape.isEmpty()) {
                     double floorLimit2 = floorValue + collisionShape.max(Axis.Y);
                     if (!(floorLimit2 < boundingBox.minY - 0.002)) {
                        if (byPos.containsKey(mutable.asLong())) {
                           floorMathLimit++;
                           if (floorLimit2 > floorLimit) {
                              floorLimit = floorLimit2;
                           }
                        } else {
                           floorCounter++;
                           if (floorLimit2 > negativeInfinity) {
                              negativeInfinity = floorLimit2;
                           }
                        }
                     }
                  }
               }
            }

            return canFlag(floorCounter, floorMathLimit) || floorLimit > negativeInfinity + 0.002;
         } else {
            return false;
         }
      }
   }

   public static void handle(boolean floorMathFlag) {
      if (floorMathFlag) {
         handledCount++;
      } else {
         floorMathCount++;
      }
   }

   private static Long2ObjectOpenHashMap<?> getByPos(Level world) {
      if (world instanceof ClientLevel clientWorld) {
         BlockStatePredictionHandler matrixPendingUpdates = ((AccessorClientWorldPending)clientWorld).matrixPendingUpdates();
         return matrixPendingUpdates == null ? null : ((AccessorPendingUpdateManager)matrixPendingUpdates).matrixPendingByPos();
      } else {
         return null;
      }
   }

   private FloorMathUtilsBlock() {
   }
}

package com.matrix.client.utils;

import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.inventory.BlockEntityUtils;
import com.matrix.client.mixins.AccessorMinecraftClient;
import com.matrix.client.world.BoxLengthUtils;
import com.matrix.client.world.MathClampUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.BotActionType;
import com.matrix.client.utils.PlayerInputOverride;
import com.matrix.client.utils.HotbarSlotSwitcher;
import com.matrix.client.utils.HandswapGate;
import com.matrix.client.utils.TickActionLedger;
import com.matrix.client.utils.TrackFlick;
import com.matrix.client.utils.SwordCombatMath;
import com.matrix.client.utils.SwordAttributeAndHazardUtils;

public final class EntityPlayerHook {
   private long lastSetTick;
   private double aimRatioZ;
   private boolean critRequested;
   private Vec3 lerpedPos;
   private long lerpedPosTick;
   private final TickActionLedger gates;
   private final HandswapGate crit;
   public static final String EMPTY_FAIL_REASON = "-";
   private double aimRatioY;
   private final TrackFlick trackFlick;
   private int lerpedPosStepCount;
   private int lerpedEntityId;
   private String lastFailReason;
   private int aimEntityId;
   private final Object ray;
   private long lastAttackTick = Long.MIN_VALUE;
   private final HotbarSlotSwitcher inventorySelected;
   private double aimRatioX;

   public void clearFailReason() {
      this.lastFailReason = "-";
   }

   private Vec3 computeAimPoint(LivingEntity entity, AABB box, Vec3 vec, double entityPlayerLimit, double entityPlayerValue) {
      double entityPlayerLimit2 = entityPlayerValue + 0.6;
      if (box.contains(vec)) {
         this.aimEntityId = -1;
         return BlockEntityUtils.getPointVector(box, entity, vec, this.trackFlick.getCurrentYaw(), this.trackFlick.getCurrentPitch(), entityPlayerValue, 0.1);
      } else {
         Vec3 vec3d = this.aimEntityId == entity.getId() && entityPlayerLimit <= entityPlayerLimit2 + 0.4 ? pointInBox(box, this.aimRatioX, this.aimRatioY, this.aimRatioZ) : null;
         if (vec3d != null && !BlockEntityUtils.canSubtractRaycast(vec, vec3d)) {
            vec3d = null;
         }

         if (vec3d == null || !(entityPlayerLimit > entityPlayerValue) && !isShortenedPathInsideBox(box, vec, vec3d, SwordCombatMath.subtractReachMargin(entityPlayerValue))) {
            Vec3 vec3d2 = entityPlayerLimit <= entityPlayerLimit2 ? BlockEntityUtils.getPointVector(box, entity, vec, this.trackFlick.getCurrentYaw(), this.trackFlick.getCurrentPitch(), entityPlayerValue, 0.1) : null;
            Vec3 vec3d3 = vec3d2 != null ? vec3d2 : (vec3d != null ? vec3d : getClampedCenterPoint(box, vec));
            if (entityPlayerLimit <= entityPlayerLimit2 + 0.4) {
               this.rememberAimRatios(entity.getId(), box, vec3d3);
            } else {
               this.aimEntityId = -1;
            }

            return vec3d3;
         } else {
            return vec3d;
         }
      }
   }

   static int nextLerpStepCount(boolean entityPlayerFlag, int entityPlayerValue) {
      return entityPlayerFlag ? Math.max(1, entityPlayerValue - 1) : 3;
   }

   public EntityPlayerHook(Object ray, TrackFlick trackFlick, HandswapGate crit, HotbarSlotSwitcher inventorySelected, TickActionLedger gates2) {
      this.lastFailReason = "-";
      this.aimEntityId = -1;
      this.lastSetTick = Long.MIN_VALUE;
      this.lerpedEntityId = -1;
      this.lerpedPosTick = Long.MIN_VALUE;
      this.ray = ray;
      this.trackFlick = trackFlick;
      this.crit = crit;
      this.inventorySelected = inventorySelected;
      this.gates = gates2;
   }

   public String getLastFailReason() {
      return this.lastFailReason;
   }

   static Vec3 scaleLerpDelta(Vec3 vec, int zeroLengthDivisor) {
      if (vec != null && zeroLengthDivisor > 0) {
         double leftLength = vec.length();
         return Double.isFinite(leftLength) && !(leftLength < 1.0E-4) && !(leftLength / zeroLengthDivisor > 2.0) ? vec.scale(1.0 / zeroLengthDivisor) : Vec3.ZERO;
      } else {
         return Vec3.ZERO;
      }
   }

   public long getLastAttackTick() {
      return this.lastAttackTick;
   }

   public void trackHeading(float headingTrackValue, float routedPartialValue) {
      this.trackFlick.requestSmoothedRotation(BotActionType.HEADING, headingTrackValue, routedPartialValue, TrackFlick.Speed.TRACK, 20);
   }

   public void aimAtTarget(LivingEntity entity, PlayerInputOverride.Intent intent) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      if (player != null && instance.level != null && entity != null) {
         Vec3 eyePos = player.getEyePosition();
         AABB boundingBox = entity.getBoundingBox();
         double minMax = BlockEntityUtils.getMinMax(eyePos, boundingBox);
         long flickBoundingValue = ClientThreadUtils.getTime();
         Vec3 vec3d = this.computeAimPoint(entity, boundingBox, eyePos, minMax, getInteractionRange(player));
         if (vec3d == null) {
            vec3d = getClampedCenterPoint(boundingBox, eyePos);
         }

         Vec3 zeroSubtract = applyMotionCompensation(vec3d, this.getTargetInterpolationDelta(entity, flickBoundingValue), this.getPredictedPlayerMotion(player, intent, flickBoundingValue));
         float[] wrapDegrees = MathClampUtils.getWrapDegrees(eyePos, zeroSubtract);
         TrackFlick.Speed speed = minMax < 2.6 ? TrackFlick.Speed.FLICK : (minMax < 6.0 ? TrackFlick.Speed.ACTION : TrackFlick.Speed.TRACK);
         this.trackFlick.requestSmoothedRotation(BotActionType.MELEE, wrapDegrees[0], wrapDegrees[1], speed, 70);
      }
   }

   public void resetAimState() {
      this.aimEntityId = -1;
      this.lastSetTick = Long.MIN_VALUE;
      this.lerpedEntityId = -1;
      this.lerpedPosTick = Long.MIN_VALUE;
      this.lerpedPos = null;
      this.lerpedPosStepCount = 0;
   }

   static boolean isShortenedPathInsideBox(AABB box, Vec3 vec, Vec3 vec2, double subtractLengthValue) {
      Vec3 subtract = vec2.subtract(vec);
      double varLength = subtract.length();
      return !(varLength > 1.0E-4) ? true : BoxLengthUtils.canLengthContract(box, vec, vec.add(subtract.scale(subtractLengthValue / varLength)), 0.1);
   }

   static boolean isMissCooldownActive(Minecraft client) {
      return ((AccessorMinecraftClient)client).matrixGetAttackCooldown() > 0;
   }

   static Vec3 getClampedCenterPoint(AABB box, Vec3 vec) {
      Vec3 center = box.getCenter();
      double minYOffset = box.minY + 0.35;
      double centerBound = box.maxY - 0.25;
      double y = Math.max(minYOffset, Math.min(centerBound, vec.y));
      return new Vec3(center.x, y, center.z);
   }

   public boolean wasCritRequested() {
      return this.critRequested;
   }

   private Vec3 getPredictedPlayerMotion(LocalPlayer player, PlayerInputOverride.Intent intent2, long glidingClimbingLimit) { com.matrix.client.utils.PlayerInputOverride.Tri var41_u = null; 
      Vec3 zero = getEntityMotion(player);
      if (!player.isInWater()
         && !player.isInLava()
         && !player.onClimbable()
         && !player.isPassenger()
         && !player.isFallFlying()
         && !player.getAbilities().flying) {
         Vec3 vec3d;
         boolean glidingClimbingFlag;
         boolean glidingClimbingFlag2;
         label84: {
            vec3d = player.getDeltaMovement();
            glidingClimbingFlag = this.lastSetTick != Long.MIN_VALUE && glidingClimbingLimit - this.lastSetTick <= 1L && glidingClimbingLimit >= this.lastSetTick;
            if (intent2 instanceof PlayerInputOverride.Intent) {
               PlayerInputOverride.Intent intent = intent2;

               try {
                  intent.move();
               } catch (Throwable e) {
                  throw new MatchException(e.toString(), e);
               }

               PlayerInputOverride.Intent intent4 = intent2;

               try {
                  intent4.dirX();
               } catch (Throwable e2) {
                  throw new MatchException(e2.toString(), e2);
               }

               PlayerInputOverride.Intent intent5 = intent2;

               try {
                  intent5.dirZ();
               } catch (Throwable e3) {
                  throw new MatchException(e3.toString(), e3);
               }

               PlayerInputOverride.Intent intent6 = intent2;

               try {
                  var41_u = intent6.jump();
               } catch (Throwable e4) {
                  throw new MatchException(e4.toString(), e4);
               }

               PlayerInputOverride.Tri var41_u2 = var41_u;
               PlayerInputOverride.Intent intent7 = intent2;

               try {
                  intent7.sneak();
               } catch (Throwable e5) {
                  throw new MatchException(e5.toString(), e5);
               }

               PlayerInputOverride.Intent intent8 = intent2;

               try {
                  intent8.sprint();
               } catch (Throwable e6) {
                  throw new MatchException(e6.toString(), e6);
               }

               PlayerInputOverride.Intent intent9 = intent2;

               try {
                  intent9.urgent();
               } catch (Throwable e7) {
                  throw new MatchException(e7.toString(), e7);
               }

               if (var41_u2 == PlayerInputOverride.Tri.ON) {
                  glidingClimbingFlag2 = true;
                  break label84;
               }
            }

            glidingClimbingFlag2 = false;
         }

         boolean glidingClimbingFlag3 = glidingClimbingFlag2;
         double y = getVerticalMotion(player.onGround(), vec3d.y, glidingClimbingFlag3, getJumpVelocity(player));
         return new Vec3(glidingClimbingFlag ? vec3d.x : zero.x, y, glidingClimbingFlag ? vec3d.z : zero.z);
      } else {
         return zero;
      }
   }

   static Vec3 applyMotionCompensation(Vec3 vec, Vec3 vec2, Vec3 vec3) {
      if (vec == null) {
         return null;
      } else {
         Vec3 vec3d = vec2 == null ? Vec3.ZERO : vec2;
         Vec3 vec3d2 = vec3 == null ? Vec3.ZERO : vec3;
         return vec.add(vec3d.subtract(vec3d2));
      }
   }

   private void rememberAimRatios(int entityPlayerValue, AABB box, Vec3 vec) {
      this.aimEntityId = entityPlayerValue;
      this.aimRatioX = getRatioInRange(vec.x, box.minX, box.maxX);
      this.aimRatioY = getRatioInRange(vec.y, box.minY, box.maxY);
      this.aimRatioZ = getRatioInRange(vec.z, box.minZ, box.maxZ);
   }

   private Vec3 getTargetInterpolationDelta(Entity entity, long time) {
      Vec3 zero = getEntityMotion(entity);
      InterpolationHandler interpolator = entity.getInterpolation();
      if (interpolator != null && interpolator.hasActiveInterpolation()) {
         Vec3 lerpedPos = interpolator.position();
         boolean lerpedPosFlag = this.lerpedEntityId == entity.getId() && this.lerpedPosTick == time - 1L && this.lerpedPos != null;
         int value = lerpedPosFlag ? nextLerpStepCount(lerpedPos.equals(this.lerpedPos), this.lerpedPosStepCount) : estimateLerpSteps(zero, lerpedPos.subtract(entity.position()));
         this.lerpedEntityId = entity.getId();
         this.lerpedPosTick = time;
         this.lerpedPos = lerpedPos;
         this.lerpedPosStepCount = value;
         return scaleLerpDelta(lerpedPos.subtract(entity.position()), value);
      } else {
         this.lerpedEntityId = -1;
         return interpolator == null ? zero : Vec3.ZERO;
      }
   }

   static double getVerticalMotion(boolean entityPlayerFlag, double entityPlayerBound, boolean entityPlayerFlag2, double hashRegistryBound) {
      if (!Double.isFinite(entityPlayerBound)) {
         return 0.0;
      } else if (!entityPlayerFlag) {
         return entityPlayerBound;
      } else {
         return entityPlayerFlag2 ? Math.max(hashRegistryBound, entityPlayerBound) : Math.max(0.0, entityPlayerBound);
      }
   }

   static Vec3 getEntityMotion(Entity entity) {
      if (entity == null) {
         return Vec3.ZERO;
      } else {
         double x = entity.getX() - entity.xo;
         double y = entity.getY() - entity.yo;
         double z = entity.getZ() - entity.zo;
         double zeroLimit = x * x + y * y + z * z;
         return Double.isFinite(zeroLimit) && !(zeroLimit > 4.0) ? new Vec3(x, y, z) : Vec3.ZERO;
      }
   }

   private static double getJumpVelocity(LocalPlayer player) {
      return player.getAttributeValue(Attributes.JUMP_STRENGTH) + player.getJumpBoostPower();
   }

   static double getRatioInRange(double entityPlayerValue, double entityPlayerValue2, double entityPlayerValue3) {
      double entityPlayerLimit = entityPlayerValue3 - entityPlayerValue2;
      return entityPlayerLimit > 1.0E-4 && Double.isFinite(entityPlayerValue) ? Math.max(0.0, Math.min(1.0, (entityPlayerValue - entityPlayerValue2) / entityPlayerLimit)) : 0.5;
   }

   public static boolean canRaycastHitTarget(Vec3 vec, float entityPlayerValue, float currentPitch, LivingEntity entity, double entityPlayerLimit) {
      return !(entityPlayerLimit > 0.0) ? false : BlockEntityUtils.canVectorMultiply(vec, entityPlayerValue, currentPitch, entity, entityPlayerLimit, SwordCombatMath.subtractReachMargin(entityPlayerLimit));
   }

   public boolean isSwordSlotSelected() {
      int inventoryStack = this.findBestSwordSlot();
      return inventoryStack >= 0 && this.inventorySelected.requestSlot(inventoryStack, false);
   }

   public static double getInteractionRange(LocalPlayer player) {
      return SwordCombatMath.clampInteractionRange(player.getAttributeValue(Attributes.ENTITY_INTERACTION_RANGE));
   }

   public int findBestSwordSlot() {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player == null) {
         return -1;
      } else {
         double[] doubles = new double[9];

         for (int i = 0; i < 9; i++) {
            doubles[i] = SwordAttributeAndHazardUtils.getSwordDamage(player.getInventory().getItem(i));
         }

         double inventoryStackValue = SwordAttributeAndHazardUtils.getMaxValue(doubles);
         return this.inventorySelected.findSlotMatching(best -> SwordAttributeAndHazardUtils.isSwordWithDamageAtLeast(best, inventoryStackValue), false);
      }
   }

   public boolean tryAttackTarget(LivingEntity entity, float hookGatesLimit, boolean hookFlag, boolean hookGatesFlag) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      if (player == null || instance.level == null || instance.gameMode == null) {
         return this.failWithReason("player");
      } else if (entity != null && entity.isAlive() && !entity.isRemoved()) {
         int inventoryStack = this.findBestSwordSlot();
         if (inventoryStack < 0) {
            return this.failWithReason("no sword");
         } else if (!this.inventorySelected.requestSlot(inventoryStack, false)) {
            return this.failWithReason("slot");
         } else if (!SwordAttributeAndHazardUtils.isSword(player.getMainHandItem())) {
            return this.failWithReason("fist");
         } else if (isMissCooldownActive(instance)) {
            return this.failWithReason("miss-cd");
         } else if (player.getAttackStrengthScale(0.5F) < hookGatesLimit) {
            return this.failWithReason("charge");
         } else if (!hookFlag || !hookGatesFlag && isFallingForCrit(player)) {
            if (!this.crit.isSwitchAllowed()) {
               return this.failWithReason("gates");
            } else if (this.gates.isContainerScreenActive()) {
               player.closeContainer();
               return this.failWithReason("invopen");
            } else {
               Vec3 eyePos = player.getEyePosition();
               if (!canRaycastHitTarget(eyePos, this.trackFlick.getCurrentYaw(), this.trackFlick.getCurrentPitch(), entity, getInteractionRange(player))) {
                  return this.failWithReason("ray");
               } else if (!ClientThreadUtils.canFlag(this.ray, entity)) {
                  return this.failWithReason("hook");
               } else {
                  instance.gameMode.attack(player, entity);
                  player.swing(InteractionHand.MAIN_HAND);
                  this.lastAttackTick = ClientThreadUtils.getTime();
                  this.critRequested = hookFlag;
                  this.lastFailReason = "-";
                  return true;
               }
            }
         } else {
            return this.failWithReason("crit");
         }
      } else {
         return this.failWithReason("target");
      }
   }

   static int estimateLerpSteps(Vec3 vec, Vec3 vec2) {
      double lengthValue = vec2 == null ? 0.0 : vec2.length();
      double lengthLimit = vec == null ? 0.0 : vec.length();
      return lengthLimit > 1.0E-4 && Double.isFinite(lengthValue) ? (int)Math.max(1L, Math.min(3L, Math.round(lengthValue / lengthLimit))) : 3;
   }

   public void setLastSetTick(long time) {
      this.lastSetTick = time;
   }

   static Vec3 pointInBox(AABB box, double entityPlayerFactor, double entityPlayerFactor2, double entityPlayerFactor3) {
      return new Vec3(box.minX + entityPlayerFactor * (box.maxX - box.minX), box.minY + entityPlayerFactor2 * (box.maxY - box.minY), box.minZ + entityPlayerFactor3 * (box.maxZ - box.minZ));
   }

   public static boolean isFallingForCrit(LocalPlayer player) {
      return !player.onGround()
         && player.fallDistance > 0.0
         && player.getDeltaMovement().y < 0.0
         && !player.isSprinting()
         && !player.isInWater()
         && !player.onClimbable()
         && !player.isPassenger()
         && !player.isInLava();
   }

   private boolean failWithReason(String hookText) {
      this.lastFailReason = hookText;
      return false;
   }
}

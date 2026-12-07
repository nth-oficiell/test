package com.matrix.client.utils;

import com.matrix.client.world.MathClampUtils;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.ClampPitch;
import com.matrix.client.utils.WrapDegreesUtils;

public final class HunterBody {
   private final ClampPitch clampPitch;
   private long lastSlotSwitchTick;
   public static final int UNIT_STEP = 1;
   private int selectedSlot;
   private long currentTick;
   private int heldKeyMask;
   private int previousKeyMask;
   private final Minecraft client = Minecraft.getInstance();

   public Vec3 getVisibleAimPoint(BlockPos pos2, double eyePosValue) {
      LocalPlayer player = this.client.player;
      return this.findVisibleFacePoint(player.getEyePosition(), pos2, eyePosValue);
   }

   public void releaseStaleKeys() {
      Options options = this.client.options;
      if (options != null) {
         int optionsValue = this.previousKeyMask & ~this.heldKeyMask;
         if (optionsValue != 0) {
            setKeysPressed(options, optionsValue, false);
         }
      }
   }

   public void updateRotation() {
      this.clampPitch.updateSmoothedRotation();
   }

   public static KeyMapping[] getControlKeys(Options gameOptions) {
      return new KeyMapping[]{
         gameOptions.keyUp, gameOptions.keyDown, gameOptions.keyLeft, gameOptions.keyRight, gameOptions.keyJump, gameOptions.keyShift, gameOptions.keySprint, gameOptions.keyAttack, gameOptions.keyUse, gameOptions.keyDrop, gameOptions.keySwapOffhand, gameOptions.keyInventory
      };
   }

   public BlockHitResult raycastForward(double missedValue) {
      LocalPlayer player = this.client.player;
      Vec3 eyePos = player.getEyePosition();
      Vec3 add = eyePos.add(MathClampUtils.getCosSin(player.getYRot(), player.getXRot()).scale(missedValue));
      return this.client.level.clip(new ClipContext(eyePos, add, Block.OUTLINE, Fluid.NONE, player)) instanceof BlockHitResult blockHitResult
         ? blockHitResult
         : BlockHitResult.miss(add, Direction.UP, BlockPos.containing(add));
   }

   public HunterBody() {
      this.clampPitch = new ClampPitch(0.35F, 0.8F);
      this.selectedSlot = -1;
      this.lastSlotSwitchTick = Long.MIN_VALUE;
      this.clampPitch.setMaxStep(24.0F);
   }

   public void moveTowardPoint(Vec3 vec, boolean yawFlag) {
      LocalPlayer player = this.client.player;
      if (yawFlag) {
         this.pressKeys(32);
      }

      double deltaX = vec.x - player.getX();
      double deltaZ = vec.z - player.getZ();
      if (!(deltaX * deltaX + deltaZ * deltaZ < 0.02)) {
         double angle = Math.toRadians(player.getYRot());
         double sin = Math.sin(angle);
         double cos = Math.cos(angle);
         double yawLimit = -deltaX * sin + deltaZ * cos;
         double yawLimit2 = deltaX * cos + deltaZ * sin;
         if (yawLimit > 0.08) {
            this.pressKeys(1);
         } else if (yawLimit < -0.08) {
            this.pressKeys(2);
         }

         if (yawLimit2 > 0.08) {
            this.pressKeys(4);
         } else if (yawLimit2 < -0.08) {
            this.pressKeys(8);
         }
      }
   }

   public void applyDeltaAngle(DeltaAngle deltaAngle) {
      this.clampPitch.applyInterpolatedAngles(deltaAngle);
   }

   private static void setKeysPressed(Options gameOptions, int forwardSprintValue, boolean forwardSprintFlag) {
      if ((forwardSprintValue & 1) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keyUp, forwardSprintFlag);
      }

      if ((forwardSprintValue & 2) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keyDown, forwardSprintFlag);
      }

      if ((forwardSprintValue & 4) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keyLeft, forwardSprintFlag);
      }

      if ((forwardSprintValue & 8) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keyRight, forwardSprintFlag);
      }

      if ((forwardSprintValue & 16) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keyJump, forwardSprintFlag);
      }

      if ((forwardSprintValue & 32) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keyShift, forwardSprintFlag);
      }

      if ((forwardSprintValue & 64) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keySprint, forwardSprintFlag);
      }

      if ((forwardSprintValue & 128) != 0) {
         ElytraAutoUtils.handleRawPressed(gameOptions.keyUse, forwardSprintFlag);
      }
   }

   public void releaseKeys(int optionsValue) {
      Options options = this.client.options;
      this.heldKeyMask &= ~optionsValue;
      this.previousKeyMask &= ~optionsValue;
      if (options != null) {
         setKeysPressed(options, optionsValue, false);
      }
   }

   public void aimAt(Vec3 vec, int eyeLimit) {
      LocalPlayer player = this.client.player;
      if (player != null && vec != null) {
         float[] wrapDegrees = MathClampUtils.getWrapDegrees(player.getEyePosition(), vec);
         float eyeValue = eyeLimit >= 1 ? WrapDegreesUtils.getWobbleOffset(this.currentTick, 0.25F, 0) : 0.0F;
         float eyeValue2 = eyeLimit >= 1 ? WrapDegreesUtils.getWobbleOffset(this.currentTick, 0.25F, 1) : 0.0F;
         this.clampPitch.setTargetAngles(wrapDegrees[0] + eyeValue, wrapDegrees[1] + eyeValue2, eyeLimit);
      }
   }

   public static boolean isCrosshairOnBlock(Minecraft client, BlockPos pos2) {
      return pos2 != null && client.hitResult instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK && blockHitResult.getBlockPos().equals(pos2);
   }

   public boolean isNearCell(BlockPos pos, double bottomCenterLimit) {
      return this.getHorizontalDistance(Vec3.atBottomCenterOf(pos)) <= bottomCenterLimit;
   }

   public void beginTick(long time) {
      this.currentTick = time;
      this.previousKeyMask = this.heldKeyMask;
      this.heldKeyMask = 0;
      this.clampPitch.clearTarget();
      LocalPlayer player = this.client.player;
      if (player != null) {
         int selectedSlot = player.getInventory().getSelectedSlot();
         if (selectedSlot != this.selectedSlot) {
            this.selectedSlot = selectedSlot;
            this.lastSlotSwitchTick = time;
         }
      }
   }

   public double getHorizontalDistance(Vec3 vec) {
      LocalPlayer player = this.client.player;
      return Math.hypot(vec.x - player.getX(), vec.z - player.getZ());
   }

   public void rotateTowardYaw(float clampPitchValue, float clampPitchValue2, int eyeLimit) {
      this.clampPitch.setTargetAngles(clampPitchValue, clampPitchValue2, eyeLimit);
   }

   public void pressKeys(int optionsValue) {
      Options options = this.client.options;
      if (options != null) {
         this.heldKeyMask |= optionsValue;
         setKeysPressed(options, optionsValue, true);
      }
   }

   public void walkTowardCell(BlockPos pos, boolean groundWrapFlag, boolean groundWrapFlag2) {
      LocalPlayer player = this.client.player;
      Vec3 bottomCenter = Vec3.atBottomCenterOf(pos);
      double hypot = this.getHorizontalDistance(bottomCenter);
      boolean groundWrapFlag3 = pos.getY() < this.getFeetBlock().getY();
      if (hypot < 0.6) {
         if (!groundWrapFlag3) {
            this.pressKeys(32);
         }

         this.moveTowardPoint(bottomCenter, false);
         if (groundWrapFlag && player.onGround()) {
            this.pressKeys(16);
         }
      } else {
         float degrees = this.getYawToward(bottomCenter);
         this.rotateTowardYaw(degrees, 12.0F, 0);
         if (Math.abs(Mth.wrapDegrees(degrees - player.getYRot())) < 35.0F) {
            this.pressKeys(1);
         } else {
            this.moveTowardPoint(bottomCenter, false);
         }

         if ((groundWrapFlag2 || !groundWrapFlag3 && !groundWrapFlag && hypot < 1.2) && !groundWrapFlag3) {
            this.pressKeys(32);
         }

         if (groundWrapFlag && player.onGround() && hypot < 1.5) {
            this.pressKeys(16);
         }
      }
   }

   public boolean isKeyHeld(int hunterBodyValue) {
      return (this.heldKeyMask & hunterBodyValue) != 0;
   }

   public BlockPos getFeetBlock() {
      LocalPlayer player = this.client.player;
      return BlockPos.containing(player.getX(), player.getY() + 0.6, player.getZ());
   }

   public Vec3 findVisibleFacePoint(Vec3 vec, BlockPos pos2, double offsetSubtractFactor) {
      LocalPlayer player = this.client.player;
      Vec3 offsetSubtract = null;
      double offsetSubtractValue = Double.MAX_VALUE;

      for (Direction direction : Direction.values()) {
         Vec3 add = Vec3.atCenterOf(pos2).add(direction.getStepX() * 0.49, direction.getStepY() * 0.49, direction.getStepZ() * 0.49);
         Vec3 subtract = vec.subtract(add);
         if (!(subtract.x * direction.getStepX() + subtract.y * direction.getStepY() + subtract.z * direction.getStepZ() <= 0.0)) {
            double squaredDistanceTo = vec.distanceToSqr(add);
            if (!(squaredDistanceTo > offsetSubtractFactor * offsetSubtractFactor)
               && !(squaredDistanceTo >= offsetSubtractValue)
               && !(
                  this.client.level.clip(new ClipContext(vec, add, Block.OUTLINE, Fluid.NONE, player)) instanceof BlockHitResult blockHitResult
                     && blockHitResult.getType() == Type.BLOCK
                     && !blockHitResult.getBlockPos().equals(pos2)
               )) {
               offsetSubtract = add;
               offsetSubtractValue = squaredDistanceTo;
            }
         }
      }

      return offsetSubtract;
   }

   public void selectHotbarSlot(int selectedSlot) {
      LocalPlayer player = this.client.player;
      if (player != null && selectedSlot >= 0 && selectedSlot <= 8) {
         if (player.getInventory().getSelectedSlot() != selectedSlot) {
            player.getInventory().setSelectedSlot(selectedSlot);
            this.selectedSlot = selectedSlot;
            this.lastSlotSwitchTick = this.currentTick;
         }
      }
   }

   public void steerTowardOffset(double hungerTouchingValue, double x, boolean hungerTouchingFlag, boolean hungerTouchingFlag2) {
      LocalPlayer player = this.client.player;
      if (player != null) {
         float degrees = (float)Math.toDegrees(Math.atan2(-hungerTouchingValue, x));
         this.rotateTowardYaw(degrees, 8.0F, 0);
         if (Math.abs(Mth.wrapDegrees(degrees - player.getYRot())) < 32.0F) {
            this.pressKeys(1);
            if (hungerTouchingFlag && player.getFoodData().getFoodLevel() > 6) {
               this.pressKeys(64);
            }
         }

         if (hungerTouchingFlag2 && (player.onGround() || player.isInWater())) {
            this.pressKeys(16);
         }
      }
   }

   public void endTick() {
      Options options = this.client.options;
      int clampOptionsValue = this.heldKeyMask | this.previousKeyMask;
      this.heldKeyMask = 0;
      this.previousKeyMask = 0;
      if (options != null && clampOptionsValue != 0) {
         setKeysPressed(options, clampOptionsValue, false);
      }

      this.clampPitch.clearTargetAndOverride();
   }

   public boolean isLookingToward(Vec3 vec, float degrees) {
      LocalPlayer player = this.client.player;
      Vec3 subtract = vec.subtract(player.getEyePosition());
      double varLength = subtract.length();
      if (varLength < 1.0E-4) {
         return true;
      } else {
         Vec3 cosSin = MathClampUtils.getCosSin(player.getYRot(), player.getXRot());
         return cosSin.dot(subtract) / varLength >= Math.cos(Math.toRadians(degrees));
      }
   }

   public float getYawToward(Vec3 vec) {
      LocalPlayer player = this.client.player;
      return (float)Math.toDegrees(Math.atan2(-(vec.x - player.getX()), vec.z - player.getZ()));
   }

   public boolean isSlotSelectedAndSettled(int selectedSlotValue) {
      LocalPlayer player = this.client.player;
      return player != null && player.getInventory().getSelectedSlot() == selectedSlotValue && this.currentTick - this.lastSlotSwitchTick >= 1L;
   }
}

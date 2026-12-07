package com.matrix.client.utils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.ClientInput;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;

public final class ScriptedMovementInput extends ClientInput {
   private int tickCounter;
   public int sneakHoldTicks;
   private boolean sneakRequested;
   private float strafeAmount;
   public boolean jumpBlocked;
   private float forwardAmount;
   private boolean sprintRequested;
   private boolean jumpRequested;

   public void clearInput() {
      this.forwardAmount = 0.0F;
      this.strafeAmount = 0.0F;
      this.jumpRequested = false;
      this.sprintRequested = false;
      this.sneakRequested = false;
   }

   public void setMovementInput(float fluidInputValue, float fluidInputBound, boolean fluidInputFlag, boolean fluidInputFlag2) {
      this.setMovementInputWithSneak(fluidInputValue, fluidInputBound, fluidInputFlag, fluidInputFlag2, false);
   }

   private static float axisValue(boolean fluidInputFlag, boolean fluidInputFlag2) {
      if (fluidInputFlag == fluidInputFlag2) {
         return 0.0F;
      } else {
         return fluidInputFlag ? 1.0F : -1.0F;
      }
   }

   public void setMovementInputWithSneak(float fluidInputValue, float fluidInputBound, boolean flag, boolean flag2, boolean yawInputFlag) {
      this.forwardAmount = clampToUnit(fluidInputValue);
      this.strafeAmount = clampToUnit(fluidInputBound);
      this.jumpRequested = flag;
      this.sprintRequested = flag2;
      this.sneakRequested = yawInputFlag;
   }

   private static float clampToUnit(float fluidInputBound) {
      return Math.max(-1.0F, Math.min(1.0F, fluidInputBound));
   }

   @Override
   public void tick() {
      this.tickCounter++;
      if (this.sneakHoldTicks > 0) {
         this.sneakHoldTicks--;
      }

      Minecraft instance = Minecraft.getInstance();
      LocalPlayer clientPlayerEntity = instance != null ? instance.player : null;
      boolean fluidInputFlag = false;
      boolean fluidInputFlag2 = false;
      if (clientPlayerEntity != null) {
         try {
            fluidInputFlag2 = clientPlayerEntity.isUnderWater() || clientPlayerEntity.isInLava();
            fluidInputFlag = clientPlayerEntity.isInWater() || fluidInputFlag2;
            if (!fluidInputFlag && instance.level != null) {
               BlockPos blockPos = clientPlayerEntity.blockPosition();
               fluidInputFlag = !instance.level.getBlockState(blockPos).getFluidState().isEmpty() || !instance.level.getBlockState(blockPos.above()).getFluidState().isEmpty();
            }
         } catch (Throwable e) {
         }
      }

      if (!fluidInputFlag && ExtUtils.isActionFlag2()) {
         this.keyPresses = new Input(false, false, false, false, false, false, false);
         this.moveVector = Vec2.ZERO;
      } else {
         boolean fluidInputFlag3 = !fluidInputFlag && (this.sneakRequested || this.sneakHoldTicks > 0);
         boolean fluidInputFlag4 = fluidInputFlag ? fluidInputFlag2 || !this.jumpBlocked : this.jumpRequested && !this.jumpBlocked;
         boolean axisPressed = this.isAxisPressed(this.forwardAmount);
         boolean axisPressed6 = this.isAxisPressed(-this.forwardAmount);
         boolean axisPressed7 = this.isAxisPressed(this.strafeAmount);
         boolean axisPressed8 = this.isAxisPressed(-this.strafeAmount);
         this.keyPresses = new Input(axisPressed, axisPressed6, axisPressed7, axisPressed8, fluidInputFlag4, fluidInputFlag3, this.sprintRequested && axisPressed && !fluidInputFlag3);
         this.moveVector = new Vec2(axisValue(axisPressed7, axisPressed8), axisValue(axisPressed, axisPressed6)).normalized();
      }
   }

   public void clearHoldState() {
      this.sneakHoldTicks = 0;
      this.jumpBlocked = false;
   }

   private boolean isAxisPressed(float fluidInputLimit) {
      return fluidInputLimit >= 0.5F || fluidInputLimit > 0.0F && this.tickCounter % 3 == 0;
   }
}

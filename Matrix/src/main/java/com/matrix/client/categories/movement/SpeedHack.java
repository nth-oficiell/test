package com.matrix.client.categories.movement;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.EnumSetting;
import ai.auth.Module;
import com.matrix.client.utils.HackBoatUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Input;

public class SpeedHack extends Module {
   private final BooleanSetting booleanBase;
   private final BooleanSetting sprintOnly;
   private final EnumSetting enumHelper = new EnumSetting("Mode", "Strafe glides at a fixed speed; Bhop hops as it moves", "Strafe", "Strafe", "Bhop");
   private final DoubleSetting doubleHelper = new DoubleSetting("Speed", "Movement speed multiplier over vanilla sprint", 1.4, 1.0, 5.0, 0.1);

   private boolean isEquals() {
      return "Bhop".equals(this.enumHelper.getCurrentOption());
   }

   public SpeedHack() {
      super("SpeedHack", IconsPngType.MOVEMENT);
      this.sprintOnly = new BooleanSetting("Sprint Only", "Only boost while you are sprinting", false);
      this.booleanBase = new BooleanSetting("Auto Jump", "Bhop mode: hop automatically while moving", true);
      this.addSettings(new ConfigSetting[]{this.enumHelper, this.doubleHelper, this.sprintOnly, this.booleanBase});
   }

   public void handleVelocityInput(LocalPlayer player) {
      if (!player.getAbilities().flying && !player.isFallFlying() && !player.isPassenger()) {
         if (!player.isInWater() && !player.isInLava() && !player.onClimbable()) {
            if (!this.sprintOnly.isEnabled() || player.isSprinting()) {
               Input playerInput = player.input.keyPresses;
               double velocityInputValue = (playerInput.forward() ? 1.0 : 0.0) - (playerInput.backward() ? 1.0 : 0.0);
               double hackBoatFactor = (playerInput.left() ? 1.0 : 0.0) - (playerInput.right() ? 1.0 : 0.0);
               if (velocityInputValue != 0.0 || hackBoatFactor != 0.0) {
                  double hackBoatValue = 0.2873 * this.doubleHelper.getValue();
                  double[] velocityInputValues = HackBoatUtils.getAmounts(hackBoatFactor, velocityInputValue, hackBoatValue, player.getYRot());
                  double y = player.getDeltaMovement().y;
                  if (this.isEquals() && this.booleanBase.isEnabled() && player.onGround()) {
                     y = 0.42;
                  }

                  player.setDeltaMovement(velocityInputValues[0], y, velocityInputValues[1]);
               }
            }
         }
      }
   }
}

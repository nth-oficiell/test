package com.matrix.client.categories.movement;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.EnumSetting;
import ai.auth.Module;
import com.matrix.client.utils.HackBoatUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Input;

public class Flight extends Module {
   private float flySpeed;
   private final DoubleSetting doubleHelper;
   private final DoubleSetting speedIIi;
   private boolean speedVelocityFlag;
   private final EnumSetting enumHelper = new EnumSetting(
      "Mode",
      "Velocity flies by overwriting your motion (works in survival, anticheat-visible); Creative flips your creative-flight ability (only where the server allows it)",
      "Velocity",
      "Velocity",
      "Creative"
   );

   @Override
   protected void onReset() {
      LocalPlayer player = mc.player;
      if (player != null) {
         Abilities abilities = player.getAbilities();
         if (this.isEquals()) {
            if (!this.speedVelocityFlag) {
               this.flySpeed = abilities.getFlyingSpeed();
               this.speedVelocityFlag = true;
            }

            abilities.mayfly = true;
            abilities.flying = true;
            abilities.setFlyingSpeed((float)(0.05F * this.speedIIi.getValue()));
         } else {
            this.handleSpeedFly(abilities);
         }

         player.fallDistance = 0.0;
      }
   }

   public Flight() {
      super("Flight", IconsPngType.MOVEMENT);
      this.speedIIi = new DoubleSetting(
         "Speed", "Horizontal fly speed (blocks/tick in Velocity mode; scales creative fly speed in Creative mode)", 0.8, 0.1, 5.0, 0.05
      );
      this.doubleHelper = new DoubleSetting("Vertical Speed", "Up/down speed for Space and Shift (Velocity mode only)", 0.5, 0.1, 5.0, 0.05);
      this.speedVelocityFlag = false;
      this.flySpeed = 0.05F;
      this.addSettings(new ConfigSetting[]{this.enumHelper, this.speedIIi, this.doubleHelper});
   }

   @Override
   protected void onDisable() {
      if (mc.player != null) {
         this.handleSpeedFly(mc.player.getAbilities());
      }
   }

   private void handleSpeedFly(Abilities playerAbilities) {
      if (this.speedVelocityFlag) {
         playerAbilities.setFlyingSpeed(this.flySpeed);
         if (!playerAbilities.instabuild) {
            playerAbilities.mayfly = false;
            playerAbilities.flying = false;
         }

         this.speedVelocityFlag = false;
      }
   }

   private boolean isEquals() {
      return "Creative".equals(this.enumHelper.getCurrentOption());
   }

   public boolean canPressedInput(LocalPlayer player) {
      if (this.isEquals()) {
         return false;
      } else if (player.isPassenger()) {
         return false;
      } else {
         Input playerInput = player.input.keyPresses;
         double pressedInputValue = (playerInput.forward() ? 1.0 : 0.0) - (playerInput.backward() ? 1.0 : 0.0);
         double hackBoatFactor = (playerInput.left() ? 1.0 : 0.0) - (playerInput.right() ? 1.0 : 0.0);
         double[] pressedInputValues = HackBoatUtils.getAmounts(hackBoatFactor, pressedInputValue, this.speedIIi.getValue(), player.getYRot());
         double y = 0.0;
         boolean pressed = mc.options.keyJump.isDown();
         boolean pressed2 = mc.options.keyShift.isDown();
         if (pressed != pressed2) {
            y = pressed ? this.doubleHelper.getValue() : -this.doubleHelper.getValue();
         }

         player.setDeltaMovement(pressedInputValues[0], y, pressedInputValues[1]);
         return true;
      }
   }
}

package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.utils.HackBoatUtils;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.vehicle.boat.AbstractBoat;

public class BoatFly extends Module {
   private AbstractBoat abstractBoatEntity;
   private final BooleanSetting booleanBase;
   private final DoubleSetting doubleHelper;
   private final DoubleSetting horizontalSpeed = new DoubleSetting(
      "Horizontal Speed", "Forward/back fly speed in blocks per tick (vanilla boat cruise is ~0.4)", 0.6, 0.1, 5.0, 0.05
   );

   private void updateBoatAbstract() {
      if (this.abstractBoatEntity != null) {
         this.abstractBoatEntity.noPhysics = false;
         this.abstractBoatEntity = null;
      }
   }

   public BoatFly() {
      super("Boatfly", IconsPngType.MISC);
      this.doubleHelper = new DoubleSetting("Vertical Speed", "Up/down speed for Jump and Sneak, in blocks per tick", 0.5, 0.1, 5.0, 0.05);
      this.booleanBase = new BooleanSetting(
         "NoClip",
         "Pass the boat through blocks so you can fly down through terrain to bedrock. A server that re-simulates movement (e.g. GrimAC) will reject this.",
         true
      );
      this.addSettings(new ConfigSetting[]{this.horizontalSpeed, this.doubleHelper, this.booleanBase});
   }

   @Override
   protected void onReset() {
      if (this.abstractBoatEntity != null && (mc.player == null || mc.player.getVehicle() != this.abstractBoatEntity)) {
         this.updateBoatAbstract();
      }
   }

   public boolean canPressedOptions(AbstractBoat abstractBoatEntity, MoverType movementType) {
      LocalPlayer player = mc.player;
      if (player != null && player.getVehicle() == abstractBoatEntity) {
         double pressedOptionsValue = (mc.options.keyUp.isDown() ? 1.0 : 0.0) - (mc.options.keyDown.isDown() ? 1.0 : 0.0);
         double[] pressedOptionsValues = HackBoatUtils.getAmounts(0.0, pressedOptionsValue, this.horizontalSpeed.getValue(), abstractBoatEntity.getYRot());
         double y = 0.0;
         boolean pressed = mc.options.keyJump.isDown();
         boolean pressed2 = mc.options.keyShift.isDown();
         if (pressed != pressed2) {
            y = pressed ? this.doubleHelper.getValue() : -this.doubleHelper.getValue();
         }

         abstractBoatEntity.setDeltaMovement(pressedOptionsValues[0], y, pressedOptionsValues[1]);
         abstractBoatEntity.noPhysics = this.booleanBase.isEnabled();
         this.abstractBoatEntity = abstractBoatEntity;
         abstractBoatEntity.fallDistance = 0.0;
         player.fallDistance = 0.0;
         abstractBoatEntity.move(movementType, abstractBoatEntity.getDeltaMovement());
         return true;
      } else {
         return false;
      }
   }

   @Override
   protected void onDisable() {
      this.updateBoatAbstract();
   }
}

package com.matrix.client.utils;

import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.categories.movement.Freecam;
import com.matrix.client.categories.visuals.Freelook;
import com.matrix.client.utils.RotationInterpolator;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;

public final class FrameRotationApplier {
   private final RotationInterpolator interpolator;

   public void applyInterpolatedRotation(DeltaAngle deltaAngle, boolean pitchYawFlag) {
      if (deltaAngle != null && pitchYawFlag && this.interpolator != null && !deltaAngle.isFlag()) {
         if (!Freecam.isInstanceFlag() && !Freelook.isFlag()) {
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
               if (this.interpolator.isApplicableAt(ClientThreadUtils.getTime(), player.getYRot(), player.getXRot())) {
                  float tickDelta = deltaAngle.getTickDelta();
                  deltaAngle.setAngleDegrees(this.interpolator.getInterpolatedYaw(tickDelta));
                  deltaAngle.setLerp(this.interpolator.getInterpolatedPitch(tickDelta));
                  deltaAngle.updateFlag();
               }
            }
         }
      }
   }

   public FrameRotationApplier(RotationInterpolator pitchYaw) {
      this.interpolator = pitchYaw;
   }
}

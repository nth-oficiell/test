package com.matrix.client.categories.visuals;

import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.DeltaAngle;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.util.Mth;

public class Freelook extends Module {
   private float lastPitch;
   private float startClamp;
   private float clamp;
   private float endClamp;

   @Override
   protected void onCameraAngle(DeltaAngle deltaAngle) {
      float tickDelta = deltaAngle.getTickDelta();
      deltaAngle.setAngleDegrees(Mth.lerp(tickDelta, this.startClamp, this.endClamp));
      deltaAngle.setLerp(Mth.lerp(tickDelta, this.lastPitch, this.clamp));
      deltaAngle.updateFlag();
   }

   public static boolean isFlag() {
      Freelook freelook = (Freelook)ModuleRegistry.getModule(Freelook.class);
      return freelook != null && freelook.isEnabled();
   }

   @Override
   public void onEnable() {
      if (mc.player != null) {
         this.endClamp = this.startClamp = mc.player.getYRot();
         this.clamp = this.lastPitch = mc.player.getXRot();
      }
   }

   public void handleClampAmount(double clampValue, double clampValue2) {
      this.startClamp = this.endClamp;
      this.lastPitch = this.clamp;
      this.endClamp += (float)(clampValue * 0.15);
      this.clamp = Mth.clamp(this.clamp + (float)(clampValue2 * 0.15), -90.0F, 90.0F);
   }

   public Freelook() {
      super("Freelook", IconsPngType.VISUAL);
   }
}

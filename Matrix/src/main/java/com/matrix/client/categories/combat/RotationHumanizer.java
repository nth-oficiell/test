package com.matrix.client.categories.combat;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.world.MathClampUtils;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.util.math.MathHelper;

/**
 * Global rotation humanizer: every silent rotation (aura, scaffolding, placements) is sent to
 * the server over several ticks instead of one snap, with a little noise. It only touches the
 * rotation carried by the movement packets: your camera and your aim stay where you point.
 */
public class RotationHumanizer extends Module {
   private final DoubleSetting maxYaw = new DoubleSetting("Max Yaw Step", "Degrees of yaw sent per tick during a silent rotation", 30.0, 5.0, 90.0, 1.0);
   private final DoubleSetting maxPitch = new DoubleSetting("Max Pitch Step", "Degrees of pitch sent per tick", 20.0, 5.0, 60.0, 1.0);
   private final DoubleSetting jitter = new DoubleSetting("Jitter", "Degrees of noise added to a smoothed step", 0.15, 0.0, 1.0, 0.05);
   private float lastYaw = Float.NaN;
   private float lastPitch;

   public RotationHumanizer() {
      super("Rotation Humanizer", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.maxYaw, this.maxPitch, this.jitter});
   }

   public static RotationHumanizer get() {
      return (RotationHumanizer)ModuleRegistry.getModule(RotationHumanizer.class);
   }

   @Override
   protected void onDisable() {
      this.lastYaw = Float.NaN;
   }

   @Override
   protected void onReset() {
      if (!MathClampUtils.isClampActive()) {
         this.lastYaw = Float.NaN;
      }
   }

   /** Called from the movement packet hook while a silent rotation is active. */
   public void apply(ClientPlayerEntity player) {
      float yaw = player.getYaw();
      float pitch = player.getPitch();
      if (Float.isNaN(this.lastYaw)) {
         this.lastYaw = yaw;
         this.lastPitch = pitch;
         return;
      }

      float deltaYaw = MathHelper.wrapDegrees(yaw - this.lastYaw);
      float deltaPitch = pitch - this.lastPitch;
      double step = this.maxYaw.getValue();
      if (Math.abs(deltaYaw) <= step) {
         this.lastYaw = yaw;
         this.lastPitch = pitch;
         return;
      }

      deltaYaw = (float)Math.copySign(step, deltaYaw);
      deltaPitch = MathHelper.clamp(deltaPitch, -(float)this.maxPitch.getValue(), (float)this.maxPitch.getValue());
      float noise = (float)((Math.random() - 0.5) * 2.0 * this.jitter.getValue());
      this.lastYaw += deltaYaw + noise;
      this.lastPitch = MathHelper.clamp(this.lastPitch + deltaPitch + noise * 0.5F, -90.0F, 90.0F);
      player.setYaw(this.lastYaw);
      player.setPitch(this.lastPitch);
   }
}

package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;
import ai.auth.ModuleRegistry;

/**
 * Anti-knockback: reduces the velocity the server sends you, both from hits (packet level, see
 * MixinClientPlayNetworkHandlerVelocity) and from explosions (velocity delta while hurt).
 */
public class Velocity extends Module {
   private final DoubleSetting horizontal = new DoubleSetting("Horizontal", "Percent of horizontal knockback kept", 0.0, 0.0, 100.0, 5.0);
   private final DoubleSetting vertical = new DoubleSetting("Vertical", "Percent of vertical knockback kept", 0.0, 0.0, 100.0, 5.0);
   private final BooleanSetting explosions = new BooleanSetting("Explosions", "Also damp explosion knockback", true);
   private Vec3 lastVelocity = Vec3.ZERO;

   public Velocity() {
      super("Velocity", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.horizontal, this.vertical, this.explosions});
   }

   public static Velocity get() {
      return (Velocity)ModuleRegistry.getModule(Velocity.class);
   }

   /** Horizontal multiplier for a knockback packet, or 1 when the module is off. */
   public static double scaleHorizontal() {
      Velocity velocity = get();
      return velocity == null || !velocity.isEnabled() ? 1.0 : velocity.horizontal.getValue() / 100.0;
   }

   public static double scaleVertical() {
      Velocity velocity = get();
      return velocity == null || !velocity.isEnabled() ? 1.0 : velocity.vertical.getValue() / 100.0;
   }

   @Override
   protected void onEnable() {
      this.lastVelocity = Vec3.ZERO;
   }

   @Override
   protected void onReset() {
      if (mc.player == null) {
         this.lastVelocity = Vec3.ZERO;
         return;
      }

      Vec3 current = mc.player.getDeltaMovement();
      if (this.explosions.isEnabled() && mc.player.hurtTime > 0) {
         Vec3 delta = current.subtract(this.lastVelocity);
         if (delta.lengthSqr() > 0.0225) {
            double kx = this.horizontal.getValue() / 100.0;
            double ky = this.vertical.getValue() / 100.0;
            mc.player.setDeltaMovement(
               this.lastVelocity.x + delta.x * kx, this.lastVelocity.y + delta.y * ky, this.lastVelocity.z + delta.z * kx
            );
         }
      }

      this.lastVelocity = mc.player.getDeltaMovement();
   }
}

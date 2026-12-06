package com.matrix.client.categories.movement;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import net.minecraft.client.network.ClientPlayerEntity;

/**
 * Real NoFall: every movement packet sent while falling claims you are on the ground, so the
 * server resets its fall distance and never applies fall damage. The client fall distance is
 * cleared too (singleplayer and client-side damage).
 */
public class NoFall extends Module {
   private final DoubleSetting minFall = new DoubleSetting("Min Fall", "Blocks of fall before spoofing starts", 2.0, 0.0, 10.0, 0.5);
   private final BooleanSetting clearDistance = new BooleanSetting("Clear Distance", "Reset the client fall distance too", true);

   public NoFall() {
      super("NoFall", IconsPngType.MOVEMENT);
      this.addSettings(new ConfigSetting[]{this.minFall, this.clearDistance});
   }

   public static NoFall get() {
      return (NoFall)ModuleRegistry.getModule(NoFall.class);
   }

   public static boolean shouldSpoof(ClientPlayerEntity player) {
      NoFall noFall = get();
      if (noFall == null || !noFall.isEnabled() || player == null) {
         return false;
      }

      return !player.isOnGround() && player.getVelocity().y < 0.0 && player.fallDistance >= noFall.minFall.getValue();
   }

   public static boolean shouldClearDistance() {
      NoFall noFall = get();
      return noFall != null && noFall.clearDistance.isEnabled();
   }
}

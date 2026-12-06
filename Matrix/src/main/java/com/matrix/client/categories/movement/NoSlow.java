package com.matrix.client.categories.movement;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import ai.auth.ModuleRegistry;

/**
 * Removes the movement slowdown while you eat, drink or block: vanilla multiplies horizontal
 * velocity by 0.2, the mixin divides it back (see MixinClientPlayerEntityNoSlow).
 */
public class NoSlow extends Module {
   private static final double VANILLA_FACTOR = 0.2;
   private final DoubleSetting speed = new DoubleSetting("Speed", "Percent of normal speed kept while using an item", 100.0, 10.0, 100.0, 5.0);

   public NoSlow() {
      super("NoSlow", IconsPngType.MOVEMENT);
      this.addSettings(new ConfigSetting[]{this.speed});
   }

   public static NoSlow get() {
      return (NoSlow)ModuleRegistry.getModule(NoSlow.class);
   }

   public static boolean active() {
      NoSlow noSlow = get();
      return noSlow != null && noSlow.isEnabled();
   }

   /** Target fraction of normal speed (1.0 = no slowdown at all, 0.2 = vanilla). */
   public static double target() {
      NoSlow noSlow = get();
      double percent = noSlow == null ? 100.0 : noSlow.speed.getValue();
      return VANILLA_FACTOR + (1.0 - VANILLA_FACTOR) * (percent / 100.0);
   }

   public static double vanillaFactor() {
      return VANILLA_FACTOR;
   }
}

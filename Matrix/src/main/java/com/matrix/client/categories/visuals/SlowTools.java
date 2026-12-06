package com.matrix.client.categories.visuals;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.item.ItemStack;

/**
 * Slows the first-person item-use animation (eating, drinking, bow and crossbow draw,
 * shield, fishing, trident) to a chosen percentage of normal speed. Only the pose is
 * scaled: the item use itself still finishes at the normal time.
 */
public class SlowTools extends Module {
   private final DoubleSetting speed = new DoubleSetting(
      "Animation Speed", "Percentage of normal item-use animation speed", 50.0, 25.0, 100.0, 5.0
   );

   public SlowTools() {
      super("Slow Tools", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.speed});
   }

   /** Scales the elapsed use-time the first-person renderer sees, never the real one. */
   public static int scaleUseTime(AbstractClientPlayerEntity player, int useTimeLeft) {
      SlowTools module = (SlowTools)ModuleRegistry.getModule(SlowTools.class);
      if (module == null || !module.isEnabled() || player == null || useTimeLeft <= 0) {
         return useTimeLeft;
      }

      float scale = (float)module.speed.getValue() / 100.0F;
      if (scale >= 0.999F) {
         return useTimeLeft;
      }

      ItemStack stack = player.getActiveItem();
      int max = stack.getMaxUseTime(player);
      if (max <= 0) {
         return useTimeLeft;
      }

      int elapsed = Math.max(0, max - useTimeLeft);
      return max - Math.round(elapsed * scale);
   }
}

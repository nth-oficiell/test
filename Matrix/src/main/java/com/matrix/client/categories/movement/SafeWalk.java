package com.matrix.client.categories.movement;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.utils.ElytraAutoUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;

/**
 * Sneaks by itself when the block you are about to step onto has nothing under it, so bridging and
 * walking near a drop no longer need a held key. It only releases the key it pressed itself: a sneak
 * the player holds is left alone.
 */
public class SafeWalk extends Module {
   private final BooleanSetting onlyWhenMoving;
   private boolean forcedSneak;

   public SafeWalk() {
      super("SafeWalk", IconsPngType.MOVEMENT);
      this.onlyWhenMoving = new BooleanSetting("Only When Moving", "Only sneak while you have movement input", true);
      this.addSettings(new ConfigSetting[]{this.onlyWhenMoving});
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         this.releaseSneak();
         return;
      }

      boolean moving = mc.options.forwardKey.isPressed()
         || mc.options.backKey.isPressed()
         || mc.options.leftKey.isPressed()
         || mc.options.rightKey.isPressed();
      if (!mc.player.isOnGround() || this.onlyWhenMoving.isEnabled() && !moving) {
         this.releaseSneak();
         return;
      }

      Direction direction = mc.player.getHorizontalFacing();
      BlockPos next = mc.player.getBlockPos().offset(direction);
      BlockState support = mc.world.getBlockState(next.down());
      if (support.isAir() || support.getCollisionShape(mc.world, next.down()).isEmpty()) {
         ElytraAutoUtils.handleRawPressed(mc.options.sneakKey, true);
         this.forcedSneak = true;
      } else {
         this.releaseSneak();
      }
   }

   private void releaseSneak() {
      if (this.forcedSneak) {
         ElytraAutoUtils.handleRawPressed(mc.options.sneakKey, false);
         this.forcedSneak = false;
      }
   }

   @Override
   protected void onDisable() {
      this.releaseSneak();
   }
}

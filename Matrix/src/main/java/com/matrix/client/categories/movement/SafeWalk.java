package com.matrix.client.categories.movement;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.utils.ElytraAutoUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;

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
      if (mc.player == null || mc.level == null) {
         this.releaseSneak();
         return;
      }

      boolean moving = mc.options.keyUp.isDown()
         || mc.options.keyDown.isDown()
         || mc.options.keyLeft.isDown()
         || mc.options.keyRight.isDown();
      if (!mc.player.onGround() || this.onlyWhenMoving.isEnabled() && !moving) {
         this.releaseSneak();
         return;
      }

      Direction direction = mc.player.getDirection();
      BlockPos next = mc.player.blockPosition().relative(direction);
      BlockState support = mc.level.getBlockState(next.below());
      if (support.isAir() || support.getCollisionShape(mc.level, next.below()).isEmpty()) {
         ElytraAutoUtils.handleRawPressed(mc.options.keyShift, true);
         this.forcedSneak = true;
      } else {
         this.releaseSneak();
      }
   }

   private void releaseSneak() {
      if (this.forcedSneak) {
         ElytraAutoUtils.handleRawPressed(mc.options.keyShift, false);
         this.forcedSneak = false;
      }
   }

   @Override
   protected void onDisable() {
      this.releaseSneak();
   }
}

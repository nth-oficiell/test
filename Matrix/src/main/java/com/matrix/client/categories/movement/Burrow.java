package com.matrix.client.categories.movement;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import net.minecraft.block.BlockState;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Places a solid block inside your own feet (obsidian first), the classic burrow that blocks
 * crystal and explosion damage. One shot by default: it turns itself off once the block is in.
 */
public class Burrow extends Module {
   private final BooleanSetting jump = new BooleanSetting("Jump", "Jump so you end up inside the block", true);
   private final BooleanSetting oneShot = new BooleanSetting("One Shot", "Turn off once the block is placed", true);
   private final BooleanSetting switchBack = new BooleanSetting("Keep Slot", "Return to your previous hotbar slot", true);

   public Burrow() {
      super("Burrow", IconsPngType.MOVEMENT);
      this.addSettings(new ConfigSetting[]{this.jump, this.oneShot, this.switchBack});
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null || mc.interactionManager == null) {
         return;
      }

      BlockPos feet = mc.player.getBlockPos();
      if (!mc.world.getBlockState(feet).isReplaceable()) {
         if (this.oneShot.isEnabled()) {
            this.setEnabled(false);
         }

         return;
      }

      BlockPos support = feet.down();
      BlockState supportState = mc.world.getBlockState(support);
      if (supportState.isAir() || !supportState.isSolidBlock(mc.world, support)) {
         return;
      }

      if (this.jump.isEnabled() && mc.player.isOnGround()) {
         mc.player.jump();
         return;
      }

      int slot = this.blockSlot();
      if (slot == -1) {
         return;
      }

      int previous = mc.player.getInventory().getSelectedSlot();
      SelectedInventoryUtils.handleSelectedSlot(slot);
      BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(support), Direction.UP, support, false);
      ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      mc.player.swingHand(Hand.MAIN_HAND);
      if (this.switchBack.isEnabled()) {
         SelectedInventoryUtils.handleSelectedSlot(previous);
      }

      if (result.isAccepted() && this.oneShot.isEnabled()) {
         this.setEnabled(false);
      }
   }

   private int blockSlot() {
      int fallback = -1;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) {
            continue;
         }

         if (stack.isOf(Items.OBSIDIAN)) {
            return i;
         }

         if (fallback == -1) {
            fallback = i;
         }
      }

      return fallback;
   }
}

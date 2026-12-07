package com.matrix.client.categories.movement;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;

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
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
         return;
      }

      BlockPos feet = mc.player.blockPosition();
      if (!mc.level.getBlockState(feet).canBeReplaced()) {
         if (this.oneShot.isEnabled()) {
            this.setEnabled(false);
         }

         return;
      }

      BlockPos support = feet.below();
      BlockState supportState = mc.level.getBlockState(support);
      if (supportState.isAir() || !supportState.isRedstoneConductor(mc.level, support)) {
         return;
      }

      if (this.jump.isEnabled() && mc.player.onGround()) {
         mc.player.jumpFromGround();
         return;
      }

      int slot = this.blockSlot();
      if (slot == -1) {
         return;
      }

      int previous = mc.player.getInventory().getSelectedSlot();
      SelectedInventoryUtils.handleSelectedSlot(slot);
      BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(support), Direction.UP, support, false);
      InteractionResult result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
      mc.player.swing(InteractionHand.MAIN_HAND);
      if (this.switchBack.isEnabled()) {
         SelectedInventoryUtils.handleSelectedSlot(previous);
      }

      if (result.consumesAction() && this.oneShot.isEnabled()) {
         this.setEnabled(false);
      }
   }

   private int blockSlot() {
      int fallback = -1;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.isEmpty() || !(stack.getItem() instanceof BlockItem)) {
            continue;
         }

         if (stack.is(Items.OBSIDIAN)) {
            return i;
         }

         if (fallback == -1) {
            fallback = i;
         }
      }

      return fallback;
   }
}

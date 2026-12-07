package com.matrix.client.categories.movement;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;

/**
 * Water bucket MLG: simulates the fall, finds the block you are about to hit and places water
 * on it a few ticks before impact, without moving your camera. Picks the water back up after
 * landing when asked.
 */
public class AutoMlg extends Module {
   private final DoubleSetting triggerTicks = new DoubleSetting("Trigger Ticks", "Place the water this many ticks before impact", 3.0, 1.0, 10.0, 1.0);
   private final DoubleSetting minFall = new DoubleSetting("Min Fall", "Blocks of fall before acting", 3.0, 1.0, 32.0, 1.0);
   private final BooleanSetting switchBack = new BooleanSetting("Keep Slot", "Return to your previous hotbar slot", true);
   private final BooleanSetting pickUp = new BooleanSetting("Pick Up", "Take the water back after landing", true);
   private int cooldown;
   private int pickupTicks;
   private BlockPos waterPos;

   public AutoMlg() {
      super("Auto MLG", IconsPngType.MOVEMENT);
      this.addSettings(new ConfigSetting[]{this.triggerTicks, this.minFall, this.switchBack, this.pickUp});
   }

   @Override
   protected void onDisable() {
      this.cooldown = 0;
      this.pickupTicks = 0;
      this.waterPos = null;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
         return;
      }

      if (this.cooldown > 0) {
         this.cooldown--;
      }

      if (this.waterPos != null) {
         if (!this.pickUp.isEnabled()) {
            if (mc.player.onGround() || mc.player.isInWater()) {
               this.waterPos = null;
               this.cooldown = 8;
            }
         } else if (this.pickupTicks > 0) {
            this.pickupTicks--;
         } else if (mc.player.onGround() || mc.player.isInWater()) {
            this.pickUpWater(this.waterPos);
            this.waterPos = null;
            this.cooldown = 8;
         }
      }

      if (this.cooldown > 0 || this.waterPos != null) {
         return;
      }

      if (mc.player.onGround()
         || mc.player.getAbilities().flying
         || mc.player.isFallFlying()
         || mc.player.isSwimming()
         || mc.player.isInWater()
         || mc.player.isPassenger()
         || mc.player.getDeltaMovement().y > -0.5
         || mc.player.fallDistance < this.minFall.getValue()) {
         return;
      }

      int slot = this.bucketSlot();
      if (slot == -1) {
         return;
      }

      double target = this.groundY(mc.player.getX(), mc.player.getY(), mc.player.getZ());
      if (Double.isInfinite(target)) {
         return;
      }

      int ticks = this.ticksToImpact(mc.player.getY(), mc.player.getDeltaMovement().y, target);
      if (ticks > this.triggerTicks.getValue()) {
         return;
      }

      BlockPos support = BlockPos.containing(mc.player.getX(), target - 1.01, mc.player.getZ());
      int previous = mc.player.getInventory().getSelectedSlot();
      SelectedInventoryUtils.handleSelectedSlot(slot);
      InteractionResult result = this.interact(support);
      if (this.switchBack.isEnabled()) {
         SelectedInventoryUtils.handleSelectedSlot(previous);
      }

      if (result.consumesAction()) {
         this.waterPos = support.above();
         this.pickupTicks = 20;
         this.cooldown = 6;
      }
   }

   private InteractionResult interact(BlockPos pos) {
      BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
      InteractionResult result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
      mc.player.swing(InteractionHand.MAIN_HAND);
      return result;
   }

   /** Picks the water back up: the bucket has to be held, so an empty one is selected first. */
   private void pickUpWater(BlockPos pos) {
      int empty = this.emptyBucketSlot();
      int previous = mc.player.getInventory().getSelectedSlot();
      if (empty != -1) {
         SelectedInventoryUtils.handleSelectedSlot(empty);
      }

      this.interact(pos);
      if (empty != -1 && this.switchBack.isEnabled()) {
         SelectedInventoryUtils.handleSelectedSlot(previous);
      }
   }

   private int emptyBucketSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (!stack.isEmpty() && stack.is(Items.BUCKET)) {
            return i;
         }
      }

      return -1;
   }

   private int bucketSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (!stack.isEmpty() && stack.is(Items.WATER_BUCKET)) {
            return i;
         }
      }

      return -1;
   }

   private double groundY(double x, double y, double z) {
      int start = (int)Math.floor(y - 0.2);
      BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

      for (int offset = 0; offset < 96; offset++) {
         pos.set((int)Math.floor(x), start - offset, (int)Math.floor(z));
         BlockState state = mc.level.getBlockState(pos);
         if (state.isAir()) {
            continue;
         }

         if (state.isRedstoneConductor(mc.level, pos)) {
            return pos.getY() + 1.0;
         }
      }

      return Double.NEGATIVE_INFINITY;
   }

   private int ticksToImpact(double y, double velocity, double target) {
      double height = y;
      double vy = velocity;
      int ticks = 0;

      while (height > target && ticks < 80) {
         vy = (vy - 0.08) * 0.98;
         height += vy;
         ticks++;
      }

      return ticks;
   }
}

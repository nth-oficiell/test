package com.matrix.client.categories.movement;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import net.minecraft.block.BlockState;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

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
      if (mc.player == null || mc.world == null || mc.interactionManager == null) {
         return;
      }

      if (this.cooldown > 0) {
         this.cooldown--;
      }

      if (this.waterPos != null) {
         if (!this.pickUp.isEnabled()) {
            if (mc.player.isOnGround() || mc.player.isTouchingWater()) {
               this.waterPos = null;
               this.cooldown = 8;
            }
         } else if (this.pickupTicks > 0) {
            this.pickupTicks--;
         } else if (mc.player.isOnGround() || mc.player.isTouchingWater()) {
            this.pickUpWater(this.waterPos);
            this.waterPos = null;
            this.cooldown = 8;
         }
      }

      if (this.cooldown > 0 || this.waterPos != null) {
         return;
      }

      if (mc.player.isOnGround()
         || mc.player.getAbilities().flying
         || mc.player.isGliding()
         || mc.player.isSwimming()
         || mc.player.isTouchingWater()
         || mc.player.hasVehicle()
         || mc.player.getVelocity().y > -0.5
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

      int ticks = this.ticksToImpact(mc.player.getY(), mc.player.getVelocity().y, target);
      if (ticks > this.triggerTicks.getValue()) {
         return;
      }

      BlockPos support = BlockPos.ofFloored(mc.player.getX(), target - 1.01, mc.player.getZ());
      int previous = mc.player.getInventory().getSelectedSlot();
      SelectedInventoryUtils.handleSelectedSlot(slot);
      ActionResult result = this.interact(support);
      if (this.switchBack.isEnabled()) {
         SelectedInventoryUtils.handleSelectedSlot(previous);
      }

      if (result.isAccepted()) {
         this.waterPos = support.up();
         this.pickupTicks = 20;
         this.cooldown = 6;
      }
   }

   private ActionResult interact(BlockPos pos) {
      BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false);
      ActionResult result = mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      mc.player.swingHand(Hand.MAIN_HAND);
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
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (!stack.isEmpty() && stack.isOf(Items.BUCKET)) {
            return i;
         }
      }

      return -1;
   }

   private int bucketSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (!stack.isEmpty() && stack.isOf(Items.WATER_BUCKET)) {
            return i;
         }
      }

      return -1;
   }

   private double groundY(double x, double y, double z) {
      int start = (int)Math.floor(y - 0.2);
      BlockPos.Mutable pos = new BlockPos.Mutable();

      for (int offset = 0; offset < 96; offset++) {
         pos.set((int)Math.floor(x), start - offset, (int)Math.floor(z));
         BlockState state = mc.world.getBlockState(pos);
         if (state.isAir()) {
            continue;
         }

         if (state.isSolidBlock(mc.world, pos)) {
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

package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import net.minecraft.block.BlockState;
import net.minecraft.entity.LivingEntity;
import net.minecraft.item.BedItem;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.Vec3d;

/**
 * Bed aura: places a bed next to the closest enemy and detonates it on the next tick. Works in
 * the Nether and the End, where beds explode. Self damage is not simulated: the Min Health
 * guard is the only protection.
 */
public class BedAura extends Module {
   private final DoubleSetting range = new DoubleSetting("Range", "Maximum distance to the target", 4.5, 2.0, 6.0, 0.5);
   private final DoubleSetting minHealth = new DoubleSetting("Min Health", "Never bomb under this health", 12.0, 1.0, 20.0, 1.0);
   private final IntegerSetting cooldown = new IntegerSetting("Cooldown", "Ticks between two beds", 12, 4, 40, 1);
   private final BooleanSetting switchBack = new BooleanSetting("Keep Slot", "Return to your previous hotbar slot", true);
   private BlockPos bedPos;
   private int timer;

   public BedAura() {
      super("Bed Aura", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.range, this.minHealth, this.cooldown, this.switchBack});
   }

   @Override
   protected void onDisable() {
      this.bedPos = null;
      this.timer = 0;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null || mc.interactionManager == null) {
         return;
      }

      if (!mc.player.isAlive()) {
         this.bedPos = null;
         this.timer = 0;
         return;
      }

      if (this.bedPos != null) {
         this.detonate(this.bedPos);
         return;
      }

      if (this.timer > 0) {
         this.timer--;
         return;
      }

      if (mc.player.getHealth() <= this.minHealth.getValue()) {
         return;
      }

      LivingEntity target = this.target();
      if (target == null) {
         return;
      }

      int slot = this.bedSlot();
      if (slot == -1) {
         return;
      }

      BlockPos feet = target.getBlockPos();
      BlockPos support = feet.down();
      BlockState supportState = mc.world.getBlockState(support);
      if (supportState.isAir() || !supportState.isSolidBlock(mc.world, support)) {
         return;
      }

      if (!mc.world.getBlockState(feet).isReplaceable()) {
         return;
      }

      Direction facing = mc.player.getHorizontalFacing();
      if (!this.free(feet.offset(facing)) && !this.free(feet.offset(facing.getOpposite()))) {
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

      if (result.isAccepted()) {
         this.bedPos = feet;
         this.timer = this.cooldown.getValue();
      }
   }

   private void detonate(BlockPos pos) {
      BlockHitResult hit = new BlockHitResult(Vec3d.ofCenter(pos), Direction.UP, pos, false);
      mc.interactionManager.interactBlock(mc.player, Hand.MAIN_HAND, hit);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.bedPos = null;
   }

   private boolean free(BlockPos pos) {
      if (!mc.world.getBlockState(pos).isReplaceable()) {
         return false;
      }

      BlockState below = mc.world.getBlockState(pos.down());
      return !below.isAir() && below.isSolidBlock(mc.world, pos.down());
   }

   private LivingEntity target() {
      LivingEntity nearest = null;
      double best = this.range.getValue() * this.range.getValue();
      Vec3d eye = mc.player.getEntityPos();

      for (LivingEntity entity : mc.world.getEntitiesByClass(LivingEntity.class, mc.player.getBoundingBox().expand(this.range.getValue()), value -> value != mc.player && value.isAlive() && !com.matrix.client.config.FriendNameStore.canFlag(value))) {
         double distance = eye.squaredDistanceTo(entity.getEntityPos());
         if (distance < best) {
            best = distance;
            nearest = entity;
         }
      }

      return nearest;
   }

   private int bedSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (!stack.isEmpty() && stack.getItem() instanceof BedItem) {
            return i;
         }
      }

      return -1;
   }
}

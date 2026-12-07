package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.BedItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;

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
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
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

      BlockPos feet = target.blockPosition();
      BlockPos support = feet.below();
      BlockState supportState = mc.level.getBlockState(support);
      if (supportState.isAir() || !supportState.isRedstoneConductor(mc.level, support)) {
         return;
      }

      if (!mc.level.getBlockState(feet).canBeReplaced()) {
         return;
      }

      Direction facing = mc.player.getDirection();
      if (!this.free(feet.relative(facing)) && !this.free(feet.relative(facing.getOpposite()))) {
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

      if (result.consumesAction()) {
         this.bedPos = feet;
         this.timer = this.cooldown.getValue();
      }
   }

   private void detonate(BlockPos pos) {
      BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
      mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
      mc.player.swing(InteractionHand.MAIN_HAND);
      this.bedPos = null;
   }

   private boolean free(BlockPos pos) {
      if (!mc.level.getBlockState(pos).canBeReplaced()) {
         return false;
      }

      BlockState below = mc.level.getBlockState(pos.below());
      return !below.isAir() && below.isRedstoneConductor(mc.level, pos.below());
   }

   private LivingEntity target() {
      LivingEntity nearest = null;
      double best = this.range.getValue() * this.range.getValue();
      Vec3 eye = mc.player.position();

      for (LivingEntity entity : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(this.range.getValue()), value -> value != mc.player && value.isAlive() && !com.matrix.client.config.FriendNameStore.canFlag(value))) {
         double distance = eye.distanceToSqr(entity.position());
         if (distance < best) {
            best = distance;
            nearest = entity;
         }
      }

      return nearest;
   }

   private int bedSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (!stack.isEmpty() && stack.getItem() instanceof BedItem) {
            return i;
         }
      }

      return -1;
   }
}

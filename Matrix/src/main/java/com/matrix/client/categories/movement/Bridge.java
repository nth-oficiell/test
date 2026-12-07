package com.matrix.client.categories.movement;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.PillarUpPlacer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;

/**
 * Bridges for you: while you walk, it places a block on the side of the block under your feet
 * so the floor keeps extending in front of you, without looking down. The hit is built
 * client-side, so your camera stays where you aim it.
 */
public class Bridge extends Module {
   private final BooleanSetting sneak = new BooleanSetting("Sneak", "Crouch while the block is placed (safer at edges)", false);
   private final BooleanSetting switchBack = new BooleanSetting("Keep Slot", "Return to your previous hotbar slot after placing", true);
   private final BooleanSetting aim = new BooleanSetting("Aim", "Point the camera at the block for the placement tick", false);
   private final IntegerSetting delay = new IntegerSetting("Delay", "Ticks between two placements", 0, 0, 3, 1);
   private int cooldown;
   private int sneakTicks;
   private int previousSlot = -1;
   private float previousYaw;
   private float previousPitch;
   private boolean aimActive;

   public Bridge() {
      super("Bridge", IconsPngType.MOVEMENT);
      this.addSettings(new ConfigSetting[]{this.sneak, this.switchBack, this.aim, this.delay});
   }

   @Override
   protected void onEnable() {
      this.cooldown = 0;
      this.sneakTicks = 0;
      this.previousSlot = -1;
      this.aimActive = false;
   }

   @Override
   protected void onDisable() {
      this.releaseSneak();
      this.restoreAim();
      this.restoreSlot();
   }

   @Override
   protected void onReset() {
      LocalPlayer player = mc.player;
      if (player == null || mc.level == null || mc.gameMode == null) {
         return;
      }

      this.tickSneak();
      this.tickAim();
      if (this.cooldown > 0) {
         this.cooldown--;
         return;
      }

      if (!player.onGround()
         || player.getAbilities().flying
         || player.isFallFlying()
         || player.onClimbable()
         || player.isSwimming()
         || player.isInWater()
         || player.isInLava()
         || player.isPassenger()) {
         return;
      }

      Vec3 velocity = player.getDeltaMovement();
      if (velocity.x * velocity.x + velocity.z * velocity.z < 0.0025) {
         return;
      }

      Direction direction = Math.abs(velocity.x) >= Math.abs(velocity.z)
         ? (velocity.x > 0.0 ? Direction.EAST : Direction.WEST)
         : (velocity.z > 0.0 ? Direction.SOUTH : Direction.NORTH);
      BlockPos support = player.blockPosition().below();
      BlockPos target = support.relative(direction);
      BlockState supportState = mc.level.getBlockState(support);
      BlockState targetState = mc.level.getBlockState(target);
      if (supportState.isAir() || !supportState.getFluidState().isEmpty() || !targetState.isAir() && !targetState.canBeReplaced()) {
         return;
      }

      int slot = this.findBlockSlot(player);
      if (slot == -1) {
         return;
      }

      this.selectSlot(slot);
      Vec3 hitPoint = new Vec3(
         support.getX() + 0.5 + direction.getStepX() * 0.5, support.getY() + 0.5, support.getZ() + 0.5 + direction.getStepZ() * 0.5
      );
      BlockHitResult hit = new BlockHitResult(hitPoint, direction, support, false);
      if (this.aim.isEnabled()) {
         this.aimAt(player, hitPoint);
      }

      if (this.sneak.isEnabled()) {
         this.holdSneak();
      }

      InteractionResult result = mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit);
      if (result.consumesAction()) {
         player.swing(InteractionHand.MAIN_HAND);
         this.cooldown = this.delay.getValue();
      }

      this.restoreAim();
      if (this.switchBack.isEnabled()) {
         this.restoreSlot();
      }
   }

   private int findBlockSlot(LocalPlayer player) {
      int obsidian = SelectedInventoryUtils.getInstanceInventory(stack -> stack.is(Items.OBSIDIAN));
      return obsidian != -1 ? obsidian : PillarUpPlacer.findOpaqueBlockHotbarSlot(player);
   }

   private void selectSlot(int slot) {
      if (mc.player == null || mc.getConnection() == null) {
         return;
      }

      if (mc.player.getInventory().getSelectedSlot() == slot) {
         return;
      }

      if (this.previousSlot == -1) {
         this.previousSlot = mc.player.getInventory().getSelectedSlot();
      }

      mc.player.getInventory().setSelectedSlot(slot);
      mc.getConnection().send(new ServerboundSetCarriedItemPacket(slot));
   }

   private void restoreSlot() {
      if (this.previousSlot == -1 || mc.player == null || mc.getConnection() == null) {
         this.previousSlot = -1;
         return;
      }

      mc.player.getInventory().setSelectedSlot(this.previousSlot);
      mc.getConnection().send(new ServerboundSetCarriedItemPacket(this.previousSlot));
      this.previousSlot = -1;
   }

   private void holdSneak() {
      if (mc.options == null) {
         return;
      }

      mc.options.keyShift.setDown(true);
      this.sneakTicks = 3;
   }

   private void tickSneak() {
      if (this.sneakTicks <= 0) {
         return;
      }

      if (--this.sneakTicks == 0) {
         this.releaseSneak();
      }
   }

   private void releaseSneak() {
      if (mc.options != null) {
         mc.options.keyShift.setDown(false);
      }

      this.sneakTicks = 0;
   }

   private void aimAt(LocalPlayer player, Vec3 point) {
      if (this.aimActive) {
         return;
      }

      this.previousYaw = player.getYRot();
      this.previousPitch = player.getXRot();
      this.aimActive = true;
      Vec3 eye = player.getEyePosition();
      double dx = point.x - eye.x;
      double dy = point.y - eye.y;
      double dz = point.z - eye.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      player.setYRot((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
      player.setXRot((float)(-Math.toDegrees(Math.atan2(dy, horizontal))));
   }

   private void tickAim() {
      if (this.aimActive) {
         this.restoreAim();
      }
   }

   private void restoreAim() {
      if (!this.aimActive || mc.player == null) {
         return;
      }

      mc.player.setYRot(this.previousYaw);
      mc.player.setXRot(Mth.clamp(this.previousPitch, -90.0F, 90.0F));
      this.aimActive = false;
   }
}

package com.matrix.client.categories.movement;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.PillarUpPlacer;
import ai.auth.Module;
import net.minecraft.block.BlockState;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.item.Items;
import net.minecraft.network.packet.c2s.play.UpdateSelectedSlotC2SPacket;
import net.minecraft.util.ActionResult;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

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
      ClientPlayerEntity player = mc.player;
      if (player == null || mc.world == null || mc.interactionManager == null) {
         return;
      }

      this.tickSneak();
      this.tickAim();
      if (this.cooldown > 0) {
         this.cooldown--;
         return;
      }

      if (!player.isOnGround()
         || player.getAbilities().flying
         || player.isGliding()
         || player.isClimbing()
         || player.isSwimming()
         || player.isTouchingWater()
         || player.isInLava()
         || player.hasVehicle()) {
         return;
      }

      Vec3d velocity = player.getVelocity();
      if (velocity.x * velocity.x + velocity.z * velocity.z < 0.0025) {
         return;
      }

      Direction direction = Math.abs(velocity.x) >= Math.abs(velocity.z)
         ? (velocity.x > 0.0 ? Direction.EAST : Direction.WEST)
         : (velocity.z > 0.0 ? Direction.SOUTH : Direction.NORTH);
      BlockPos support = player.getBlockPos().down();
      BlockPos target = support.offset(direction);
      BlockState supportState = mc.world.getBlockState(support);
      BlockState targetState = mc.world.getBlockState(target);
      if (supportState.isAir() || !supportState.getFluidState().isEmpty() || !targetState.isAir() && !targetState.isReplaceable()) {
         return;
      }

      int slot = this.findBlockSlot(player);
      if (slot == -1) {
         return;
      }

      this.selectSlot(slot);
      Vec3d hitPoint = new Vec3d(
         support.getX() + 0.5 + direction.getOffsetX() * 0.5, support.getY() + 0.5, support.getZ() + 0.5 + direction.getOffsetZ() * 0.5
      );
      BlockHitResult hit = new BlockHitResult(hitPoint, direction, support, false);
      if (this.aim.isEnabled()) {
         this.aimAt(player, hitPoint);
      }

      if (this.sneak.isEnabled()) {
         this.holdSneak();
      }

      ActionResult result = mc.interactionManager.interactBlock(player, Hand.MAIN_HAND, hit);
      if (result.isAccepted()) {
         player.swingHand(Hand.MAIN_HAND);
         this.cooldown = this.delay.getValue();
      }

      this.restoreAim();
      if (this.switchBack.isEnabled()) {
         this.restoreSlot();
      }
   }

   private int findBlockSlot(ClientPlayerEntity player) {
      int obsidian = SelectedInventoryUtils.getInstanceInventory(stack -> stack.isOf(Items.OBSIDIAN));
      return obsidian != -1 ? obsidian : PillarUpPlacer.findOpaqueBlockHotbarSlot(player);
   }

   private void selectSlot(int slot) {
      if (mc.player == null || mc.getNetworkHandler() == null) {
         return;
      }

      if (mc.player.getInventory().getSelectedSlot() == slot) {
         return;
      }

      if (this.previousSlot == -1) {
         this.previousSlot = mc.player.getInventory().getSelectedSlot();
      }

      mc.player.getInventory().setSelectedSlot(slot);
      mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(slot));
   }

   private void restoreSlot() {
      if (this.previousSlot == -1 || mc.player == null || mc.getNetworkHandler() == null) {
         this.previousSlot = -1;
         return;
      }

      mc.player.getInventory().setSelectedSlot(this.previousSlot);
      mc.getNetworkHandler().sendPacket(new UpdateSelectedSlotC2SPacket(this.previousSlot));
      this.previousSlot = -1;
   }

   private void holdSneak() {
      if (mc.options == null) {
         return;
      }

      mc.options.sneakKey.setPressed(true);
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
         mc.options.sneakKey.setPressed(false);
      }

      this.sneakTicks = 0;
   }

   private void aimAt(ClientPlayerEntity player, Vec3d point) {
      if (this.aimActive) {
         return;
      }

      this.previousYaw = player.getYaw();
      this.previousPitch = player.getPitch();
      this.aimActive = true;
      Vec3d eye = player.getEyePos();
      double dx = point.x - eye.x;
      double dy = point.y - eye.y;
      double dz = point.z - eye.z;
      double horizontal = Math.sqrt(dx * dx + dz * dz);
      player.setYaw((float)(Math.toDegrees(Math.atan2(dz, dx)) - 90.0));
      player.setPitch((float)(-Math.toDegrees(Math.atan2(dy, horizontal))));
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

      mc.player.setYaw(this.previousYaw);
      mc.player.setPitch(MathHelper.clamp(this.previousPitch, -90.0F, 90.0F));
      this.aimActive = false;
   }
}

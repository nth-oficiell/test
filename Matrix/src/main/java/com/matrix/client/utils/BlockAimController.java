package com.matrix.client.utils;

import com.matrix.client.world.StateBlockUtilsCenter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.matrix.client.utils.Drill;
import com.matrix.client.utils.SmoothAimRotator;

public final class BlockAimController {
   private final Drill drill;
   private BlockPos currentTarget;
   private boolean usedDrillFallback;
   private final Minecraft minecraftClient;
   private Vec3 targetAimPoint;
   private double lastEyeZ;
   private BlockPos previewTarget;
   private BlockAimController.DigGuard breakGuard;
   private Vec3 previewAimPoint;
   private double lastEyeX;
   private final SmoothAimRotator yawClamp = new SmoothAimRotator();
   private final Set<BlockPos> outlineAimBlocks;
   private double lastEyeY;

   private Vec3 findAimPoint(LocalPlayer player, BlockPos pos2, double offsetCenterValue) {
      Vec3 center = Vec3.atCenterOf(pos2);
      if (this.outlineAimBlocks.contains(pos2)) {
         Vec3 boxesOutline = this.findAimPointOnOutline(player, pos2, offsetCenterValue);
         if (boxesOutline != null) {
            return boxesOutline;
         }
      }

      if (canRaycastHit(player, pos2, center, offsetCenterValue)) {
         return center;
      } else {
         AABB minMax = getPartialBlockBox(player.level(), pos2);
         if (minMax != null) {
            Vec3 center2 = minMax.getCenter();
            if (canRaycastHit(player, pos2, center2, offsetCenterValue)) {
               return center2;
            }

            for (Direction direction : sortDirectionsToward(player.getEyePosition(), center2)) {
               Vec3 vec3d = new Vec3(
                  direction.getStepX() > 0 ? minMax.maxX - 0.01 : (direction.getStepX() < 0 ? minMax.minX + 0.01 : center2.x),
                  direction.getStepY() > 0 ? minMax.maxY - 0.01 : (direction.getStepY() < 0 ? minMax.minY + 0.01 : center2.y),
                  direction.getStepZ() > 0 ? minMax.maxZ - 0.01 : (direction.getStepZ() < 0 ? minMax.minZ + 0.01 : center2.z)
               );
               if (canRaycastHit(player, pos2, vec3d, offsetCenterValue)) {
                  return vec3d;
               }
            }
         }

         double x = pos2.getX();
         double y = pos2.getY();
         double z = pos2.getZ();
         if (y <= player.getY() + 0.5) {
            Vec3[] vec3ds = new Vec3[]{
               new Vec3(x + 0.5, y + 0.9, z + 0.5),
               new Vec3(x + 0.3, y + 0.9, z + 0.5),
               new Vec3(x + 0.7, y + 0.9, z + 0.5),
               new Vec3(x + 0.5, y + 0.9, z + 0.3),
               new Vec3(x + 0.5, y + 0.9, z + 0.7)
            };

            for (Vec3 offsetCenter : vec3ds) {
               if (canRaycastHit(player, pos2, offsetCenter, offsetCenterValue)) {
                  return offsetCenter;
               }
            }
         }

         for (Direction direction2 : sortDirectionsToward(player.getEyePosition(), center)) {
            Vec3 vec = StateBlockUtilsCenter.getOffsetCenter(pos2, direction2);
            if (canRaycastHit(player, pos2, vec, offsetCenterValue)) {
               return vec;
            }
         }

         return null;
      }
   }

   private Vec3 resolveAimPoint(LocalPlayer player, BlockPos pos2, double vecImmutableValue) {
      if (pos2.equals(this.currentTarget) && this.targetAimPoint != null && canRaycastHit(player, pos2, this.targetAimPoint, vecImmutableValue)) {
         return this.targetAimPoint;
      } else {
         return pos2.equals(this.previewTarget) && this.previewAimPoint != null && canRaycastHit(player, pos2, this.previewAimPoint, vecImmutableValue)
            ? this.previewAimPoint
            : this.findAimPoint(player, pos2, vecImmutableValue);
      }
   }

   static AABB getPartialBlockBox(BlockGetter blockView, BlockPos pos2) {
      VoxelShape outlineShape = blockView.getBlockState(pos2).getShape(blockView, pos2);
      if (outlineShape.isEmpty()) {
         return null;
      } else {
         AABB boundingBox = outlineShape.bounds();
         return boundingBox.minX <= 0.001 && boundingBox.minY <= 0.001 && boundingBox.minZ <= 0.001 && boundingBox.maxX >= 0.999 && boundingBox.maxY >= 0.999 && boundingBox.maxZ >= 0.999
            ? null
            : boundingBox.move(pos2);
      }
   }

   public boolean canSeeBlockFromStandSpot(BlockPos pos2, BlockPos pos3, double centerMinecraftFactor) {
      LocalPlayer player = this.minecraftClient.player;
      ClientLevel world = this.minecraftClient.level;
      if (player != null && world != null) {
         Vec3 vec3d = new Vec3(pos2.getX() + 0.5, pos2.getY() + player.getEyeHeight(), pos2.getZ() + 0.5);
         AABB minMax = getPartialBlockBox(world, pos3);
         Vec3 vec3d2 = minMax == null ? Vec3.atCenterOf(pos3) : minMax.getCenter();
         if (vec3d.distanceToSqr(vec3d2) > centerMinecraftFactor * centerMinecraftFactor) {
            return false;
         } else {
            BlockHitResult raycast = world.clip(new ClipContext(vec3d, vec3d2, Block.OUTLINE, Fluid.NONE, player));
            return raycast.getType() == Type.BLOCK && raycast.getBlockPos().equals(pos3);
         }
      } else {
         return false;
      }
   }

   static int selectFastestHotbarSlot(LocalPlayer player, BlockState blockState) {
      Inventory inventory = player.getInventory();
      int selectedSlot = inventory.getSelectedSlot();
      float selectedSlotValue = -1.0F;
      boolean selectedSlotFlag = false;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = inventory.getItem(i);
         float selectedSlotLimit = stack.isEmpty() ? 1.0F : stack.getDestroySpeed(blockState);
         boolean selectedSlotFlag2 = !stack.isEmpty() && stack.isCorrectToolForDrops(blockState);
         if (selectedSlotFlag2 && !selectedSlotFlag || selectedSlotFlag2 == selectedSlotFlag && selectedSlotLimit > selectedSlotValue) {
            selectedSlotValue = selectedSlotLimit;
            selectedSlot = i;
            selectedSlotFlag = selectedSlotFlag2;
         }
      }

      if (selectedSlot != inventory.getSelectedSlot()) {
         inventory.setSelectedSlot(selectedSlot);
      }

      return selectedSlot;
   }

   public int findDrillSlot(LocalPlayer player) {
      String drillText = this.drill.drillToolName == null ? "" : this.drill.drillToolName.trim().toLowerCase();
      if (drillText.isEmpty()) {
         return -1;
      } else {
         Inventory inventory = player.getInventory();

         for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && stack.getHoverName().getString().toLowerCase().contains(drillText)) {
               return i;
            }
         }

         return -1;
      }
   }

   private Vec3 findAimPointOnOutline(LocalPlayer player, BlockPos pos2, double boxesOutlineValue) {
      Level entityWorld = player.level();
      ArrayList arrayList = new ArrayList<>(entityWorld.getBlockState(pos2).getShape(entityWorld, pos2).toAabbs());
      arrayList.sort((obj, obj2) -> Double.compare(getBoxWeight(((net.minecraft.world.phys.AABB) (obj2))), getBoxWeight(((net.minecraft.world.phys.AABB) (obj)))));
      Vec3 eyePos = player.getEyePosition();

      for (AABB box : (Iterable<net.minecraft.world.phys.AABB>) (arrayList)) {
         AABB offset = box.move(pos2);
         Vec3 center = offset.getCenter();
         double y = eyePos.y > offset.maxY ? offset.maxY - 0.01 : (eyePos.y < offset.minY ? offset.minY + 0.01 : center.y);
         Vec3 vec3d = new Vec3(center.x, y, center.z);
         if (canRaycastHit(player, pos2, vec3d, boxesOutlineValue)) {
            return vec3d;
         }

         if (canRaycastHit(player, pos2, center, boxesOutlineValue)) {
            return center;
         }
      }

      return null;
   }

   public boolean consumeDrillFallbackFlag() {
      boolean blockPosFlag = this.usedDrillFallback;
      this.usedDrillFallback = false;
      return blockPosFlag;
   }

   public void invalidateAimPoint(BlockPos pos2) {
      this.outlineAimBlocks.add(pos2.immutable());
      if (pos2.equals(this.currentTarget)) {
         this.targetAimPoint = null;
      }

      if (pos2.equals(this.previewTarget)) {
         this.previewAimPoint = null;
      }
   }

   private static double getBoxWeight(AABB box) {
      return box.getXsize() * box.getZsize() + box.getYsize() * Math.max(box.getXsize(), box.getZsize());
   }

   public boolean canReachBlock(BlockPos pos2, double minecraftClientValue) {
      LocalPlayer player = this.minecraftClient.player;
      return player != null && this.resolveAimPoint(player, pos2, minecraftClientValue) != null;
   }

   public boolean aimAndSelectTool(BlockPos pos2, double immutableMinecraftValue, boolean immutableMinecraftFlag) {
      LocalPlayer player = this.minecraftClient.player;
      ClientLevel world = this.minecraftClient.level;
      if (player != null && world != null && this.minecraftClient.gameMode != null) {
         BlockState blockState = world.getBlockState(pos2);
         if (blockState.isAir()) {
            this.clearTargetAndCancelBreaking();
            return false;
         } else {
            boolean allowsFlag = immutableMinecraftFlag && this.findDrillSlot(player) >= 0;
            if (this.breakGuard != null && !this.breakGuard.allows(pos2, allowsFlag)) {
               if (this.currentTarget != null) {
                  this.clearTargetAndCancelBreaking();
               }

               return false;
            } else {
               Vec3 vec3d = this.resolveAimPoint(player, pos2, immutableMinecraftValue);
               if (vec3d == null) {
                  if (!pos2.equals(this.currentTarget)) {
                     this.clearTargetAndCancelBreaking();
                  }

                  return false;
               } else {
                  if (!pos2.equals(this.currentTarget)) {
                     this.minecraftClient.gameMode.stopDestroyBlock();
                     this.currentTarget = pos2.immutable();
                  }

                  this.targetAimPoint = vec3d;
                  this.selectToolSlot(player, blockState, immutableMinecraftFlag);
                  if (!this.isCrosshairStillOn(pos2)) {
                     this.yawClamp.rotateTowardPoint(player, vec3d, 32.0F);
                  }

                  return true;
               }
            }
         }
      } else {
         return false;
      }
   }

   private static Direction[] sortDirectionsToward(Vec3 vec, Vec3 vec2) {
      Direction[] clone = (Direction[])Direction.values().clone();
      double[] doubles = new double[clone.length];

      for (int i = 0; i < clone.length; i++) {
         doubles[i] = clone[i].getStepX() * (vec.x - vec2.x)
            + clone[i].getStepY() * (vec.y - vec2.y)
            + clone[i].getStepZ() * (vec.z - vec2.z);
      }

      for (int j = 1; j < clone.length; j++) {
         Direction direction = clone[j];
         double offsetLimit = doubles[j];

         int index;
         for (index = j - 1; index >= 0 && doubles[index] < offsetLimit; index--) {
            clone[index + 1] = clone[index];
            doubles[index + 1] = doubles[index];
         }

         clone[index + 1] = direction;
         doubles[index + 1] = offsetLimit;
      }

      return clone;
   }

   public BlockPos getCurrentTarget() {
      return this.currentTarget;
   }

   public void clearTargetAndCancelBreaking() {
      this.currentTarget = null;
      this.targetAimPoint = null;
      this.previewTarget = null;
      this.previewAimPoint = null;
      if (this.minecraftClient.gameMode != null) {
         this.minecraftClient.gameMode.stopDestroyBlock();
      }
   }

   private static boolean canRaycastHit(LocalPlayer player, BlockPos pos2, Vec3 vec, double posRaycastFactor) {
      Vec3 eyePos = player.getEyePosition();
      if (eyePos.distanceToSqr(vec) > posRaycastFactor * posRaycastFactor) {
         return false;
      } else {
         BlockHitResult raycast = player.level().clip(new ClipContext(eyePos, vec, Block.OUTLINE, Fluid.NONE, player));
         return raycast.getType() == Type.BLOCK && raycast.getBlockPos().equals(pos2);
      }
   }

   public BlockAimController(Minecraft minecraftClient, Drill drill) {
      this.lastEyeX = Double.NaN;
      this.outlineAimBlocks = new HashSet<>();
      this.minecraftClient = minecraftClient;
      this.drill = drill;
   }

   public void clearTarget() {
      this.currentTarget = null;
      this.targetAimPoint = null;
   }

   private boolean isCrosshairStillOn(BlockPos pos2) {
      LocalPlayer player = this.minecraftClient.player;
      if (player == null) {
         return false;
      } else {
         Vec3 eyePos = player.getEyePosition();
         boolean naN = Double.isNaN(this.lastEyeX);
         double deltaX = eyePos.x - this.lastEyeX;
         double deltaY = eyePos.y - this.lastEyeY;
         double deltaZ = eyePos.z - this.lastEyeZ;
         this.lastEyeX = eyePos.x;
         this.lastEyeY = eyePos.y;
         this.lastEyeZ = eyePos.z;
         return !naN && !(deltaX * deltaX + deltaY * deltaY + deltaZ * deltaZ > 1.0E-4)
            ? this.minecraftClient.hitResult instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK && blockHitResult.getBlockPos().equals(pos2)
            : false;
      }
   }

   private void selectToolSlot(LocalPlayer player, BlockState blockState, boolean selectedSlotFlag) {
      Inventory inventory = player.getInventory();
      int drillText = this.findDrillSlot(player);
      if (drillText < 0) {
         selectFastestHotbarSlot(player, blockState);
      } else if (selectedSlotFlag) {
         if (inventory.getSelectedSlot() != drillText) {
            inventory.setSelectedSlot(drillText);
         }
      } else {
         int selectedSlot = -1;
         float selectedSlotValue = -1.0F;

         for (int i = 0; i < 9; i++) {
            if (i != drillText) {
               ItemStack stack = inventory.getItem(i);
               if (!stack.isEmpty() && stack.isCorrectToolForDrops(blockState)) {
                  float miningSpeedMultiplier = stack.getDestroySpeed(blockState);
                  if (miningSpeedMultiplier > selectedSlotValue) {
                     selectedSlotValue = miningSpeedMultiplier;
                     selectedSlot = i;
                  }
               }
            }
         }

         if (selectedSlot < 0) {
            if (inventory.getItem(drillText).isCorrectToolForDrops(blockState)) {
               selectedSlot = drillText;
               this.usedDrillFallback = true;
            } else {
               for (int j = 0; j < 9; j++) {
                  if (j != drillText) {
                     ItemStack stack2 = inventory.getItem(j);
                     float selectedSlotLimit = stack2.isEmpty() ? 1.0F : stack2.getDestroySpeed(blockState);
                     if (selectedSlotLimit > selectedSlotValue) {
                        selectedSlotValue = selectedSlotLimit;
                        selectedSlot = j;
                     }
                  }
               }
            }
         }

         if (selectedSlot >= 0 && selectedSlot != inventory.getSelectedSlot()) {
            inventory.setSelectedSlot(selectedSlot);
         }
      }
   }

   public void clearOutlineAimBlocks() {
      this.outlineAimBlocks.clear();
   }

   public boolean aimAtBlock(BlockPos pos2, double vecImmutableValue) {
      LocalPlayer player = this.minecraftClient.player;
      ClientLevel world = this.minecraftClient.level;
      if (player == null || world == null) {
         return false;
      } else if (world.getBlockState(pos2).isAir()) {
         return false;
      } else {
         Vec3 vec3d = pos2.equals(this.previewTarget) && this.previewAimPoint != null && canRaycastHit(player, pos2, this.previewAimPoint, vecImmutableValue)
            ? this.previewAimPoint
            : this.findAimPoint(player, pos2, vecImmutableValue);
         if (vec3d == null) {
            return false;
         } else {
            this.previewTarget = pos2.immutable();
            this.previewAimPoint = vec3d;
            if (!this.isCrosshairStillOn(pos2)) {
               this.yawClamp.rotateTowardPoint(player, vec3d, 32.0F);
            }

            return true;
         }
      }
   }

   public void setBreakGuard(BlockAimController.DigGuard handler) {
      this.breakGuard = handler;
   }

   public interface DigGuard {
      boolean allows(BlockPos pos, boolean allowsFlag);
   }
}

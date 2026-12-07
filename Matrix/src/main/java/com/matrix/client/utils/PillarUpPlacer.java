package com.matrix.client.utils;

import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.SmoothAimRotator;
import com.matrix.client.utils.ScriptedMovementInput;

public final class PillarUpPlacer {
   private PillarUpPlacer.Phase phase;
   private BlockPos pillarStartPos;
   private BlockPos placedBlockPos;
   private final Minecraft minecraftClient;
   private final LinkedHashSet<BlockPos> recentPlacedPositions;
   private final SmoothAimRotator aimRotator = new SmoothAimRotator();
   private int successfulRiseCount;
   private final ScriptedMovementInput movementInput;
   private int placeCooldownTicks;
   private int failedSettleCount;

   public boolean tryPlaceBlockAt(Level world, BlockPos pos2) {
      if (world != null && pos2 != null && this.minecraftClient.gameMode != null && this.minecraftClient.player != null) {
         LocalPlayer player = this.minecraftClient.player;
         HitResult crosshairTarget = this.minecraftClient.hitResult;
         if (crosshairTarget instanceof BlockHitResult blockHitResult && crosshairTarget.getType() == Type.BLOCK && blockHitResult.getBlockPos().relative(blockHitResult.getDirection()).equals(pos2)) {
            InteractionResult interactBlock = this.minecraftClient.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, blockHitResult);
            if (interactBlock.consumesAction()) {
               player.swing(InteractionHand.MAIN_HAND);
            }

            this.movementInput.sneakHoldTicks = 4;
            this.recordPlacedPosition(pos2);
            return true;
         } else {
            Vec3 offsetBlock = findPlacementAimPoint(world, player, pos2);
            if (offsetBlock != null) {
               this.aimRotator.rotateTowardPoint(player, offsetBlock, 32.0F);
            }

            return false;
         }
      } else {
         return false;
      }
   }

   public void clearRecentPlacements() {
      this.recentPlacedPositions.clear();
   }

   private static Vec3 findPlacementAimPoint(Level world, LocalPlayer player, BlockPos pos2) {
      Vec3 eyePos = player.getEyePosition();
      Vec3 offsetBlock = null;
      double offsetBlockValue = 20.25;

      for (Direction direction : Direction.values()) {
         BlockPos offset = pos2.relative(direction);
         BlockState blockState = world.getBlockState(offset);
         if (!blockState.isAir() && blockState.getFluidState().isEmpty() && blockState.isSolidRender()) {
            Direction opposite = direction.getOpposite();
            double x = offset.getX() + 0.5 + opposite.getStepX() * 0.5;
            double z = offset.getZ() + 0.5 + opposite.getStepZ() * 0.5;
            double y = opposite.getAxis() == Axis.Y ? offset.getY() + 0.5 + opposite.getStepY() * 0.5 : offset.getY() + 0.5;
            Vec3 vec3d = new Vec3(x, y, z);
            double squaredDistanceTo = eyePos.distanceToSqr(vec3d);
            if (!(squaredDistanceTo > offsetBlockValue)) {
               BlockHitResult raycast = world.clip(new ClipContext(eyePos, vec3d, Block.COLLIDER, Fluid.NONE, player));
               if (raycast != null && raycast.getType() == Type.BLOCK) {
                  boolean equals = raycast.getBlockPos().equals(offset);
                  boolean equals2 = raycast.getBlockPos().relative(raycast.getDirection()).equals(pos2);
                  if (!equals && !equals2) {
                     continue;
                  }
               }

               offsetBlockValue = squaredDistanceTo;
               offsetBlock = vec3d;
            }
         }
      }

      return offsetBlock;
   }

   public PillarUpPlacer(Minecraft minecraftClient, ScriptedMovementInput stateFluidInput) {
      this.recentPlacedPositions = new LinkedHashSet<>();
      this.phase = PillarUpPlacer.Phase.READY;
      this.minecraftClient = minecraftClient;
      this.movementInput = stateFluidInput;
   }

   public static int findOpaqueBlockHotbarSlot(LocalPlayer player) {
      Inventory inventory = player.getInventory();

      for (int i = 0; i < 9; i++) {
         ItemStack stack = inventory.getItem(i);
         if (!stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock().defaultBlockState().isSolidRender()) {
            return i;
         }
      }

      return -1;
   }

   private static boolean isStandingAboveBlock(LocalPlayer player, BlockPos pos) {
      return player.getBoundingBox().minY >= pos.getY() + 1.0 - 0.02;
   }

   public void recordPlacedPosition(BlockPos pos2) {
      BlockPos immutable = pos2.immutable();
      this.recentPlacedPositions.remove(immutable);
      this.recentPlacedPositions.add(immutable);

      while (this.recentPlacedPositions.size() > 64) {
         Iterator iterator = this.recentPlacedPositions.iterator();
         iterator.next();
         iterator.remove();
      }
   }

   public int getSuccessfulRiseCount() {
      return this.successfulRiseCount;
   }

   public static boolean hasOpaqueBlockInHotbar(LocalPlayer player) {
      return player != null && findOpaqueBlockHotbarSlot(player) >= 0;
   }

   public boolean selectBlockAndPlaceAt(LocalPlayer player, BlockPos pos2, double selectedSlotValue) {
      ClientLevel world = this.minecraftClient.level;
      if (world == null || this.minecraftClient.gameMode == null) {
         return false;
      } else if (!world.getBlockState(pos2).canBeReplaced()) {
         return false;
      } else {
         int opaqueCube = findOpaqueBlockHotbarSlot(player);
         if (opaqueCube < 0) {
            return false;
         } else {
            Inventory inventory = player.getInventory();
            if (inventory.getSelectedSlot() != opaqueCube) {
               inventory.setSelectedSlot(opaqueCube);
            }

            if (this.placeCooldownTicks > 0) {
               this.placeCooldownTicks--;
               return true;
            } else if (this.tryPlaceBlockAt(world, pos2)) {
               this.placeCooldownTicks = 2;
               return true;
            } else {
               return false;
            }
         }
      }
   }

   public void resetRiseState() {
      this.phase = PillarUpPlacer.Phase.READY;
      this.pillarStartPos = null;
      this.placeCooldownTicks = 0;
      this.successfulRiseCount = 0;
      this.placedBlockPos = null;
      this.failedSettleCount = 0;
   }

   public boolean tickPillarRise(LocalPlayer player, boolean[] risingPlacedFlags) {
      ClientLevel world = this.minecraftClient.level;
      if (world != null && this.minecraftClient.gameMode != null) {
         int opaqueCube = findOpaqueBlockHotbarSlot(player);
         if (opaqueCube < 0) {
            return false;
         } else if (this.failedSettleCount >= 3) {
            this.failedSettleCount = 0;
            return false;
         } else {
            Inventory inventory = player.getInventory();
            if (inventory.getSelectedSlot() != opaqueCube) {
               inventory.setSelectedSlot(opaqueCube);
            }

            if (this.placeCooldownTicks > 0) {
               this.placeCooldownTicks--;
            }

            switch (this.phase) {
               case READY:
                  pitchPlayerDown(player);
                  if (player.onGround() && this.placeCooldownTicks == 0 && player.getXRot() >= 85.0F) {
                     this.pillarStartPos = player.blockPosition();
                     risingPlacedFlags[0] = true;
                     this.phase = PillarUpPlacer.Phase.RISING;
                  }
                  break;
               case RISING:
                  if (this.pillarStartPos == null) {
                     this.phase = PillarUpPlacer.Phase.READY;
                  } else {
                     BlockPos blockPos = new BlockPos(player.getBlockX(), this.pillarStartPos.getY(), player.getBlockZ());
                     pitchPlayerDown(player);
                     if (!world.getBlockState(blockPos).isAir()) {
                        this.phase = PillarUpPlacer.Phase.PLACED;
                        this.successfulRiseCount = 0;
                        this.placedBlockPos = blockPos.immutable();
                     } else if (player.onGround()) {
                        this.successfulRiseCount++;
                        this.phase = PillarUpPlacer.Phase.READY;
                        this.placeCooldownTicks = 5;
                     } else if (this.placeCooldownTicks == 0 && isStandingAboveBlock(player, blockPos) && this.tryPlaceBlockAt(world, blockPos)) {
                        this.placeCooldownTicks = 4;
                     }
                  }
                  break;
               case PLACED:
                  if (player.onGround()) {
                     this.phase = PillarUpPlacer.Phase.SETTLE;
                     this.placeCooldownTicks = 5;
                  }
                  break;
               case SETTLE:
                  if (this.placeCooldownTicks == 0) {
                     this.failedSettleCount = this.placedBlockPos != null && world.getBlockState(this.placedBlockPos).isAir() ? this.failedSettleCount + 1 : 0;
                     this.placedBlockPos = null;
                     this.phase = PillarUpPlacer.Phase.READY;
                     this.pillarStartPos = null;
                  }
            }

            return true;
         }
      } else {
         return false;
      }
   }

   private static void pitchPlayerDown(LocalPlayer player) {
      player.setXRot(Math.min(90.0F, player.getXRot() + 45.0F));
   }

   public Set<BlockPos> getRecentPlacedPositions() {
      return this.recentPlacedPositions;
   }

   private static enum Phase {
      READY,
      RISING,
      PLACED,
      SETTLE;
   }
}

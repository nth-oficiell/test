package com.matrix.client.categories.combat;

import com.matrix.client.utils.FrameSnapshot;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.arrow.AbstractArrow;
import net.minecraft.world.entity.projectile.arrow.ThrownTrident;
import net.minecraft.world.entity.vehicle.minecart.MinecartTNT;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class AutoCart extends Module {
   private final Set<Integer> handledProjectileIds = new HashSet<>();
   private long nextPlaceAllowedMs;

   private BlockPos predictProjectileLandingPos(AbstractArrow persistentProjectileEntity) {
      Vec3 entityPos = persistentProjectileEntity.position();
      Vec3 velocity = persistentProjectileEntity.getDeltaMovement();

      for (int i = 1; i <= 80; i++) {
         Vec3 vec3d = entityPos;
         entityPos = entityPos.add(velocity);
         velocity = this.applyProjectileDrag(vec3d, velocity);
         BlockHitResult raycastCollider = this.raycastColliderBetween(vec3d, entityPos, persistentProjectileEntity);
         if (raycastCollider.getType() != Type.MISS) {
            return this.resolvePlacementPos(raycastCollider);
         }

         if (entityPos.y < mc.level.getMinY() - 2) {
            break;
         }
      }

      return null;
   }

   @Override
   protected void onEnable() {
      this.handledProjectileIds.clear();
      this.nextPlaceAllowedMs = 0L;
   }

   public AutoCart() {
      super("AutoCart", IconsPngType.COMBAT);
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null && mc.gameMode != null) {
         var hashSet = new HashSet();

         for (Entity entity : FrameSnapshot.entities()) {
            if (entity instanceof AbstractArrow persistentProjectileEntity && !(persistentProjectileEntity instanceof ThrownTrident) && persistentProjectileEntity.getOwner() == mc.player) {
               int id = persistentProjectileEntity.getId();
               hashSet.add(id);
               if (!this.handledProjectileIds.contains(id) && this.hasRailAndTntMinecart() && this.isProjectileFlying(persistentProjectileEntity)) {
                  BlockPos bottomVelocity = this.predictProjectileLandingPos(persistentProjectileEntity);
                  if (bottomVelocity != null) {
                     if (mc.player.distanceToSqr(Vec3.atCenterOf(bottomVelocity)) > 25.0) {
                        this.handledProjectileIds.add(id);
                     } else if (this.tryPlaceRailAndCart(bottomVelocity) || persistentProjectileEntity.onGround()) {
                        this.handledProjectileIds.add(id);
                     }
                  }
               }
            }
         }

         this.handledProjectileIds.retainAll(hashSet);
      }
   }

   @Override
   protected void onDisable() {
      this.handledProjectileIds.clear();
      this.nextPlaceAllowedMs = 0L;
   }

   private void moveTntMinecartToHotbar(int minecartTntLimit) {
      if (minecartTntLimit >= 0 && minecartTntLimit <= 8) {
         if (!mc.player.getInventory().getItem(minecartTntLimit).is(Items.TNT_MINECART)) {
            int inventoryStack = this.findItemSlot(Items.TNT_MINECART, 9, 36);
            if (inventoryStack != -1) {
               mc.gameMode
                  .handleContainerInput(mc.player.containerMenu.containerId, inventoryStack, minecartTntLimit, ContainerInput.SWAP, mc.player);
            }
         }
      }
   }

   private boolean hasTntMinecartAt(BlockPos pos) {
      AABB expand = new AABB(pos).inflate(0.2, 1.0, 0.2);

      for (Entity entity : mc.level.getEntities(null, expand)) {
         if (entity instanceof MinecartTNT) {
            return true;
         }
      }

      return false;
   }

   private BlockPos resolvePlacementPos(BlockHitResult blockHitResult) {
      BlockPos blockPos = blockHitResult.getBlockPos();
      if (this.isRailAt(blockPos)) {
         return blockPos;
      } else {
         BlockPos pos2 = blockHitResult.getDirection() == Direction.UP ? blockPos.above() : blockPos;
         if (this.isValidRailSpot(pos2)) {
            return pos2;
         } else {
            BlockPos blockAbovePos = blockPos.above();
            if (this.isValidRailSpot(blockAbovePos)) {
               return blockAbovePos;
            } else {
               BlockPos down = blockPos.below();
               return this.isValidRailSpot(down) ? down : null;
            }
         }
      }
   }

   private int findItemSlot(Item item2, int inventoryStackValue, int inventoryStackLimit) {
      for (int i = inventoryStackValue; i < inventoryStackLimit; i++) {
         if (mc.player.getInventory().getItem(i).is(item2)) {
            return i;
         }
      }

      return -1;
   }

   private boolean isValidRailSpot(BlockPos pos2) {
      if (this.isRailAt(pos2)) {
         return true;
      } else {
         BlockState blockState = mc.level.getBlockState(pos2);
         if (!this.isReplaceableVegetation(blockState)) {
            return false;
         } else {
            BlockPos down = pos2.below();
            return mc.level.getBlockState(down).isFaceSturdy(mc.level, down, Direction.UP);
         }
      }
   }

   private boolean tryPlaceRailAndCart(BlockPos pos) {
      int selectedSlotValue = this.findHotbarSlot(Items.RAIL);
      int hotbarSlot = this.findHotbarSlot(Items.TNT_MINECART);
      if (selectedSlotValue != -1 && hotbarSlot != -1) {
         int selectedSlot = mc.player.getInventory().getSelectedSlot();

         boolean selectedSlot2;
         try {
            if (this.isRailAt(pos) || this.placeRail(pos, selectedSlotValue)) {
               if (this.hasTntMinecartAt(pos)) {
                  return true;
               }

               if (System.currentTimeMillis() >= this.nextPlaceAllowedMs) {
                  if (this.placeTntMinecart(pos, hotbarSlot)) {
                     this.nextPlaceAllowedMs = System.currentTimeMillis() + 100L;
                     this.moveTntMinecartToHotbar(hotbarSlot);
                  }

                  return this.hasTntMinecartAt(pos);
               }

               return false;
            }

            selectedSlot2 = false;
         } finally {
            mc.player.getInventory().setSelectedSlot(selectedSlot);
         }

         return selectedSlot2;
      } else {
         return false;
      }
   }

   private int findHotbarSlot(Item item2) {
      return this.findItemSlot(item2, 0, 9);
   }

   private boolean isProjectileFlying(AbstractArrow persistentProjectileEntity) {
      return !persistentProjectileEntity.onGround() && persistentProjectileEntity.getDeltaMovement().lengthSqr() > 1.0E-4;
   }

   private boolean hasRailAndTntMinecart() {
      return this.findHotbarSlot(Items.RAIL) != -1 && this.findHotbarSlot(Items.TNT_MINECART) != -1;
   }

   private boolean placeTntMinecart(BlockPos pos, int selectedSlot) {
      mc.player.getInventory().setSelectedSlot(selectedSlot);
      BlockHitResult blockHitResult = new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY() + 0.15, pos.getZ() + 0.5), Direction.UP, pos, false);
      InteractionResult interactBlock = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, blockHitResult);
      if (interactBlock.consumesAction()) {
         mc.player.swing(InteractionHand.MAIN_HAND);
         return true;
      } else {
         return false;
      }
   }

   private BlockHitResult raycastColliderBetween(Vec3 vec, Vec3 vec2, Entity entity) {
      return mc.level.clip(new ClipContext(vec, vec2, Block.COLLIDER, Fluid.NONE, entity));
   }

   private Vec3 applyProjectileDrag(Vec3 vec, Vec3 vec2) {
      FluidState fluidState = mc.level.getBlockState(BlockPos.containing(vec)).getFluidState();
      double flooredValue = fluidState.is(FluidTags.WATER) ? 0.6 : 0.99;
      return vec2.scale(flooredValue).add(0.0, -0.05, 0.0);
   }

   private boolean placeRail(BlockPos pos, int selectedSlot) {
      mc.player.getInventory().setSelectedSlot(selectedSlot);
      BlockPos down = pos.below();
      BlockHitResult blockHitResult = new BlockHitResult(new Vec3(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5), Direction.UP, down, false);
      InteractionResult interactBlock = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, blockHitResult);
      if (interactBlock.consumesAction()) {
         mc.player.swing(InteractionHand.MAIN_HAND);
         return true;
      } else {
         return this.isRailAt(pos);
      }
   }

   private boolean isReplaceableVegetation(BlockState blockState) {
      if (blockState.canBeReplaced()) {
         return true;
      } else if (blockState.is(BlockTags.SNOW)) {
         return true;
      } else {
         return blockState.is(BlockTags.SWORD_EFFICIENT)
            ? true
            : blockState.is(Blocks.SHORT_GRASS)
               || blockState.is(Blocks.TALL_GRASS)
               || blockState.is(Blocks.FERN)
               || blockState.is(Blocks.LARGE_FERN)
               || blockState.is(Blocks.DEAD_BUSH)
               || blockState.is(Blocks.VINE)
               || blockState.is(Blocks.SNOW);
      }
   }

   private boolean isRailAt(BlockPos pos2) {
      return mc.level.getBlockState(pos2).is(BlockTags.RAILS);
   }
}

package com.matrix.client.utils;

import com.matrix.client.inventory.InventoryStackUtilsHandle;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.HotbarSlotUtils;
import com.matrix.client.utils.AnchorBreaker;
import com.matrix.client.utils.HunterBody;
import com.matrix.client.utils.DigMover;
import com.matrix.client.utils.StashPlan;

public final class EnderStash {
   private long lastInteractTick;
   public static final Set<Block> FILLER_BLOCKS = Set.of(
      Blocks.COBBLESTONE,
      Blocks.COBBLED_DEEPSLATE,
      Blocks.DIRT,
      Blocks.STONE,
      Blocks.TUFF,
      Blocks.ANDESITE,
      Blocks.DIORITE,
      Blocks.GRANITE,
      Blocks.GRAVEL,
      Blocks.DEEPSLATE,
      Blocks.NETHERRACK,
      Blocks.SAND,
      Blocks.GRASS_BLOCK
   );
   private final AnchorBreaker anchorBreaker;
   private boolean protectedAreaDetected;
   private boolean chestScreenOpen;
   private int enderChestCountBefore;
   private final HunterBody hunterBody;
   private long pickupStartTick;
   private String failureReason;
   private boolean openingChest;
   private int anchorsInInventory;
   private int syncId;
   private long currentTick;
   private final Minecraft client = Minecraft.getInstance();
   private final Object inventoryAccess;
   private long stepStartTick;
   private BlockPos chestPos;
   private final DigMover digMover;
   private String completionNote;
   private int placeAttempts;
   private int step;
   private int anchorsStoredCount;

   private BlockPos findChestPlacementSpot() {
      BlockPos floored = this.hunterBody.getFeetBlock();
      BlockPos add = null;
      double enderStashLimit = Double.MAX_VALUE;

      for (int i = -2; i <= 2; i++) {
         for (int j = -2; j <= 2; j++) {
            for (int k = -1; k <= 1; k++) {
               BlockPos pos = floored.offset(i, k, j);
               if (this.isValidChestSpot(pos)) {
                  double enderStashLimit2 = this.client.player.getEyePosition().distanceTo(Vec3.atCenterOf(pos)) + Math.abs(k) * 0.5;
                  if (!(enderStashLimit2 < 1.4) && !(enderStashLimit2 > 3.4) && enderStashLimit2 < enderStashLimit) {
                     enderStashLimit = enderStashLimit2;
                     add = pos;
                  }
               }
            }
         }
      }

      return add;
   }

   public String getFailureReason() {
      return this.failureReason;
   }

   private void openChest(BlockPos pos2) {
      LocalPlayer player = this.client.player;
      if (player.getEyePosition().distanceTo(Vec3.atCenterOf(pos2)) > 4.0) {
         this.digMover
            .moveAlongPath(
               this.currentTick,
               "open" + pos2.asLong(),
               posx -> Vec3.atCenterOf(posx.above()).distanceToSqr(Vec3.atCenterOf(pos2)) <= 10.240000000000002 && !posx.equals(pos2),
               pos2,
               pos2,
               false
            );
      } else {
         Vec3 eyePos = this.hunterBody.getVisibleAimPoint(pos2, 4.0);
         if (eyePos != null) {
            this.hunterBody.aimAt(eyePos, 1);
            if (!player.isShiftKeyDown() && this.hunterBody.isLookingToward(eyePos, 6.0F) && this.currentTick - this.lastInteractTick >= 6L) {
               BlockHitResult missed = this.hunterBody.raycastForward(4.0);
               if (missed.getType() == Type.BLOCK && missed.getBlockPos().equals(pos2)) {
                  if (this.client.level.getBlockState(pos2).is(Blocks.ENDER_CHEST)) {
                     this.lastInteractTick = this.currentTick;
                     this.openingChest = true;
                     this.client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, missed);
                     player.swing(InteractionHand.MAIN_HAND);
                  }
               }
            }
         }
      }
   }

   public static boolean hasChestAndSilkPickaxe(LocalPlayer player, AnchorBreaker anchorBreaker) {
      Inventory inventory = player.getInventory();
      boolean inventoryEnderFlag = false;
      boolean inventoryEnderFlag2 = false;

      for (int i = 0; i <= 35; i++) {
         ItemStack stack = inventory.getItem(i);
         if (stack.is(Items.ENDER_CHEST)) {
            inventoryEnderFlag = true;
         }

         if (anchorBreaker.isSilkTouchPickaxeUsable(stack)) {
            inventoryEnderFlag2 = true;
         }
      }

      return inventoryEnderFlag && inventoryEnderFlag2;
   }

   public boolean tryDropFillerBlock() {
      LocalPlayer player = this.client.player;
      if (player != null && player.containerMenu == player.inventoryMenu && !ExtUtils.isAction()) {
         Inventory inventory = player.getInventory();

         for (int i = 0; i <= 35; i++) {
            if (isFillerBlock(inventory.getItem(i))) {
               if (!InventoryStackUtilsHandle.canFlagForObject(this.inventoryAccess)) {
                  return false;
               }

               int screenValue = i;
               ExtUtils.handleExt(
                  () -> {
                     LocalPlayer var2x = this.client.player;
                     if (var2x != null && this.client.gameMode != null && var2x.containerMenu == var2x.inventoryMenu) {
                        if (isFillerBlock(var2x.getInventory().getItem(screenValue))) {
                           this.client
                              .gameMode
                              .handleContainerInput(var2x.inventoryMenu.containerId, HotbarSlotUtils.toScreenSlot(screenValue), 1, ContainerInput.THROW, var2x);
                        }
                     }
                  },
                  true
               );
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   private boolean isValidChestSpot(BlockPos pos) {
      BlockState blockState = this.client.level.getBlockState(pos);
      BlockState blockState2 = this.client.level.getBlockState(pos.below());
      BlockState blockState3 = this.client.level.getBlockState(pos.above());
      if (!blockState.isAir()) {
         return false;
      } else if (blockState2.is(Blocks.RESPAWN_ANCHOR) || blockState2.hasBlockEntity() || blockState2.getCollisionShape(this.client.level, pos.below()).isEmpty()) {
         return false;
      } else if (!blockState2.isSolidRender()) {
         return false;
      } else if (!blockState3.getCollisionShape(this.client.level, pos.above()).isEmpty()) {
         return false;
      } else {
         AABB box = new AABB(pos);
         return !this.client.player.getBoundingBox().intersects(box) && !this.client.player.getBoundingBox().intersects(new AABB(pos.above()))
            ? this.client.level.getEntities(this.client.player, box.inflate(0.1)).isEmpty()
            : false;
      }
   }

   public EnderStash.StashStatus tick(long enderChestTime) {
      this.currentTick = enderChestTime;
      LocalPlayer player = this.client.player;
      if (player != null && this.client.level != null && this.client.gameMode != null) {
         if (this.currentTick - this.stepStartTick > 300L) {
            return this.fail("ender chest step " + this.step + " timed out");
         } else {
            if (this.protectedAreaDetected) {
               this.protectedAreaDetected = false;
               if (this.step <= 1) {
                  return this.fail("this area is protected");
               }
            }

            if (!player.onGround() && this.step != 1) {
               return EnderStash.StashStatus.RUNNING;
            } else {
               switch (this.step) {
                  case 0:
                     boolean enderChestFlag = this.chestPos != null && this.client.level.getBlockState(this.chestPos).is(Blocks.ENDER_CHEST);
                     boolean hasKit = enderChestFlag || hasChestAndSilkPickaxe(player, this.anchorBreaker);
                     if (!enderChestFlag && hasKit && this.chestPos == null) {
                        this.chestPos = this.findChestPlacementSpot();
                     }

                     switch (StashPlan.getKitPlacement(enderChestFlag, hasKit, this.chestPos != null)) {
                        case OPEN:
                           this.setStep(1);
                           return EnderStash.StashStatus.RUNNING;
                        case NO_KIT:
                           return this.fail("no ender chest or Silk Touch pickaxe");
                        case NO_SPOT:
                           return this.fail("no room to place the ender chest");
                        default:
                           if (!this.tryPlaceChest(this.chestPos) && this.currentTick - this.stepStartTick > 120L) {
                              this.chestPos = null;
                              if (++this.placeAttempts >= 3) {
                                 return this.fail("could not place the ender chest");
                              }

                              this.stepStartTick = this.currentTick;
                           }

                           return EnderStash.StashStatus.RUNNING;
                     }
                  case 1:
                     if (this.isContainerScreenOpen()) {
                        this.syncId = player.containerMenu.containerId;
                        this.chestScreenOpen = true;
                        this.setStep(2);
                        return EnderStash.StashStatus.RUNNING;
                     }

                     if (!this.client.level.getBlockState(this.chestPos).is(Blocks.ENDER_CHEST)) {
                        if (++this.placeAttempts >= 3) {
                           return this.fail("could not place the ender chest");
                        }

                        this.setStep(0);
                        this.chestPos = null;
                        return EnderStash.StashStatus.RUNNING;
                     }

                     this.openChest(this.chestPos);
                     break;
                  case 2:
                     if (!this.isContainerScreenOpen()) {
                        this.setStep(1);
                        return EnderStash.StashStatus.RUNNING;
                     }

                     AbstractContainerMenu currentScreenHandler = player.containerMenu;
                     int slotsSlot = findInventorySlotInContainer(currentScreenHandler, stack -> stack.is(Items.RESPAWN_ANCHOR));
                     if (slotsSlot >= 0 && findContainerSlot(currentScreenHandler, ItemStack::isEmpty) >= 0) {
                        if (this.currentTick - this.lastInteractTick >= 4L) {
                           this.lastInteractTick = this.currentTick;
                           this.client.gameMode.handleContainerInput(currentScreenHandler.containerId, slotsSlot, 0, ContainerInput.QUICK_MOVE, player);
                        }
                        break;
                     }

                     this.anchorsStoredCount = Math.max(0, this.anchorsInInventory - countItem(player, Items.RESPAWN_ANCHOR));
                     if (this.anchorsStoredCount == 0) {
                        this.completionNote = slotsSlot < 0 ? "no anchors to store" : "ender chest full";
                     }

                     this.setStep(3);
                     return EnderStash.StashStatus.RUNNING;
                  case 3:
                     if (this.isContainerScreenOpen()) {
                        player.closeContainer();
                        this.chestScreenOpen = false;
                        return EnderStash.StashStatus.RUNNING;
                     }

                     this.enderChestCountBefore = countItem(player, Items.ENDER_CHEST);
                     this.setStep(4);
                     break;
                  case 4:
                     if (!this.client.level.getBlockState(this.chestPos).is(Blocks.ENDER_CHEST)) {
                        this.setStep(5);
                        this.pickupStartTick = this.currentTick;
                        return EnderStash.StashStatus.RUNNING;
                     }

                     if (countEmptySlots(player) < 1 && !this.tryDropFillerBlock()) {
                        return this.fail("no room to pick the ender chest up");
                     }

                     if (player.getEyePosition().distanceTo(Vec3.atCenterOf(this.chestPos)) > 4.0) {
                        DigMover.PathMoveResult pathStep = this.digMover
                           .moveAlongPath(
                              this.currentTick,
                              "chest" + this.chestPos.asLong(),
                              pos -> Vec3.atCenterOf(pos.above()).distanceToSqr(Vec3.atCenterOf(this.chestPos)) <= 10.240000000000002 && !pos.equals(this.chestPos),
                              this.chestPos,
                              this.chestPos,
                              false
                           );
                        if (pathStep == DigMover.PathMoveResult.FAILED) {
                           return this.fail("cannot reach the ender chest");
                        }

                        return EnderStash.StashStatus.RUNNING;
                     }

                     AnchorBreaker.BreakStatus hunterBody = this.anchorBreaker.tickBreakTarget(this.chestPos, true);
                     if (hunterBody == AnchorBreaker.BreakStatus.NO_TOOL) {
                        return this.fail("no Silk Touch pickaxe");
                     }

                     if (hunterBody == AnchorBreaker.BreakStatus.WORKING) {
                        this.anchorBreaker.setBreakRequested(true);
                     }
                     break;
                  case 5:
                     if (countItem(player, Items.ENDER_CHEST) > this.enderChestCountBefore) {
                        return this.completionNote != null ? this.fail(this.completionNote) : this.finishSuccess();
                     }

                     ItemEntity entityEntities = findNearestItemEntity(player, 8.0, itemEntity -> itemEntity.getItem().is(Items.ENDER_CHEST));
                     if (entityEntities != null && this.currentTick - this.pickupStartTick < 200L) {
                        BlockPos blockPos = entityEntities.blockPosition();
                        DigMover.PathMoveResult moveAlongPath = this.digMover
                           .moveAlongPath(
                              this.currentTick,
                              "pick" + blockPos.asLong(),
                              pos2 -> pos2.getX() == blockPos.getX() && pos2.getZ() == blockPos.getZ() && Math.abs(pos2.getY() - blockPos.getY()) <= 1,
                              blockPos,
                              blockPos,
                              false
                           );
                        if (moveAlongPath == DigMover.PathMoveResult.ARRIVED) {
                           this.hunterBody.moveTowardPoint(entityEntities.position(), false);
                        }

                        return EnderStash.StashStatus.RUNNING;
                     }

                     if (this.currentTick - this.pickupStartTick > 60L) {
                        return this.fail("lost the ender chest");
                     }
                     break;
                  default:
                     return this.fail("bad step");
               }

               return EnderStash.StashStatus.RUNNING;
            }
         }
      } else {
         return this.fail("not in game");
      }
   }

   public void start(long enderChestTime) {
      this.step = 0;
      this.currentTick = enderChestTime;
      this.stepStartTick = enderChestTime;
      this.chestPos = null;
      this.syncId = -1;
      this.enderChestCountBefore = -1;
      this.pickupStartTick = -1L;
      this.placeAttempts = 0;
      this.failureReason = "";
      this.chestScreenOpen = false;
      this.openingChest = false;
      this.anchorsInInventory = this.client.player == null ? 0 : countItem(this.client.player, Items.RESPAWN_ANCHOR);
      this.anchorsStoredCount = 0;
      this.completionNote = null;
      this.protectedAreaDetected = false;
   }

   public void cleanup() {
      if (this.shouldCloseChestScreen() && this.client.player != null) {
         this.client.player.closeContainer();
      }

      this.chestScreenOpen = false;
      this.openingChest = false;
      InventoryStackUtilsHandle.handle(this.inventoryAccess);
   }

   private void swapItemToHotbar(Predicate<ItemStack> predicate) {
      LocalPlayer player = this.client.player;
      if (!ExtUtils.isAction() && player.containerMenu == player.inventoryMenu) {
         Inventory inventory = player.getInventory();

         for (int i = 9; i <= 35; i++) {
            if (predicate.test(inventory.getItem(i))) {
               if (!InventoryStackUtilsHandle.canFlagForObject(this.inventoryAccess)) {
                  return;
               }

               int screenValue = i;
               int stackPickaxes = AnchorBreaker.findFreeHotbarSlot(inventory);
               ExtUtils.handleExt(
                  () -> {
                     LocalPlayer var4x = this.client.player;
                     if (var4x != null && this.client.gameMode != null && var4x.containerMenu == var4x.inventoryMenu) {
                        if (predicate.test(var4x.getInventory().getItem(screenValue))) {
                           this.client
                              .gameMode
                              .handleContainerInput(
                                 var4x.inventoryMenu.containerId,
                                 HotbarSlotUtils.toScreenSlot(screenValue),
                                 HotbarSlotUtils.requireHotbarSlot(stackPickaxes),
                                 ContainerInput.SWAP,
                                 var4x
                              );
                        }
                     }
                  },
                  true
               );
               return;
            }
         }
      }
   }

   private EnderStash.StashStatus finishSuccess() {
      this.cleanup();
      return EnderStash.StashStatus.DONE;
   }

   private boolean tryPlaceChest(BlockPos pos2) {
      LocalPlayer player = this.client.player;
      int blockValue = -1;

      for (int i = 0; i < 9; i++) {
         if (player.getInventory().getItem(i).is(Items.ENDER_CHEST)) {
            blockValue = i;
         }
      }

      if (blockValue < 0) {
         this.swapItemToHotbar(stack -> stack.is(Items.ENDER_CHEST));
         return false;
      } else {
         this.hunterBody.pressKeys(32);
         BlockPos down = pos2.below();
         Vec3 add = Vec3.atCenterOf(down).add(0.0, 0.5, 0.0);
         this.hunterBody.aimAt(add, 1);
         if (player.getInventory().getSelectedSlot() != blockValue) {
            this.hunterBody.selectHotbarSlot(blockValue);
            return false;
         } else if (player.isShiftKeyDown()
            && this.hunterBody.isLookingToward(add, 5.0F)
            && this.hunterBody.isSlotSelectedAndSettled(blockValue)
            && this.currentTick - this.lastInteractTick >= 6L) {
            BlockHitResult missed = this.hunterBody.raycastForward(4.0);
            if (missed.getType() != Type.BLOCK || !missed.getBlockPos().equals(down) || missed.getDirection() != Direction.UP) {
               return false;
            } else if (this.client.level.getBlockState(missed.getBlockPos()).is(Blocks.RESPAWN_ANCHOR)) {
               return false;
            } else {
               this.lastInteractTick = this.currentTick;
               this.client.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, missed);
               player.swing(InteractionHand.MAIN_HAND);
               return this.client.level.getBlockState(pos2).is(Blocks.ENDER_CHEST);
            }
         } else {
            return false;
         }
      }
   }

   private EnderStash.StashStatus fail(String text) {
      this.failureReason = text;
      this.cleanup();
      return EnderStash.StashStatus.FAILED;
   }

   public boolean shouldCloseChestScreen() {
      return StashPlan.isStashAllowed(this.isContainerScreenOpen(), this.chestScreenOpen, this.openingChest, this.step);
   }

   private static int findContainerSlot(AbstractContainerMenu screenHandler, Predicate<ItemStack> predicate) {
      int slotStackLimit = screenHandler.slots.size() - 36;

      for (int i = 0; i < slotStackLimit; i++) {
         if (predicate.test(screenHandler.getSlot(i).getItem())) {
            return i;
         }
      }

      return -1;
   }

   public EnderStash(HunterBody hunterBody, AnchorBreaker anchorBreaker, DigMover digMover, Object object) {
      this.syncId = -1;
      this.enderChestCountBefore = -1;
      this.pickupStartTick = -1L;
      this.lastInteractTick = -2305843009213693952L;
      this.failureReason = "";
      this.hunterBody = hunterBody;
      this.anchorBreaker = anchorBreaker;
      this.digMover = digMover;
      this.inventoryAccess = object;
   }

   public void markProtectedArea() {
      this.protectedAreaDetected = true;
   }

   private void setStep(int protectedAreaValue) {
      this.step = protectedAreaValue;
      this.stepStartTick = this.currentTick;
   }

   public boolean isContainerScreenOpen() {
      LocalPlayer player = this.client.player;
      return player != null
         && this.client.screen instanceof AbstractContainerScreen
         && !(this.client.screen instanceof InventoryScreen)
         && player.containerMenu != null
         && player.containerMenu != player.inventoryMenu;
   }

   public int getAnchorsStoredCount() {
      return this.anchorsStoredCount;
   }

   public static ItemEntity findNearestItemEntity(LocalPlayer player, double entityEntitiesValue, Predicate<ItemEntity> predicate) {
      Vec3 entityPos = player.position();
      AABB box = new AABB(entityPos.x - entityEntitiesValue, entityPos.y - entityEntitiesValue, entityPos.z - entityEntitiesValue, entityPos.x + entityEntitiesValue, entityPos.y + entityEntitiesValue, entityPos.z + entityEntitiesValue);
      ItemEntity entityEntities = null;
      double entityEntitiesLimit = Double.MAX_VALUE;

      for (ItemEntity itemEntity : player.level().getEntitiesOfClass(ItemEntity.class, box, predicate)) {
         double squaredDistanceTo = itemEntity.distanceToSqr(player);
         if (squaredDistanceTo < entityEntitiesLimit) {
            entityEntitiesLimit = squaredDistanceTo;
            entityEntities = itemEntity;
         }
      }

      return entityEntities;
   }

   public static int countEmptySlots(LocalPlayer player) {
      int inventoryStack = 0;
      Inventory inventory = player.getInventory();

      for (int i = 0; i <= 35; i++) {
         if (inventory.getItem(i).isEmpty()) {
            inventoryStack++;
         }
      }

      return inventoryStack;
   }

   private static int findInventorySlotInContainer(AbstractContainerMenu screenHandler, Predicate<ItemStack> predicate) {
      int slotsSlotValue = screenHandler.slots.size() - 36;
      if (slotsSlotValue < 0) {
         return -1;
      } else {
         for (int i = screenHandler.slots.size() - 1; i >= slotsSlotValue; i--) {
            if (predicate.test(screenHandler.getSlot(i).getItem())) {
               return i;
            }
         }

         return -1;
      }
   }

   public static int countItem(LocalPlayer player, Item item2) {
      int stackHand = 0;
      Inventory inventory = player.getInventory();

      for (int i = 0; i <= 35; i++) {
         ItemStack stack = inventory.getItem(i);
         if (stack.is(item2)) {
            stackHand += stack.getCount();
         }
      }

      ItemStack offHandStack = player.getOffhandItem();
      if (offHandStack.is(item2)) {
         stackHand += offHandStack.getCount();
      }

      return stackHand;
   }

   public static boolean hasRoomForAnchor(LocalPlayer player) {
      Inventory inventory = player.getInventory();

      for (int i = 0; i <= 35; i++) {
         ItemStack stack = inventory.getItem(i);
         if (stack.isEmpty()) {
            return true;
         }

         if (stack.is(Items.RESPAWN_ANCHOR) && stack.getCount() < stack.getMaxStackSize()) {
            return true;
         }
      }

      return false;
   }

   public static boolean isFillerBlock(ItemStack stack) {
      return !stack.isEmpty() && stack.getItem() instanceof BlockItem blockItem && FILLER_BLOCKS.contains(blockItem.getBlock());
   }

   public static enum StashStatus {
      RUNNING,
      DONE,
      FAILED;
   }
}

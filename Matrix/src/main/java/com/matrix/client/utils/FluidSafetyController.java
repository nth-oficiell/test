package com.matrix.client.utils;

import com.matrix.client.world.StateBlockUtilsCenter;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.BlockStateUtilsFluid;
import com.matrix.client.utils.AreaMinerController;
import com.matrix.client.utils.MinerPathNavigator;

public final class FluidSafetyController {
   private final AreaMinerController water;
   private int updateTickCounter;
   private BlockStateUtilsFluid.Placement currentPlacement;
   private final Map<BlockPos, Integer> plugAttemptCounts;
   private final Set<Long> triedPlugFaceKeys;
   private int aimSettledTicks;
   private int placeCooldownTicks;
   private boolean inputLockActive;
   private BlockStateUtilsFluid.Target currentTarget;
   private static final String[] FOOD_NAME_FRAGMENTS = new String[]{
      "cooked_",
      "bread",
      "carrot",
      "potato",
      "apple",
      "berry",
      "berries",
      "melon",
      "pie",
      "stew",
      "soup",
      "cookie",
      "steak",
      "porkchop",
      "mutton",
      "chicken",
      "beef",
      "salmon",
      "cod"
   };
   private boolean hazardActive;
   private long lastLavaWarningMs;
   private int aimAttemptTicks;
   private boolean eatingActive;
   private final Map<BlockPos, Integer> skippedCellCooldowns = new HashMap<>();
   private final ArrayDeque<BlockPos> recentSafePositions;
   private final Minecraft minecraftClient;
   private int eatWaitTicks;

   static boolean hasInventoryStackMatching(LocalPlayer player, Predicate<ItemStack> predicate) {
      if (player == null) {
         return false;
      } else {
         Inventory inventory = player.getInventory();

         for (int i = 0; i < 36; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) {
               return true;
            }
         }

         return false;
      }
   }

   public boolean isInLavaOrDrowning(LocalPlayer player, Level world) {
      if (player != null && world != null) {
         BlockPos blockPos = player.blockPosition();
         return !player.isInLava() && !StateBlockUtilsCenter.canStateBlock(world, blockPos) && !StateBlockUtilsCenter.canStateBlock(world, blockPos.above())
            ? player.isUnderWater() && player.getAirSupply() < player.getMaxAirSupply() / 3
            : true;
      } else {
         return false;
      }
   }

   private BlockPos findNearestSafeStandPos(LocalPlayer player, Level world) {
      BlockPos blockPos = player.blockPosition();
      BlockPos dequeArray = null;
      double dequeArrayLimit = Double.MAX_VALUE;

      for (BlockPos pos : this.recentSafePositions) {
         int deltaY = pos.getY() - blockPos.getY();
         if (deltaY <= 2 && deltaY >= -3) {
            double horizontalDistanceSq = MinerPathNavigator.horizontalDistanceSq(player, pos);
            if (!(horizontalDistanceSq > 64.0) && isSafeStandPos(world, pos)) {
               double dequeArrayValue = horizontalDistanceSq + Math.abs(deltaY) * 2.0 + countSolidNeighbors(world, pos) * 6.0;
               if (dequeArrayValue < dequeArrayLimit) {
                  dequeArrayLimit = dequeArrayValue;
                  dequeArray = pos;
               }
            }
         }
      }

      if (dequeArray != null) {
         return dequeArray;
      } else {
         for (int i = 1; i <= 3; i++) {
            for (int j = -i; j <= i; j++) {
               for (int k = -i; k <= i; k++) {
                  if (Math.max(Math.abs(j), Math.abs(k)) == i) {
                     for (int m = 1; m >= -1; m--) {
                        BlockPos add = blockPos.offset(j, m, k);
                        if (isSafeStandPos(world, add)) {
                           double dequeArrayValue2 = MinerPathNavigator.horizontalDistanceSq(player, add) + Math.abs(m) * 2.0 + countSolidNeighbors(world, add) * 6.0;
                           if (dequeArrayValue2 < dequeArrayLimit) {
                              dequeArrayLimit = dequeArrayValue2;
                              dequeArray = add;
                           }
                        }
                     }
                  }
               }
            }

            if (dequeArray != null) {
               return dequeArray;
            }
         }

         return null;
      }
   }

   FluidSafetyController(AreaMinerController water, Minecraft minecraftClient) {
      this.plugAttemptCounts = new HashMap<>();
      this.triedPlugFaceKeys = new HashSet<>();
      this.recentSafePositions = new ArrayDeque<>();
      this.water = water;
      this.minecraftClient = minecraftClient;
   }

   private void tickCooldowns() {
      if (this.placeCooldownTicks > 0) {
         this.placeCooldownTicks--;
      }

      if (!this.skippedCellCooldowns.isEmpty()) {
         this.skippedCellCooldowns.replaceAll((pos, integer) -> integer - 1);
         this.skippedCellCooldowns.values().removeIf(integer2 -> integer2 <= 0);
      }

      if (++this.updateTickCounter >= 200) {
         this.updateTickCounter = 0;
         this.plugAttemptCounts.clear();
         this.triedPlugFaceKeys.clear();
      }
   }

   private boolean isTargetStillPluggable(LocalPlayer player, Level world, Vec3 vec, double oppositeFactor) {
      BlockPos cell = this.currentTarget.cell();
      if (this.skippedCellCooldowns.containsKey(cell)) {
         return false;
      } else if (!BlockStateUtilsFluid.isLavaOrWater(world.getFluidState(this.currentTarget.fluid()))) {
         return false;
      } else if (!world.getBlockState(cell).canBeReplaced()) {
         return false;
      } else if (player.getBoundingBox().intersects(new AABB(cell))) {
         return false;
      } else {
         return vec.distanceToSqr(this.currentPlacement.aim()) > oppositeFactor * oppositeFactor
            ? false
            : BlockStateUtilsFluid.isSolidPlaceableBlock(world, this.currentPlacement.anchor());
      }
   }

   int findOrFetchHotbarSlot(LocalPlayer player, Predicate<ItemStack> predicate) {
      if (player == null) {
         return -1;
      } else {
         Inventory inventory = player.getInventory();

         for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) {
               return i;
            }
         }

         for (int j = 9; j < 36; j++) {
            ItemStack center = inventory.getItem(j);
            if (!center.isEmpty() && predicate.test(center)) {
               if (!ExtUtils.isAction()) {
                  ExtUtils.handleExt(() -> this.swapMatchingStackToHotbar(predicate), true);
               }

               return -2;
            }
         }

         return -1;
      }
   }

   private boolean tickPlugCurrentTarget(LocalPlayer player, Level world, Vec3 vec, double waterShortValue) {
      BlockStateUtilsFluid.Target next = this.currentTarget;
      BlockStateUtilsFluid.Placement oppositeOffsetData = this.currentPlacement;
      BlockPos cell = next.cell();
      String waterShortText = next.lava() ? "lava" : "water";
      this.water.getSyntheticInput().clearInput();
      this.lockInput();
      this.water.releaseAimTargets();
      InteractionHand handSelected = this.selectPlugItemHand(player, world, next);
      HitResult raycast = player.pick(waterShortValue, 0.0F, false);
      if (handSelected != null && this.placeCooldownTicks <= 0 && BlockStateUtilsFluid.hitMatchesPlacement(raycast, oppositeOffsetData.anchor(), oppositeOffsetData.face(), cell)) {
         BlockHitResult blockHitResult = (BlockHitResult)raycast;
         BlockPos immutable = blockHitResult.getBlockPos().relative(blockHitResult.getDirection()).immutable();
         if (immutable.equals(cell) && !player.getBoundingBox().intersects(new AABB(immutable)) && BlockStateUtilsFluid.isSolidPlaceableBlock(world, blockHitResult.getBlockPos())) {
            boolean still = world.getFluidState(immutable).isSource();
            InteractionResult interactBlock = this.minecraftClient.gameMode.useItemOn(player, handSelected, blockHitResult);
            if (interactBlock.consumesAction()) {
               player.swing(handSelected);
            }

            this.placeCooldownTicks = 2;
            this.water.getSyntheticInput().sneakHoldTicks = 2;
            if (this.plugAttemptCounts.merge(immutable, 1, Integer::sum) >= 4) {
               this.plugAttemptCounts.remove(immutable);
               this.skippedCellCooldowns.put(immutable, 300);
               this.water.setStatusText("the server keeps refusing the plug at " + immutable.toShortString() + " \u2014 moving on");
            }

            this.water.registerPlugBlock(immutable, still);
            this.water.setStatusText("blocked " + waterShortText + " " + describeFluidKind(next) + " at " + immutable.toShortString());
            this.clearCurrentTarget();
            this.releaseInputLock();
            return true;
         }
      }

      float[] clamp = computeYawPitchToward(vec, oppositeOffsetData.aim());
      float absWrapDegrees = Math.abs(Mth.wrapDegrees(clamp[0] - player.getYRot()));
      float abs2 = Math.abs(clamp[1] - player.getXRot());
      rotateTowardAngles(player, clamp);
      if (handSelected == null) {
         this.water.setStatusText("waiting for a block to reach the hotbar to stop the " + waterShortText);
         if (++this.aimAttemptTicks > 50) {
            this.giveUpOnCell(next, oppositeOffsetData);
         }

         return true;
      } else if (absWrapDegrees < 1.2F && abs2 < 1.2F && ++this.aimSettledTicks > 6) {
         this.triedPlugFaceKeys.add(BlockStateUtilsFluid.encodePosDirectionKey(cell, oppositeOffsetData.face()));
         this.clearCurrentTarget();
         return true;
      } else if (++this.aimAttemptTicks > 50) {
         this.giveUpOnCell(next, oppositeOffsetData);
         return true;
      } else {
         this.water.setStatusText("blocking " + waterShortText + " " + describeFluidKind(next) + " at " + cell.toShortString());
         return true;
      }
   }

   private void swapMatchingStackToHotbar(Predicate<ItemStack> predicate) {
      LocalPlayer player = this.minecraftClient.player;
      if (player != null && this.minecraftClient.gameMode != null && player.containerMenu == player.inventoryMenu) {
         Inventory inventory = player.getInventory();

         for (int i = 0; i < 9; i++) {
            ItemStack stack = inventory.getItem(i);
            if (!stack.isEmpty() && predicate.test(stack)) {
               return;
            }
         }

         for (int j = 9; j < 36; j++) {
            ItemStack center = inventory.getItem(j);
            if (!center.isEmpty() && predicate.test(center)) {
               this.minecraftClient.gameMode.handleContainerInput(player.inventoryMenu.containerId, j, getHotbarSwapSlot(inventory), ContainerInput.SWAP, player);
               return;
            }
         }
      }
   }

   private void releaseInputLock() {
      if (this.inputLockActive) {
         this.inputLockActive = false;
         this.water.getSyntheticInput().jumpBlocked = false;
      }
   }

   private static int countSolidNeighbors(Level world, BlockPos pos) {
      int southNorth = 0;

      for (int i = 0; i <= 1; i++) {
         BlockPos up = pos.above(i);
         if (StateBlockUtilsCenter.canStateBlock(world, up.north())) {
            southNorth++;
         }

         if (StateBlockUtilsCenter.canStateBlock(world, up.south())) {
            southNorth++;
         }

         if (StateBlockUtilsCenter.canStateBlock(world, up.east())) {
            southNorth++;
         }

         if (StateBlockUtilsCenter.canStateBlock(world, up.west())) {
            southNorth++;
         }
      }

      if (StateBlockUtilsCenter.canStateBlock(world, pos.above(2))) {
         southNorth++;
      }

      return southNorth;
   }

   private void clearCurrentTarget() {
      this.currentTarget = null;
      this.currentPlacement = null;
      this.aimAttemptTicks = 0;
      this.aimSettledTicks = 0;
   }

   private InteractionHand selectPlugItemHand(LocalPlayer player, Level world, BlockStateUtilsFluid.Target target) {
      Inventory inventory = player.getInventory();
      if (!target.lava()) {
         if (isSponge(player.getOffhandItem())) {
            return InteractionHand.OFF_HAND;
         }

         int stackEmpty = this.findOrFetchHotbarSlot(player, FluidSafetyController::isSponge);
         if (stackEmpty >= 0) {
            inventory.setSelectedSlot(stackEmpty);
            return InteractionHand.MAIN_HAND;
         }

         if (stackEmpty == -2) {
            return null;
         }
      }

      int stackInventory = this.findBestPlugSlot(player, target.lava(), this.hazardActive);
      if (stackInventory < 0) {
         return stackInventory == -1 && BlockStateUtilsFluid.getBlockPlacementPriority(player.getOffhandItem(), target.lava()) >= 0 ? InteractionHand.OFF_HAND : null;
      } else {
         if (inventory.getSelectedSlot() != stackInventory) {
            inventory.setSelectedSlot(stackInventory);
         }

         return InteractionHand.MAIN_HAND;
      }
   }

   public void resetState() {
      this.skippedCellCooldowns.clear();
      this.plugAttemptCounts.clear();
      this.triedPlugFaceKeys.clear();
      this.recentSafePositions.clear();
      this.placeCooldownTicks = 0;
      this.hazardActive = false;
      this.inputLockActive = false;
      this.clearCurrentTarget();
      if (this.eatingActive && this.minecraftClient.options != null) {
         this.minecraftClient.options.keyUse.setDown(false);
      }

      this.eatingActive = false;
      this.eatWaitTicks = 0;
   }

   private static float signWithDeadzone(double playerEntityLimit) {
      if (Math.abs(playerEntityLimit) < 0.12) {
         return 0.0F;
      } else {
         return playerEntityLimit > 0.0 ? 1.0F : -1.0F;
      }
   }

   private static float[] computeYawPitchToward(Vec3 vec, Vec3 vec2) {
      double deltaX = vec2.x - vec.x;
      double deltaY = vec2.y - vec.y;
      double deltaZ = vec2.z - vec.z;
      double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float clampValue = (float)(Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0);
      float clamp = Mth.clamp((float)(-Math.toDegrees(Math.atan2(deltaY, distance))), -90.0F, 90.0F);
      return new float[]{clampValue, clamp};
   }

   private void recordSafePosition(LocalPlayer player, Level world) {
      if (player.onGround() && !player.isInLava() && !player.isUnderWater()) {
         BlockPos immutable = player.blockPosition().immutable();
         if (isSafeStandPos(world, immutable)) {
            if (!immutable.equals(this.recentSafePositions.peekFirst())) {
               this.recentSafePositions.remove(immutable);
               this.recentSafePositions.addFirst(immutable);

               while (this.recentSafePositions.size() > 48) {
                  this.recentSafePositions.removeLast();
               }
            }
         }
      }
   }

   static boolean isSponge(ItemStack stack) {
      return stack != null && !stack.isEmpty() && stack.getItem() == Blocks.SPONGE.asItem();
   }

   private boolean tickFluidPlugging(LocalPlayer player, Level world) {
      double blockInteractionRange = player.blockInteractionRange();
      Vec3 eyePos = player.getEyePosition();
      if (this.currentTarget != null && !this.isTargetStillPluggable(player, world, eyePos, blockInteractionRange)) {
         this.clearCurrentTarget();
      }

      if (this.currentTarget == null) {
         List fluidState = BlockStateUtilsFluid.findFluidTargets(world, player.blockPosition(), player.getBoundingBox(), eyePos, player.getViewVector(1.0F));
         if (fluidState.isEmpty()) {
            return false;
         }

         boolean handStack = this.hasPlugItem(player, true);
         boolean plugItem2 = this.hasPlugItem(player, false);
         double boundingBoxValue = (blockInteractionRange + 1.0) * (blockInteractionRange + 1.0);
         AABB expand = player.getBoundingBox().inflate(3.0);
         int boundingBoxCounter = 0;

         for (BlockStateUtilsFluid.Target next : (Iterable<com.matrix.client.utils.BlockStateUtilsFluid.Target>) (fluidState)) {
            if (!this.skippedCellCooldowns.containsKey(next.cell())
               && (next.lava() ? handStack : plugItem2)
               && !(eyePos.distanceToSqr(Vec3.atCenterOf(next.cell())) > boundingBoxValue)
               && (next.lava() || next.kind() != BlockStateUtilsFluid.Kind.RECEDING)
               && (next.lava() || next.kind() != BlockStateUtilsFluid.Kind.FLOW || expand.intersects(new AABB(next.cell())))) {
               if (++boundingBoxCounter > 24) {
                  break;
               }

               BlockStateUtilsFluid.Placement oppositeOffsetData = BlockStateUtilsFluid.findPlacementToward(world, eyePos, blockInteractionRange, next.cell(), this.triedPlugFaceKeys);
               if (oppositeOffsetData != null) {
                  this.currentTarget = next;
                  this.currentPlacement = oppositeOffsetData;
                  this.aimAttemptTicks = 0;
                  this.aimSettledTicks = 0;
                  break;
               }
            }
         }

         if (this.currentTarget == null) {
            this.warnIfNoPlugBlocks(player, fluidState);
            this.releaseInputLock();
            return false;
         }
      }

      return this.tickPlugCurrentTarget(player, world, eyePos, blockInteractionRange);
   }

   private void warnIfNoPlugBlocks(LocalPlayer player, List<BlockStateUtilsFluid.Target> list) {
      boolean plugCobblestoneFlag = false;

      for (BlockStateUtilsFluid.Target target : list) {
         if (target.lava()) {
            plugCobblestoneFlag = true;
            break;
         }
      }

      if (plugCobblestoneFlag && !this.hasPlugItem(player, true)) {
         long timeMillis = System.currentTimeMillis();
         if (timeMillis - this.lastLavaWarningMs >= 15000L) {
            this.lastLavaWarningMs = timeMillis;
            this.water.sendChatMessage("\u00a7cLava next to you and no blocks to plug it \u2014 put cobblestone in your hotbar!");
         }
      }
   }

   private static void rotateTowardAngles(LocalPlayer player, float[] clampPitchValues) {
      float yaw = player.getYRot();
      float wrapDegrees = Mth.wrapDegrees(clampPitchValues[0] - yaw);
      float clampPitchValue = Math.abs(wrapDegrees) <= 2.0F ? wrapDegrees : Mth.clamp(wrapDegrees * 0.6F, -32.0F, 32.0F);
      player.setYRot(yaw + clampPitchValue);
      float pitch = player.getXRot();
      float planValuesItem = clampPitchValues[1] - pitch;
      float clampPitchValue3 = Math.abs(planValuesItem) <= 2.0F ? planValuesItem : Mth.clamp(planValuesItem * 0.6F, -32.0F, 32.0F);
      player.setXRot(Mth.clamp(pitch + clampPitchValue3, -90.0F, 90.0F));
   }

   boolean hasPlugItem(LocalPlayer player, boolean handStackFlag) {
      if (player == null) {
         return false;
      } else if (handStackFlag || !isSponge(player.getOffhandItem()) && !hasInventoryStackMatching(player, FluidSafetyController::isSponge)) {
         return BlockStateUtilsFluid.getBlockPlacementPriority(player.getOffhandItem(), handStackFlag) >= 0
            ? true
            : hasInventoryStackMatching(player, lavax -> BlockStateUtilsFluid.getBlockPlacementPriority(lavax, handStackFlag) >= 0);
      } else {
         return true;
      }
   }

   private void lockInput() {
      this.water.getSyntheticInput().jumpBlocked = true;
      this.inputLockActive = true;
   }

   private void giveUpOnCell(BlockStateUtilsFluid.Target target, BlockStateUtilsFluid.Placement placement) {
      this.skippedCellCooldowns.put(target.cell(), 120);
      this.triedPlugFaceKeys.add(BlockStateUtilsFluid.encodePosDirectionKey(target.cell(), placement.face()));
      this.water.setStatusText("can't reach a face to plug " + target.cell().toShortString() + " \u2014 trying another spot");
      this.clearCurrentTarget();
   }

   private static int getHotbarSwapSlot(Inventory playerInventory) {
      for (int i = 0; i < 9; i++) {
         if (playerInventory.getItem(i).isEmpty()) {
            return i;
         }
      }

      for (int j = 8; j >= 0; j--) {
         ItemStack stack = playerInventory.getItem(j);
         if (stack.getItem() instanceof BlockItem && !isSponge(stack)) {
            return j;
         }
      }

      for (int k = 8; k >= 0; k--) {
         ItemStack stack2 = playerInventory.getItem(k);
         if (!stack2.isDamageableItem() && !isFoodItem(stack2) && k != playerInventory.getSelectedSlot()) {
            return k;
         }
      }

      return 8;
   }

   private int findBestPlugSlot(LocalPlayer player, boolean stackInventoryFlag, boolean stackInventoryFlag2) {
      Inventory inventory = player.getInventory();
      int stackInventory = -1;
      int stackInventoryLimit = -1;

      for (int i = 0; i < 9; i++) {
         int oreBurnable = BlockStateUtilsFluid.getBlockPlacementPriority(inventory.getItem(i), stackInventoryFlag);
         if (oreBurnable > stackInventoryLimit) {
            stackInventoryLimit = oreBurnable;
            stackInventory = i;
         }
      }

      if (stackInventoryLimit >= 2) {
         return stackInventory;
      } else {
         int stackInventoryBound = -1;

         for (int j = 9; j < 36; j++) {
            stackInventoryBound = Math.max(stackInventoryBound, BlockStateUtilsFluid.getBlockPlacementPriority(inventory.getItem(j), stackInventoryFlag));
         }

         if (stackInventoryBound > stackInventoryLimit && (!stackInventoryFlag2 || stackInventory < 0)) {
            int stackInventoryValue = stackInventoryBound;
            int stackEmpty = this.findOrFetchHotbarSlot(player, want -> BlockStateUtilsFluid.getBlockPlacementPriority(want, stackInventoryFlag) >= stackInventoryValue);
            if (stackEmpty >= 0 || stackEmpty == -2) {
               return stackEmpty;
            }
         }

         return stackInventory;
      }
   }

   private static String describeFluidKind(BlockStateUtilsFluid.Target target) {
      return switch (target.kind()) {
         case SOURCE -> "source";
         case SEAL -> "next to its source";
         case FLOW -> "flow";
         case RECEDING -> "beside you";
      };
   }

   static boolean isFoodItem(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         String lowerCase = stack.getItem().getDescriptionId().toLowerCase();

         for (String translationSalmonText : FOOD_NAME_FRAGMENTS) {
            if (lowerCase.contains(translationSalmonText)) {
               return true;
            }
         }

         return false;
      } else {
         return false;
      }
   }

   public boolean runSafetyTick() {
      LocalPlayer player = this.minecraftClient.player;
      ClientLevel world = this.minecraftClient.level;
      if (player != null && world != null) {
         this.tickCooldowns();
         this.recordSafePosition(player, world);
         boolean airSubmerged = this.isInLavaOrDrowning(player, world);
         this.hazardActive = airSubmerged || player.isOnFire();
         if (airSubmerged) {
            this.stopEating();
            this.clearCurrentTarget();
            if (this.tickEscapeHazard(player, world)) {
               return true;
            }
         }

         if (this.water.getDrillSettings().placeBlocks && this.tickFluidPlugging(player, world)) {
            this.stopEating();
            return true;
         } else {
            this.releaseInputLock();
            return this.tickAutoEatFood(player);
         }
      } else {
         return false;
      }
   }

   private static boolean isSafeStandPos(Level world, BlockPos pos) {
      return !StateBlockUtilsCenter.canDown(world, pos) ? false : !StateBlockUtilsCenter.canStateFluid(world, pos.above());
   }

   private boolean tickAutoEatFood(LocalPlayer player) {
      if (!this.water.getDrillSettings().autoEatEnabled) {
         if (this.eatingActive) {
            this.eatingActive = false;
            this.minecraftClient.options.keyUse.setDown(false);
         }

         return false;
      } else {
         int foodLevel = player.getFoodData().getFoodLevel();
         if (!this.eatingActive && foodLevel <= 10 && this.findOrFetchHotbarSlot(player, FluidSafetyController::isFoodItem) >= 0) {
            this.eatingActive = true;
         }

         if (!this.eatingActive) {
            return false;
         } else if (foodLevel >= 20) {
            this.eatingActive = false;
            this.minecraftClient.options.keyUse.setDown(false);
            return false;
         } else {
            int stackEmpty = this.findOrFetchHotbarSlot(player, FluidSafetyController::isFoodItem);
            if (stackEmpty == -2 && ++this.eatWaitTicks <= 100) {
               this.minecraftClient.options.keyUse.setDown(false);
               this.water.getSyntheticInput().clearInput();
               this.water.setStatusText("waiting for food to reach the hotbar (" + foodLevel + "/20)...");
               return true;
            } else {
               this.eatWaitTicks = 0;
               if (stackEmpty < 0) {
                  this.eatingActive = false;
                  this.minecraftClient.options.keyUse.setDown(false);
                  return false;
               } else {
                  player.getInventory().setSelectedSlot(stackEmpty);
                  this.minecraftClient.options.keyUse.setDown(true);
                  this.water.getSyntheticInput().clearInput();
                  this.water.setStatusText("eating (" + foodLevel + "/20)...");
                  return true;
               }
            }
         }
      }
   }

   private boolean tickEscapeHazard(LocalPlayer player, Level world) {
      BlockPos dequeArray = this.findNearestSafeStandPos(player, world);
      if (dequeArray == null) {
         return false;
      } else {
         this.water.releaseAimTargets();
         double lavaGettingFactor = dequeArray.getX() + 0.5 - player.getX();
         double lavaGettingFactor2 = dequeArray.getZ() + 0.5 - player.getZ();
         double angle = Math.toRadians(player.getYRot());
         double sin = Math.sin(angle);
         double cos = Math.cos(angle);
         double lavaGettingValue = lavaGettingFactor2 * cos - lavaGettingFactor * sin;
         double playerEntityLimit = lavaGettingFactor2 * sin + lavaGettingFactor * cos;
         this.inputLockActive = false;
         this.water.getSyntheticInput().jumpBlocked = false;
         this.water.getSyntheticInput().setMovementInput(signWithDeadzone(lavaGettingValue), signWithDeadzone(playerEntityLimit), true, false);
         boolean lavaGettingFlag = player.isInLava() || StateBlockUtilsCenter.canStateBlock(world, player.blockPosition());
         this.water.setStatusText((lavaGettingFlag ? "in lava" : "running out of air") + " \u2014 getting out to " + dequeArray.toShortString());
         return true;
      }
   }

   private void stopEating() {
      if (this.eatingActive) {
         this.eatingActive = false;
         this.eatWaitTicks = 0;
         if (this.minecraftClient.options != null) {
            this.minecraftClient.options.keyUse.setDown(false);
         }
      }
   }
}

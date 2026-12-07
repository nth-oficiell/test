package com.matrix.client.categories.combat;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.KeybindSetting;
import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.entity.FloorMathUtilsBlock;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.inventory.BlockPosUtilsRespawn;
import com.matrix.client.inventory.InventorySelectedUtils;
import com.matrix.client.world.MathClampUtils;
import com.mojang.blaze3d.platform.InputConstants;
import java.util.Random;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CandleCakeBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.lwjgl.glfw.GLFW;
import com.matrix.client.utils.AutoVanish;
import com.matrix.client.utils.InventoryPlayer;
import com.matrix.client.categories.settings.Notifications;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.categories.combat.AnchorMacro;
import com.matrix.client.utils.AnchorMacroUtils;
import com.matrix.client.categories.combat.AutoInventoryTotem;
import com.matrix.client.utils.GlowstoneTimeout;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.PageRaltUtils;
import com.matrix.client.utils.WeaknessGodApi;

public class SafeAnchor extends Module implements WeaknessGodApi {
   private BlockHitResult glowstone;
   private SafeAnchor.AutoState autoState;
   private BlockHitResult shieldPlaceHit;
   private boolean detonatePhaseActive;
   private int lastInteractAgeTicks;
   private boolean wasTriggerKeyPressed;
   private final BooleanSetting autoAnchorMode;
   private boolean selfInteracting;
   private boolean clickedThisTick;
   private BlockPos macroFallbackPos;
   private boolean coverPlaceSent;
   private final BooleanSetting fastCombo;
   private BlockHitResult detonateAnchorHit;
   private int autoTotemSlot;
   private int shieldGlowstoneSlot;
   private final BooleanSetting placeCover;
   private final KeybindSetting triggerKey;
   private GlowstoneTimeout.State previousShieldState;
   private final EnumSetting rotationMode = new EnumSetting(
      "Rotation",
      "How to face the block before placing/detonating (needed \u2014 interacting with a block your aim can't support is a hard anticheat flag). Visible: the camera briefly turns to the block; keeps FULL movement speed and is the cleanest profile (a real aim, so no Simulation/PacketOrder/RotationPlace). Silent: camera stays still, but your movement coasts/slows on each aim tick (yaw-independent so GrimAC's movement sim stays clean) and you may still see occasional low-VL flags. Off: never rotate \u2014 it only clicks when your own crosshair is already on the block.",
      "Visible",
      "Visible",
      "Silent",
      "Off"
   );
   private final BooleanSetting swapBackToAnchor;
   private boolean anchorPlaceSent;
   private int detonateDelayTicks;
   private boolean anchorCharged;
   private BlockPos cover;
   private final BooleanSetting lootSafety;
   private BlockPos detonate;
   private BlockPos anchor;
   private boolean rotationOffNoticeShown;
   private BlockPos shieldBlockPos;
   private final IntegerSetting confirmTimeoutSetting;
   private final GlowstoneTimeout glowstoneTimeout;
   private boolean detonateClicked;
   private boolean shieldPlaceSent;
   private static final Random RANDOM = new Random();
   private final IntegerSetting totemSlot;
   private final BooleanSetting macroFallback = new BooleanSetting(
      "Macro Fallback",
      "If a shielded detonation isn't possible (a tight 1x3, no solid block to place the shield against, or no glowstone), hand the charged anchor back to Anchor Macro so it detonates normally. Off = only ever detonate once the glowstone shield is confirmed.",
      true
   );
   private int detonateItemSlot;
   private boolean coverRetried;
   private boolean chargeRetried;
   private int lastProcessedAgeTicks;
   private BlockHitResult detonateAimHit;
   private BlockHitResult autoComboHit;
   private int aimWaitTicks;
   private boolean shieldableBlocked;
   private int lastPlayerAgeTicks;
   private int originalSlot;
   private int stepWaitTicks;

   private AABB getOutlineBox(BlockPos pos) {
      VoxelShape outlineShape = mc.level.getBlockState(pos).getShape(mc.level, pos);
      return outlineShape.isEmpty() ? null : outlineShape.bounds().move(pos);
   }

   private boolean hasLootNear(BlockPos pos2) {
      return BlockPosUtilsRespawn.canHelmetBoots(pos2, 10.0);
   }

   private BlockHitResult raycastAlongAim() {
      Vec3 eyePos = mc.player.getEyePosition();
      double minBlockInteractionRange = Math.min(4.5, mc.player.blockInteractionRange());
      Vec3 add = eyePos.add(this.getLookDirection().scale(minBlockInteractionRange));
      return mc.level.clip(new ClipContext(eyePos, add, Block.OUTLINE, Fluid.NONE, mc.player));
   }

   private boolean trySelectAnchorTarget() {
      HitResult crosshairTarget = mc.hitResult;
      if (crosshairTarget != null && crosshairTarget.getType() == Type.BLOCK) {
         BlockHitResult blockHitResult = (BlockHitResult)crosshairTarget;
         BlockPos blockPos = blockHitResult.getBlockPos();
         BlockPos anchor = this.isReplaceableAir(blockPos) ? blockPos : blockPos.relative(blockHitResult.getDirection());
         BlockPos blockPos2 = mc.player.blockPosition();
         if (anchor.equals(blockPos2) || anchor.equals(blockPos2.above()) || anchor.equals(blockPos2.below())) {
            return false;
         } else if (!this.isWithinEyeReach(Vec3.atCenterOf(anchor))) {
            return false;
         } else {
            this.anchor = anchor;
            this.cover = this.findCoverPos(anchor);
            this.autoComboHit = this.isPlacementHitValid(blockHitResult) ? blockHitResult : this.findPlacementHit(anchor, null);
            return true;
         }
      } else {
         return false;
      }
   }

   private BlockHitResult getAimedPlacementHit(BlockHitResult blockHitResult) {
      if (blockHitResult != null && this.canClickThisTick()) {
         BlockHitResult posBlock = this.getAimedHitAt(blockHitResult.getBlockPos());
         if (posBlock == null) {
            return null;
         } else {
            return !this.isReplaceableAir(blockHitResult.getBlockPos()) && posBlock.getDirection() != blockHitResult.getDirection() ? null : posBlock;
         }
      } else {
         return null;
      }
   }

   private boolean isInteractableBlock(BlockState state, BlockPos pos2) {
      net.minecraft.world.level.block.Block block = state.getBlock();
      return state.hasBlockEntity()
         || block instanceof RespawnAnchorBlock
         || block instanceof DoorBlock
         || block instanceof TrapDoorBlock
         || block instanceof FenceGateBlock
         || block instanceof ButtonBlock
         || block instanceof LeverBlock
         || block instanceof NoteBlock
         || block instanceof DiodeBlock
         || block instanceof CakeBlock
         || block instanceof CandleCakeBlock
         || block instanceof DragonEggBlock
         || block instanceof RedStoneWireBlock
         || block instanceof ComposterBlock
         || block instanceof FlowerPotBlock
         || state.getMenuProvider(mc.level, pos2) != null;
   }

   private void resyncAnchorMacroSlot() {
      if (ModuleRegistry.getModule(AnchorMacro.class) instanceof AnchorMacro anchorMacro && anchorMacro.isEnabled()) {
         anchorMacro.startPearlSequence();
      }
   }

   private boolean isDetonateClickBlocked(BlockPos pos, boolean handStackFlag) {
      boolean handStackFlag2 = !mc.player.getMainHandItem().isEmpty() || !mc.player.getOffhandItem().isEmpty();
      if (mc.player.isSecondaryUseActive() && handStackFlag2) {
         return true;
      } else if (!handStackFlag) {
         return false;
      } else {
         BlockState blockState = mc.level.getBlockState(pos);
         return (mc.player.getOffhandItem().is(Items.GLOWSTONE) || mc.player.getMainHandItem().is(Items.GLOWSTONE))
            && blockState.is(Blocks.RESPAWN_ANCHOR)
            && blockState.getValue(RespawnAnchorBlock.CHARGE) < 4;
      }
   }

   private InteractionResult interactAndRecordAge(BlockHitResult blockHitResult, String ageInteractText) {
      this.rotateToward(blockHitResult.getLocation());
      this.selfInteracting = true;

      InteractionResult ageInteract;
      try {
         ageInteract = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, blockHitResult);
      } finally {
         this.selfInteracting = false;
      }

      this.lastInteractAgeTicks = mc.player.tickCount;
      return ageInteract;
   }

   private boolean canPlaceGlowstoneAt(BlockPos pos2) {
      return BlockPosUtilsRespawn.canAbsentPlace(pos2, Blocks.GLOWSTONE.defaultBlockState());
   }

   private int findHotbarGlowstoneSlot() {
      Inventory inventory = mc.player.getInventory();

      for (int i = 0; i < 9; i++) {
         if (inventory.getItem(i).is(Items.GLOWSTONE)) {
            return i;
         }
      }

      return -1;
   }

   private void resetAllState() {
      this.glowstoneTimeout.updateTimeoutAim();
      this.previousShieldState = GlowstoneTimeout.State.IDLE;
      this.macroFallbackPos = null;
      this.resetShieldState();
      this.resetAutoCombo();
      this.wasTriggerKeyPressed = true;
      this.rotationOffNoticeShown = false;
   }

   private Vec3 getInsetHitPos(BlockHitResult blockHitResult) {
      BlockPos blockPos = blockHitResult.getBlockPos();
      VoxelShape outlineShape = mc.level.getBlockState(blockPos).getShape(mc.level, blockPos);
      AABB box = outlineShape.isEmpty() ? new AABB(blockPos) : outlineShape.bounds().move(blockPos);
      Vec3 pos = blockHitResult.getLocation();
      Axis axis = blockHitResult.getDirection().getAxis();
      double x = axis == Axis.X ? pos.x : clampInsideRange(pos.x, box.minX, box.maxX);
      double y = axis == Axis.Y ? pos.y : clampInsideRange(pos.y, box.minY, box.maxY);
      double z = axis == Axis.Z ? pos.z : clampInsideRange(pos.z, box.minZ, box.maxZ);
      return new Vec3(x, y, z);
   }

   private BlockHitResult aimUntilReady(BlockHitResult autoAnchor, BlockHitResult coverAuto) {
      if (coverAuto != null) {
         this.aimWaitTicks = 0;
         return coverAuto;
      } else {
         this.autoComboHit = autoAnchor;
         this.rotateToward(this.getInsetHitPos(autoAnchor));
         this.aimWaitTicks++;
         return null;
      }
   }

   public boolean isAutoComboRunning() {
      return this.autoAnchorMode.isEnabled() && this.autoState != SafeAnchor.AutoState.IDLE;
   }

   @Override
   public void onDisable() {
      this.resetAllState();
   }

   private GlowstoneTimeout.Signals createInactiveSignals() {
      GlowstoneTimeout.Signals signals = new GlowstoneTimeout.Signals();
      signals.glowstoneDetonateActive = false;
      return signals;
   }

   private void executeShieldAction(GlowstoneTimeout.Action action) {
      switch (action) {
         case SELECT_GLOWSTONE_SLOT:
            this.selectHotbarSlot(this.shieldGlowstoneSlot, "glowstone");
            if (this.glowstone != null) {
               this.rotateToward(this.glowstone.getLocation());
            }
            break;
         case PLACE_GLOWSTONE:
            if (this.shieldPlaceHit != null) {
               this.interactAndRecordAge(this.shieldPlaceHit, "PLACE_PROTECTION");
               this.shieldPlaceSent = FloorMathUtilsBlock.canInstanceWorld(this.shieldBlockPos);
            }
            break;
         case SELECT_DETONATE_SLOT:
            this.selectHotbarSlot(this.detonateItemSlot, "detonate");
            if (this.detonate != null) {
               if (!this.isHitReachableFromEye(this.detonateAimHit)) {
                  this.detonateAimHit = this.findAnchorClickHit(this.detonate);
               }

               if (this.detonateAimHit != null) {
                  this.rotateToward(this.detonateAimHit.getLocation());
               }
            }
            break;
         case DETONATE:
            this.clickDetonateAnchor();
            break;
         case RESTORE_SLOT:
            this.selectHotbarSlot(this.getRestoreSlot(), "restore");
         case NONE:
      }
   }

   @Override
   public boolean isAgePlayer() {
      if (mc.player == null) {
         return false;
      } else if (this.autoState == SafeAnchor.AutoState.IDLE && mc.player.tickCount != this.lastInteractAgeTicks) {
         GlowstoneTimeout.State protectionDetonateType = this.glowstoneTimeout.getProtectionDetonateType();
         return protectionDetonateType != GlowstoneTimeout.State.IDLE && protectionDetonateType != GlowstoneTimeout.State.DONE && protectionDetonateType != GlowstoneTimeout.State.FAILED;
      } else {
         return true;
      }
   }

   private GlowstoneTimeout.Signals buildShieldSignals(boolean flag) {
      GlowstoneTimeout.Signals signals = new GlowstoneTimeout.Signals();
      signals.glowstoneDetonateActive = flag;
      signals.timeoutLimit = this.detonateDelayTicks > 0 ? this.detonateDelayTicks : this.confirmTimeoutSetting.getValue();
      signals.detonateCharges = this.isDetonateTargetCharged();
      signals.invalidAnchorFlag = this.detonate != null && this.shieldBlockPos == null && this.shieldableBlocked;
      this.shieldGlowstoneSlot = this.findHotbarGlowstoneSlot();
      signals.glowstoneReplaceableFlag = this.shieldGlowstoneSlot != -1;
      this.detonateItemSlot = this.findDetonateItemSlot();
      signals.signalsActive = this.detonateItemSlot != -1;
      this.shieldPlaceHit = null;
      if (this.shieldBlockPos != null) {
         signals.replaceableGlowstoneFlag = this.isReplaceableAir(this.shieldBlockPos) && this.canPlaceGlowstoneAt(this.shieldBlockPos) && !isPlayerBlocking(this.shieldBlockPos);
         if (!this.isPlacementHitValid(this.glowstone)) {
            this.glowstone = this.findPlacementHit(this.shieldBlockPos, this.detonate);
         }

         signals.replaceableFaceFlag = this.glowstone != null;
         boolean of = mc.level.getBlockState(this.shieldBlockPos).is(Blocks.GLOWSTONE);
         boolean instanceWorld = FloorMathUtilsBlock.canInstanceWorld(this.shieldBlockPos);
         signals.glowstoneTimeoutActive = of && !instanceWorld;
         signals.glowstoneRefusedFlag = this.shieldPlaceSent && !instanceWorld && !of;
         this.shieldPlaceHit = this.getAimedPlacementHit(this.glowstone);
         signals.faceSupportFlag = this.shieldPlaceHit != null;
      }

      this.detonateAnchorHit = this.detonate == null ? null : this.getClickableAimHit(this.detonate, true);
      signals.timeoutConfirmationFlag = this.detonateAnchorHit != null;
      this.detonatePhaseActive = this.glowstoneTimeout.getProtectionDetonateType() == GlowstoneTimeout.State.DETONATE;
      return signals;
   }

   private boolean isUseButtonHeld() {
      return GLFW.glfwGetMouseButton(mc.getWindow().handle(), 1) == 1;
   }

   private BlockHitResult findBestSupportClick(BlockPos pos, BlockPos pos2) {
      Vec3 eyePos = mc.player.getEyePosition();
      Vec3 vec3d = this.getLookDirection();
      BlockHitResult productDot = null;
      double productDotValue = -2.0;

      for (Direction direction : Direction.values()) {
         BlockPos offset = pos.relative(direction);
         if (!offset.equals(pos2) && this.isClickableSupportBlock(offset)) {
            Direction opposite = direction.getOpposite();
            Vec3 minMax = this.getFaceClickPoint(offset, opposite, eyePos);
            if (minMax != null) {
               BlockHitResult blockHitResult = new BlockHitResult(minMax, opposite, offset, false);
               if (this.isFaceFacingEye(blockHitResult) && this.isHitClickable(blockHitResult)) {
                  double dotProduct = minMax.subtract(eyePos).normalize().dot(vec3d);
                  if (dotProduct > productDotValue) {
                     productDotValue = dotProduct;
                     productDot = blockHitResult;
                  }
               }
            }
         }
      }

      return productDot;
   }

   private boolean isDetonateTargetCharged() {
      if (this.detonate == null) {
         return false;
      } else {
         BlockState blockState = mc.level.getBlockState(this.detonate);
         if (!blockState.is(Blocks.RESPAWN_ANCHOR)) {
            return false;
         } else {
            return blockState.getValue(RespawnAnchorBlock.CHARGE) == 0 ? false : this.isWithinEyeReach(Vec3.atCenterOf(this.detonate));
         }
      }
   }

   private GlowstoneTimeout.CoverPlan planGlowstoneCover(BlockPos pos, Predicate<BlockPos> predicate) {
      return BlockPosUtilsRespawn.getMinMax(pos, mc.player.getBoundingBox(), predicate, Blocks.GLOWSTONE.defaultBlockState());
   }

   private void selectHotbarSlot(int selectedSlotLimit, String selectedSlotText) {
      if (selectedSlotLimit >= 0 && selectedSlotLimit <= 8 && mc.player != null) {
         Inventory inventory = mc.player.getInventory();
         if (inventory.getSelectedSlot() != selectedSlotLimit) {
            InventorySelectedUtils.handleSelectedSlot(selectedSlotLimit);
         }
      }
   }

   private BlockHitResult getAimedHitAt(BlockPos pos) {
      if (pos != null && mc.player != null && mc.level != null) {
         BlockHitResult raycast = this.raycastAlongAim();
         if (raycast != null && raycast.getType() == Type.BLOCK && raycast.getBlockPos().equals(pos)) {
            return this.isHitInBlockRange(raycast) && this.getInsetHitPos(raycast).distanceToSqr(raycast.getLocation()) < 1.0E-8 ? raycast : null;
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private boolean isWithinEyeReach(Vec3 vec) {
      return mc.player.getEyePosition().distanceToSqr(vec) <= 25.0;
   }

   private boolean isFaceVisibleFromEye(BlockHitResult blockHitResult) {
      if (blockHitResult != null && mc.player != null && mc.level != null) {
         Vec3 eyePos = mc.player.getEyePosition();
         Vec3 subtract = blockHitResult.getLocation().subtract(eyePos);
         double varLength = subtract.length();
         if (varLength < 1.0E-4) {
            return false;
         } else {
            Vec3 add = blockHitResult.getLocation().add(subtract.scale(0.05 / varLength));
            BlockHitResult raycast = mc.level.clip(new ClipContext(eyePos, add, Block.OUTLINE, Fluid.NONE, mc.player));
            return raycast != null && raycast.getType() == Type.BLOCK && raycast.getBlockPos().equals(blockHitResult.getBlockPos()) && raycast.getDirection() == blockHitResult.getDirection();
         }
      } else {
         return false;
      }
   }

   private boolean isHitClickable(BlockHitResult blockHitResult) {
      return this.isHitInBlockRange(blockHitResult) && this.isFaceVisibleFromEye(blockHitResult);
   }

   private int findDetonateItemSlot() {
      Inventory inventory = mc.player.getInventory();
      if (this.originalSlot >= 0 && this.originalSlot <= 8 && isDetonateItem(inventory.getItem(this.originalSlot))) {
         return this.originalSlot;
      } else {
         for (int i = 0; i < 9; i++) {
            if (isDetonateItem(inventory.getItem(i))) {
               return i;
            }
         }

         return -1;
      }
   }

   private Vec3 getFaceClickPoint(BlockPos pos, Direction direction, Vec3 vec) {
      AABB offset = this.getOutlineBox(pos);
      if (offset == null) {
         return null;
      } else {
         double x = (offset.minX + offset.maxX) / 2.0;
         double y = (offset.minY + offset.maxY) / 2.0;
         double z = (offset.minZ + offset.maxZ) / 2.0;

         Vec3 minMax = switch (direction) {
            case DOWN -> new Vec3(x, offset.minY, z);
            case UP -> new Vec3(x, offset.maxY, z);
            case NORTH -> new Vec3(x, y, offset.minZ);
            case SOUTH -> new Vec3(x, y, offset.maxZ);
            case WEST -> new Vec3(offset.minX, y, z);
            case EAST -> new Vec3(offset.maxX, y, z);
         };
         double rangeInteraction = BlockPosUtilsRespawn.getRangeInteraction();
         if (vec.distanceToSqr(minMax) <= rangeInteraction * rangeInteraction) {
            return minMax;
         } else {
            Axis axis = direction.getAxis();
            Vec3 vec3d = new Vec3(
               axis == Axis.X ? minMax.x : clampInsideFace(vec.x, offset.minX, offset.maxX, x),
               axis == Axis.Y ? minMax.y : clampInsideFace(vec.y, offset.minY, offset.maxY, y),
               axis == Axis.Z ? minMax.z : clampInsideFace(vec.z, offset.minZ, offset.maxZ, z)
            );
            return vec.distanceToSqr(vec3d) <= rangeInteraction * rangeInteraction ? vec3d : null;
         }
      }
   }

   private void abortIfAimStalled(boolean coverFlag) {
      if (this.aimWaitTicks > 12) {
         this.notifyUser(this.describeAimFailure(coverFlag));
         this.resetAutoCombo();
      }
   }

   private int getRestoreSlot() {
      if (this.swapBackToAnchor.isEnabled() && this.detonateClicked) {
         int inventoryRespawn = this.findHotbarAnchorSlot();
         if (inventoryRespawn != -1) {
            return inventoryRespawn;
         }
      }

      return this.originalSlot;
   }

   @Override
   protected void onPacketSend(InventoryPlayer inventoryPlayer) {
      if (mc.player != null && mc.isSameThread()) {
         if (inventoryPlayer.packet instanceof ServerboundUseItemOnPacket && !this.selfInteracting && !inventoryPlayer.isOpenedByClient()) {
            this.lastPlayerAgeTicks = mc.player.tickCount;
         }

         if (inventoryPlayer.packet instanceof ServerboundUseItemOnPacket && !inventoryPlayer.isOpenedByClient()) {
            AnchorMacroUtils.recordInteractTime(ClientThreadUtils.getTime());
         }
      }
   }

   private BlockHitResult findAnchorClickHit(BlockPos pos) {
      Vec3 eyePos = mc.player.getEyePosition();
      Vec3 rotationVec = mc.player.getViewVector(1.0F);
      BlockHitResult posSide = this.clampHitToInteractionRange(BlockPosUtilsRespawn.getOffsetCenter(pos, eyePos, rotationVec, BlockPosUtilsRespawn.getRangeInteraction(), RANDOM));
      if (!this.isHitReachableFromEye(posSide)) {
         posSide = this.clampHitToInteractionRange(BlockPosUtilsRespawn.getOffsetCenter(pos, eyePos, rotationVec, 5.0, RANDOM));
      }

      if (!this.isHitReachableFromEye(posSide)) {
         posSide = this.findBestFaceClick(pos);
      }

      if (posSide == null
         && mc.hitResult instanceof BlockHitResult blockHitResult
         && blockHitResult.getType() == Type.BLOCK
         && blockHitResult.getBlockPos().equals(pos)
         && this.isHitReachableFromEye(blockHitResult)) {
         posSide = blockHitResult;
      }

      return posSide;
   }

   private void tickAutoCombo() {
      switch (this.autoState) {
         case PLACE_ANCHOR:
            if (!this.isReplaceableAir(this.anchor)) {
               if (mc.level.getBlockState(this.anchor).is(Blocks.RESPAWN_ANCHOR)) {
                  this.autoState = this.placeCover.isEnabled() ? SafeAnchor.AutoState.SEL_COVER : SafeAnchor.AutoState.SEL_CHARGE;
                  this.stepWaitTicks = 0;
                  this.autoComboHit = null;
               } else {
                  this.resetAutoCombo();
               }

               return;
            }

            BlockHitResult blockHitResult = this.isPlacementHitValid(this.autoComboHit) ? this.autoComboHit : this.findPlacementHit(this.anchor, null);
            if (blockHitResult == null) {
               this.resetAutoCombo();
               return;
            }

            if (isPlayerBlocking(this.anchor)) {
               this.notifyUser("A player is in that spot \u2014 the anchor would ghost");
               this.resetAutoCombo();
               return;
            }

            this.selectHotbarSlot(this.findHotbarAnchorSlot(), "auto-anchor");
            BlockHitResult coverAuto = this.aimUntilReady(blockHitResult, this.getAimedPlacementHit(blockHitResult));
            if (coverAuto == null) {
               this.abortIfAimStalled(false);
               return;
            }

            this.clickBlockAndMarkAge(coverAuto, "anchor");
            this.anchorPlaceSent = FloorMathUtilsBlock.canInstanceWorld(this.anchor);
            this.autoState = this.placeCover.isEnabled() ? SafeAnchor.AutoState.SEL_COVER : SafeAnchor.AutoState.SEL_CHARGE;
            this.stepWaitTicks = 0;
            this.autoComboHit = null;
            break;
         case SEL_COVER:
            int inventoryGlowstone = this.findHotbarGlowstoneSlot();
            this.autoComboHit = this.cover == null ? null : this.findPlacementHit(this.cover, this.anchor);
            if (this.autoComboHit == null || inventoryGlowstone == -1 || !this.isCoverPlaceable()) {
               this.autoComboHit = null;
               this.autoState = this.getChargeOrTotemState();
               this.stepWaitTicks = 0;
               return;
            }

            this.selectHotbarSlot(inventoryGlowstone, "auto-cover");
            this.rotateToward(this.autoComboHit.getLocation());
            this.autoState = SafeAnchor.AutoState.PLACE_COVER;
            break;
         case PLACE_COVER:
            int hotbarGlowstoneSlot = this.findHotbarGlowstoneSlot();
            BlockHitResult blockHitResult2 = this.isPlacementHitValid(this.autoComboHit)
               ? this.autoComboHit
               : (this.cover == null ? null : this.findPlacementHit(this.cover, this.anchor));
            if (blockHitResult2 != null && hotbarGlowstoneSlot != -1 && this.isCoverPlaceable()) {
               this.selectHotbarSlot(hotbarGlowstoneSlot, "auto-cover");
               BlockHitResult aimUntilReady2 = this.aimUntilReady(blockHitResult2, this.getAimedPlacementHit(blockHitResult2));
               if (aimUntilReady2 == null && this.aimWaitTicks <= 12) {
                  return;
               }

               if (aimUntilReady2 != null) {
                  this.clickBlockAndMarkAge(aimUntilReady2, "cover");
                  this.coverPlaceSent = FloorMathUtilsBlock.canInstanceWorld(this.cover);
               }
            }

            this.autoState = this.getChargeOrTotemState();
            this.stepWaitTicks = 0;
            this.aimWaitTicks = 0;
            this.autoComboHit = null;
            break;
         case SEL_CHARGE:
            int selectedSlotLimit = this.findHotbarGlowstoneSlot();
            if (selectedSlotLimit == -1) {
               this.resetAutoCombo();
               return;
            }

            boolean anchorAutoFlag = !FloorMathUtilsBlock.canInstanceWorld(this.anchor);
            boolean of = mc.level.getBlockState(this.anchor).is(Blocks.RESPAWN_ANCHOR);
            if (anchorAutoFlag && !of && this.anchorPlaceSent) {
               this.notifyUser("The server refused the anchor \u2014 stopped before it could ghost");
               this.resetAutoCombo();
               return;
            }

            if (!of) {
               if (++this.stepWaitTicks > this.confirmTimeoutSetting.getValue()) {
                  this.resetAutoCombo();
               }

               return;
            }

            if (!this.isHitReachableFromEye(this.autoComboHit)) {
               this.autoComboHit = this.findAnchorClickHit(this.anchor);
            }

            if (this.autoComboHit == null) {
               this.notifyUser("No face of the anchor you can legally click to charge it");
               this.resetAutoCombo();
               return;
            }

            this.selectHotbarSlot(selectedSlotLimit, "auto-charge");
            this.rotateToward(this.autoComboHit.getLocation());
            if (anchorAutoFlag) {
               this.autoState = SafeAnchor.AutoState.CHARGE;
            } else if (++this.stepWaitTicks > this.confirmTimeoutSetting.getValue()) {
               this.resetAutoCombo();
            }
            break;
         case CHARGE:
            int hotbarGlowstoneSlot4 = this.findHotbarGlowstoneSlot();
            if (hotbarGlowstoneSlot4 == -1) {
               this.resetAutoCombo();
               return;
            }

            BlockHitResult autoAnchor = this.isHitReachableFromEye(this.autoComboHit) ? this.autoComboHit : this.findAnchorClickHit(this.anchor);
            if (autoAnchor == null) {
               this.resetAutoCombo();
               return;
            }

            this.selectHotbarSlot(hotbarGlowstoneSlot4, "auto-charge");
            BlockHitResult aimUntilReady3 = this.aimUntilReady(autoAnchor, this.getClickableAimHit(this.anchor, false));
            if (aimUntilReady3 == null) {
               this.abortIfAimStalled(true);
               return;
            }

            this.clickBlockAndMarkAge(aimUntilReady3, "charge");
            this.autoComboHit = autoAnchor;
            this.autoState = SafeAnchor.AutoState.SEL_TOTEM;
            this.stepWaitTicks = 0;
            break;
         case SEL_TOTEM:
            if (!this.isHitReachableFromEye(this.autoComboHit)) {
               this.autoComboHit = this.findAnchorClickHit(this.anchor);
            }

            if (this.autoComboHit == null) {
               this.resetAutoCombo();
               return;
            }

            this.rotateToward(this.autoComboHit.getLocation());
            int totemAutoValue = this.findTotemSlot();
            if (totemAutoValue == -1) {
               if (++this.stepWaitTicks <= this.confirmTimeoutSetting.getValue()) {
                  return;
               }

               if (!mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) || AutoInventoryTotem.isSlotInPendingSwap(40)) {
                  this.notifyUser("No totem in hand \u2014 detonation refused");
                  this.resetAutoCombo();
                  return;
               }

               totemAutoValue = this.totemSlot.getValue() - 1;
               if (mc.player.getInventory().getItem(totemAutoValue).is(Items.GLOWSTONE)) {
                  totemAutoValue = this.findDetonateItemSlot();
               }

               if (totemAutoValue == -1) {
                  this.notifyUser("Glowstone in the Totem Slot would charge the anchor instead of detonating it");
                  this.resetAutoCombo();
                  return;
               }
            }

            this.autoTotemSlot = totemAutoValue;
            this.selectHotbarSlot(totemAutoValue, "auto-totem");
            if (FloorMathUtilsBlock.canInstanceWorld(this.anchor) || this.cover != null && FloorMathUtilsBlock.canInstanceWorld(this.cover)) {
               if (++this.stepWaitTicks > this.confirmTimeoutSetting.getValue()) {
                  this.notifyUser("No answer from the server for the charge \u2014 stopped (raise Confirm Timeout on high ping)");
                  this.resetAutoCombo();
               }

               return;
            }

            if (this.getAnchorCharges() <= 0) {
               boolean of2 = mc.level.getBlockState(this.anchor).is(Blocks.RESPAWN_ANCHOR);
               if (!this.chargeRetried && of2) {
                  this.chargeRetried = true;
                  this.autoState = SafeAnchor.AutoState.SEL_CHARGE;
                  this.stepWaitTicks = 0;
                  this.autoComboHit = null;
               } else {
                  if (of2) {
                     this.notifyUser("The server refused the anchor charge 2 times \u2014 stopped, no more clicks on it");
                  }

                  this.resetAutoCombo();
               }

               return;
            }

            this.anchorCharged = true;
            if (this.coverPlaceSent && !this.coverRetried && !mc.level.getBlockState(this.cover).is(Blocks.GLOWSTONE)) {
               this.coverRetried = true;
               this.coverPlaceSent = false;
               this.cover = this.findCoverPos(this.anchor);
               if (this.cover != null) {
                  this.autoState = SafeAnchor.AutoState.SEL_COVER;
                  this.stepWaitTicks = 0;
                  this.autoComboHit = null;
                  return;
               }
            }

            this.autoState = SafeAnchor.AutoState.DETONATE;
            break;
         case DETONATE:
            if (this.getAnchorCharges() == 0) {
               this.resetAutoCombo();
               return;
            }

            if (this.lootSafety.isEnabled() && this.hasLootNear(this.anchor)) {
               this.notifyUser("Loot nearby \u2014 detonation refused");
               this.resetAutoCombo();
               return;
            }

            boolean anchorAutoFlag2 = this.autoTotemSlot >= 0 && mc.player.getInventory().getItem(this.autoTotemSlot).is(Items.TOTEM_OF_UNDYING);
            if (!anchorAutoFlag2 && !mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
               this.autoState = SafeAnchor.AutoState.SEL_TOTEM;
               this.stepWaitTicks = 0;
               return;
            }

            BlockHitResult blockHitResult3 = this.isHitReachableFromEye(this.autoComboHit) ? this.autoComboHit : this.findAnchorClickHit(this.anchor);
            if (blockHitResult3 == null) {
               this.resetAutoCombo();
               return;
            }

            this.selectHotbarSlot(this.autoTotemSlot, "auto-totem");
            BlockHitResult aimUntilReady4 = this.aimUntilReady(blockHitResult3, this.getClickableAimHit(this.anchor, true));
            if (aimUntilReady4 == null) {
               this.abortIfAimStalled(true);
               return;
            }

            this.clickBlockAndMarkAge(aimUntilReady4, "detonate");
            this.resetAutoCombo();
      }
   }

   public SafeAnchor() {
      super("Safe Anchor", IconsPngType.COMBAT);
      this.swapBackToAnchor = new BooleanSetting(
         "Swap Back To Anchor",
         "After a detonation, restore your held slot to the respawn anchor (if one is in your hotbar) instead of the item you had before, so you can place the next anchor without pressing the slot key yourself. Off = restore your original slot.",
         true
      );
      this.confirmTimeoutSetting = new IntegerSetting(
         "Confirm Timeout",
         "Max ticks to wait for the server to confirm a placed block before retry/abort (raise for high ping). Nothing is charged or detonated on a block the server hasn't confirmed.",
         10,
         2,
         40
      );
      this.autoAnchorMode = new BooleanSetting(
         "Auto Anchor",
         "Run the WHOLE anchor combo on a single Trigger Key press instead of shielding an already-charged anchor with right-click: place a respawn anchor on the block you're looking at, charge it with glowstone, drop a glowstone cover between you and the blast, swap to your Totem Slot and detonate \u2014 all automatically. The press latches, so it finishes even if you let go of the key; presses while a combo is still running are ignored (one press = one anchor).",
         false
      );
      this.triggerKey = new KeybindSetting(
         "Trigger Key",
         "Auto Anchor only: press this key or mouse button to fire the full place \u2192 charge \u2192 cover \u2192 totem \u2192 detonate combo on the block under your crosshair. Default V.",
         86
      );
      this.totemSlot = new IntegerSetting(
         "Totem Slot",
         "Auto Anchor only: hotbar slot (1-9) to switch to for the detonation \u2014 keep a totem here so the blast can't kill you. The combo never detonates without a totem in hand: if this slot is empty (the last blast popped it) it uses any other hotbar totem, or waits a few ticks for Auto Inventory Totem's refill. Keep it equal to that module's Reserve Slot so the refill lands here.",
         9,
         1,
         9
      );
      this.placeCover = new BooleanSetting(
         "Place Cover",
         "Auto Anchor only: after charging, drop a glowstone block between you and the anchor to soak the blast (needs a 2nd glowstone beyond the one used to charge; skipped if there's no room).",
         true
      );
      this.lootSafety = new BooleanSetting(
         "Loot Safety",
         "Auto Anchor only: refuse to detonate when dropped armour, a sword, or TNT is lying within 10 blocks of the anchor, so the blast can't destroy valuable loot.",
         true
      );
      this.fastCombo = new BooleanSetting(
         "Fast Combo",
         "Auto Anchor only: do each step's slot swap, aim and click on the SAME tick \u2014 the anchor explodes 3 ticks after the press (4 with Place Cover) plus your ping instead of 6 (8): the charge waits for the server to confirm the anchor and the detonation waits for it to confirm the charge, so a refused block stops the combo instead of leaving a ghost. Every click waits until the look the server already has really points at the block face it clicks (turns are capped per tick), so a big turn adds a tick or two. Packet order stays vanilla (the slot change is sent right before the click, like pressing a number key and right-clicking together) and the rotation on the movement packet after each click looks at the clicked block. Turn OFF if you ever see RotationPlace flags: the slower sequence also aims a full tick ahead of every click.",
         true
      );
      this.glowstoneTimeout = new GlowstoneTimeout();
      this.shieldGlowstoneSlot = -1;
      this.detonateItemSlot = -1;
      this.originalSlot = -1;
      this.previousShieldState = GlowstoneTimeout.State.IDLE;
      this.lastProcessedAgeTicks = Integer.MIN_VALUE;
      this.lastPlayerAgeTicks = Integer.MIN_VALUE;
      this.lastInteractAgeTicks = Integer.MIN_VALUE;
      this.autoState = SafeAnchor.AutoState.IDLE;
      this.autoTotemSlot = -1;
      this.wasTriggerKeyPressed = true;
      this.addSettings(
         new ConfigSetting[]{
            this.autoAnchorMode,
            this.triggerKey,
            this.totemSlot,
            this.placeCover,
            this.lootSafety,
            this.fastCombo,
            this.rotationMode,
            this.macroFallback,
            this.swapBackToAnchor,
            this.confirmTimeoutSetting
         }
      );
   }

   private BlockHitResult clampHitToInteractionRange(BlockHitResult posSide) {
      if (posSide == null) {
         return null;
      } else {
         Vec3 eyePos = mc.player.getEyePosition();
         double rangeInteraction = BlockPosUtilsRespawn.getRangeInteraction();
         if (eyePos.distanceToSqr(posSide.getLocation()) <= rangeInteraction * rangeInteraction) {
            return posSide;
         } else {
            Vec3 clampOffset = clampPointOnFace(posSide.getBlockPos(), posSide.getDirection(), eyePos);
            return eyePos.distanceToSqr(clampOffset) > rangeInteraction * rangeInteraction ? null : new BlockHitResult(clampOffset, posSide.getDirection(), posSide.getBlockPos(), false);
         }
      }
   }

   private boolean isValidShieldPos(BlockPos pos, BlockPos pos2) {
      return !isPlayerBlocking(pos2) && this.findPlacementHit(pos2, pos) != null && this.hasUnobstructedFaceTo(pos, pos2);
   }

   private int getAnchorCharges() {
      BlockState blockState = mc.level.getBlockState(this.anchor);
      return blockState.is(Blocks.RESPAWN_ANCHOR) ? blockState.getValue(RespawnAnchorBlock.CHARGE) : 0;
   }

   private void reportShieldFailure(String glowstoneRefusedText) {
      if ("NO_GLOWSTONE".equals(glowstoneRefusedText)) {
         this.notifyUser("No glowstone in hotbar");
      } else if ("AIM_TIMEOUT".equals(glowstoneRefusedText)) {
         this.notifyUser(this.describeAimFailure(this.detonatePhaseActive));
      } else if ("GLOWSTONE_REFUSED".equals(glowstoneRefusedText)) {
         this.notifyUser("Server refused the shield glowstone twice \u2014 it would have been a ghost block");
      }
   }

   private BlockHitResult findPlacementHit(BlockPos pos, BlockPos pos2) {
      if (this.isReplaceableAir(pos) && this.hasSolidOutline(pos)) {
         return this.findBestFaceClick(pos);
      } else {
         Vec3 eyePos = mc.player.getEyePosition();
         Vec3 rotationVec = mc.player.getViewVector(1.0F);
         BlockHitResult posSide = this.clampHitToInteractionRange(
            BlockPosUtilsRespawn.getOffsetManhattan(pos, pos2, eyePos, rotationVec, BlockPosUtilsRespawn.getRangeInteraction(), RANDOM)
         );
         if (!this.isPlacementHitValid(posSide)) {
            posSide = this.clampHitToInteractionRange(BlockPosUtilsRespawn.getOffsetManhattan(pos, pos2, eyePos, rotationVec, 5.0, RANDOM));
         }

         if (!this.isPlacementHitValid(posSide)) {
            posSide = this.findBestSupportClick(pos, pos2);
         }

         return posSide;
      }
   }

   private static double clampInsideFace(double value, double clampValue, double clampValue2, double clampBound) {
      return Mth.clamp(value, Math.min(clampValue + 0.1, clampBound), Math.max(clampValue2 - 0.1, clampBound));
   }

   private SafeAnchor.AutoState getChargeOrTotemState() {
      return this.anchorCharged ? SafeAnchor.AutoState.SEL_TOTEM : SafeAnchor.AutoState.SEL_CHARGE;
   }

   private static BlockPos getCoverPosByIndex(BlockPos pos, int blockPosValue) {
      return BlockPosUtilsRespawn.getBlockPos(pos, blockPosValue);
   }

   private String describeAimFailure(boolean rotationCrouchingFlag) {
      if (rotationCrouchingFlag && mc.player != null && mc.player.isShiftKeyDown()) {
         return "Stop crouching \u2014 a crouched click can't charge or detonate an anchor";
      } else {
         return "Off".equals(this.rotationMode.getCurrentOption()) && !this.autoAnchorMode.isEnabled()
            ? "Rotation is Off \u2014 it only clicks when your own crosshair is on the block"
            : "Couldn't turn to the block in time \u2014 another module is holding the rotation";
      }
   }

   public boolean isBusyForMacro(BlockPos pos2) {
      return this.isEnabled() && this.isShieldOrComboRunning();
   }

   private void clickBlockAndMarkAge(BlockHitResult blockHitResult, String ageText) {
      this.rotateToward(blockHitResult.getLocation());
      this.selfInteracting = true;

      try {
         mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, blockHitResult);
      } finally {
         this.selfInteracting = false;
      }

      this.lastInteractAgeTicks = mc.player.tickCount;
      this.clickedThisTick = true;
   }

   private void advanceAutoCombo() {
      SafeAnchor.AutoState autoState = this.autoState;
      this.tickAutoCombo();
      if (this.fastCombo.isEnabled() && !this.clickedThisTick && this.autoState != autoState && isClickingState(this.autoState)) {
         this.tickAutoCombo();
      }
   }

   private BlockHitResult getClickableAimHit(BlockPos pos, boolean blockHitFlag) {
      return this.canClickThisTick() && !FloorMathUtilsBlock.canInstanceWorld(pos) && !this.isDetonateClickBlocked(pos, blockHitFlag) ? this.getAimedHitAt(pos) : null;
   }

   @Override
   protected void onPacketReceive(AutoVanish autoVanish) {
   }

   public boolean isMacroFallbackPos(BlockPos pos2) {
      return this.macroFallback.isEnabled() && pos2 != null && pos2.equals(this.macroFallbackPos);
   }

   private void tickAutoAnchorMode() {
      if (this.glowstoneTimeout.getProtectionDetonateType() != GlowstoneTimeout.State.IDLE) {
         this.glowstoneTimeout.updateTimeoutAim();
         this.resetShieldState();
         this.previousShieldState = GlowstoneTimeout.State.IDLE;
      }

      if (mc.screen != null) {
         this.resetAutoCombo();
      } else {
         this.clickedThisTick = false;
         boolean explodeSpawnFlag = this.isTriggerKeyPressed();
         boolean anchorExplodeFlag = explodeSpawnFlag && !this.wasTriggerKeyPressed;
         this.wasTriggerKeyPressed = explodeSpawnFlag;
         if (this.autoState != SafeAnchor.AutoState.IDLE) {
            this.advanceAutoCombo();
         } else if (anchorExplodeFlag) {
            if (!AutoInventoryTotem.isHandSwapSlotActive()) {
               if (!BlockPosUtilsRespawn.isRegistryWorld()) {
                  this.notifyUser("Respawn anchors don't explode in the Nether \u2014 the click would only set your spawn");
               } else if (this.findHotbarAnchorSlot() == -1 || this.findHotbarGlowstoneSlot() == -1) {
                  this.notifyUser("Need a respawn anchor + glowstone in the hotbar");
               } else if (this.trySelectAnchorTarget()) {
                  if (this.autoComboHit == null) {
                     this.notifyUser("No block face you can legally click to place the anchor there");
                     this.resetAutoCombo();
                  } else {
                     this.selectHotbarSlot(this.findHotbarAnchorSlot(), "auto-anchor");
                     this.rotateToward(this.autoComboHit.getLocation());
                     this.autoState = SafeAnchor.AutoState.PLACE_ANCHOR;
                     this.stepWaitTicks = 0;
                     if (this.fastCombo.isEnabled()) {
                        this.tickAutoCombo();
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isPlacementHitValid(BlockHitResult blockHitResult) {
      if (blockHitResult == null) {
         return false;
      } else {
         return this.isReplaceableAir(blockHitResult.getBlockPos())
            ? this.hasSolidOutline(blockHitResult.getBlockPos()) && this.isHitReachableFromEye(blockHitResult)
            : (BlockPosUtilsRespawn.canPosBlock(blockHitResult, mc.player.getEyePosition(), 5.0) || this.isFaceFacingEye(blockHitResult))
               && this.isClickableSupportBlock(blockHitResult.getBlockPos())
               && this.isHitClickable(blockHitResult);
      }
   }

   private Vec3 getLookDirection() {
      return MathClampUtils.getCosSin(MathClampUtils.getYaw(), MathClampUtils.getClamp());
   }

   public boolean isShieldOrComboRunning() {
      return this.isEnabled()
         && (this.glowstoneTimeout.getProtectionDetonateType() != GlowstoneTimeout.State.IDLE || this.autoState != SafeAnchor.AutoState.IDLE);
   }

   private boolean isUsingFoodOrShield() {
      boolean handStackFlag = mc.player.getMainHandItem().getItem().components().has(DataComponents.FOOD)
         || mc.player.getOffhandItem().getItem().components().has(DataComponents.FOOD);
      boolean handStackFlag2 = mc.player.getMainHandItem().getItem() instanceof ShieldItem
         || mc.player.getOffhandItem().getItem() instanceof ShieldItem;
      return (handStackFlag || handStackFlag2) && this.isUseButtonHeld();
   }

   private BlockHitResult findBestFaceClick(BlockPos pos) {
      Vec3 eyePos = mc.player.getEyePosition();
      Vec3 vec3d = this.getLookDirection();
      BlockHitResult productDot = null;
      double productDotValue = -2.0;

      for (Direction direction : Direction.values()) {
         Vec3 minMax = this.getFaceClickPoint(pos, direction, eyePos);
         if (minMax != null) {
            BlockHitResult blockHitResult = new BlockHitResult(minMax, direction, pos, false);
            if (this.isFaceFacingEye(blockHitResult) && this.isHitClickable(blockHitResult)) {
               double dotProduct = minMax.subtract(eyePos).normalize().dot(vec3d);
               if (dotProduct > productDotValue) {
                  productDotValue = dotProduct;
                  productDot = blockHitResult;
               }
            }
         }
      }

      return productDot;
   }

   private void rotateToward(Vec3 vec) {
      if (mc.player != null) {
         Vec3 subtract = this.compensateForPlayerMotion(vec);
         String formatText = this.rotationMode.getCurrentOption();
         boolean booleanValue = this.autoAnchorMode.isEnabled();
         if ("Off".equals(formatText) && booleanValue) {
            formatText = "Silent";
            if (!this.rotationOffNoticeShown) {
               this.rotationOffNoticeShown = true;
               this.notifyUser("Auto Anchor: Rotation=Off runs Silent + move-fix (keep moving) \u2014 Visible if you flag while sprinting");
            }
         }

         switch (formatText) {
            case "Visible":
               if (booleanValue) {
                  MathClampUtils.handleInstanceEye(this, subtract, 90, false, false, true);
               } else {
                  MathClampUtils.handleInstanceEye(this, subtract, 90, false);
               }
               break;
            case "Silent":
               if (booleanValue) {
                  MathClampUtils.handleInstanceEye(this, subtract, 90, true, true, false);
               } else {
                  MathClampUtils.handleInstanceEye(this, subtract, 90, true, false, true);
               }
         }
      }
   }

   private int findHotbarAnchorSlot() {
      Inventory inventory = mc.player.getInventory();

      for (int i = 0; i < 9; i++) {
         if (inventory.getItem(i).is(Items.RESPAWN_ANCHOR)) {
            return i;
         }
      }

      return -1;
   }

   private int findTotemSlot() {
      Inventory inventory = mc.player.getInventory();
      int undyingStack = this.totemSlot.getValue() - 1;
      if (inventory.getItem(undyingStack).is(Items.TOTEM_OF_UNDYING) && !AutoInventoryTotem.isSlotInPendingSwap(undyingStack)) {
         return undyingStack;
      } else {
         for (int i = 0; i < 9; i++) {
            if (inventory.getItem(i).is(Items.TOTEM_OF_UNDYING) && !AutoInventoryTotem.isSlotInPendingSwap(i)) {
               return i;
            }
         }

         return -1;
      }
   }

   private boolean isClickableSupportBlock(BlockPos pos2) {
      if (!this.isReplaceableAir(pos2) && !FloorMathUtilsBlock.canInstanceWorld(pos2)) {
         BlockState blockState = mc.level.getBlockState(pos2);
         return this.getOutlineBox(pos2) == null ? false : mc.player.isShiftKeyDown() || !this.isInteractableBlock(blockState, pos2);
      } else {
         return false;
      }
   }

   private static double clampInsideRange(double safeAnchorBound, double safeAnchorValue, double safeAnchorValue2) {
      double min3 = Math.min(0.15, Math.max(0.0, (safeAnchorValue2 - safeAnchorValue) / 2.0 - 0.01));
      return Math.max(safeAnchorValue + min3, Math.min(safeAnchorValue2 - min3, safeAnchorBound));
   }

   private void clickDetonateAnchor() {
      if (this.detonate != null && mc.gameMode != null && this.detonateAnchorHit != null) {
         this.interactAndRecordAge(this.detonateAnchorHit, "DETONATE");
         this.detonateClicked = true;
      }
   }

   private static boolean isClickingState(SafeAnchor.AutoState autoState) {
      return autoState == SafeAnchor.AutoState.PLACE_ANCHOR
         || autoState == SafeAnchor.AutoState.CHARGE
         || autoState == SafeAnchor.AutoState.PLACE_COVER
         || autoState == SafeAnchor.AutoState.DETONATE;
   }

   private void resetAutoCombo() {
      this.autoState = SafeAnchor.AutoState.IDLE;
      this.anchor = null;
      this.cover = null;
      this.autoComboHit = null;
      this.autoTotemSlot = -1;
      this.stepWaitTicks = 0;
      this.aimWaitTicks = 0;
      this.anchorPlaceSent = false;
      this.coverPlaceSent = false;
      this.anchorCharged = false;
      this.chargeRetried = false;
      this.coverRetried = false;
   }

   private static Vec3 clampPointOnFace(BlockPos pos, Direction direction, Vec3 vec) {
      Vec3 add = Vec3.atCenterOf(pos).add(direction.getStepX() * 0.5, direction.getStepY() * 0.5, direction.getStepZ() * 0.5);
      Axis axis = direction.getAxis();
      return new Vec3(
         axis == Axis.X ? add.x : Mth.clamp(vec.x, add.x - 0.45, add.x + 0.45),
         axis == Axis.Y ? add.y : Mth.clamp(vec.y, add.y - 0.45, add.y + 0.45),
         axis == Axis.Z ? add.z : Mth.clamp(vec.z, add.z - 0.45, add.z + 0.45)
      );
   }

   private boolean isReplaceableAir(BlockPos pos2) {
      return BlockPosUtilsRespawn.canReplaceableAir(pos2);
   }

   private void trackShieldStateChange() {
      GlowstoneTimeout.State protectionDetonateType = this.glowstoneTimeout.getProtectionDetonateType();
      if (protectionDetonateType == GlowstoneTimeout.State.FAILED && this.previousShieldState != GlowstoneTimeout.State.FAILED) {
         this.reportShieldFailure(this.glowstoneTimeout.getText());
         if (this.detonate != null) {
            this.macroFallbackPos = this.detonate;
         }

         this.glowstoneTimeout.updateTimeoutAim();
         this.resetShieldState();
         this.previousShieldState = GlowstoneTimeout.State.IDLE;
      } else {
         if (protectionDetonateType == GlowstoneTimeout.State.DONE && this.previousShieldState != GlowstoneTimeout.State.DONE && this.detonateClicked) {
            this.resyncAnchorMacroSlot();
         }

         this.previousShieldState = protectionDetonateType;
         if (protectionDetonateType == GlowstoneTimeout.State.IDLE) {
            this.resetShieldState();
         }
      }
   }

   private boolean isHitReachableFromEye(BlockHitResult blockHitResult) {
      return blockHitResult != null && (BlockPosUtilsRespawn.canSidePos(blockHitResult, mc.player.getEyePosition(), 5.0) || this.isFaceFacingEye(blockHitResult)) && this.isHitClickable(blockHitResult);
   }

   private boolean isFaceFacingEye(BlockHitResult blockHitResult) {
      if (blockHitResult == null) {
         return false;
      } else {
         AABB offset = this.getOutlineBox(blockHitResult.getBlockPos());
         if (offset == null) {
            return false;
         } else {
            Vec3 eyePos = mc.player.getEyePosition();

            double posLimit = switch (blockHitResult.getDirection()) {
               case DOWN -> offset.minY - eyePos.y;
               case UP -> eyePos.y - offset.maxY;
               case NORTH -> offset.minZ - eyePos.z;
               case SOUTH -> eyePos.z - offset.maxZ;
               case WEST -> offset.minX - eyePos.x;
               case EAST -> eyePos.x - offset.maxX;
            };
            return posLimit >= 0.1;
         }
      }
   }

   private boolean hasSolidOutline(BlockPos pos2) {
      return !mc.level.getBlockState(pos2).isAir() && this.getOutlineBox(pos2) != null;
   }

   private boolean canClickThisTick() {
      return mc.player != null
         && mc.player.tickCount != this.lastPlayerAgeTicks
         && mc.player.tickCount != this.lastInteractAgeTicks
         && AnchorMacroUtils.canInteractAt(ClientThreadUtils.getTime());
   }

   private boolean isCoverPlaceable() {
      return this.cover != null && this.isReplaceableAir(this.cover) && this.canPlaceGlowstoneAt(this.cover) && !isPlayerBlocking(this.cover);
   }

   @Override
   public void onEnable() {
      this.resetAllState();
   }

   private boolean hasUnobstructedFaceTo(BlockPos pos, BlockPos pos2) {
      Vec3 eyePos = mc.player.getEyePosition();
      AABB box = new AABB(pos2);
      double rangeInteraction = BlockPosUtilsRespawn.getRangeInteraction();

      for (Direction direction : Direction.values()) {
         if (!pos.relative(direction).equals(pos2)) {
            Vec3 add = Vec3.atCenterOf(pos).add(direction.getStepX() * 0.5, direction.getStepY() * 0.5, direction.getStepZ() * 0.5);
            double offsetRaycastValue = (eyePos.x - add.x) * direction.getStepX() + (eyePos.y - add.y) * direction.getStepY() + (eyePos.z - add.z) * direction.getStepZ();
            if (!(offsetRaycastValue < 0.1)) {
               Vec3 vec3d = eyePos.distanceToSqr(add) <= rangeInteraction * rangeInteraction ? add : clampPointOnFace(pos, direction, eyePos);
               if (!(eyePos.distanceToSqr(vec3d) > rangeInteraction * rangeInteraction) && !box.clip(eyePos, vec3d).isPresent()) {
                  BlockHitResult raycast = mc.level
                     .clip(new ClipContext(eyePos, vec3d, Block.OUTLINE, Fluid.NONE, mc.player));
                  if (raycast == null || raycast.getType() == Type.MISS || raycast.getBlockPos().equals(pos)) {
                     return true;
                  }
               }
            }
         }
      }

      return false;
   }

   private void selectDetonateTarget() {
      HitResult crosshairTarget = mc.hitResult;
      if (crosshairTarget != null && crosshairTarget.getType() == Type.BLOCK) {
         BlockPos detonate = ((BlockHitResult)crosshairTarget).getBlockPos();
         BlockState blockState = mc.level.getBlockState(detonate);
         if (blockState.is(Blocks.RESPAWN_ANCHOR)) {
            if (blockState.getValue(RespawnAnchorBlock.CHARGE) != 0) {
               if (!detonate.equals(this.macroFallbackPos)) {
                  if (BlockPosUtilsRespawn.isRegistryWorld()) {
                     this.detonate = detonate;
                     GlowstoneTimeout.CoverPlan defaultBounding = this.planGlowstoneCover(this.detonate, pos -> this.isValidShieldPos(this.detonate, pos));
                     this.shieldBlockPos = defaultBounding.isFlag() ? getCoverPosByIndex(this.detonate, defaultBounding.index()) : null;
                     this.shieldableBlocked = defaultBounding.isShieldableBlocked();
                     this.glowstone = this.shieldBlockPos == null ? null : this.findPlacementHit(this.shieldBlockPos, this.detonate);
                     this.originalSlot = mc.player.getInventory().getSelectedSlot();
                     this.detonateDelayTicks = this.confirmTimeoutSetting.getValue() + RANDOM.nextInt(3);
                  }
               }
            }
         }
      }
   }

   private void resetShieldState() {
      this.detonate = null;
      this.shieldBlockPos = null;
      this.shieldableBlocked = false;
      this.glowstone = null;
      this.detonateAimHit = null;
      this.shieldPlaceHit = null;
      this.detonateAnchorHit = null;
      this.shieldGlowstoneSlot = -1;
      this.detonateItemSlot = -1;
      this.originalSlot = -1;
      this.detonateDelayTicks = 0;
      this.shieldPlaceSent = false;
      this.detonatePhaseActive = false;
      this.detonateClicked = false;
   }

   private boolean isHitInBlockRange(BlockHitResult blockHitResult) {
      double minBlockInteractionRange = Math.min(4.5, mc.player.blockInteractionRange());
      return blockHitResult != null && mc.player.getEyePosition().distanceToSqr(blockHitResult.getLocation()) <= minBlockInteractionRange * minBlockInteractionRange;
   }

   private BlockPos findCoverPos(BlockPos pos) {
      GlowstoneTimeout.CoverPlan defaultBounding = this.planGlowstoneCover(pos, anchorx -> this.isValidShieldPos(pos, anchorx));
      return defaultBounding.isFlag() && !defaultBounding.isShieldableBlocked() ? getCoverPosByIndex(pos, defaultBounding.index()) : null;
   }

   private boolean isTriggerKeyPressed() {
      int pressedValue = this.triggerKey.getKeyCode();
      if (pressedValue < 0) {
         return false;
      } else {
         return PageRaltUtils.canFlag(pressedValue)
            ? GLFW.glfwGetMouseButton(mc.getWindow().handle(), PageRaltUtils.getValue(pressedValue)) == 1
            : InputConstants.isKeyDown(mc.getWindow(), pressedValue);
      }
   }

   private static boolean isPlayerBlocking(BlockPos pos) {
      return FloorMathUtilsBlock.canInterpolatorLerped(pos, FloorMathUtilsBlock.getValueInt());
   }

   @Override
   public void onReset() {
      if (mc.player != null && mc.level != null && mc.gameMode != null) {
         int age = mc.player.tickCount;
         if (age != this.lastProcessedAgeTicks) {
            this.lastProcessedAgeTicks = age;
            if (this.autoAnchorMode.isEnabled()) {
               this.tickAutoAnchorMode();
            } else {
               if (this.autoState != SafeAnchor.AutoState.IDLE) {
                  this.resetAutoCombo();
               }

               if (mc.screen == null && !this.isUsingFoodOrShield()) {
                  boolean handleGlfw = this.isUseButtonHeld();
                  if (!handleGlfw) {
                     this.macroFallbackPos = null;
                  }

                  if (this.glowstoneTimeout.getProtectionDetonateType() == GlowstoneTimeout.State.IDLE && handleGlfw) {
                     this.selectDetonateTarget();
                  }

                  if (this.detonate != null && handleGlfw) {
                     mc.options.keyUse.setDown(false);
                  }

                  this.executeShieldAction(this.glowstoneTimeout.getGlowstoneTimeout(this.buildShieldSignals(handleGlfw)));
                  this.trackShieldStateChange();
               } else {
                  this.executeShieldAction(this.glowstoneTimeout.getGlowstoneTimeout(this.createInactiveSignals()));
                  this.trackShieldStateChange();
               }
            }
         }
      } else {
         this.resetAllState();
      }
   }

   public boolean shouldMacroDefer(BlockPos pos2) {
      return !this.autoAnchorMode.isEnabled() ? !this.isMacroFallbackPos(pos2) : this.autoState != SafeAnchor.AutoState.IDLE || !this.macroFallback.isEnabled();
   }

   private void notifyUser(String safeAnchorText) {
      if (!Notifications.isInstanceBase()) {
         if (mc.player != null) {
            com.matrix.client.compat.CompatMessages.send(mc.player, Component.literal("\u00a77[Safe Anchor]\u00a7r " + safeAnchorText), false);
         }
      } else {
         DisabledEnabled.getInstance().handleDisabledEnabled("SafeAnchor", safeAnchorText, false);
      }
   }

   private Vec3 compensateForPlayerMotion(Vec3 vec) {
      Vec3 vec3d = new Vec3(
         mc.player.getX() - mc.player.xo,
         mc.player.getY() - mc.player.yo,
         mc.player.getZ() - mc.player.zo
      );
      return vec3d.lengthSqr() > 1.0 ? vec : vec.subtract(vec3d);
   }

   private static boolean isDetonateItem(ItemStack itemStack) {
      return BlockPosUtilsRespawn.canRespawnGlowstone(itemStack);
   }

   private static enum AutoState {
      IDLE,
      PLACE_ANCHOR,
      SEL_COVER,
      PLACE_COVER,
      SEL_CHARGE,
      CHARGE,
      SEL_TOTEM,
      DETONATE;
   }
}

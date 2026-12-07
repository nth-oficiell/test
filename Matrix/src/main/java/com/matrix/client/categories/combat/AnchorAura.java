package com.matrix.client.categories.combat;

import com.matrix.client.utils.FrameSnapshot;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.categories.movement.Freecam;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ColorSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.utils.CrystalDamage;
import com.matrix.client.config.FriendNameStore;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.world.MathClampUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class AnchorAura extends Module {
   private static final float ANCHOR_POWER = 5.0F;
   private static final int DETONATE_STEP = 1;
   private static final int CHARGE_STEP = 2;
   private static final int PLACE_STEP = 3;
   private static final int ACTION_COOLDOWN_TICKS = 1;

   private final DoubleSetting range = new DoubleSetting("Range", "Max click distance to an anchor cell, in blocks.", 4.5, 3.0, 6.0, 0.1);
   private final DoubleSetting minDamage = new DoubleSetting("Min Damage", "Minimum damage the blast must deal to the target.", 6.0, 0.0, 20.0, 0.5);
   private final DoubleSetting maxSelfDamage = new DoubleSetting("Max Self Damage", "Blasts that would hurt you more than this are skipped.", 6.0, 0.0, 20.0, 0.5);
   private final BooleanSetting autoPlace = new BooleanSetting("Auto Place", "Places a respawn anchor near the target when none is charged.", true);
   private final BooleanSetting switchBack = new BooleanSetting("Switch Back", "Returns to your previous hotbar slot after acting.", true);
   private final BooleanSetting render = new BooleanSetting("Render", "Highlights the anchor cell being used.", true);
   private final ColorSetting renderColor = new ColorSetting("Render Color", "Color of the anchor highlight.", -26052);
   private BlockPos plannedCell;
   private long plannedCellTick;
   private long lastActionTick = -100L;

   public AnchorAura() {
      super("Anchor Aura", IconsPngType.COMBAT);
      this.addSettings(
         new ConfigSetting[]{
            this.range, this.minDamage, this.maxSelfDamage, this.autoPlace, this.switchBack, this.render, this.renderColor
         }
      );
   }

   @Override
   protected void onEnable() {
      this.resetState();
   }

   @Override
   protected void onDisable() {
      this.restoreSlot();
      this.resetState();
   }

   private void resetState() {
      this.plannedCell = null;
      this.plannedCellTick = -100L;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.level == null || mc.gameMode == null) {
         return;
      }

      if (mc.screen != null || mc.player.isUsingItem()) {
         return;
      }

      Module crystal = ModuleRegistry.getModule(CrystalAura.class);
      if (crystal != null && crystal.isEnabled()) {
         return;
      }

      if (Freecam.isBaseInstance() || Freecam.isInstanceFlag()) {
         return;
      }

      // A respawn anchor only detonates when it cannot set the spawn: skip those dimensions.
      if (mc.level.environmentAttributes().getValue(EnvironmentAttributes.RESPAWN_ANCHOR_WORKS, mc.player.blockPosition())) {
         this.restoreSlot();
         return;
      }

      long time = ClientThreadUtils.getTime();
      if (time - this.lastActionTick < ACTION_COOLDOWN_TICKS) {
         return;
      }

      Player self = mc.player;
      Vec3 eye = self.getEyePosition();
      Player target = this.findTarget(eye);
      if (target == null) {
         this.restoreSlot();
         return;
      }

      int radius = Math.max(1, Math.round((float)this.range.getValue()));
      int verticalRadius = Math.max(1, Math.min(radius, 3));
      double maxDistanceSquared = Math.pow(this.range.getValue() + 0.5D, 2.0D);
      CrystalDamage.Victim selfVictim = new CrystalDamage.Victim(self, Vec3.ZERO);
      CrystalDamage.Victim targetVictim = new CrystalDamage.Victim(target, Vec3.ZERO);
      BlockPos bestDetonate = null;
      float bestDetonateDamage = Float.NEGATIVE_INFINITY;
      BlockPos bestCharge = null;
      float bestChargeDamage = Float.NEGATIVE_INFINITY;
      BlockPos bestPlace = null;
      float bestPlaceDamage = Float.NEGATIVE_INFINITY;
      boolean hasGlowstone = SelectedInventoryUtils.getValue(Items.GLOWSTONE) != -1;
      boolean canPlace = this.autoPlace.isEnabled() && hasGlowstone
         && SelectedInventoryUtils.getValue(Items.RESPAWN_ANCHOR) != -1;

      for (BlockPos cell : BlockPos.withinManhattan(target.blockPosition(), radius, verticalRadius, radius)) {
         BlockState state = mc.level.getBlockState(cell);
         boolean anchor = state.is(Blocks.RESPAWN_ANCHOR);
         if (!anchor && (!canPlace || !state.isAir())) {
            continue;
         }

         if (!anchor
            && (!mc.level.getBlockState(cell.below()).isFaceSturdy(mc.level, cell.below(), Direction.UP) || !this.isCellFree(cell))) {
            continue;
         }

         Vec3 center = Vec3.atCenterOf(cell);
         if (eye.distanceToSqr(center) > maxDistanceSquared) {
            continue;
         }

         if (anchor) {
            float damage = targetVictim.damage(center, ANCHOR_POWER, null);
            float selfDamage = selfVictim.damage(center, ANCHOR_POWER, null);
            if (selfDamage > this.maxSelfDamage.getValue() || CrystalDamage.endangers(self, selfDamage)) {
               continue;
            }

            if (damage < this.minDamage.getValue()) {
               continue;
            }

            if (state.getValue(BlockStateProperties.RESPAWN_ANCHOR_CHARGES) > 0) {
               if (damage > bestDetonateDamage) {
                  bestDetonateDamage = damage;
                  bestDetonate = cell.immutable();
               }
            } else if (hasGlowstone && damage > bestChargeDamage) {
               bestChargeDamage = damage;
               bestCharge = cell.immutable();
            }
         } else {
            // Estimate the future blast with the same exposure model as a real anchor instead of
            // the fully-exposed worst case, which rejected every cell next to the player.
            float damage = targetVictim.damage(center, ANCHOR_POWER, null);
            if (damage < this.minDamage.getValue() || damage <= bestPlaceDamage) {
               continue;
            }

            float selfDamage = selfVictim.damage(center, ANCHOR_POWER, null);
            if (selfDamage > this.maxSelfDamage.getValue() || CrystalDamage.endangers(self, selfDamage)) {
               continue;
            }

            bestPlace = cell.immutable();
            bestPlaceDamage = damage;
         }
      }

      // A charged anchor is free damage: detonate it before spending glowstone on another cell.
      BlockPos planned;
      int step;
      if (bestDetonate != null && this.detonatorSlot() != -1) {
         planned = bestDetonate;
         step = DETONATE_STEP;
      } else if (bestCharge != null) {
         planned = bestCharge;
         step = CHARGE_STEP;
      } else {
         planned = bestPlace;
         step = PLACE_STEP;
      }
      if (planned != null) {
         if (this.act(planned, step)) {
            this.lastActionTick = time;
         }

         this.showCell(planned);
         return;
      }

      this.restoreSlot();
   }

   private boolean act(BlockPos cell, int step) {
      int slot = step == PLACE_STEP
         ? SelectedInventoryUtils.getValue(Items.RESPAWN_ANCHOR)
         : (step == CHARGE_STEP ? SelectedInventoryUtils.getValue(Items.GLOWSTONE) : this.detonatorSlot());
      if (slot == -1) {
         return false;
      }

      Vec3 aim = step == PLACE_STEP ? Vec3.atBottomCenterOf(cell) : Vec3.atCenterOf(cell);
      // Silent aim only: block interactions are validated on the server by distance, not by the
      // client look vector, so waiting for the rotation to settle just dropped actions whenever
      // the target moved and the planned cell changed between ticks.
      MathClampUtils.handleInstanceEye(this, aim, 60, true, true, false);

      SelectedInventoryUtils.handleSelectedSlot(slot);
      BlockPos hitPos = step == PLACE_STEP ? cell.below() : cell;
      BlockHitResult hit = new BlockHitResult(aim, Direction.UP, hitPos, false);
      InteractionResult result = mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, hit);
      if (result.consumesAction()) {
         mc.player.swing(InteractionHand.MAIN_HAND);
      }

      // Give the hotbar back immediately instead of leaving it on glowstone for two seconds.
      this.restoreSlot();
      return result.consumesAction();
   }

   /** True when no living entity or crystal sits in the cell (never place an anchor under a player). */
   private boolean isCellFree(BlockPos cell) {
      for (Entity entity : mc.level.getEntities(null, new AABB(cell))) {
         if (entity instanceof LivingEntity || entity instanceof EndCrystal) {
            return false;
         }
      }

      return true;
   }

   private int detonatorSlot() {
      if (mc.player == null) {
         return -1;
      }

      int selected = mc.player.getInventory().getSelectedSlot();
      if (canDetonateWith(mc.player.getInventory().getItem(selected))) {
         return selected;
      }

      // An empty hand is the safest detonation: no item can place a block on the anchor.
      for (int i = 0; i < 9; i++) {
         if (mc.player.getInventory().getItem(i).isEmpty()) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (canDetonateWith(mc.player.getInventory().getItem(i))) {
            return i;
         }
      }

      // A charged anchor detonates from the block's own use before the held item is used, so a
      // hotbar full of blocks is no reason to leave free damage on the table.
      ItemStack held = mc.player.getInventory().getItem(selected);
      return held.is(Items.GLOWSTONE) || held.is(Items.RESPAWN_ANCHOR) ? -1 : selected;
   }

   /** Detonating needs a hand that won't use on the anchor (empty, sword, tool...). */
   private static boolean canDetonateWith(ItemStack stack) {
      if (stack.isEmpty()) {
         return true;
      }

      return !stack.is(Items.GLOWSTONE)
         && !stack.is(Items.RESPAWN_ANCHOR)
         && !(stack.getItem() instanceof BlockItem)
         && !(stack.getItem() instanceof BucketItem);
   }

   private void restoreSlot() {
      if (this.switchBack.isEnabled()) {
         SelectedInventoryUtils.updateSelectedSlot();
      }
   }

   private Player findTarget(Vec3 eye) {
      double limit = this.range.getValue() + 6.0D;
      double limitSquared = limit * limit;
      Player best = null;
      double bestDistance = Double.MAX_VALUE;

      for (Entity entity : FrameSnapshot.entities()) {
         if (entity instanceof Player player
            && player != mc.player
            && player.isAlive()
            && !player.isSpectator()
            && !FriendNameStore.canFlag(player)) {
            double distance = eye.distanceToSqr(player.position());
            if (distance <= limitSquared && distance < bestDistance) {
               best = player;
               bestDistance = distance;
            }
         }
      }

      return best;
   }

   private void showCell(BlockPos cell) {
      this.plannedCell = cell;
      this.plannedCellTick = ClientThreadUtils.getTime();
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.level == null || mc.player == null || !this.render.isEnabled() || this.plannedCell == null) {
         return;
      }

      if (ClientThreadUtils.getTime() - this.plannedCellTick > 20L) {
         this.plannedCell = null;
         return;
      }

      int color = this.renderColor.getColor() & 0xFFFFFF;
      int fillColor = 60 << 24 | color;
      int edgeColor = 255 << 24 | color;
      float sr = (fillColor >> 16 & 0xFF) / 255.0F;
      float sg = (fillColor >> 8 & 0xFF) / 255.0F;
      float sb = (fillColor & 0xFF) / 255.0F;
      float sa = (fillColor >>> 24 & 0xFF) / 255.0F;
      double x1 = this.plannedCell.getX();
      double y1 = this.plannedCell.getY();
      double z1 = this.plannedCell.getZ();
      double x2 = x1 + 1.0D;
      double y2 = y1 + 1.0D;
      double z2 = z1 + 1.0D;
      if (VertexBuilderUtils.canVector(x1 + 0.5D, y1 + 0.5D, z1 + 0.5D, 96.0F)) {
         return;
      }

      float ax1 = VertexBuilderUtils.getAmountX(x1);
      float ax2 = VertexBuilderUtils.getAmountX(x2);
      float ay1 = VertexBuilderUtils.getAmount(y1);
      float ay2 = VertexBuilderUtils.getAmount(y2);
      float az1 = VertexBuilderUtils.getAmountForDouble(z1);
      float az2 = VertexBuilderUtils.getAmountForDouble(z2);
      Matrix4f matrix = VertexBuilderUtils.getMatrix();
      VertexBuilderUtils.handle(matrix, ax1, ay1, az1, ax2, ay2, az2, sr, sg, sb, sa);
      VertexBuilderUtils.handle(matrix, ax1, ay1, az1, ax2, ay2, az2, edgeColor, 2.0F);
      VertexBuilderUtils.updateDrawImmediate();
   }
}

package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.world.MathClampUtils;
import ai.auth.Module;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Mace aura: picks the closest target itself, swaps to the mace, aims silently, builds the fall
 * (jump and/or wind charge), and only smashes once the fall distance makes the mace hit worth it.
 *
 * The smash bonus comes from the fall distance the server sees, so the module waits in the air
 * instead of spamming hits on the ground.
 */
public class MaceAura extends Module {
   private final DoubleSetting range = new DoubleSetting("Range", "Maximum distance to the target", 4.0, 2.0, 6.0, 0.1);
   private final DoubleSetting minFall = new DoubleSetting("Min Fall", "Fall distance required for a smash", 1.0, 0.0, 10.0, 0.25);
   private final IntegerSetting attackDelay = new IntegerSetting("Attack Delay", "Ticks between two attacks", 4, 1, 20, 1);
   private final BooleanSetting autoSlot = new BooleanSetting("Auto Slot", "Switch to the mace by itself", true);
   private final BooleanSetting switchBack = new BooleanSetting("Switch Back", "Return to your previous slot when done", true);
   private final BooleanSetting autoJump = new BooleanSetting("Auto Jump", "Jump to build fall distance", true);
   private final BooleanSetting windCharge = new BooleanSetting("Wind Charge", "Throw a wind charge down to launch before the smash", false);
   private final BooleanSetting onlySmash = new BooleanSetting("Only Smash", "Only attack when the fall distance is enough", true);
   private final BooleanSetting silentAim = new BooleanSetting("Silent Aim", "Aim server-side without moving your camera", true);
   private final BooleanSetting onlyVisible = new BooleanSetting("Only Visible", "Ignore targets behind blocks", true);
   private final BooleanSetting mobs = new BooleanSetting("Mobs", "Also target mobs", false);
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Mace state line above the hotbar", true);
   private int timer;
   private int previousSlot = -1;
   private LivingEntity target;
   private String state = "idle";

   public MaceAura() {
      super("Mace Aura", IconsPngType.COMBAT);
      this.addSettings(
         new ConfigSetting[]{
            this.range,
            this.minFall,
            this.attackDelay,
            this.autoSlot,
            this.switchBack,
            this.autoJump,
            this.windCharge,
            this.onlySmash,
            this.silentAim,
            this.onlyVisible,
            this.mobs,
            this.hud
         }
      );
   }

   @Override
   protected void onEnable() {
      this.timer = 0;
      this.previousSlot = -1;
      this.target = null;
      this.state = "idle";
   }

   @Override
   protected void onDisable() {
      this.restoreSlot();
      this.target = null;
      this.state = "idle";
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null || mc.interactionManager == null || mc.currentScreen != null) {
         this.restoreSlot();
         return;
      }

      if (this.timer > 0) {
         this.timer--;
      }

      int maceSlot = this.maceSlot();
      if (maceSlot == -1) {
         this.state = "no mace";
         this.restoreSlot();
         return;
      }

      LivingEntity found = this.findTarget();
      if (found == null) {
         this.target = null;
         this.state = "no target";
         this.restoreSlot();
         return;
      }

      this.target = found;
      if (this.autoSlot.isEnabled()) {
         this.selectMace(maceSlot);
      }

      double distance = mc.player.getEyePos().distanceTo(found.getBoundingBox().getCenter());
      boolean ready = mc.player.getAttackCooldownProgress(0.5F) >= 0.95F;
      boolean smash = mc.player.fallDistance >= this.minFall.getValue();

      if (this.windCharge.isEnabled() && mc.player.isOnGround() && !smash && this.timer == 0) {
         int chargeSlot = this.hotbarSlot(Items.WIND_CHARGE);

         if (chargeSlot != -1) {
            this.launch(chargeSlot);
            return;
         }
      }

      if (this.autoJump.isEnabled() && mc.player.isOnGround() && !smash && !this.windCharge.isEnabled()) {
         mc.player.jump();
         this.state = "jumping";
         return;
      }

      this.aim(found);
      boolean allowed = !this.onlySmash.isEnabled() || smash;

      if (!allowed) {
         this.state = String.format("falling %.1fb", mc.player.fallDistance);
         return;
      }

      if (!ready || this.timer > 0 || distance > this.range.getValue()) {
         this.state = ready ? "in range" : "cooldown";
         return;
      }

      if (this.onlyVisible.isEnabled() && !this.visible(found)) {
         this.state = "blocked";
         return;
      }

      mc.interactionManager.attackEntity(mc.player, found);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.timer = this.attackDelay.getValue();
      this.state = smash ? String.format("smash %.1fb", mc.player.fallDistance) : "hit";

      if (this.switchBack.isEnabled() && !this.onlySmash.isEnabled()) {
         this.restoreSlot();
      }
   }

   private void aim(LivingEntity entity) {
      float[] rotation = MathClampUtils.getWrapDegrees(mc.player.getEyePos(), entity.getBoundingBox().getCenter());
      if (this.silentAim.isEnabled()) {
         MathClampUtils.handle(this, rotation[0], rotation[1], 50, false);
      } else {
         mc.player.setYaw(rotation[0]);
         mc.player.setPitch(rotation[1]);
      }
   }

   private void launch(int slot) {
      int previous = mc.player.getInventory().getSelectedSlot();
      SelectedInventoryUtils.handleSelectedSlot(slot);
      MathClampUtils.handle(this, mc.player.getYaw(), 90.0F, 90, false);
      mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
      mc.player.swingHand(Hand.MAIN_HAND);
      if (this.switchBack.isEnabled()) {
         SelectedInventoryUtils.handleSelectedSlot(previous);
      }

      this.timer = 12;
      this.state = "wind charge";
   }

   private void selectMace(int slot) {
      int selected = mc.player.getInventory().getSelectedSlot();
      if (selected == slot) {
         return;
      }

      if (this.previousSlot == -1) {
         this.previousSlot = selected;
      }

      SelectedInventoryUtils.handleSelectedSlot(slot);
   }

   private void restoreSlot() {
      if (this.previousSlot != -1 && mc.player != null && this.switchBack.isEnabled()) {
         SelectedInventoryUtils.handleSelectedSlot(this.previousSlot);
      }

      this.previousSlot = -1;
   }

   private LivingEntity findTarget() {
      List<AbstractClientPlayerEntity> players = mc.world.getPlayers();
      LivingEntity best = null;
      double bestDistance = this.range.getValue() * this.range.getValue();

      for (AbstractClientPlayerEntity player : players) {
         if (player == mc.player || !player.isAlive() || player.isSpectator()) {
            continue;
         }

         LivingEntity candidate = player;
         double distance = mc.player.getEntityPos().squaredDistanceTo(candidate.getEntityPos());
         if (distance < bestDistance) {
            bestDistance = distance;
            best = candidate;
         }
      }

      if (this.mobs.isEnabled()) {
         for (MobEntity mob : mc.world.getEntitiesByClass(MobEntity.class, mc.player.getBoundingBox().expand(this.range.getValue()), value -> value.isAlive())) {
            double distance = mc.player.getEntityPos().squaredDistanceTo(mob.getEntityPos());
            if (distance < bestDistance) {
               bestDistance = distance;
               best = mob;
            }
         }
      }

      return best;
   }

   private boolean visible(LivingEntity entity) {
      Vec3d eye = mc.player.getEyePos();
      Vec3d center = entity.getBoundingBox().getCenter();
      HitResult result = mc.world.raycast(new RaycastContext(eye, center, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, mc.player));
      if (result.getType() == HitResult.Type.MISS) {
         return true;
      }

      if (result instanceof BlockHitResult blockHit) {
         Box box = entity.getBoundingBox().expand(0.25);
         return box.contains(Vec3d.ofCenter(blockHit.getBlockPos()));
      }

      return false;
   }

   private int maceSlot() {
      int fallback = -1;

      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.isEmpty() || !stack.isOf(Items.MACE)) {
            continue;
         }

         if (stack.hasEnchantments()) {
            return i;
         }

         if (fallback == -1) {
            fallback = i;
         }
      }

      return fallback;
   }

   private int hotbarSlot(net.minecraft.item.Item item) {
      for (int i = 0; i < 9; i++) {
         if (mc.player.getInventory().getStack(i).isOf(item)) {
            return i;
         }
      }

      return -1;
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || mc.player == null) {
         return;
      }

      DrawContext context = tickProgress.drawContext;
      boolean smash = mc.player.fallDistance >= this.minFall.getValue();
      String text = "MACE · " + this.state;
      int width = mc.textRenderer.getWidth(text) + 12;
      int x = mc.getWindow().getScaledWidth() / 2 - width / 2;
      int y = mc.getWindow().getScaledHeight() - 76;
      context.fill(x, y, x + width, y + 13, 0xCC160B0B);
      context.drawText(mc.textRenderer, text, x + 6, y + 3, smash ? 0xFF3BE07A : 0xFFE0B13B, false);
   }
}

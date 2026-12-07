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
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.MobEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;

/**
 * Mace aura: picks the closest target, keeps the mace in hand the whole time the target lives,
 * stuns shields with an axe first, builds the fall (jump and/or wind charge) and only smashes
 * once the fall distance and the descent make the hit count.
 *
 * The slot only goes back to what you were holding when the target is gone (or on disable), so
 * the hotbar no longer flickers between hits.
 */
public class MaceAura extends Module {
   private final DoubleSetting range = new DoubleSetting("Range", "Maximum distance to the target", 4.0, 2.0, 6.0, 0.1);
   private final DoubleSetting minFall = new DoubleSetting("Min Fall", "Fall distance required for a smash", 1.0, 0.0, 10.0, 0.25);
   private final IntegerSetting attackDelay = new IntegerSetting("Attack Delay", "Ticks between two attacks", 4, 1, 20, 1);
   private final IntegerSetting idleTicks = new IntegerSetting("Idle Ticks", "Ticks without a target before the slot is restored", 20, 5, 100, 5);
   private final BooleanSetting autoSlot = new BooleanSetting("Auto Slot", "Switch to the mace by itself", true);
   private final BooleanSetting switchBack = new BooleanSetting("Switch Back", "Return to your previous slot at the end", true);
   private final BooleanSetting stunShield = new BooleanSetting("Stun Shield", "Hit a blocking target with an axe before the smash", true);
   private final BooleanSetting autoJump = new BooleanSetting("Auto Jump", "Jump to build fall distance", true);
   private final BooleanSetting windCharge = new BooleanSetting("Wind Charge", "Throw a wind charge down to launch before the smash", false);
   private final BooleanSetting onlySmash = new BooleanSetting("Only Smash", "Only attack when the fall distance is enough", true);
   private final BooleanSetting silentAim = new BooleanSetting("Silent Aim", "Aim server-side without moving your camera", true);
   private final BooleanSetting predict = new BooleanSetting("Predict", "Lead the target by your ping", true);
   private final BooleanSetting onlyVisible = new BooleanSetting("Only Visible", "Ignore targets behind blocks", true);
   private final BooleanSetting mobs = new BooleanSetting("Mobs", "Also target mobs", false);
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Mace state line above the hotbar", true);
   private int timer;
   private int idle;
   private int previousSlot = -1;
   private long stunnedUntil;
   private LivingEntity target;
   private String state = "idle";

   public MaceAura() {
      super("Mace Aura", IconsPngType.COMBAT);
      this.addSettings(
         new ConfigSetting[]{
            this.range,
            this.minFall,
            this.attackDelay,
            this.idleTicks,
            this.autoSlot,
            this.switchBack,
            this.stunShield,
            this.autoJump,
            this.windCharge,
            this.onlySmash,
            this.silentAim,
            this.predict,
            this.onlyVisible,
            this.mobs,
            this.hud
         }
      );
   }

   @Override
   protected void onEnable() {
      this.reset();
   }

   @Override
   protected void onDisable() {
      this.restoreSlot();
      this.reset();
   }

   private void reset() {
      this.timer = 0;
      this.idle = 0;
      this.target = null;
      this.stunnedUntil = 0L;
      this.state = "idle";
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null || mc.interactionManager == null) {
         this.restoreSlot();
         return;
      }

      if (mc.player.isDead()) {
         this.restoreSlot();
         this.reset();
         this.state = "dead";
         return;
      }

      if (mc.currentScreen != null) {
         this.state = "paused";
         return;
      }

      if (this.timer > 0) {
         this.timer--;
      }

      LivingEntity found = this.findTarget();
      if (found == null) {
         this.target = null;
         this.idle++;
         if (this.idle >= this.idleTicks.getValue()) {
            if (this.previousSlot != -1) {
               this.restoreSlot();
            }

            this.state = "idle";
         }

         return;
      }

      this.target = found;
      this.idle = 0;
      int mace = this.maceSlot();
      if (mace == -1) {
         this.state = "no mace";
         this.restoreSlot();
         return;
      }

      if (!this.autoSlot.isEnabled() && !mc.player.getMainHandStack().isOf(Items.MACE)) {
         this.state = "mace not in hand";
         return;
      }

      if (this.stun(found)) {
         return;
      }

      if (this.autoSlot.isEnabled()) {
         this.equip(mace);
      }

      int charge = this.windCharge.isEnabled() ? this.stunSlot(Items.WIND_CHARGE) : -1;
      if (charge != -1 && mc.player.isOnGround() && !this.smashReady() && this.timer == 0) {
         this.launch(charge);
         return;
      }

      if (this.autoJump.isEnabled()
         && this.onlySmash.isEnabled()
         && this.timer == 0
         && this.ready()
         && mc.player.isOnGround()
         && !this.smashReady()) {
         mc.player.jump();
         this.state = "jumping";
         return;
      }

      boolean smash = this.smashReady();
      if (this.onlySmash.isEnabled() && !smash) {
         this.state = String.format("falling %.1fb", mc.player.fallDistance);
         return;
      }

      if (this.timer > 0) {
         this.state = "delay";
         return;
      }

      if (!this.ready()) {
         this.state = "cooldown";
         return;
      }

      if (!this.inRange(found)) {
         this.state = "out of reach";
         return;
      }

      if (this.onlyVisible.isEnabled() && !this.visible(found)) {
         this.state = "blocked";
         return;
      }

      if (mc.player.isUsingItem()) {
         this.state = "using item";
         return;
      }

      this.aim(found);
      this.attack(found);
      this.state = smash ? String.format("smash %.1fb", mc.player.fallDistance) : "hit";
   }

   /** Axe stun against a shield; returns true when the tick was spent on it. */
   private boolean stun(LivingEntity found) {
      if (!this.stunShield.isEnabled()
         || !found.isBlocking()
         || System.currentTimeMillis() < this.stunnedUntil
         || this.timer > 0
         || !this.ready()
         || mc.player.isUsingItem()
         || !this.inRange(found)) {
         return false;
      }

      int axe = this.axeSlot();
      if (axe == -1) {
         return false;
      }

      if (this.onlyVisible.isEnabled() && !this.visible(found)) {
         return false;
      }

      this.equip(axe);
      this.aim(found);
      this.attack(found);
      this.stunnedUntil = System.currentTimeMillis() + 5000L;
      this.state = "shield broken";
      return true;
   }

   private void aim(LivingEntity entity) {
      Vec3d point = entity.getBoundingBox().getCenter();
      if (this.predict.isEnabled()) {
         point = point.add(entity.getVelocity().multiply(this.pingTicks()));
      }

      float[] rotation = MathClampUtils.getWrapDegrees(mc.player.getEyePos(), point);
      if (this.silentAim.isEnabled()) {
         MathClampUtils.handle(this, rotation[0], rotation[1], 50, false);
      } else {
         mc.player.setYaw(rotation[0]);
         mc.player.setPitch(rotation[1]);
      }
   }

   private void attack(LivingEntity entity) {
      mc.interactionManager.attackEntity(mc.player, entity);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.timer = this.attackDelay.getValue();
   }

   private void launch(int slot) {
      this.equip(slot);
      MathClampUtils.handle(this, mc.player.getYaw(), 90.0F, 90, false);
      mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
      mc.player.swingHand(Hand.MAIN_HAND);
      this.timer = 12;
      this.state = "wind charge";
   }

   private void equip(int slot) {
      int selected = mc.player.getInventory().getSelectedSlot();
      if (selected != slot) {
         if (this.previousSlot == -1) {
            this.previousSlot = selected;
         }

         SelectedInventoryUtils.handleSelectedSlot(slot);
      }
   }

   private void restoreSlot() {
      if (this.switchBack.isEnabled() && this.previousSlot != -1 && mc.player != null) {
         SelectedInventoryUtils.handleSelectedSlot(this.previousSlot);
      }

      this.previousSlot = -1;
   }

   private boolean smashReady() {
      return mc.player.fallDistance >= this.minFall.getValue() && mc.player.getVelocity().y < 0.0;
   }

   private boolean ready() {
      return mc.player.getAttackCooldownProgress(0.5F) >= 0.95F;
   }

   private boolean inRange(LivingEntity entity) {
      return this.reach(entity) <= this.range.getValue();
   }

   private double reach(LivingEntity entity) {
      Vec3d eye = mc.player.getEyePos();
      Box box = entity.getBoundingBox();
      return eye.distanceTo(
         new Vec3d(
            MathHelper.clamp(eye.x, box.minX, box.maxX),
            MathHelper.clamp(eye.y, box.minY, box.maxY),
            MathHelper.clamp(eye.z, box.minZ, box.maxZ)
         )
      );
   }

   private double pingTicks() {
      if (mc.getNetworkHandler() == null || mc.player == null) {
         return 0.0;
      }

      PlayerListEntry entry = mc.getNetworkHandler().getPlayerListEntry(mc.player.getUuid());
      return entry == null ? 0.0 : Math.min(6.0, Math.max(0, entry.getLatency()) / 50.0);
   }

   private LivingEntity findTarget() {
      List<AbstractClientPlayerEntity> players = mc.world.getPlayers();
      LivingEntity best = null;
      double bestDistance = this.range.getValue() * this.range.getValue();

      for (AbstractClientPlayerEntity player : players) {
         if (player == mc.player
            || !player.isAlive()
            || player.isSpectator()
            || com.matrix.client.config.FriendNameStore.canFlag(player)) {
            continue;
         }

         double distance = mc.player.getEntityPos().squaredDistanceTo(player.getEntityPos());
         if (distance < bestDistance) {
            bestDistance = distance;
            best = player;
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
         return entity.getBoundingBox().expand(0.25).contains(Vec3d.ofCenter(blockHit.getBlockPos()));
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

   private int axeSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getStack(i);
         if (stack.isEmpty()) {
            continue;
         }

         String path = Registries.ITEM.getId(stack.getItem()).getPath();
         if (path.endsWith("_axe")) {
            return i;
         }
      }

      return -1;
   }

   private int stunSlot(net.minecraft.item.Item item) {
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
      boolean smash = this.smashReady();
      String name = this.target == null ? "" : " · " + this.target.getName().getString();
      String text = "MACE · " + this.state + name;
      int width = mc.textRenderer.getWidth(text) + 12;
      int x = mc.getWindow().getScaledWidth() / 2 - width / 2;
      int y = mc.getWindow().getScaledHeight() - 76;
      context.fill(x, y, x + width, y + 13, 0xCC160B0B);
      context.drawText(mc.textRenderer, text, x + 6, y + 3, smash ? 0xFF3BE07A : 0xFFE0B13B, false);
   }
}

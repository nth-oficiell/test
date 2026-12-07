package com.matrix.client.categories.combat;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.entity.ThreadClientHandlerConst;
import com.matrix.client.entity.ThreadClientHandlerConst.Result;
import com.matrix.client.inventory.SelectedInventoryUtils;
import ai.auth.Module;
import com.matrix.client.categories.combat.AutoInventoryTotem;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;

public class TridentAssist extends Module implements ThreadClientHandlerConst {
   private long approvedAttackTime;
   private int approvedAttackTargetId;
   private final BooleanSetting autoRelease;
   private final BooleanSetting meleeTiming = new BooleanSetting(
      "Melee Timing",
      "Holds your trident hit until it is fully charged, then lands it that tick, so every hit does full damage. Swings at the air are skipped while it charges.",
      true
   );
   private int critWaitTicks;
   private final BooleanSetting critTiming = new BooleanSetting(
      "Crit Timing", "When you jump, waits the few ticks until you start falling so the hit lands as a critical.", true
   );
   private int targetEntityId;
   private long targetSetTimeMs;

   static boolean isTridentCharged(int tridentAssistLimit) {
      return tridentAssistLimit >= 10;
   }

   private void releaseChargedTrident(LocalPlayer player) {
      if (player.isUsingItem() && player.getUseItem().is(Items.TRIDENT)) {
         int itemUseTime = player.getTicksUsingItem();
         if (isTridentCharged(itemUseTime)) {
            mc.gameMode.releaseUsingItem(player);
            mc.options.keyUse.setDown(false);
         }
      }
   }

   public TridentAssist() {
      super("Trident Assist", IconsPngType.COMBAT);
      this.autoRelease = new BooleanSetting(
         "Auto Release", "Lets go of a charging trident on the exact tick it is fully charged, for a perfect throw or riptide.", true
      );
      this.targetEntityId = -1;
      this.approvedAttackTargetId = -1;
      this.approvedAttackTime = -1L;
      this.addSettings(new ConfigSetting[]{this.meleeTiming, this.critTiming, this.autoRelease});
   }

   private static boolean isFreeFalling(LocalPlayer player) {
      return !player.onGround() && !player.onClimbable() && !player.isInWater() && !player.isInLava() && !player.isPassenger() && !player.isFallFlying() && !player.getAbilities().flying;
   }

   private void resetState() {
      this.clearTarget();
      this.targetSetTimeMs = 0L;
      this.approvedAttackTargetId = -1;
      this.approvedAttackTime = -1L;
   }

   static boolean isCooldownFull(float tridentAssistLimit) {
      return tridentAssistLimit >= 1.0F;
   }

   @Override
   protected void onDisable() {
      this.resetState();
   }

   private static boolean hasMaceSmashAvailable(LocalPlayer player) {
      if (!MaceItem.canSmashAttack(player)) {
         return false;
      } else {
         for (int i = 0; i < Inventory.getSelectionSize(); i++) {
            if (player.getInventory().getItem(i).getItem() instanceof MaceItem) {
               return true;
            }
         }

         return false;
      }
   }

   private void clearTarget() {
      this.targetEntityId = -1;
      this.critWaitTicks = 0;
   }

   static boolean hasTargetExpired(long tridentAssistValue, long tridentAssistValue2) {
      return tridentAssistValue - tridentAssistValue2 > 24L;
   }

   private boolean isAttackBlocked() {
      return mc.missTime > 0
         || ClientThreadUtils.isEntityActive()
         || ClientThreadUtils.isARRAY_DEQUE()
         || ClientThreadUtils.isFlag4()
         || AutoInventoryTotem.isHandSwapSlotActive()
         || SelectedInventoryUtils.isSelectedSlot();
   }

   @Override
   public Result resolveAttackIntercept(Object obj, Entity entity) {
      LocalPlayer player = mc.player;
      if (player == null || !this.isTimingEnabled() || !isHoldingTrident(player)) {
         return Result.PASS;
      } else if (obj != this) {
         if (obj != null) {
            return Result.PASS;
         } else if (entity == null) {
            return this.meleeTiming.isEnabled() && this.isCrosshairMiss() && !isCooldownFull(player.getAttackStrengthScale(0.0F)) ? Result.BLOCK : Result.PASS;
         } else if (!(entity instanceof LivingEntity livingEntity && livingEntity.isAlive() && !hasMaceSmashAvailable(player))) {
            return Result.PASS;
         } else if (this.isReadyToAttack(player)) {
            this.clearTarget();
            return Result.PASS;
         } else {
            this.setTarget(player, livingEntity);
            return Result.BLOCK;
         }
      } else {
         boolean passChargingFlag = entity != null && entity.getId() == this.approvedAttackTargetId && this.approvedAttackTime == ClientThreadUtils.getTime();
         this.approvedAttackTargetId = -1;
         return passChargingFlag ? Result.PASS : Result.BLOCK;
      }
   }

   private LivingEntity getCrosshairEntity() {
      return mc.hitResult instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() instanceof LivingEntity livingEntity ? livingEntity : null;
   }

   static boolean isWaitingForCritFall(boolean tridentAssistFlag, boolean tridentAssistFlag2, double tridentAssistValue, int tridentAssistValue2) {
      return tridentAssistFlag && tridentAssistFlag2 && tridentAssistValue <= 0.0 && tridentAssistValue2 < 8;
   }

   private void updateScheduledAttack(LocalPlayer player) {
      long chargingRiptideTime = ClientThreadUtils.getTime();
      if (this.isTimingEnabled() && isHoldingTrident(player) && !player.isUsingItem() && mc.screen == null && !hasTargetExpired(chargingRiptideTime, this.targetSetTimeMs)) {
         LivingEntity crosshairEntity = this.getCrosshairEntity();
         if (crosshairEntity != null && crosshairEntity.getId() == this.targetEntityId) {
            if (!crosshairEntity.isAlive()) {
               this.clearTarget();
            } else if (isCooldownSatisfied(this.meleeTiming.isEnabled(), player.getAttackStrengthScale(0.0F))) {
               if (this.shouldWaitForCrit(player)) {
                  this.critWaitTicks++;
               } else if (!this.isAttackBlocked() && !ClientThreadUtils.isOptionsPressed()) {
                  if (ClientThreadUtils.canOptionsInstance(this)) {
                     this.approvedAttackTargetId = this.targetEntityId;
                     this.approvedAttackTime = chargingRiptideTime;
                  }

                  this.clearTarget();
               }
            }
         }
      } else {
         this.clearTarget();
      }
   }

   @Override
   protected void onReset() {
      LocalPlayer player = mc.player;
      if (player != null && mc.gameMode != null && mc.options != null) {
         if (this.autoRelease.isEnabled()) {
            this.releaseChargedTrident(player);
         }

         if (this.targetEntityId != -1) {
            this.updateScheduledAttack(player);
         }
      } else {
         this.resetState();
      }
   }

   private void setTarget(LocalPlayer player, LivingEntity entity) {
      long time = ClientThreadUtils.getTime();
      if (this.targetEntityId != entity.getId()) {
         this.critWaitTicks = 0;
      }

      this.targetEntityId = entity.getId();
      this.targetSetTimeMs = time;
   }

   private boolean shouldWaitForCrit(LocalPlayer player) {
      return this.critTiming.isEnabled() && isWaitingForCritFall(isFreeFalling(player), canCritNormally(player), player.fallDistance, this.critWaitTicks);
   }

   private boolean isReadyToAttack(LocalPlayer player) {
      return isCooldownSatisfied(this.meleeTiming.isEnabled(), player.getAttackStrengthScale(0.0F)) && !this.shouldWaitForCrit(player);
   }

   static boolean isCooldownSatisfied(boolean tridentAssistFlag, float tridentAssistValue) {
      return !tridentAssistFlag || isCooldownFull(tridentAssistValue);
   }

   private boolean isCrosshairMiss() {
      HitResult crosshairTarget = mc.hitResult;
      return crosshairTarget == null || crosshairTarget.getType() == Type.MISS;
   }

   private static boolean isHoldingTrident(LocalPlayer player) {
      return player.getMainHandItem().is(Items.TRIDENT);
   }

   @Override
   protected void onEnable() {
      this.resetState();
   }

   private static boolean canCritNormally(LocalPlayer player) {
      return !player.isSprinting() && !player.isMobilityRestricted() && !player.hasEffect(MobEffects.SLOW_FALLING) && !player.hasEffect(MobEffects.LEVITATION);
   }

   private boolean isTimingEnabled() {
      return this.meleeTiming.isEnabled() || this.critTiming.isEnabled();
   }
}

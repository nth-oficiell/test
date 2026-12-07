package com.matrix.client.categories.combat;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.RangeSetting;
import com.matrix.client.entity.EntityPlayerUtilsLiving;
import com.matrix.client.entity.EntityPlayerUtilsLiving.Options;
import com.matrix.client.mixins.AccessorKeyBinding;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import org.lwjgl.glfw.GLFW;
import com.matrix.client.utils.EntityDamageUtils;
import com.matrix.client.utils.InventoryPlayer;
import com.matrix.client.utils.PlayerCrystalUtils;
import ai.auth.Module;
import com.matrix.client.utils.WTapCycle;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.matrix.client.utils.KnockbackMath;
import com.matrix.client.utils.ElytraAutoUtils;
import com.matrix.client.utils.IconsPngType;

public class WTap extends Module {
   private long tickCounter;
   private final WTapCycle wTapCycle;
   private final BooleanSetting selectHitsSetting;
   private static final Options PLAYER_TARGET_FILTER = Options.INSTANCE2.getAnimalsTeammates(true).getInvisiblesAnimalsOptions(true);
   private final RangeSetting holdLength;
   private LocalPlayer activePlayer;
   private final IntegerSetting releaseDelaySetting;
   private final IntegerSetting chance = new IntegerSetting("Chance", "How often to tap W when you hit a player", 90, 0, 100);

   private static boolean isKeyHeld(KeyMapping keyBinding) {
      if (mc.getWindow() != null && mc.isWindowActive()) {
         Key boundKey = ((AccessorKeyBinding)keyBinding).getBoundKey();
         long handle = mc.getWindow().handle();
         if (boundKey.getType() != Type.KEYSYM) {
            return boundKey.getType() == Type.MOUSE ? GLFW.glfwGetMouseButton(handle, boundKey.getValue()) == 1 : false;
         } else {
            return boundKey.getValue() != InputConstants.UNKNOWN.getValue() && GLFW.glfwGetKey(handle, boundKey.getValue()) == 1;
         }
      } else {
         return false;
      }
   }

   @Override
   protected void onPacketSend(InventoryPlayer inventoryPlayer) {
      if (inventoryPlayer.packet instanceof ServerboundInteractPacket playerInteractEntityC2SPacke) {
         LocalPlayer player = mc.player;
         if (player != null && mc.level != null && mc.options != null && mc.isSameThread()) {
            if (mc.screen == null && PlayerCrystalUtils.canHandleFlag(playerInteractEntityC2SPacke)) {
               int entityId = PlayerCrystalUtils.getEntityId(playerInteractEntityC2SPacke);
               if (!inventoryPlayer.isOpenedByClient() && this.wTapCycle.confirmPendingTap(entityId, this.tickCounter)) {
                  this.activePlayer = player;
               } else if (this.wTapCycle.isIdle()) {
                  Entity entityById = mc.level.getEntity(entityId);
                  if (EntityPlayerUtilsLiving.canSpectatorDead(entityById, PLAYER_TARGET_FILTER)) {
                     if (KnockbackMath.isSprintHitReady(player.isSprinting(), player.getAttackStrengthScale(0.5F))) {
                        if (mc.options.keyUp.isDown() && isKeyHeld(mc.options.keyUp)) {
                           if (!this.selectHitsSetting.isEnabled()
                              || KnockbackMath.isAtMostBound(EntityDamageUtils.getMax((LivingEntity)entityById), EntityDamageUtils.getValueInt())) {
                              ThreadLocalRandom current = ThreadLocalRandom.current();
                              if (KnockbackMath.rollPercentChance((double)this.chance.getValue(), current.nextDouble())) {
                                 double llIValue = KnockbackMath.lerpClamped(this.holdLength.getMin(), this.holdLength.getMax(), current.nextDouble());
                                 int msToTicks = KnockbackMath.msToTicks(this.releaseDelaySetting.getValue());
                                 int rocketsBuyBound = KnockbackMath.msToTicks(llIValue);
                                 if (inventoryPlayer.isOpenedByClient()) {
                                    this.wTapCycle.queuePendingTap(entityId, this.tickCounter, msToTicks, rocketsBuyBound);
                                 } else {
                                    if (this.wTapCycle.armTap(this.tickCounter, msToTicks, rocketsBuyBound)) {
                                       this.activePlayer = player;
                                    }
                                 }
                              }
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      this.restoreForwardKey();
      this.wTapCycle.reset();
      this.activePlayer = null;
   }

   @Override
   protected void onReset() {
      this.tickCounter++;
      if (!this.wTapCycle.isIdle()) {
         if (mc.player == null || mc.player != this.activePlayer || mc.options == null) {
            this.restoreForwardKey();
            this.wTapCycle.reset();
         } else if (mc.screen != null) {
            this.wTapCycle.reset();
         } else {
            KeyMapping forwardKey = mc.options.keyUp;
            switch (this.wTapCycle.advanceTap(this.tickCounter, isKeyHeld(forwardKey))) {
               case RELEASE:
               case HOLD:
                  ElytraAutoUtils.handleRawPressed(forwardKey, false);
                  break;
               case REPRESS:
                  ElytraAutoUtils.handleRawPressed(forwardKey, isKeyHeld(forwardKey));
            }
         }
      }
   }

   @Override
   protected void onEnable() {
      this.wTapCycle.reset();
      this.activePlayer = null;
   }

   private void restoreForwardKey() {
      if (this.wTapCycle.isReleased() && mc.options != null) {
         ElytraAutoUtils.handleRawPressed(
            mc.options.keyUp, mc.screen == null && isKeyHeld(mc.options.keyUp)
         );
      }
   }

   public WTap() {
      super("W Tap", IconsPngType.COMBAT);
      this.releaseDelaySetting = new IntegerSetting("Release Delay", "Milliseconds to wait after the hit before letting go of W. 0 = right away", 0, 0, 500, 50);
      this.holdLength = new RangeSetting("Hold Length", "Random milliseconds W stays let go. 0 = one tick, the fastest reset", 50.0, 100.0, 0.0, 400.0, 10.0);
      this.selectHitsSetting = new BooleanSetting("Select Hits", "Skip the tap when the enemy can't take knockback yet", true);
      this.wTapCycle = new WTapCycle();
      this.addSettings(new ConfigSetting[]{this.chance, this.releaseDelaySetting, this.holdLength, this.selectHitsSetting});
   }
}

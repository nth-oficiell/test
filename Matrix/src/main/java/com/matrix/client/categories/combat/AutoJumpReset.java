package com.matrix.client.categories.combat;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.utils.KnockbackMath.JumpStep;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.RangeSetting;
import com.matrix.client.entity.EntityPlayerUtilsLiving;
import com.matrix.client.entity.EntityPlayerUtilsLiving.Options;
import com.matrix.client.mixins.AccessorKeyBinding;
import com.matrix.client.world.ThreadClientHandlerHandle;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.glfw.GLFW;
import com.matrix.client.utils.KnockbackMath;
import com.matrix.client.utils.EntityDamageUtils;
import ai.auth.Module;
import com.matrix.client.categories.combat.SilentAim;
import com.matrix.client.utils.ElytraAutoUtils;
import com.matrix.client.utils.IconsPngType;

public class AutoJumpReset extends Module implements ThreadClientHandlerHandle {
   private int ticksSinceHit;
   private final BooleanSetting onlyWhenTargeting;
   private boolean jumpResetPending;
   private final IntegerSetting chanceSetting = new IntegerSetting("Chance", "How often to try a jump reset when you get hit", 40, 0, 100);
   private final RangeSetting accuracy = new RangeSetting(
      "Accuracy", "How often the jump lands on the exact right tick. Lower looks more human", 40.0, 60.0, 0.0, 100.0, 1.0
   );
   private boolean optionsJumpActive;
   private LocalPlayer player;

   public AutoJumpReset() {
      super("Auto Jump Reset", IconsPngType.COMBAT);
      this.onlyWhenTargeting = new BooleanSetting("Only When Targeting", "Only jump reset while you and an enemy face each other", false);
      this.addSettings(new ConfigSetting[]{this.chanceSetting, this.accuracy, this.onlyWhenTargeting});
   }

   @Override
   protected void onEnable() {
      this.jumpResetPending = false;
      this.ticksSinceHit = 0;
      this.optionsJumpActive = false;
      this.player = null;
   }

   private boolean isSafeToJump(LocalPlayer clientPlayerEntity) {
      if (clientPlayerEntity.isUsingItem() || clientPlayerEntity.isPassenger()) {
         return false;
      } else if (clientPlayerEntity.isInWater() || clientPlayerEntity.isInLava()) {
         return false;
      } else {
         return clientPlayerEntity.hasEffect(MobEffects.JUMP_BOOST)
            ? false
            : mc.level != null
               && mc.level.getBlockStates(clientPlayerEntity.getBoundingBox().deflate(0.001)).noneMatch(state -> state.is(Blocks.COBWEB));
      }
   }

   private void releaseJumpKey() {
      if (this.optionsJumpActive) {
         this.optionsJumpActive = false;
         if (mc.options != null) {
            ElytraAutoUtils.handleRawPressed(
               mc.options.keyJump, mc.screen == null && isKeyPhysicallyDown(mc.options.keyJump)
            );
         }
      }
   }

   @Override
   protected void onReset() {
      if (this.optionsJumpActive) {
         this.releaseJumpKey();
      }

      if (this.jumpResetPending) {
         LocalPlayer player = mc.player;
         if (player != null && player == this.player && mc.options != null) {
            boolean iIiFlag = mc.screen == null && this.isSafeToJump(player) && !mc.options.keyJump.isDown();
            JumpStep jumpStep = iIiFlag ? KnockbackMath.getJumpResetStep(this.ticksSinceHit, player.onGround(), this.rollPerfectTiming()) : JumpStep.DROP;
            switch (jumpStep) {
               case PRESS:
                  ElytraAutoUtils.handleRawPressed(mc.options.keyJump, true);
                  this.optionsJumpActive = true;
                  this.jumpResetPending = false;
                  break;
               case WAIT:
                  this.ticksSinceHit++;
                  break;
               case DROP:
                  this.jumpResetPending = false;
            }
         } else {
            this.jumpResetPending = false;
         }
      }
   }

   private boolean rollPerfectTiming() {
      ThreadLocalRandom current = ThreadLocalRandom.current();
      double minmaxValue = KnockbackMath.lerpClamped(this.accuracy.getMin(), this.accuracy.getMax(), current.nextDouble());
      return KnockbackMath.rollPercentChance(minmaxValue, current.nextDouble());
   }

   @Override
   public void handlePlayerReduction(Vec3 vec, boolean playerReductionFlag) {
      LocalPlayer player = mc.player;
      if (!playerReductionFlag && vec != null && player != null && mc.level != null) {
         if (KnockbackMath.isKnockbackVelocity(vec.x, vec.y, vec.z)) {
            if (player.onGround() && this.isSafeToJump(player)) {
               if (KnockbackMath.isHurtTimeActiveOrRecent(player.hurtTime, EntityDamageUtils.getMin(player.getId()), 22)) {
                  if (!this.onlyWhenTargeting.isEnabled() || this.isFacingEnemyMutually(player)) {
                     if (KnockbackMath.rollPercentChance((double)this.chanceSetting.getValue(), ThreadLocalRandom.current().nextDouble())) {
                        this.jumpResetPending = true;
                        this.ticksSinceHit = 0;
                        this.player = player;
                     }
                  }
               }
            }
         }
      }
   }

   private boolean isFacingEnemyMutually(LocalPlayer player) {
      double yawSilent = SilentAim.getYawSilent();

      for (AbstractClientPlayer abstractClientPlayerEntity : FrameSnapshot.players()) {
         if (abstractClientPlayerEntity != player
            && EntityPlayerUtilsLiving.canSpectatorDead(abstractClientPlayerEntity, Options.INSTANCE2)
            && !(player.distanceTo(abstractClientPlayerEntity) >= 6.0)
            && KnockbackMath.isFacingWithinDegrees(yawSilent, player.getX(), player.getZ(), abstractClientPlayerEntity.getX(), abstractClientPlayerEntity.getZ(), 60.0)
            && KnockbackMath.isFacingWithinDegrees(abstractClientPlayerEntity.getYRot(), abstractClientPlayerEntity.getX(), abstractClientPlayerEntity.getZ(), player.getX(), player.getZ(), 60.0)) {
            return true;
         }
      }

      return false;
   }

   @Override
   protected void onDisable() {
      this.releaseJumpKey();
      this.jumpResetPending = false;
      this.ticksSinceHit = 0;
      this.player = null;
   }

   private static boolean isKeyPhysicallyDown(KeyMapping keyBinding) {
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
}

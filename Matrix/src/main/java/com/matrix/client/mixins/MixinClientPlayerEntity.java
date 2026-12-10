package com.matrix.client.mixins;

import com.matrix.client.world.MathClampUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Input;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.At.Shift;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.bots.AutoBuilder;
import com.matrix.client.categories.misc.AutoPromo;
import com.matrix.client.categories.movement.Flight;
import com.matrix.client.categories.movement.SpeedHack;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.ElytraAutoUtils;
import com.matrix.client.utils.ExtUtils;

@Mixin({LocalPlayer.class})
public class MixinClientPlayerEntity {
   @Shadow
   protected int sprintTriggerTime;
   @Unique
   private float matrixRealYaw;
   @Unique
   private float matrixRealPitch;
   @Unique
   private boolean matrixRotationSwapped;
   @Unique
   private final float matrixPrevSentYaw = Float.NaN;

   @Inject(
      method = {"method_6007()V"},
      at = {@At("HEAD")}
   )
   private void matrixGapJumpIsAWalkingHop(CallbackInfo callbackInfo) {
      if (AutoBuilder.matrixGapActive) {
         AutoBuilder builder = (AutoBuilder)ModuleRegistry.getModule(AutoBuilder.class);
         if (builder != null && builder.isEnabled()) {
            LocalPlayer self = (LocalPlayer)((net.minecraft.client.player.LocalPlayer) (Object) (this));
            this.sprintTriggerTime = 0;
            Options options = Minecraft.getInstance().options;
            if (options != null) {
               ElytraAutoUtils.handleRawPressed(options.keySprint, false);
            }

            if (self.isSprinting()) {
               self.setSprinting(false);
            }
         } else {
            AutoBuilder.matrixGapActive = false;
         }
      }
   }

   @Inject(
      method = {"method_6007()V"},
      at = {@At("HEAD")}
   )
   private void matrixWalkerNeedsGravity(CallbackInfo callbackInfo) {
      LocalPlayer self = (LocalPlayer)((net.minecraft.client.player.LocalPlayer) (Object) (this));
      Abilities ab = self.getAbilities();
      AutoBuilder builder = (AutoBuilder)ModuleRegistry.getModule(AutoBuilder.class);
      if (builder != null && builder.isEnabled()) {
         if (ab.instabuild || ab.mayfly || ab.flying) {
            if (ab.mayfly) {
               AutoBuilder.switchedDisableFlag = true;
            }

            ab.mayfly = false;
            if (ab.flying) {
               ab.flying = false;
               self.onUpdateAbilities();
            }
         }
      }
   }

   @Inject(
      method = {"method_6007()V"},
      at = {@At("TAIL")}
   )
   private void matrixMovementHacks(CallbackInfo callbackInfo) {
      LocalPlayer self = (LocalPlayer)((net.minecraft.client.player.LocalPlayer) (Object) (this));
      Flight flight = (Flight)ModuleRegistry.getModule(Flight.class);
      if (flight == null || !flight.isEnabled() || !flight.canPressedInput(self)) {
         SpeedHack speed = (SpeedHack)ModuleRegistry.getModule(SpeedHack.class);
         if (speed != null && speed.isEnabled()) {
            speed.handleVelocityInput(self);
         }
      }
   }

   @Inject(
      method = {"method_7353(Lnet/minecraft/class_2561;Z)V"},
      at = {@At("HEAD")}
   )
   private void onMessage(Component text, boolean messageFlag, CallbackInfo callbackInfo) {
      if (text != null && !messageFlag) {
         LocalPlayer self = (LocalPlayer)((net.minecraft.client.player.LocalPlayer) (Object) (this));
         AutoPromo autoPromo = (AutoPromo)ModuleRegistry.getModule(AutoPromo.class);
         if (autoPromo != null && autoPromo.isEnabled()) {
            String raw = text.getString();
            String myName = self.getName().getString();
            String lower = raw.toLowerCase();
            String lowerMe = myName.toLowerCase();
            String victim = null;
            if (lower.contains(" by " + lowerMe)) {
               int wasIdx = lower.indexOf(" was ");
               if (wasIdx > 0) {
                  victim = raw.substring(0, wasIdx).trim();
               }
            } else if (lower.startsWith(lowerMe + " killed ")) {
               victim = raw.substring((myName + " killed ").length()).trim();
            }

            if (victim != null && !victim.equalsIgnoreCase(myName)) {
               autoPromo.handleBase(victim);
            }
         }
      }
   }

   @WrapOperation(
      method = {"method_39759(Lnet/minecraft/class_243;)Z"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_746;method_36454()F"
      )
   )
   private float matrixCollidedSoftlyYaw(LocalPlayer player, Operation<Float> original) {
      return MathClampUtils.isClampSettled() ? MathClampUtils.getYaw() : original.call(player);
   }

   @Inject(
      method = {"method_3136()V"},
      at = {@At("HEAD")}
   )
   private void matrixSilentAimHead(CallbackInfo callbackInfo) {
      this.matrixRotationSwapped = false;
      LocalPlayer self = (LocalPlayer)((net.minecraft.client.player.LocalPlayer) (Object) (this));
      boolean silent = MathClampUtils.isClampActive();
      if (silent) {
         this.matrixRealYaw = self.getYRot();
         this.matrixRealPitch = self.getXRot();
         self.setYRot(MathClampUtils.getYaw());
         self.setXRot(MathClampUtils.getClamp());
         this.matrixRotationSwapped = true;
         com.matrix.client.categories.combat.RotationHumanizer humanizer = com.matrix.client.categories.combat.RotationHumanizer.get();
         if (humanizer != null && humanizer.isEnabled()) {
            humanizer.apply(self);
         }
      }
   }

   @Inject(
      method = {"method_3136()V"},
      at = {@At("RETURN")}
   )
   private void matrixSilentAimReturn(CallbackInfo callbackInfo) {
      if (this.matrixRotationSwapped) {
         LocalPlayer self = (LocalPlayer)((net.minecraft.client.player.LocalPlayer) (Object) (this));
         self.setYRot(this.matrixRealYaw);
         self.setXRot(this.matrixRealPitch);
         this.matrixRotationSwapped = false;
      }
   }

   @Inject(
      method = {"method_3136()V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_746;method_46742()V",
         shift = Shift.AFTER
      )}
   )
   private void matrixFireSilentInventory(CallbackInfo callbackInfo) {
      LocalPlayer self = (LocalPlayer)((net.minecraft.client.player.LocalPlayer) (Object) (this));
      Input p = self.input.keyPresses;
      boolean quiet = !p.forward() && !p.backward() && !p.left() && !p.right() && !p.jump() && !p.shift() && !self.isSprinting();
      double speed = Math.hypot(self.getDeltaMovement().x, self.getDeltaMovement().z);
      ExtUtils.handleActionFlag(quiet, speed, self.onGround());
   }
}

package com.matrix.client.mixins;

import com.matrix.client.render.ClampMatrixUtils;
import com.matrix.client.world.MathClampUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.bots.CrystalPvpBot;
import com.matrix.client.categories.bots.SwordPvpBot;
import com.matrix.client.categories.combat.HitBoxes;
import com.matrix.client.categories.combat.SilentAim;
import com.matrix.client.categories.bots.AutoBuilder;
import com.matrix.client.categories.movement.Freecam;
import com.matrix.client.categories.visuals.Freelook;
import com.matrix.client.categories.visuals.NoFlame;
import com.matrix.client.categories.visuals.PlayerESP;
import ai.auth.ModuleRegistry;

@Mixin({Entity.class})
public class MixinEntity {
   @Shadow
   protected static Vec3 getInputVector(Vec3 vec, float movementInputValue, float serverYaw) {
      throw new AssertionError("shadow");
   }

   @Inject(
      method = {"method_5862()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onDoesRenderOnFire(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      NoFlame noFlame = (NoFlame)ModuleRegistry.getModule(NoFlame.class);
      if (noFlame != null && noFlame.isEnabled()) {
         callbackInfoReturnable.setReturnValue(false);
      }
   }

   @Inject(
      method = {"method_5851()Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onIsGlowing(CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      Entity self = (Entity)((net.minecraft.world.entity.Entity) (Object) (this));
      PlayerESP playerESP = (PlayerESP)ModuleRegistry.getModule(PlayerESP.class);
      if (playerESP != null && playerESP.canGlowOutline(self)) {
         callbackInfoReturnable.setReturnValue(true);
      }
   }

   @Inject(
      method = {"method_22861()I"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetTeamColorValue(CallbackInfoReturnable<Integer> callbackInfoReturnable) {
      Entity self = (Entity)((net.minecraft.world.entity.Entity) (Object) (this));
      PlayerESP playerESP = (PlayerESP)ModuleRegistry.getModule(PlayerESP.class);
      if (playerESP != null && playerESP.canGlowOutline(self)) {
         callbackInfoReturnable.setReturnValue(playerESP.getReleaseRight());
      }
   }

   @Inject(
      method = {"method_5756(Lnet/minecraft/class_1657;)Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrixFreecamSeeOwnBody(Player player, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      Minecraft mc = Minecraft.getInstance();
      if (mc.player != null && ((Object) this) == mc.player && player == mc.player) {
         if (Freecam.isBaseInstance() || ClampMatrixUtils.isFrameCamera()) {
            callbackInfoReturnable.setReturnValue(false);
         }
      }
   }

   @Inject(
      method = {"method_5871()F"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onGetTargetingMargin(CallbackInfoReturnable<Float> callbackInfoReturnable) {
      HitBoxes hitBoxes = (HitBoxes)ModuleRegistry.getModule(HitBoxes.class);
      if (hitBoxes != null && hitBoxes.isEnabled()) {
         Entity self = (Entity)((net.minecraft.world.entity.Entity) (Object) (this));
         if (self != Minecraft.getInstance().player) {
            if (hitBoxes.isPlayersOnly() ? self instanceof Player : self instanceof LivingEntity) {
               callbackInfoReturnable.setReturnValue(hitBoxes.getExpandAmount());
            }
         }
      }
   }

   @Inject(
      method = {"method_5872(DD)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void onChangeLookDirection(double changeLookValue, double changeLookValue2, CallbackInfo callbackInfo) {
      if (((Object) this) == Minecraft.getInstance().player) {
         if (Freecam.isInstanceFlag()) {
            Freecam.getInstance().handleClampAmount(changeLookValue, changeLookValue2);
            callbackInfo.cancel();
         } else {
            SilentAim silentAim = (SilentAim)ModuleRegistry.getModule(SilentAim.class);
            if (silentAim != null && silentAim.isSilentTurnRunning()) {
               silentAim.applyRotationDelta(changeLookValue, changeLookValue2);
               callbackInfo.cancel();
            } else {
               Freelook freelook = (Freelook)ModuleRegistry.getModule(Freelook.class);
               if (freelook != null && freelook.isEnabled()) {
                  freelook.handleClampAmount(changeLookValue, changeLookValue2);
                  callbackInfo.cancel();
               } else {
                  if (AutoBuilder.isAggressiveBuilderActive()) {
                     AutoBuilder.addMouseDelta(changeLookValue, changeLookValue2);
                     callbackInfo.cancel();
                  }

                  if (!callbackInfo.isCancelled() && CrystalPvpBot.isWaitingPlayer()) {
                     CrystalPvpBot.ignoreValues(changeLookValue, changeLookValue2);
                     callbackInfo.cancel();
                  }

                  if (!callbackInfo.isCancelled() && SwordPvpBot.isSwordBotActive()) {
                     callbackInfo.cancel();
                  }
               }
            }
         }
      }
   }

   @WrapOperation(
      method = {"method_5724(FLnet/minecraft/class_243;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1297;method_18795(Lnet/minecraft/class_243;FF)Lnet/minecraft/class_243;"
      )
   )
   private Vec3 matrixMoveFix(Vec3 vec, float matrixMoveValue, float matrixMoveValue2, Operation<Vec3> original) {
      if (MathClampUtils.isClampSettled() && ((Object) this) == Minecraft.getInstance().player) {
         float serverYaw = MathClampUtils.getYaw();
         return getInputVector(vec, matrixMoveValue, serverYaw);
      } else {
         return original.call(vec, matrixMoveValue, matrixMoveValue2);
      }
   }
}

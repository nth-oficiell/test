package com.matrix.client.categories.combat;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.mixins.AccessorKeyBinding;
import org.lwjgl.glfw.GLFW;
import com.matrix.client.utils.WrapDegreesUtils;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import ai.auth.Module;
import com.matrix.client.utils.DeltaAngle;
import com.matrix.client.utils.IconsPngType;

public class PerfectWindCharge extends Module {
   private boolean pitchOverrideActive;
   private float targetPitch;
   private int originalSlot;
   private int windChargeTickCount;
   private boolean jumpKeyForced;
   private final BooleanSetting jumpSetting = new BooleanSetting(
      "Jump",
      "Jump at the instant the charge fires \u2014 the jump's upward velocity stacks with the blast for the maximum-height launch. Off = launch without jumping (e.g. under a low ceiling).",
      true
   );
   private boolean chargeFired;
   private boolean slotPrepared;
   private float playerPitch;

   private boolean isJumpKeyHeld() {
      if (mc.options != null && mc.getWindow() != null) {
         long handle = mc.getWindow().handle();
         Key boundKey = ((AccessorKeyBinding)mc.options.keyJump).getBoundKey();
         if (boundKey.getType() == Type.KEYSYM) {
            return GLFW.glfwGetKey(handle, boundKey.getValue()) == 1;
         } else {
            return boundKey.getType() == Type.MOUSE ? GLFW.glfwGetMouseButton(handle, boundKey.getValue()) == 1 : false;
         }
      } else {
         return false;
      }
   }

   @Override
   public void onReset() {
      if (mc.player != null && mc.gameMode != null && mc.player.connection != null) {
         if (mc.screen != null) {
            this.pitchOverrideActive = false;
         } else if (this.chargeFired) {
            this.restoreJumpKey();
            if (this.originalSlot != -1 && mc.player.getInventory().getSelectedSlot() != this.originalSlot) {
               mc.player.getInventory().setSelectedSlot(this.originalSlot);
            }

            this.originalSlot = -1;
            this.pitchOverrideActive = false;
            this.setEnabled(false);
         } else {
            int selectedSlot = SelectedInventoryUtils.getValue(Items.WIND_CHARGE);
            if (selectedSlot == -1) {
               this.pitchOverrideActive = false;
               this.setEnabled(false);
            } else {
               if (!this.slotPrepared) {
                  int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
                  this.originalSlot = selectedSlot2 != selectedSlot ? selectedSlot2 : -1;
                  if (selectedSlot2 != selectedSlot) {
                     mc.player.getInventory().setSelectedSlot(selectedSlot);
                  }

                  this.slotPrepared = true;
               }

               this.playerPitch = mc.player.getXRot();
               this.pitchOverrideActive = true;
               float clamp = Mth.clamp(WrapDegreesUtils.stepAngleProportional(this.playerPitch, 90.0F, 0.5F, 60.0F, 8.0F), -90.0F, 90.0F);
               mc.player.setXRot(clamp);
               this.targetPitch = clamp;
               this.windChargeTickCount++;
               if (this.windChargeTickCount >= 2 && 90.0F - clamp <= 1.0F && mc.player.onGround()) {
                  if (this.jumpSetting.isEnabled() && mc.options != null) {
                     mc.options.keyJump.setDown(true);
                     this.jumpKeyForced = true;
                  }

                  mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                  mc.player.swing(InteractionHand.MAIN_HAND);
                  this.chargeFired = true;
               }
            }
         }
      }
   }

   @Override
   protected void onCameraAngle(DeltaAngle deltaAngle) {
      if (this.pitchOverrideActive && mc.player != null) {
         deltaAngle.setLerp(Mth.lerp(deltaAngle.getTickDelta(), this.playerPitch, this.targetPitch));
         deltaAngle.updateFlag();
      }
   }

   @Override
   protected void onDisable() {
      this.restoreJumpKey();
      this.pitchOverrideActive = false;
      if (this.originalSlot != -1 && mc.player != null && mc.player.getInventory().getSelectedSlot() != this.originalSlot) {
         mc.player.getInventory().setSelectedSlot(this.originalSlot);
      }

      this.originalSlot = -1;
      this.slotPrepared = false;
      this.chargeFired = false;
      this.windChargeTickCount = 0;
   }

   public PerfectWindCharge() {
      super("Perfect Wind Charge", IconsPngType.COMBAT);
      this.originalSlot = -1;
      this.addSettings(new ConfigSetting[]{this.jumpSetting});
   }

   @Override
   protected void onEnable() {
      this.originalSlot = -1;
      this.slotPrepared = false;
      this.chargeFired = false;
      this.windChargeTickCount = 0;
      this.pitchOverrideActive = false;
      this.restoreJumpKey();
   }

   private void restoreJumpKey() {
      if (this.jumpKeyForced && mc.options != null) {
         mc.options.keyJump.setDown(this.isJumpKeyHeld());
      }

      this.jumpKeyForced = false;
   }
}

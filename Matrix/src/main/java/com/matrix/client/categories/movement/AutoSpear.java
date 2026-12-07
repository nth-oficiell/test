package com.matrix.client.categories.movement;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.IntegerSetting;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.PiercingWeapon;

public class AutoSpear extends Module {
   private final BooleanSetting booleanBase;
   private final BooleanSetting jumpIIi;
   private int selectedSlot;
   private int spearPhase;
   private final IntegerSetting integerHelper = new IntegerSetting("Spear Slot", "Hotbar slot (1-9) that holds the spear", 1, 1, 9);

   private void updatePiercingHand() {
      ItemStack mainHandStack = mc.player.getMainHandItem();
      PiercingWeapon piercingWeaponComponent = mainHandStack.get(DataComponents.PIERCING_WEAPON);
      if (piercingWeaponComponent != null) {
         mc.gameMode.piercingAttack(piercingWeaponComponent);
         mc.player.swing(InteractionHand.MAIN_HAND);
      }
   }

   @Override
   protected void onEnable() {
      this.spearPhase = 0;
      this.selectedSlot = -1;
   }

   @Override
   public void onReset() {
      if (mc.player != null
         && mc.gameMode != null
         && mc.level != null
         && mc.player.connection != null) {
         if (mc.screen != null) {
            this.setEnabled(false);
         } else {
            switch (this.spearPhase) {
               case 0:
                  int iIiValue = this.integerHelper.getValue() - 1;
                  this.selectedSlot = mc.player.getInventory().getSelectedSlot();
                  if (this.jumpIIi.isEnabled() && mc.player.onGround()) {
                     mc.options.keyJump.setDown(true);
                  }

                  if (this.selectedSlot != iIiValue) {
                     this.handleSelectedSlot(iIiValue);
                  }

                  this.updatePiercingHand();
                  this.spearPhase = 1;
                  return;
               default:
                  mc.options.keyJump.setDown(false);
                  if (this.booleanBase.isEnabled() && this.selectedSlot != -1) {
                     this.handleSelectedSlot(this.selectedSlot);
                  }

                  this.selectedSlot = -1;
                  this.setEnabled(false);
            }
         }
      }
   }

   @Override
   protected void onDisable() {
      if (mc.options != null) {
         mc.options.keyJump.setDown(false);
      }

      if (this.booleanBase.isEnabled() && this.selectedSlot != -1 && mc.player != null && mc.player.connection != null) {
         this.handleSelectedSlot(this.selectedSlot);
      }

      this.selectedSlot = -1;
   }

   public AutoSpear() {
      super("Auto Spear", IconsPngType.MOVEMENT);
      this.jumpIIi = new BooleanSetting("Jump", "Jump as the lunge fires", true);
      this.booleanBase = new BooleanSetting(
         "Swap Back", "Return to your previous item after the lunge (one clean swap each way \u2014 GrimAC-safe). Off = stay on the spear.", true
      );
      this.selectedSlot = -1;
      this.addSettings(new ConfigSetting[]{this.integerHelper, this.jumpIIi, this.booleanBase});
   }

   private void handleSelectedSlot(int selectedSlot) {
      mc.player.getInventory().setSelectedSlot(selectedSlot);
   }
}

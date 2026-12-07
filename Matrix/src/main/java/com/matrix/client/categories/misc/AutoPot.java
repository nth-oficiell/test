package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.EnumSetting;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import ai.auth.Module;
import com.matrix.client.utils.RefillPotion;
import com.matrix.client.utils.EffectStackUtils;
import com.matrix.client.utils.IconsPngType;

public class AutoPot extends Module {
   public final DoubleSetting doubleHelper;
   private final RefillPotion iIiRefillPotion;
   public final EnumSetting enumHelper = new EnumSetting("Mode", "When to throw a potion", "Auto", "Auto", "While Holding");
   public final DoubleSetting pitchIIi;

   public AutoPot() {
      super("Auto Pot", IconsPngType.MISC);
      this.doubleHelper = new DoubleSetting("Health", "Throw once health is at or below this (Auto mode)", 10.0, 0.1, 20.0, 0.1);
      this.pitchIIi = new DoubleSetting("Pitch", "Downward pitch to throw at", 70.0, 50.0, 90.0, 1.0);
      this.iIiRefillPotion = new RefillPotion();
      this.addSettings(new ConfigSetting[]{this.enumHelper, this.doubleHelper, this.pitchIIi});
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.screen == null && mc.isWindowActive()) {
         boolean equals = this.enumHelper.getCurrentOption().equals("Auto");
         if (equals && mc.player.getHealth() > this.doubleHelper.getValue()) {
            this.iIiRefillPotion.updateTime();
         } else if (this.iIiRefillPotion.canFlag(300.0)) {
            int selectedSlot;
            if (equals) {
               selectedSlot = EffectStackUtils.getSplashPotion(0, 9, MobEffects.INSTANT_HEALTH);
               if (selectedSlot == -1) {
                  return;
               }
            } else {
               selectedSlot = mc.player.getInventory().getSelectedSlot();
            }

            float pitch = mc.player.getXRot();
            int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
            mc.player.getInventory().setSelectedSlot(selectedSlot);
            mc.player.setXRot((float)this.pitchIIi.getValue() - 1.0F + ThreadLocalRandom.current().nextFloat());
            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            mc.player.setXRot(pitch);
            mc.player.getInventory().setSelectedSlot(selectedSlot2);
            this.iIiRefillPotion.updateTime();
         }
      }
   }
}

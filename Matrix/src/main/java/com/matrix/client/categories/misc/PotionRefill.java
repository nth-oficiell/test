package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.RangeSetting;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Items;
import ai.auth.Module;
import com.matrix.client.utils.RefillPotion;
import com.matrix.client.utils.EffectStackUtils;
import com.matrix.client.utils.IconsPngType;

public class PotionRefill extends Module {
   public final RangeSetting delay = new RangeSetting("Delay", "Random milliseconds between each potion move", 30.0, 50.0, 0.0, 300.0, 1.0);
   private double healthPotAmount;
   private final RefillPotion iIiRefillPotion;
   public final BooleanSetting booleanBase = new BooleanSetting("Health Pot Only", "Only refill Instant Health potions", false);

   public PotionRefill() {
      super("Potion Refill", IconsPngType.MISC);
      this.iIiRefillPotion = new RefillPotion();
      this.healthPotAmount = 30.0;
      this.addSettings(new ConfigSetting[]{this.delay, this.booleanBase});
   }

   private void updateMinmaxPot() {
      this.healthPotAmount = this.delay.getMin() + ThreadLocalRandom.current().nextDouble() * (this.delay.getMax() - this.delay.getMin());
   }

   @Override
   protected void onReset() {
      if (mc.player != null) {
         if (mc.screen instanceof InventoryScreen inventoryScreen) {
            if (this.getInventoryStack() != -1 && this.iIiRefillPotion.canFlag(this.healthPotAmount)) {
               int splashPotion = EffectStackUtils.getSplashPotion(9, 36, this.booleanBase.isEnabled() ? MobEffects.INSTANT_HEALTH : null);
               if (splashPotion != -1) {
                  mc.gameMode.handleContainerInput(inventoryScreen.getMenu().containerId, splashPotion, 0, ContainerInput.QUICK_MOVE, mc.player);
                  this.updateMinmaxPot();
                  this.iIiRefillPotion.updateTime();
               }
            }
         } else {
            this.updateMinmaxPot();
            this.iIiRefillPotion.updateTime();
         }
      }
   }

   private int getInventoryStack() {
      for (int i = 0; i < 9; i++) {
         if (mc.player.getInventory().getItem(i).getItem() == Items.AIR) {
            return i;
         }
      }

      return -1;
   }
}

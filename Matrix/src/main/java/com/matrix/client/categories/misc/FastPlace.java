package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.IntegerSetting;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import ai.auth.Module;
import com.matrix.client.utils.Cooldown;
import com.matrix.client.utils.IconsPngType;

public class FastPlace extends Module {
   private final BooleanSetting booleanBase;
   private final IntegerSetting integerHelper;
   private final BooleanSetting fastPlaceBooleanBase;
   private final BooleanSetting onlyXp = new BooleanSetting("Only XP", "", false);
   private final BooleanSetting anticheatSafe;

   @Override
   public void onPostItemUse(Cooldown cooldown) {
      ItemStack mainHandStack = mc.player.getMainHandItem();
      ItemStack offHandStack = mc.player.getOffhandItem();
      Item item = mainHandStack.getItem();
      Item item2 = mc.player.getOffhandItem().getItem();
      if (mainHandStack.is(Items.EXPERIENCE_BOTTLE) || offHandStack.is(Items.EXPERIENCE_BOTTLE) || !this.onlyXp.isEnabled()) {
         if (!this.onlyXp.isEnabled()) {
            if (!(item instanceof BlockItem) && !(item2 instanceof BlockItem)) {
               if (!this.fastPlaceBooleanBase.isEnabled()) {
                  return;
               }
            } else if (!this.booleanBase.isEnabled()) {
               return;
            }
         }

         if (item.components().get(DataComponents.FOOD) == null) {
            if (item2.components().get(DataComponents.FOOD) == null) {
               if (!mainHandStack.is(Items.RESPAWN_ANCHOR) && !mainHandStack.is(Items.GLOWSTONE) && !offHandStack.is(Items.RESPAWN_ANCHOR) && !offHandStack.is(Items.GLOWSTONE)) {
                  if (!(item instanceof ProjectileWeaponItem) && !(item2 instanceof ProjectileWeaponItem)) {
                     int useCooldown = this.integerHelper.getValue();
                     if (this.anticheatSafe.isEnabled() && useCooldown < 2) {
                        double randomDouble = ThreadLocalRandom.current().nextDouble();
                        useCooldown = randomDouble < 0.05 ? 4 : (randomDouble < 0.3 ? 3 : 2);
                     }

                     cooldown.useCooldown = useCooldown;
                  }
               }
            }
         }
      }
   }

   public FastPlace() {
      super("Fast Place", IconsPngType.MISC);
      this.booleanBase = new BooleanSetting("Blocks", "", true);
      this.fastPlaceBooleanBase = new BooleanSetting("Items", "", true);
      this.integerHelper = new IntegerSetting("Delay", "", 0, 0, 10);
      this.anticheatSafe = new BooleanSetting(
         "Anticheat Safe",
         "Delay 0-1 places every tick (50ms) \u2014 under Vulcan Fastplace's minimum, flags every place. Safe floors it at the fastest passing cadence (jittered 2-3 ticks); off = raw delay",
         true
      );
      this.addSettings(new ConfigSetting[]{this.onlyXp, this.booleanBase, this.fastPlaceBooleanBase, this.integerHelper, this.anticheatSafe});
   }
}

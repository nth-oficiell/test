package com.matrix.client.categories.misc;

import com.matrix.client.utils.FrameSnapshot;
import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;

public class AntiTrap extends Module {
   private static final int SWEEP_INTERVAL_TICKS = 20;

   private final BooleanSetting armorStands;
   private final BooleanSetting chestMinecarts;
   private int sweepCounter;

   public AntiTrap() {
      super("Anti Trap", IconsPngType.MISC);
      this.armorStands = new BooleanSetting("Armor Stands", "Removes armor stands placed around you to block your movement.", true);
      this.chestMinecarts = new BooleanSetting("Chest Minecarts", "Removes chest minecarts placed around you to block your movement.", true);
      this.addSettings(new ConfigSetting[]{this.armorStands, this.chestMinecarts});
   }

   @Override
   protected void onEnable() {
      this.sweepCounter = 0;
      int removed = this.sweep();
      if (removed > 0) {
         DisabledEnabled.getInstance()
            .handleDisabledEnabled("Anti Trap", removed + (removed == 1 ? " trap entity removed" : " trap entities removed"), false);
      }
   }

   @Override
   protected void onReset() {
      if (mc.level == null || mc.player == null) {
         return;
      }

      if (++this.sweepCounter < SWEEP_INTERVAL_TICKS) {
         return;
      }

      this.sweepCounter = 0;
      this.sweep();
   }

   private int sweep() {
      if (mc.level == null || mc.player == null) {
         return 0;
      }

      int removed = 0;

      for (Entity entity : FrameSnapshot.entities()) {
         if (this.isTrapEntity(entity) && this.canRemove(entity) && entity.isAlive()) {
            entity.discard();
            removed++;
         }
      }

      return removed;
   }

   private boolean isTrapEntity(Entity entity) {
      if (entity == null) {
         return false;
      } else {
         return this.armorStands.isEnabled() && entity instanceof ArmorStand
            || this.chestMinecarts.isEnabled() && entity instanceof MinecartChest;
      }
   }

   private boolean canRemove(Entity entity) {
      return entity != mc.player && entity.getRootVehicle() != mc.player;
   }
}

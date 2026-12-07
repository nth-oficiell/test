package com.matrix.client.categories.visuals;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.entity.FloorMathUtilsDirection;
import com.matrix.client.entity.FloorMathUtilsDirection.Result;
import com.matrix.client.gui.DisabledEnabled;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class PearlCatch extends Module {
   private final Set<Integer> pearlWarnSet;
   private final DoubleSetting doubleHelper = new DoubleSetting("Radius", "Warn when a pearl lands within this many blocks", 5.0, 1.0, 30.0, 0.5);

   @Override
   public void onEnable() {
      this.pearlWarnSet.clear();
   }

   public PearlCatch() {
      super("Pearl Catch", IconsPngType.VISUAL);
      this.pearlWarnSet = new HashSet<>();
      this.addSettings(new ConfigSetting[]{this.doubleHelper});
   }

   @Override
   public void onReset() {
      if (mc.player != null && mc.level != null) {
         this.pearlWarnSet.removeIf(integer -> mc.level.getEntity(integer) == null);

         for (Entity entity : FrameSnapshot.entities()) {
            if (entity instanceof ThrownEnderpearl enderPearlEntity && !this.pearlWarnSet.contains(enderPearlEntity.getId())) {
               Entity owner = enderPearlEntity.getOwner();
               if (owner instanceof Player && owner != mc.player) {
                  Result vecDirection = FloorMathUtilsDirection.getVecDirectionForVec3dInt(enderPearlEntity.position(), enderPearlEntity.getDeltaMovement(), 300);
                  double distanceTo = mc.player.position().distanceTo(vecDirection.targetPos);
                  if (distanceTo <= this.doubleHelper.getValue()) {
                     DisabledEnabled.getInstance().handleDisabledEnabled("Pearl Incoming!", String.format("Landing ~%.0fm away", distanceTo), true);
                     this.pearlWarnSet.add(enderPearlEntity.getId());
                  }
               }
            }
         }
      }
   }
}

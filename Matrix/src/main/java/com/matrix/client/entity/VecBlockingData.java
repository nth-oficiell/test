package com.matrix.client.entity;

import com.matrix.client.world.BlockStateUtilsDirections;
import com.matrix.client.world.PosBlockUtilsBonus;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.BowGappleType;

public record VecBlockingData(
   int id,
   String name,
   LivingEntity entity,
   Vec3 pos,
   Vec3 serverPos,
   Vec3 velocity,
   Vec3 eye,
   boolean onGround,
   double distance,
   boolean visible,
   float health,
   float absorption,
   boolean healthTrusted,
   float modelEhp,
   PosBlockUtilsBonus.Armor armor,
   float meleeEpf,
   float armorMinDurability,
   float calibration,
   boolean totemInHand,
   BowGappleType main,
   BowGappleType off,
   boolean eating,
   boolean blocking,
   int ticksSinceFresh,
   float lastScaledTaken,
   boolean lastFreshOurs,
   int pops,
   long lastPopTick,
   boolean awaitingTotem,
   BlockStateUtilsDirections.Hole hole,
   double strafeRate,
   double sigma,
   Vec3 lateral,
   boolean immune
) {
   public boolean isHoleSides() {
      return this.hole != null && this.hole.type() != BlockStateUtilsDirections.Type.NONE && this.hole.openSides() == 0;
   }

   public float getHealthTrusted() {
      return this.healthTrusted ? this.health + this.absorption : this.modelEhp;
   }
}

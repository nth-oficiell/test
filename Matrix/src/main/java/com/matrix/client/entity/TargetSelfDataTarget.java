package com.matrix.client.entity;

import com.matrix.client.inventory.BlockEntityUtils;
import com.matrix.client.world.ForcedFaceData;
import com.matrix.client.world.PosBlockUtilsBonus;
import java.util.function.Predicate;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.BonusLevelData;

public record TargetSelfDataTarget(
   LivingEntity target,
   BonusLevelData tuning,
   float maxSelfDamage,
   boolean allowTotemTrade,
   boolean autoObsidian,
   int predictTicks,
   Vec3 spread,
   BlockEntityUtils.Predicted self,
   PosBlockUtilsBonus.Window targetWindow,
   PosBlockUtilsBonus.Window selfWindow,
   float targetEhp,
   boolean targetTotem,
   Predicate<Vec3> veto,
   ForcedFaceData directive
) {
   public TargetSelfDataTarget getSelfTarget(ForcedFaceData d) {
      return new TargetSelfDataTarget(
         this.target,
         this.tuning,
         this.maxSelfDamage,
         this.allowTotemTrade,
         this.autoObsidian,
         this.predictTicks,
         this.spread,
         this.self,
         this.targetWindow,
         this.selfWindow,
         this.targetEhp,
         this.targetTotem,
         this.veto,
         d
      );
   }

   public TargetSelfDataTarget(
      LivingEntity predictTicks,
      BonusLevelData targetEhp,
      float target,
      boolean targetWindow,
      boolean selfWindow,
      int autoObsidian,
      Vec3 self,
      BlockEntityUtils.Predicted tuning,
      PosBlockUtilsBonus.Window targetTotem,
      PosBlockUtilsBonus.Window allowTotemTrade,
      float spread,
      boolean maxSelfDamage,
      Predicate<Vec3> veto
   ) {
      this(
         predictTicks, targetEhp, target, targetWindow, selfWindow, autoObsidian, self, tuning, targetTotem, allowTotemTrade, spread, maxSelfDamage, veto, null
      );
   }
}

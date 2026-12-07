package com.matrix.client.utils;

import net.minecraft.world.phys.Vec3;

public record PreferAnchorData(Vec3 anchor, PreferAnchorData.Kind kind, Vec3 prefer) {
   public Vec3 getPreferAnchor() {
      return this.prefer != null ? this.prefer : this.anchor;
   }

   public PreferAnchorData(Vec3 anchor, PreferAnchorData.Kind kind, Vec3 prefer) {
      if (kind == null) {
         kind = PreferAnchorData.Kind.CELL;
      }

      this.anchor = anchor;
      this.kind = kind;
      this.prefer = prefer;
   }

   public static PreferAnchorData getLowMelee(Vec3 prefer, Vec3 targetFeet) {
      return new PreferAnchorData(prefer, PreferAnchorData.Kind.MELEE_LOW, targetFeet);
   }

   public static PreferAnchorData getMelee(Vec3 prefer, Vec3 targetFeet) {
      return new PreferAnchorData(prefer, PreferAnchorData.Kind.MELEE, targetFeet);
   }

   public static PreferAnchorData getCell(Vec3 at) {
      return new PreferAnchorData(at, PreferAnchorData.Kind.CELL, at);
   }

   public static PreferAnchorData getCrystal(Vec3 prefer, Vec3 crystalCentre) {
      return new PreferAnchorData(prefer, PreferAnchorData.Kind.CRYSTAL, crystalCentre);
   }

   public static enum Kind {
      MELEE,
      CRYSTAL,
      CELL,
      MELEE_LOW;
   }
}

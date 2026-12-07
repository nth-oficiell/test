package com.matrix.client.utils;

import com.matrix.client.utils.BackTrackUtils;
import net.minecraft.world.phys.Vec3;

public record FrameArrivalData(int id, Vec3 base, Vec3 pos, long arrivalFrame) {
   public FrameArrivalData getPositionPosData(Vec3 frame, long position) {
      return new FrameArrivalData(this.id, frame, frame, position);
   }

   public static FrameArrivalData getPositionPosData(int frame, long id) {
      return new FrameArrivalData(frame, null, null, id);
   }

   public FrameArrivalData getBase(Vec3 frame, long position) {
      return new FrameArrivalData(this.id, this.base, frame, position);
   }

   public FrameArrivalData getArrivalFrame(Vec3 newPos, Vec3 newBase) {
      return new FrameArrivalData(this.id, newPos, newBase, this.arrivalFrame);
   }

   public boolean isBasePos() {
      return this.base != null && this.pos != null;
   }

   public FrameArrivalData getBase(long dx, long dy, long frame, long dz) {
      if (this.base == null) {
         return new FrameArrivalData(this.id, null, null, dz);
      } else {
         Vec3 vec3d = BackTrackUtils.getVec3d(this.base, dx, dy, frame);
         return new FrameArrivalData(this.id, vec3d, vec3d, dz);
      }
   }
}

package com.matrix.client.entity;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class BoxVisibilityRaycaster {
   private static final double[] X_SIDES = new double[]{0.0, 1.0};
   private static final double[] Y_FRACTIONS = new double[]{0.0, 0.5, 1.0};
   private static final double[] Z_SIDES = new double[]{0.0, 1.0};

   private BoxVisibilityRaycaster() {
   }

   public static float computeVisibleFraction(Vec3 vec, AABB box, Entity entity, BlockPos pos, BlockPos pos2) {
      ClientLevel world = Minecraft.getInstance().level;
      if (world != null && vec != null && box != null) {
         AABB box3 = pos == null
            ? null
            : new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.0 - 0.001, pos.getZ() + 1.0);
         CollisionContext shapeContext = entity == null ? CollisionContext.empty() : CollisionContext.of(entity);
         int raycastCounter = 0;

         for (double raycastValue : X_SIDES) {
            for (double raycastFactor : Y_FRACTIONS) {
               for (double zSidesItem : Z_SIDES) {
                  double x = raycastValue == 0.0 ? box.minX + 0.001 : box.maxX - 0.001;
                  double y = box.minY + (box.maxY - box.minY) * raycastFactor;
                  double z = zSidesItem == 0.0 ? box.minZ + 0.001 : box.maxZ - 0.001;
                  Vec3 vec3d = new Vec3(x, y, z);
                  BlockHitResult raycast = world.clip(new ClipContext(vec3d, vec, Block.COLLIDER, Fluid.NONE, shapeContext));
                  boolean raycastFlag = raycast.getType() == Type.MISS || pos2 != null && raycast.getType() == Type.BLOCK && raycast.getBlockPos().equals(pos2);
                  if (raycastFlag && box3 != null && box3.clip(vec3d, vec).isPresent()) {
                     raycastFlag = false;
                  }

                  if (raycastFlag) {
                     raycastCounter++;
                  }
               }
            }
         }

         return raycastCounter / 12.0F;
      } else {
         return 0.0F;
      }
   }
}

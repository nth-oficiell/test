package com.matrix.client.entity;

import com.matrix.client.inventory.BlockEntityUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class EntityCenterUtils {

   public static float getBoxBounding(BlockPos pos, BlockPos pos2, BlockEntityUtils.Predicted predicted) {
      LocalPlayer player = Minecraft.getInstance().player;
      if (player != null && pos != null) {
         Vec3 vec3d = predicted != null ? predicted.feet() : player.position();
         AABB box = predicted != null ? predicted.box() : player.getBoundingBox();
         return BlockEntityUtils.getCreativeSpectator(player, Vec3.atCenterOf(pos), vec3d, box, pos2, pos, 5.0F);
      } else {
         return 0.0F;
      }
   }

   public static float getBoxBounding(LivingEntity entity, BlockEntityUtils.Predicted predicted, BlockPos pos, BlockPos pos2) {
      if (entity != null && pos != null) {
         Vec3 vec3d = predicted != null ? predicted.feet() : entity.position();
         AABB box = predicted != null ? predicted.box() : entity.getBoundingBox();
         return BlockEntityUtils.getCreativeSpectator(entity, Vec3.atCenterOf(pos), vec3d, box, pos2, pos, 5.0F);
      } else {
         return 0.0F;
      }
   }

   private EntityCenterUtils() {
   }
}

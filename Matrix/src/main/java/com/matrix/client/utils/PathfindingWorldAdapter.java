package com.matrix.client.utils;

import com.matrix.client.inventory.BlockEntityUtils;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.matrix.client.utils.AStarPathfinder;
import com.matrix.client.utils.BlockHazardFlags;

public final class PathfindingWorldAdapter implements AStarPathfinder.World {
   private final LongOpenHashSet crystalCellKeys;
   private long cachedTick;
   private static RegistryAccess registryManager;
   private static Holder<Enchantment> featherFallingEntry;
   private Level cachedWorld;
   private final MutableBlockPos scratchPos = new MutableBlockPos();

   @Override
   public int getBlockFlags(int x2, int y2, int z2) {
      Level world = getClientWorld();
      if (world == null) {
         return 0;
      } else {
         int stateBlock = BlockHazardFlags.getHazardFlags(world, new BlockPos(x2, y2, z2));
         if (this.isOccupiedByCrystal(world, x2, y2, z2)) {
            stateBlock |= 1048576;
         }

         return stateBlock;
      }
   }

   static boolean isWorldAndPlayerPresent() {
      Minecraft instance = Minecraft.getInstance();
      return instance != null && instance.level != null && instance.player != null;
   }

   private boolean isOccupiedByCrystal(Level world, int hashOpenValue, int y2, int z2) {
      long time = world.getGameTime();
      if (world != this.cachedWorld || time != this.cachedTick) {
         this.cachedWorld = world;
         this.cachedTick = time;
         this.refreshCrystalCells(world);
      }

      return this.crystalCellKeys.isEmpty()
         ? false
         : this.crystalCellKeys.contains(AStarPathfinder.packPosKey(hashOpenValue, y2, z2)) || this.crystalCellKeys.contains(AStarPathfinder.packPosKey(hashOpenValue, y2 + 1, z2));
   }

   @Override
   public double getCollisionTopY(int mutableHashValue, int mutableHashValue2, int mutableHashValue3) {
      Level world = getClientWorld();
      if (world == null) {
         return Double.NaN;
      } else {
         this.scratchPos.set(mutableHashValue, mutableHashValue2, mutableHashValue3);
         BlockState blockState = world.getBlockState(this.scratchPos);
         VoxelShape collisionShape = blockState.getCollisionShape(world, this.scratchPos);
         return collisionShape.isEmpty() ? Double.NaN : mutableHashValue2 + collisionShape.max(Axis.Y);
      }
   }

   public static float getArmorProtectionScore(LivingEntity entity) {
      if (entity == null) {
         return 0.0F;
      } else {
         Minecraft instance = Minecraft.getInstance();
         if (instance != null && instance.level != null) {
            float registryEquipped = BlockEntityUtils.getRegistryEquipped(entity);
            RegistryAccess dynamicRegistryManager = instance.level.registryAccess();
            if (dynamicRegistryManager != registryManager) {
               registryManager = dynamicRegistryManager;
               featherFallingEntry = findFeatherFallingEntry(dynamicRegistryManager);
            }

            int registryEquippedValue = featherFallingEntry == null ? 0 : EnchantmentHelper.getItemEnchantmentLevel(featherFallingEntry, entity.getItemBySlot(EquipmentSlot.FEET));
            return registryEquipped + 3.0F * registryEquippedValue;
         } else {
            return 0.0F;
         }
      }
   }

   private void refreshCrystalCells(Level world) {
      this.crystalCellKeys.clear();
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer clientPlayerEntity = instance == null ? null : instance.player;
      if (clientPlayerEntity != null) {
         AABB expand = clientPlayerEntity.getBoundingBox().inflate(32.0, 24.0, 32.0);
         int boundingBoxCounter = 0;

         for (EndCrystal endCrystalEntity : world.getEntitiesOfClass(EndCrystal.class, expand, Entity::isAlive)) {
            if (boundingBoxCounter++ >= 24) {
               break;
            }

            AABB boundingBox = endCrystalEntity.getBoundingBox();
            int floorMinX = (int)Math.floor(boundingBox.minX);
            int boundingBoxLimit = (int)Math.floor(boundingBox.maxX - 1.0E-6);
            int floorMinY = (int)Math.floor(boundingBox.minY);
            int floor2 = (int)Math.floor(boundingBox.maxY - 1.0E-6);
            int floorMinZ = (int)Math.floor(boundingBox.minZ);
            int floor3 = (int)Math.floor(boundingBox.maxZ - 1.0E-6);

            for (int i = floorMinX; i <= boundingBoxLimit; i++) {
               for (int j = floorMinY; j <= floor2; j++) {
                  for (int k = floorMinZ; k <= floor3; k++) {
                     this.crystalCellKeys.add(AStarPathfinder.packPosKey(i, j, k));
                  }
               }
            }
         }
      }
   }

   private static Holder<Enchantment> findFeatherFallingEntry(RegistryAccess dynamicRegistryManager) {
      Optional optional = dynamicRegistryManager.lookup(Registries.ENCHANTMENT);
      if (optional.isEmpty()) {
         return null;
      } else {
         Optional optional2 = ((Registry)optional.get()).get(Enchantments.FEATHER_FALLING);
         return optional2.isPresent() ? (Holder)optional2.get() : null;
      }
   }

   private static Level getClientWorld() {
      Minecraft instance = Minecraft.getInstance();
      return instance == null ? null : instance.level;
   }

   @Override
   public int getBottomY() {
      Level world = getClientWorld();
      return world == null ? -64 : world.getMinY();
   }

   @Override
   public boolean hasCollision(int mutableByteValue, int mutableByteValue2, int mutableByteValue3) {
      Level world = getClientWorld();
      if (world == null) {
         return false;
      } else {
         this.scratchPos.set(mutableByteValue, mutableByteValue2, mutableByteValue3);
         return !world.getBlockState(this.scratchPos).getCollisionShape(world, this.scratchPos).isEmpty();
      }
   }

   public PathfindingWorldAdapter() {
      this.crystalCellKeys = new LongOpenHashSet();
      this.cachedTick = Long.MIN_VALUE;
   }
}

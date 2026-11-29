package com.matrix.client.utils;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.BlockState;
import net.minecraft.block.ShapeContext;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.enchantment.Enchantments;
import net.minecraft.entity.DamageUtil;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.effect.StatusEffectInstance;
import net.minecraft.entity.effect.StatusEffects;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.World;

public final class CrystalDamage {
   private static final RegistryKey<Enchantment>[] PROTECTION_KEYS = new RegistryKey[]{Enchantments.PROTECTION, Enchantments.BLAST_PROTECTION};

   private static final net.minecraft.entity.EquipmentSlot[] ARMOR_SLOTS = new net.minecraft.entity.EquipmentSlot[]{
      net.minecraft.entity.EquipmentSlot.HEAD, net.minecraft.entity.EquipmentSlot.CHEST, net.minecraft.entity.EquipmentSlot.LEGS, net.minecraft.entity.EquipmentSlot.FEET
   };

   private CrystalDamage() {
   }

   public static float estimate(Vec3d center, LivingEntity entity) {
      return new CrystalDamage.Victim(entity, Vec3d.ZERO).damage(center, 6.0F, null);
   }

   public static float health(LivingEntity entity) {
      return entity.getHealth() + entity.getAbsorptionAmount();
   }

   public static boolean endangers(PlayerEntity self, float damage) {
      return !self.isCreative() && damage * 1.15F + 2.0F >= health(self);
   }

   private static float falloff(double exposure, double diameter) {
      return (float)((exposure * exposure + exposure) / 2.0D * 7.0D * diameter + 1.0D);
   }

   private static float scaled(LivingEntity entity, float damage) {
      if (!(entity instanceof PlayerEntity)) {
         return damage;
      } else {
         return switch (entity.getEntityWorld().getDifficulty()) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(damage / 2.0F + 1.0F, damage);
            case NORMAL -> damage;
            case HARD -> damage * 1.5F;
         };
      }
   }

   private static float protection(LivingEntity entity) {
      try {
         Registry<Enchantment> enchantments = entity.getEntityWorld().getRegistryManager().getOrThrow(RegistryKeys.ENCHANTMENT);
         int total = 0;

         for (net.minecraft.entity.EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getEquippedStack(slot);
            if (!stack.isEmpty()) {
               int weight = 1;

               for (RegistryKey<Enchantment> key : PROTECTION_KEYS) {
                  Enchantment enchantment = enchantments.get(key);
                  if (enchantment != null) {
                     total += weight * EnchantmentHelper.getLevel(enchantments.getEntry(enchantment), stack);
                  }

                  weight = 2;
               }
            }
         }

         return (float)total;
      } catch (Throwable var7) {
         return 0.0F;
      }
   }

   public static final class Victim {
      private final LivingEntity entity;
      private final Vec3d position;
      private final Box box;
      private final float armor;
      private final float toughness;
      private final float protection;
      private final float resistance;
      private final Map<Vec3d, Float> exposures = new HashMap<>();

      public Victim(LivingEntity entity, Vec3d offset) {
         this.entity = entity;
         this.position = entity.getEntityPos().add(offset);
         this.box = entity.getBoundingBox().offset(offset);
         this.armor = entity.getArmor();
         this.toughness = (float)entity.getAttributeValue(EntityAttributes.ARMOR_TOUGHNESS);
         this.protection = CrystalDamage.protection(entity);
         StatusEffectInstance effect = entity.getStatusEffect(StatusEffects.RESISTANCE);
         this.resistance = effect == null ? 1.0F : Math.max(25 - (effect.getAmplifier() + 1) * 5, 0) / 25.0F;
      }

      public LivingEntity entity() {
         return this.entity;
      }

      public float damage(Vec3d center, float power, BlockPos ignored) {
         return this.reduce(this.raw(center, power, ignored));
      }

      public float raw(Vec3d center, float power, BlockPos ignored) {
         double diameter = power * 2.0D;
         double distance = Math.sqrt(this.position.squaredDistanceTo(center)) / diameter;
         if (distance > 1.0D) {
            return 0.0F;
         } else {
            float damage = CrystalDamage.scaled(this.entity, CrystalDamage.falloff((1.0D - distance) * this.exposure(center, ignored), diameter));
            return damage - this.blocked(center, damage);
         }
      }

      public float upperBound(Vec3d center, float power) {
         double diameter = power * 2.0D;
         double distance = Math.sqrt(this.position.squaredDistanceTo(center)) / diameter;
         return distance > 1.0D ? 0.0F : this.reduce(CrystalDamage.scaled(this.entity, CrystalDamage.falloff(1.0D - distance, diameter)));
      }

      public float reduce(float raw) {
         float damage = DamageUtil.getDamageLeft(
            this.entity, raw, this.entity.getEntityWorld().getDamageSources().explosion(null, null), this.armor, this.toughness
         );
         return DamageUtil.getInflictedDamage(damage * this.resistance, this.protection);
      }

      private float blocked(Vec3d center, float damage) {
         if (damage <= 0.0F || !this.entity.isBlocking()) {
            return 0.0F;
         } else {
            Vec3d facing = this.entity.getRotationVec(0.0F);
            Vec3d toward = center.subtract(this.position);
            Vec3d flat = new Vec3d(toward.x, 0.0D, toward.z).normalize();
            double dot = MathHelper.clamp(flat.dotProduct(facing), -1.0D, 1.0D);
            return Math.acos(dot) <= 1.0D ? damage : 0.0F;
         }
      }

      private float exposure(Vec3d center, BlockPos ignored) {
         Float known = this.exposures.get(center);
         if (known != null) {
            return known;
         } else {
            float seen = this.openAir(center, ignored) ? 1.0F : this.seenPercent(center, ignored);
            this.exposures.put(center, seen);
            return seen;
         }
      }

      private boolean openAir(Vec3d center, BlockPos ignored) {
         World level = this.entity.getEntityWorld();
         ShapeContext context = ShapeContext.of(this.entity);
         int minX = MathHelper.floor(Math.min(this.box.minX, center.x));
         int minY = MathHelper.floor(Math.min(this.box.minY, center.y));
         int minZ = MathHelper.floor(Math.min(this.box.minZ, center.z));
         int maxX = MathHelper.floor(Math.max(this.box.maxX, center.x));
         int maxY = MathHelper.floor(Math.max(this.box.maxY, center.y));
         int maxZ = MathHelper.floor(Math.max(this.box.maxZ, center.z));
         BlockPos.Mutable cursor = new BlockPos.Mutable();

         for (int x = minX; x <= maxX; x++) {
            for (int y = minY; y <= maxY; y++) {
               for (int z = minZ; z <= maxZ; z++) {
                  cursor.set(x, y, z);
                  if (!cursor.equals(ignored)) {
                     BlockState state = level.getBlockState(cursor);
                     if (!state.getCollisionShape(level, cursor, context).isEmpty()) {
                        return false;
                     }
                  }
               }
            }
         }

         return true;
      }

      private float seenPercent(Vec3d center, BlockPos ignored) {
         double stepX = 1.0D / ((this.box.maxX - this.box.minX) * 2.0D + 1.0D);
         double stepY = 1.0D / ((this.box.maxY - this.box.minY) * 2.0D + 1.0D);
         double stepZ = 1.0D / ((this.box.maxZ - this.box.minZ) * 2.0D + 1.0D);
         double offsetX = (1.0D - Math.floor(1.0D / stepX) * stepX) / 2.0D;
         double offsetZ = (1.0D - Math.floor(1.0D / stepZ) * stepZ) / 2.0D;
         World level = this.entity.getEntityWorld();
         int seen = 0;
         int total = 0;

         for (double fx = 0.0D; fx <= 1.0D; fx += stepX) {
            for (double fy = 0.0D; fy <= 1.0D; fy += stepY) {
               for (double fz = 0.0D; fz <= 1.0D; fz += stepZ) {
                  Vec3d from = new Vec3d(
                     MathHelper.lerp(fx, this.box.minX, this.box.maxX) + offsetX,
                     MathHelper.lerp(fy, this.box.minY, this.box.maxY),
                     MathHelper.lerp(fz, this.box.minZ, this.box.maxZ) + offsetZ
                  );
                  BlockHitResult hit = level.raycast(
                     new RaycastContext(from, center, RaycastContext.ShapeType.COLLIDER, RaycastContext.FluidHandling.NONE, this.entity)
                  );
                  if (hit.getType() == HitResult.Type.MISS || hit.getBlockPos().equals(ignored)) {
                     seen++;
                  }

                  total++;
               }
            }
         }

         return (float)seen / (float)total;
      }
   }
}

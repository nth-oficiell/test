package com.matrix.client.utils;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class CrystalDamage {
   private static final ResourceKey<Enchantment>[] PROTECTION_KEYS = new ResourceKey[]{Enchantments.PROTECTION, Enchantments.BLAST_PROTECTION};

   private static final net.minecraft.world.entity.EquipmentSlot[] ARMOR_SLOTS = new net.minecraft.world.entity.EquipmentSlot[]{
      net.minecraft.world.entity.EquipmentSlot.HEAD, net.minecraft.world.entity.EquipmentSlot.CHEST, net.minecraft.world.entity.EquipmentSlot.LEGS, net.minecraft.world.entity.EquipmentSlot.FEET
   };

   private CrystalDamage() {
   }

   public static float estimate(Vec3 center, LivingEntity entity) {
      return new CrystalDamage.Victim(entity, Vec3.ZERO).damage(center, 6.0F, null);
   }

   public static float health(LivingEntity entity) {
      return entity.getHealth() + entity.getAbsorptionAmount();
   }

   public static boolean endangers(Player self, float damage) {
      return !self.isCreative() && damage * 1.15F + 2.0F >= health(self);
   }

   private static float falloff(double exposure, double diameter) {
      return (float)((exposure * exposure + exposure) / 2.0D * 7.0D * diameter + 1.0D);
   }

   private static float scaled(LivingEntity entity, float damage) {
      if (!(entity instanceof Player)) {
         return damage;
      } else {
         return switch (entity.level().getDifficulty()) {
            case PEACEFUL -> 0.0F;
            case EASY -> Math.min(damage / 2.0F + 1.0F, damage);
            case NORMAL -> damage;
            case HARD -> damage * 1.5F;
         };
      }
   }

   private static float protection(LivingEntity entity) {
      try {
         Registry<Enchantment> enchantments = entity.level().registryAccess().lookupOrThrow(Registries.ENCHANTMENT);
         int total = 0;

         for (net.minecraft.world.entity.EquipmentSlot slot : ARMOR_SLOTS) {
            ItemStack stack = entity.getItemBySlot(slot);
            if (!stack.isEmpty()) {
               int weight = 1;

               for (ResourceKey<Enchantment> key : PROTECTION_KEYS) {
                  Enchantment enchantment = enchantments.getValue(key);
                  if (enchantment != null) {
                     total += weight * EnchantmentHelper.getItemEnchantmentLevel(enchantments.wrapAsHolder(enchantment), stack);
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
      private final Vec3 position;
      private final AABB box;
      private final float armor;
      private final float toughness;
      private final float protection;
      private final float resistance;
      private final Map<Vec3, Float> exposures = new HashMap<>();

      public Victim(LivingEntity entity, Vec3 offset) {
         this.entity = entity;
         this.position = entity.position().add(offset);
         this.box = entity.getBoundingBox().move(offset);
         this.armor = entity.getArmorValue();
         this.toughness = (float)entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS);
         this.protection = CrystalDamage.protection(entity);
         MobEffectInstance effect = entity.getEffect(MobEffects.RESISTANCE);
         this.resistance = effect == null ? 1.0F : Math.max(25 - (effect.getAmplifier() + 1) * 5, 0) / 25.0F;
      }

      public LivingEntity entity() {
         return this.entity;
      }

      public float damage(Vec3 center, float power, BlockPos ignored) {
         return this.reduce(this.raw(center, power, ignored));
      }

      public float raw(Vec3 center, float power, BlockPos ignored) {
         double diameter = power * 2.0D;
         double distance = Math.sqrt(this.position.distanceToSqr(center)) / diameter;
         if (distance > 1.0D) {
            return 0.0F;
         } else {
            float damage = CrystalDamage.scaled(this.entity, CrystalDamage.falloff((1.0D - distance) * this.exposure(center, ignored), diameter));
            return damage - this.blocked(center, damage);
         }
      }

      public float upperBound(Vec3 center, float power) {
         double diameter = power * 2.0D;
         double distance = Math.sqrt(this.position.distanceToSqr(center)) / diameter;
         return distance > 1.0D ? 0.0F : this.reduce(CrystalDamage.scaled(this.entity, CrystalDamage.falloff(1.0D - distance, diameter)));
      }

      public float reduce(float raw) {
         float damage = CombatRules.getDamageAfterAbsorb(
            this.entity, raw, this.entity.level().damageSources().explosion(null, null), this.armor, this.toughness
         );
         return CombatRules.getDamageAfterMagicAbsorb(damage * this.resistance, this.protection);
      }

      private float blocked(Vec3 center, float damage) {
         if (damage <= 0.0F || !this.entity.isBlocking()) {
            return 0.0F;
         } else {
            Vec3 facing = this.entity.getViewVector(0.0F);
            Vec3 toward = center.subtract(this.position);
            Vec3 flat = new Vec3(toward.x, 0.0D, toward.z).normalize();
            double dot = Mth.clamp(flat.dot(facing), -1.0D, 1.0D);
            return Math.acos(dot) <= 1.0D ? damage : 0.0F;
         }
      }

      private float exposure(Vec3 center, BlockPos ignored) {
         Float known = this.exposures.get(center);
         if (known != null) {
            return known;
         } else {
            float seen = this.openAir(center, ignored) ? 1.0F : this.seenPercent(center, ignored);
            this.exposures.put(center, seen);
            return seen;
         }
      }

      private boolean openAir(Vec3 center, BlockPos ignored) {
         Level level = this.entity.level();
         CollisionContext context = CollisionContext.of(this.entity);
         int minX = Mth.floor(Math.min(this.box.minX, center.x));
         int minY = Mth.floor(Math.min(this.box.minY, center.y));
         int minZ = Mth.floor(Math.min(this.box.minZ, center.z));
         int maxX = Mth.floor(Math.max(this.box.maxX, center.x));
         int maxY = Mth.floor(Math.max(this.box.maxY, center.y));
         int maxZ = Mth.floor(Math.max(this.box.maxZ, center.z));
         BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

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

      private float seenPercent(Vec3 center, BlockPos ignored) {
         double stepX = 1.0D / ((this.box.maxX - this.box.minX) * 2.0D + 1.0D);
         double stepY = 1.0D / ((this.box.maxY - this.box.minY) * 2.0D + 1.0D);
         double stepZ = 1.0D / ((this.box.maxZ - this.box.minZ) * 2.0D + 1.0D);
         double offsetX = (1.0D - Math.floor(1.0D / stepX) * stepX) / 2.0D;
         double offsetZ = (1.0D - Math.floor(1.0D / stepZ) * stepZ) / 2.0D;
         Level level = this.entity.level();
         int seen = 0;
         int total = 0;

         for (double fx = 0.0D; fx <= 1.0D; fx += stepX) {
            for (double fy = 0.0D; fy <= 1.0D; fy += stepY) {
               for (double fz = 0.0D; fz <= 1.0D; fz += stepZ) {
                  Vec3 from = new Vec3(
                     Mth.lerp(fx, this.box.minX, this.box.maxX) + offsetX,
                     Mth.lerp(fy, this.box.minY, this.box.maxY),
                     Mth.lerp(fz, this.box.minZ, this.box.maxZ) + offsetZ
                  );
                  BlockHitResult hit = level.clip(
                     new ClipContext(from, center, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this.entity)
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

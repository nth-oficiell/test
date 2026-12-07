package com.matrix.client.utils;

import com.matrix.client.inventory.InventoryStackUtilsEmpty;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public final class SwordAttributeAndHazardUtils {
   public static final double[] STEP_PROBE_DISTANCES = new double[]{0.45, 1.0};

   private SwordAttributeAndHazardUtils() {
   }

   static boolean hasCollision(Level world, BlockPos pos2) {
      BlockState blockState = world.getBlockState(pos2);
      return !blockState.getCollisionShape(world, pos2).isEmpty();
   }

   public static boolean isStepDirectionSafe(Level world, Vec3 vec, double downValue, double deltaZ) {
      if (world != null && vec != null) {
         double hypot = Math.hypot(downValue, deltaZ);
         if (!(hypot > 1.0E-6)) {
            return true;
         } else {
            double downFactor = downValue / hypot;
            double downFactor2 = deltaZ / hypot;
            int y = (int)Math.floor(vec.y + 0.01);

            for (double stepProbeDistancesItem : STEP_PROBE_DISTANCES) {
               int x = (int)Math.floor(vec.x + downFactor * stepProbeDistancesItem);
               int z = (int)Math.floor(vec.z + downFactor2 * stepProbeDistancesItem);
               if (isHazardBlock(world, new BlockPos(x, y, z)) || isHazardBlock(world, new BlockPos(x, y + 1, z))) {
                  return false;
               }

               BlockPos blockPos = new BlockPos(x, y, z);
               if (!hasCollision(world, blockPos)) {
                  boolean downFlag = false;
                  int downCounter = 1;

                  while (true) {
                     if (downCounter <= 4) {
                        BlockPos down = blockPos.below(downCounter);
                        if (isHazardBlock(world, down) || isLava(world.getBlockState(down))) {
                           return false;
                        }

                        if (!hasCollision(world, down)) {
                           downCounter++;
                           continue;
                        }

                        downFlag = true;
                     }

                     if (!downFlag) {
                        return false;
                     }
                     break;
                  }
               }
            }

            return true;
         }
      } else {
         return true;
      }
   }

   public static boolean isSwordWithDamageAtLeast(ItemStack stack, double blockAttributeValue) {
      return isSword(stack) && getSwordDamage(stack) >= blockAttributeValue - 1.0E-6;
   }

   public static double getSwordDamage(ItemStack stack) {
      if (!isSword(stack)) {
         return Double.NEGATIVE_INFINITY;
      } else {
         double[] doubles = new double[1];
         stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, sum) -> {
            if (isSameAttribute(attr, Attributes.ATTACK_DAMAGE) && sum.operation() == Operation.ADD_VALUE) {
               doubles[0] += sum.amount();
            }
         });
         return 1.0 + doubles[0] + getSharpnessBonus(InventoryStackUtilsEmpty.getEnchantmentsDefault(stack, Enchantments.SHARPNESS));
      }
   }

   static boolean isLava(BlockState state) {
      return state != null && state.getFluidState().is(FluidTags.LAVA);
   }

   public static double getSharpnessBonus(int blockAttributeLimit) {
      return blockAttributeLimit > 0 ? 0.5 * blockAttributeLimit + 0.5 : 0.0;
   }

   public static double getMaxValue(double[] blockAttributeValues) {
      double blockAttributeValue = Double.NEGATIVE_INFINITY;
      if (blockAttributeValues != null) {
         for (double blockAttributeLimit : blockAttributeValues) {
            if (blockAttributeLimit > blockAttributeValue) {
               blockAttributeValue = blockAttributeLimit;
            }
         }
      }

      return blockAttributeValue;
   }

   public static boolean isSword(ItemStack stack) {
      return InventoryStackUtilsEmpty.canSwordsEmpty(stack);
   }

   static boolean isHazardBlock(Level world, BlockPos pos2) {
      BlockState blockState = world.getBlockState(pos2);
      return isLava(blockState)
         ? true
         : blockState.is(Blocks.FIRE)
            || blockState.is(Blocks.SOUL_FIRE)
            || blockState.is(Blocks.MAGMA_BLOCK)
            || blockState.is(Blocks.CACTUS)
            || blockState.is(Blocks.SWEET_BERRY_BUSH)
            || blockState.is(Blocks.POWDER_SNOW)
            || blockState.is(Blocks.COBWEB)
            || blockState.is(Blocks.WITHER_ROSE)
            || blockState.is(Blocks.CAMPFIRE)
            || blockState.is(Blocks.SOUL_CAMPFIRE);
   }

   public static double getAttackSpeed(ItemStack stack) {
      if (stack != null && !stack.isEmpty()) {
         double[] doubles = new double[1];
         stack.forEachModifier(EquipmentSlot.MAINHAND, (attr, mod) -> {
            if (isSameAttribute(attr, Attributes.ATTACK_SPEED) && mod.operation() == Operation.ADD_VALUE) {
               doubles[0] += mod.amount();
            }
         });
         double modifiersAttributeLimit = 4.0 + doubles[0];
         return modifiersAttributeLimit > 0.0 ? modifiersAttributeLimit : 4.0;
      } else {
         return 4.0;
      }
   }

   private static boolean isSameAttribute(Holder<Attribute> registryEntry, Holder<Attribute> registryEntry2) {
      if (registryEntry == registryEntry2) {
         return true;
      } else {
         Optional optional = registryEntry2.unwrapKey();
         return optional.isPresent() && registryEntry.is((ResourceKey)optional.get());
      }
   }
}

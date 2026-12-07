package com.matrix.client.inventory;

import com.matrix.client.world.BoxLengthUtils;
import com.matrix.client.world.MathClampUtils;
import com.matrix.client.world.PosBlockUtilsBonus;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CartographyTableBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CraftingTableBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DragonEggBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.GrindstoneBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LoomBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.StonecutterBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;

public final class BlockEntityUtils {
   public static final Direction[] idleDirections = new Direction[]{Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
   public static final Direction[] directions = new Direction[]{Direction.UP};
   private static Holder<Enchantment> registryEntry;
   private static final double[] squaredTable = new double[]{0.2, 0.35, 0.5, 0.65, 0.8};
   private static final double[] pointVectorTable = new double[]{0.25, 0.5, 0.75};
   private static final int[][] blockEntityInts = new int[][]{{0, -1}, {0, 1}, {-1, 0}, {1, 0}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
   private static final EquipmentSlot[] equipmentSlots = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};
   private static final Minecraft blockEntityMinecraftClient = Minecraft.getInstance();
   private static final int UNUSED_ONE = 1;
   private static RegistryAccess registryManager;
   private static Holder<Enchantment> optionalEnchantment;

   public static boolean canEntitiesInstance(BlockPos pos) {
      return canBedrockObsidian(pos) && blockEntityMinecraftClient.level.isEmptyBlock(pos.above()) && blockEntityMinecraftClient.level.getEntities(null, getBox3(pos)).isEmpty();
   }

   public static boolean canBedrockObsidian(BlockPos pos2) {
      BlockState blockState = blockEntityMinecraftClient.level.getBlockState(pos2);
      return blockState.is(Blocks.OBSIDIAN) || blockState.is(Blocks.BEDROCK);
   }

   public static boolean isEmpty(BlockPos pos) {
      if (blockEntityMinecraftClient.level.getBlockState(pos).canBeReplaced() && blockEntityMinecraftClient.level.isEmptyBlock(pos.above())) {
         return !blockEntityMinecraftClient.level.isUnobstructed(Blocks.OBSIDIAN.defaultBlockState(), pos, CollisionContext.empty())
            ? false
            : blockEntityMinecraftClient.level.getEntities(null, getBox3(pos)).isEmpty();
      } else {
         return false;
      }
   }

   public static boolean isModifyBlocks() {
      return blockEntityMinecraftClient.player.mayBuild();
   }

   public static boolean isAmplifierEffect() {
      MobEffectInstance statusEffect = blockEntityMinecraftClient.player.getEffect(MobEffects.WEAKNESS);
      if (statusEffect == null) {
         return true;
      } else {
         MobEffectInstance statusEffect2 = blockEntityMinecraftClient.player.getEffect(MobEffects.STRENGTH);
         double amplifierEffectLimit = 1.0 - 4.0 * (statusEffect.getAmplifier() + 1) + (statusEffect2 == null ? 0.0 : 3.0 * (statusEffect2.getAmplifier() + 1));
         return amplifierEffectLimit > 0.0;
      }
   }

   private static Vec3 getVectorMultiply(Vec3 vec, float vectorMultiplyValue, float degrees, double raycastVectorFactor) {
      return vec.add(blockEntityMinecraftClient.player.calculateViewVector(degrees, vectorMultiplyValue).scale(raycastVectorFactor + 1.0));
   }

   public static boolean canModifyInstance(BlockPos pos) {
      if (blockEntityMinecraftClient.player.mayBuild()) {
         return true;
      } else {
         int modifyLimit = SelectedInventoryUtils.getValue(Items.END_CRYSTAL);
         return modifyLimit >= 0 && blockEntityMinecraftClient.player.getInventory().getItem(modifyLimit).canPlaceOnBlockInAdventureMode(new BlockInWorld(blockEntityMinecraftClient.level, pos, false));
      }
   }

   public static boolean canAbsorptionHealth(Vec3 vec, BlockPos pos, boolean absorptionHealthFlag, float absorptionHealthValue) {
      LocalPlayer player = blockEntityMinecraftClient.player;
      float attributeArmor = getAttributeArmor(vec, pos);
      return BoxLengthUtils.canFlag(attributeArmor, player.getHealth(), player.getAbsorptionAmount(), absorptionHealthFlag, absorptionHealthValue);
   }

   public static float getAmount(Vec3 vec, AABB box, Entity entity, BlockPos pos) {
      return getLerpMin(vec, box, entity, pos, null);
   }

   public static boolean canBoundingBox(Vec3 vec, float boundingBoxValue, float degrees, Entity entity, double raycastVectorFactor) {
      if (!canRaycastVector(vec, boundingBoxValue, degrees, entity, raycastVectorFactor)) {
         return false;
      } else {
         AABB boundingBox = entity.getBoundingBox();
         return boundingBox.contains(vec) ? true : BoxLengthUtils.canLengthContract(boundingBox, vec, getVectorMultiply(vec, boundingBoxValue, degrees, raycastVectorFactor), 0.1);
      }
   }

   public static boolean canFlag(float blockEntityValue, float clamp, float[] blockEntityValues, float blockEntityLimit) {
      return blockEntityValues != null && blockEntityValues.length >= 2 && blockEntityLimit > 0.0F && Float.isFinite(blockEntityLimit)
         ? Math.abs(BoxLengthUtils.getAmount3((double)blockEntityValues[0] - blockEntityValue)) <= blockEntityLimit && Math.abs((double)blockEntityValues[1] - clamp) <= blockEntityLimit
         : false;
   }

   public static boolean canSquaredDirections(BlockPos pos, Vec3 vec, double squaredDirectionsFactor) {
      for (Direction direction : idleDirections) {
         if (canFlag(vec, pos, direction)) {
            Vec3 vec3d = getVec3d(pos, direction, 0.5, 0.5);
            if (!(vec.distanceToSqr(vec3d) > squaredDirectionsFactor * squaredDirectionsFactor) && canSubtractRaycast(vec, vec3d)) {
               return true;
            }
         }
      }

      return false;
   }

   public static double getMinMax(Vec3 vec, AABB box) {
      return BoxLengthUtils.getAmount(vec.x, vec.y, vec.z, box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ);
   }

   public static Vec3 getVec3d(BlockPos pos2, Direction direction) {
      return getVec3d(pos2, direction, 0.5, 0.5);
   }

   public static Vec3 getVec3d(AABB box, Entity entity, Vec3 vec, float vec3dValue, float vec3dValue2, double vec3dValue3) {
      return getPointVector(box, entity, vec, vec3dValue, vec3dValue2, vec3dValue3, 0.0);
   }

   public static Vec3 getVec3d(BlockPos pos) {
      return new Vec3(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5);
   }

   private static void handle(double[] blockEntityValues, double blockEntityFactor, double blockEntityValue, double blockEntityFactor2, double blockEntityFactor3, boolean blockEntityFlag) {
      double blockEntityFactor4 = blockEntityFactor * (1.0 - blockEntityValue);
      if (blockEntityFactor4 > 0.0) {
         blockEntityValues[0] = blockEntityValues[0] / 2.0 + blockEntityFactor2 * blockEntityFactor4;
         blockEntityValues[1] = blockEntityFlag ? Math.min(0.4, blockEntityValues[1] / 2.0 + blockEntityFactor4) : blockEntityValues[1];
         blockEntityValues[2] = blockEntityValues[2] / 2.0 + blockEntityFactor3 * blockEntityFactor4;
      }
   }

   public static float getAttributeArmor(Vec3 vec, BlockPos pos) {
      LocalPlayer player = blockEntityMinecraftClient.player;
      if (player != null && blockEntityMinecraftClient.level != null && !player.isCreative() && !player.isSpectator()) {
         double sqrt = Math.sqrt(player.distanceToSqr(vec));
         if (sqrt > 12.0) {
            return 0.0F;
         } else {
            float attributeArmorValue = getAmount(vec, player.getBoundingBox(), player, pos);
            float boxLengthValue = (float)BoxLengthUtils.getAmount3(sqrt, attributeArmorValue, 6.0);
            MobEffectInstance statusEffect = player.getEffect(MobEffects.RESISTANCE);
            return BoxLengthUtils.getAmount(
               boxLengthValue,
               blockEntityMinecraftClient.level.getDifficulty().getId(),
               (float)player.getAttributeValue(Attributes.ARMOR),
               (float)player.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
               statusEffect == null ? -1 : statusEffect.getAmplifier(),
               getRegistryLevel(player)
            );
         }
      } else {
         return 0.0F;
      }
   }

   public static boolean canFlag(Vec3 vec, Vec3 vec2, float blockEntityValue, double boxLengthLimit) {
      return BoxLengthUtils.canFlag(vec2.x - vec.x, vec2.z - vec.z, blockEntityValue, boxLengthLimit);
   }

   public static float[] getAmounts(Vec3 vec, float blockEntityValue, float clamp, float blockEntityLimit, Predicate<HitResult> predicate) {
      if (vec != null && predicate != null && blockEntityLimit > 0.0F && Float.isFinite(blockEntityLimit)) {
         int max2 = Math.max(1, Math.min(10, (int)Math.ceil(3.0 / blockEntityLimit)));

         for (int i = 1; i <= max2; i++) {
            float blockEntityFactor = i * blockEntityLimit;

            for (int[] blockEntityValues : blockEntityInts) {
               float multiplySquaredValue = blockEntityValue + blockEntityValues[0] * blockEntityFactor;
               float blockEntityLimit3 = clamp + blockEntityValues[1] * blockEntityFactor;
               if (!(blockEntityLimit3 < -90.0F) && !(blockEntityLimit3 > 90.0F) && predicate.test(getMultiplySquared(vec, multiplySquaredValue, blockEntityLimit3))) {
                  return new float[]{multiplySquaredValue, blockEntityLimit3};
               }
            }
         }

         return null;
      } else {
         return null;
      }
   }

   private static void updateRegistryProtection() {
      RegistryAccess dynamicRegistryManager = blockEntityMinecraftClient.level.registryAccess();
      if (dynamicRegistryManager != registryManager) {
         registryManager = dynamicRegistryManager;
         optionalEnchantment = getOptionalEnchantment(dynamicRegistryManager, Enchantments.PROTECTION);
         registryEntry = getOptionalEnchantment(dynamicRegistryManager, Enchantments.BLAST_PROTECTION);
      }
   }

   public static EndCrystal getNext(BlockPos pos) {
      BlockPos up = pos.above();

      for (EndCrystal next : blockEntityMinecraftClient.level.getEntitiesOfClass(EndCrystal.class, getBox3(pos), endCrystalEntity -> endCrystalEntity.isAlive() && !endCrystalEntity.isRemoved())) {
         if (next.blockPosition().equals(up)) {
            return next;
         }
      }

      return null;
   }

   public static AABB getBox(BlockPos pos) {
      return new AABB(pos.getX() - 0.5, pos.getY() + 1.0, pos.getZ() - 0.5, pos.getX() + 1.5, pos.getY() + 3.0, pos.getZ() + 1.5);
   }

   static boolean canFlag(Vec3 vec, BlockPos pos2, Direction direction) {
      return switch (direction) {
         case UP -> vec.y > pos2.getY() + 1.0;
         case DOWN -> vec.y < pos2.getY();
         case NORTH -> vec.z < pos2.getZ();
         case SOUTH -> vec.z > pos2.getZ() + 1.0;
         case WEST -> vec.x < pos2.getX();
         case EAST -> vec.x > pos2.getX() + 1.0;
      };
   }

   private static BlockEntityUtils.Sample getVecDataForVec3dFloat(Vec3 vec, Vec3 vec2, float vecValue, float clamp) {
      float[] wrapDegrees = MathClampUtils.getWrapDegrees(vec, vec2);
      return new BlockEntityUtils.Sample(vec2, wrapDegrees[0], wrapDegrees[1], BoxLengthUtils.getAmount(vecValue, clamp, wrapDegrees[0], wrapDegrees[1]));
   }

   public static float getAmount(LivingEntity entity, double blockEntityValue, float distanceValue) {
      return PosBlockUtilsBonus.getAmount((float)BoxLengthUtils.getAmount3(blockEntityValue, 1.0, distanceValue), getDifficultyInstance(entity));
   }

   public static boolean canBlockSquare(BlockPos pos2, Direction direction) {
      BlockState blockState = blockEntityMinecraftClient.level.getBlockState(pos2);
      return !blockState.hasBlockEntity() && !canFlag(blockState.getBlock()) ? blockState.isFaceSturdy(blockEntityMinecraftClient.level, pos2, direction) : false;
   }

   public static float getCreativeSpectator(LivingEntity entity, Vec3 vec, Vec3 vec2, AABB box, BlockPos pos, BlockPos pos2, float creativeSpectatorValue) {
      return !(entity instanceof Player playerEntity && (playerEntity.isCreative() || playerEntity.isSpectator()))
         ? PosBlockUtilsBonus.getAmount(getDistance(vec, vec2, box, entity, pos, pos2, creativeSpectatorValue), getDifficultyInstance(entity))
         : 0.0F;
   }

   public static HitResult getMultiplySquared(Vec3 vec, float multiplySquaredValue, float clamp) {
      LocalPlayer player = blockEntityMinecraftClient.player;
      double blockInteractionRange = player.blockInteractionRange();
      double multiplySquaredFactor = Math.max(blockInteractionRange, 3.0);
      Vec3 rotationVector = player.calculateViewVector(clamp, multiplySquaredValue);
      Vec3 add = vec.add(rotationVector.scale(multiplySquaredFactor));
      BlockHitResult raycast = blockEntityMinecraftClient.level.clip(new ClipContext(vec, add, Block.OUTLINE, Fluid.NONE, player));
      double squaredDistanceTo = vec.distanceToSqr(raycast.getLocation());
      double squaredDistanceTo3 = multiplySquaredFactor * multiplySquaredFactor;
      double multiplySquaredFactor4 = multiplySquaredFactor;
      if (raycast.getType() != Type.MISS) {
         squaredDistanceTo3 = squaredDistanceTo;
         multiplySquaredFactor4 = Math.sqrt(squaredDistanceTo);
      }

      Vec3 add2 = vec.add(rotationVector.scale(multiplySquaredFactor4));
      AABB expand = player.getBoundingBox().expandTowards(rotationVector.scale(multiplySquaredFactor4)).inflate(1.0);
      EntityHitResult raycast2 = ProjectileUtil.getEntityHitResult(player, vec, add2, expand, entity -> !entity.isSpectator() && entity.isPickable(), squaredDistanceTo3);
      if (raycast2 != null && vec.distanceToSqr(raycast2.getLocation()) < squaredDistanceTo) {
         return vec.distanceToSqr(raycast2.getLocation()) < 9.0 ? raycast2 : null;
      } else {
         return raycast.getType() == Type.BLOCK && !(squaredDistanceTo > blockInteractionRange * blockInteractionRange) ? raycast : null;
      }
   }

   public static boolean canHandUndying(LivingEntity entity) {
      return entity.getMainHandItem().is(Items.TOTEM_OF_UNDYING) || entity.getOffhandItem().is(Items.TOTEM_OF_UNDYING);
   }

   private static boolean canMinMax(Vec3 vec, AABB box, Direction direction) {
      return switch (direction) {
         case UP -> vec.y > box.maxY;
         case DOWN -> vec.y < box.minY;
         case NORTH -> vec.z < box.minZ;
         case SOUTH -> vec.z > box.maxZ;
         case WEST -> vec.x < box.minX;
         case EAST -> vec.x > box.maxX;
      };
   }

   public static BlockEntityUtils.Predicted getBoxBoundingDataForLivingEntityInt(LivingEntity entity, int boxBoundingValue, boolean boxBoundingFlag) {
      return getInterpolatorInstance(entity, boxBoundingValue, boxBoundingFlag, false);
   }

   public static AABB getBoxForBlockPos(BlockPos pos2) {
      return new AABB(pos2.getX(), pos2.getY(), pos2.getZ(), pos2.getX() + 1.0, pos2.getY() + 1.0, pos2.getZ() + 1.0);
   }

   public static boolean canVectorMultiply(Vec3 vec, float vectorMultiplyValue, float currentPitch, Entity entity, double raycastVectorFactor, double vectorMultiplyBound) {
      if (!canRaycastVector(vec, vectorMultiplyValue, currentPitch, entity, raycastVectorFactor)) {
         return false;
      } else {
         AABB boundingBox = entity.getBoundingBox();
         if (boundingBox.contains(vec)) {
            return true;
         } else {
            Vec3 add = vec.add(blockEntityMinecraftClient.player.calculateViewVector(currentPitch, vectorMultiplyValue).scale(Math.max(0.0, vectorMultiplyBound)));
            return BoxLengthUtils.canLengthContract(boundingBox, vec, add, 0.1);
         }
      }
   }

   public static PosBlockUtilsBonus.Armor getAttributeArmor(LivingEntity entity) {
      MobEffectInstance statusEffect = entity.getEffect(MobEffects.RESISTANCE);
      return new PosBlockUtilsBonus.Armor(
         (float)entity.getAttributeValue(Attributes.ARMOR),
         (float)entity.getAttributeValue(Attributes.ARMOR_TOUGHNESS),
         statusEffect == null ? -1 : statusEffect.getAmplifier(),
         getRegistryLevel(entity),
         getDifficultyInstance(entity)
      );
   }

   public static BlockEntityUtils.Predicted getOffsetFeet(BlockEntityUtils.Predicted predicted, Vec3 vec) {
      return new BlockEntityUtils.Predicted(predicted.feet().add(vec), predicted.box().move(vec));
   }

   public static AABB getBox3(BlockPos pos) {
      return new AABB(pos.getX(), pos.getY() + 1.0, pos.getZ(), pos.getX() + 1.0, pos.getY() + 3.0, pos.getZ() + 1.0);
   }

   public static boolean canSubtractRaycast(Vec3 vec, Vec3 vec2) {
      Vec3 subtract = vec2.subtract(vec);
      double varLength = subtract.length();
      if (varLength < 1.0E-4) {
         return true;
      } else {
         Vec3 add = vec.add(subtract.scale(Math.max(0.0, varLength - 0.05) / varLength));
         return blockEntityMinecraftClient.level.clip(new ClipContext(vec, add, Block.OUTLINE, Fluid.NONE, blockEntityMinecraftClient.player)).getType() == Type.MISS;
      }
   }

   public static float[] getAmounts(Vec3 vec, float blockEntityValue, float amountFloat, BlockPos pos2, Direction direction, float blockEntityFactor) {
      int max3 = Math.max(1, Math.min(3, (int)Math.floor(1.5 / Math.max((double)blockEntityFactor, 0.001))));
      float blockEntityValue4 = (1 + ThreadLocalRandom.current().nextInt(max3)) * blockEntityFactor;
      float[][] floats = new float[][]{{blockEntityValue + blockEntityValue4, amountFloat}, {blockEntityValue - blockEntityValue4, amountFloat}, {blockEntityValue, amountFloat + blockEntityValue4}, {blockEntityValue, amountFloat - blockEntityValue4}};
      int randomInt = ThreadLocalRandom.current().nextInt(floats.length);

      for (int i = 0; i < floats.length; i++) {
         float[] blockEntityValues = floats[(randomInt + i) % floats.length];
         if (!(blockEntityValues[1] < -90.0F) && !(blockEntityValues[1] > 90.0F) && getPosBlock(getMultiplySquared(vec, blockEntityValues[0], blockEntityValues[1]), pos2, direction, vec, 4.4) != null) {
            return blockEntityValues;
         }
      }

      return null;
   }

   public static double getDistanceFeet(BlockEntityUtils.Predicted predicted, Entity entity, Vec3 vec, BlockPos pos) {
      double distanceTo = predicted.feet().distanceTo(vec);
      if (distanceTo > 12.0) {
         return 0.0;
      } else {
         float distanceFeetValue = getAmount(vec, predicted.box(), entity, pos);
         return BoxLengthUtils.getAmountForDouble(BoxLengthUtils.getAmount3(distanceTo, distanceFeetValue, 6.0));
      }
   }

   public static boolean canOppositeOffset(BlockPos pos) {
      for (Direction direction : Direction.values()) {
         if (canBlockState(pos.relative(direction), direction.getOpposite())) {
            return true;
         }
      }

      return false;
   }

   public static boolean canBlockState(BlockPos pos2, Direction direction) {
      return canBlockSquare(pos2, direction) || blockEntityMinecraftClient.level.getBlockState(pos2).getBlock() instanceof LeavesBlock;
   }

   public static boolean canFlag(BlockPos pos2) {
      return canBlockSquare(pos2, Direction.UP);
   }

   private BlockEntityUtils() {
   }

   public static BlockHitResult getAmountsSquared(
      BlockPos pos2, Direction[] directions, Direction direction, Vec3 vec, float squaredValue, float clamp, double squaredFactor
   ) {
      ArrayList arrayList = new ArrayList();

      for (Direction directionsItem : directions) {
         if (canFlag(vec, pos2, directionsItem)) {
            for (double squaredTableItem : squaredTable) {
               for (double vec3dValue2 : squaredTable) {
                  Vec3 vec3d = getVec3d(pos2, directionsItem, squaredTableItem, vec3dValue2);
                  if (!(vec.distanceToSqr(vec3d) > squaredFactor * squaredFactor)) {
                     arrayList.add(getVecDataForVec3dFloat(vec, vec3d, squaredValue, clamp));
                  }
               }
            }
         }
      }

      arrayList.sort(Comparator.comparingDouble(BlockEntityUtils.Sample::angle));
      int squaredCounter = 0;

      for (BlockEntityUtils.Sample sample : (Iterable<com.matrix.client.inventory.BlockEntityUtils.Sample>) (arrayList)) {
         if (squaredCounter++ >= 16) {
            break;
         }

         BlockHitResult posBlock = getPosBlock(getMultiplySquared(vec, sample.yaw(), sample.pitch()), pos2, direction, vec, squaredFactor);
         if (posBlock != null) {
            return posBlock;
         }
      }

      return null;
   }

   public static double getMax(LivingEntity entity) {
      if (entity == null) {
         return 0.0;
      } else {
         Item[] items = new Item[]{Items.NETHERITE_HELMET, Items.NETHERITE_CHESTPLATE, Items.NETHERITE_LEGGINGS, Items.NETHERITE_BOOTS};
         int blockEntityCounter = 0;

         for (int i = 0; i < equipmentSlots.length; i++) {
            ItemStack equippedStack = entity.getItemBySlot(equipmentSlots[i]);
            if (equippedStack != null && equippedStack.is(items[i])) {
               blockEntityCounter++;
            }
         }

         double blockEntityValue = 0.0;
         if (entity.getAttributes() != null && entity.getAttributes().hasAttribute(Attributes.KNOCKBACK_RESISTANCE)) {
            blockEntityValue = entity.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
         }

         double blockEntityBound = Math.max(Double.isFinite(blockEntityValue) ? blockEntityValue : 0.0, 0.1 * blockEntityCounter);
         return Math.max(0.0, Math.min(1.0, blockEntityBound));
      }
   }

   public static BlockEntityUtils.Support getOppositeImmutable(BlockPos pos, Vec3 vec, float oppositeImmutableValue, float clamp, double squaredFactor) {
      BlockEntityUtils.Support oppositeImmutable = null;
      double oppositeImmutableLimit = Double.POSITIVE_INFINITY;

      for (Direction direction : Direction.values()) {
         BlockPos offset = pos.relative(direction);
         Direction opposite = direction.getOpposite();
         if (canBlockState(offset, opposite)) {
            BlockHitResult amountsSquared = getAmountsSquared(offset, new Direction[]{opposite}, opposite, vec, oppositeImmutableValue, clamp, squaredFactor);
            if (amountsSquared != null) {
               float[] wrapDegrees = MathClampUtils.getWrapDegrees(vec, amountsSquared.getLocation());
               double oppositeImmutableValue4 = BoxLengthUtils.getAmount(oppositeImmutableValue, clamp, wrapDegrees[0], wrapDegrees[1]);
               if (oppositeImmutableValue4 < oppositeImmutableLimit) {
                  oppositeImmutableLimit = oppositeImmutableValue4;
                  oppositeImmutable = new BlockEntityUtils.Support(offset.immutable(), opposite);
               }
            }
         }
      }

      return oppositeImmutable;
   }

   public static BlockHitResult getPosBlock(HitResult hitResult, BlockPos pos2, Direction direction, Vec3 vec, double posBlockFactor) {
      if (!(hitResult instanceof BlockHitResult blockHitResult && blockHitResult.getType() == Type.BLOCK)) {
         return null;
      } else if (!blockHitResult.getBlockPos().equals(pos2)) {
         return null;
      } else if (direction != null && blockHitResult.getDirection() != direction) {
         return null;
      } else {
         return vec.distanceToSqr(blockHitResult.getLocation()) > posBlockFactor * posBlockFactor ? null : blockHitResult;
      }
   }

   private static Holder<Enchantment> getOptionalEnchantment(RegistryAccess dynamicRegistryManager, ResourceKey<Enchantment> registryKey) {
      Optional optional = dynamicRegistryManager.lookup(Registries.ENCHANTMENT);
      if (optional.isEmpty()) {
         return null;
      } else {
         Optional optional2 = ((Registry)optional.get()).get(registryKey);
         return optional2.isPresent() ? (Holder)optional2.get() : null;
      }
   }

   public static double[] getAmounts(double blockEntityValue, double y, double z, double blockEntityFactor, double blockEntityFactor2, boolean blockEntityFlag, double blockEntityLimit, int blockEntityLimit2) {
      double[] doubles = new double[]{blockEntityValue, y, z};
      double distance = Math.sqrt(blockEntityFactor * blockEntityFactor + blockEntityFactor2 * blockEntityFactor2);
      double blockEntityValue4 = distance > 1.0E-4 ? blockEntityFactor / distance : 0.0;
      double blockEntityValue5 = distance > 1.0E-4 ? blockEntityFactor2 / distance : 0.0;
      double blockEntityValue6 = blockEntityLimit > 0.0 ? Math.min(1.0, blockEntityLimit) : 0.0;
      handle(doubles, 0.4F, blockEntityValue6, blockEntityValue4, blockEntityValue5, blockEntityFlag);
      if (blockEntityLimit2 > 0) {
         handle(doubles, 0.5 * blockEntityLimit2, blockEntityValue6, blockEntityValue4, blockEntityValue5, blockEntityFlag);
      }

      return doubles;
   }

   public static float getLerpMin(Vec3 vec, AABB box, Entity entity, BlockPos pos, BlockPos pos2) {
      double lerpDivisor = 1.0 / ((box.maxX - box.minX) * 2.0 + 1.0);
      double lerpValue = 1.0 / ((box.maxY - box.minY) * 2.0 + 1.0);
      double lerpDivisor2 = 1.0 / ((box.maxZ - box.minZ) * 2.0 + 1.0);
      if (!(lerpDivisor < 0.0) && !(lerpValue < 0.0) && !(lerpDivisor2 < 0.0)) {
         double lerpValue2 = (1.0 - Math.floor(1.0 / lerpDivisor) * lerpDivisor) / 2.0;
         double lerpValue3 = (1.0 - Math.floor(1.0 / lerpDivisor2) * lerpDivisor2) / 2.0;
         AABB box3 = pos == null
            ? null
            : new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0, pos.getY() + 1.0 - 0.001, pos.getZ() + 1.0);
         int lerpCounter = 0;
         int lerpCounter2 = 0;

         for (double delta = 0.0; delta <= 1.0; delta += lerpDivisor) {
            for (double delta2 = 0.0; delta2 <= 1.0; delta2 += lerpValue) {
               for (double delta3 = 0.0; delta3 <= 1.0; delta3 += lerpDivisor2) {
                  Vec3 vec3d = new Vec3(
                     Mth.lerp(delta, box.minX, box.maxX) + lerpValue2,
                     Mth.lerp(delta2, box.minY, box.maxY),
                     Mth.lerp(delta3, box.minZ, box.maxZ) + lerpValue3
                  );
                  BlockHitResult raycast = blockEntityMinecraftClient.level.clip(new ClipContext(vec3d, vec, Block.COLLIDER, Fluid.NONE, entity));
                  boolean lerpFlag = raycast.getType() == Type.MISS || pos2 != null && raycast.getBlockPos().equals(pos2);
                  if (lerpFlag && box3 != null && box3.clip(vec3d, vec).isPresent()) {
                     lerpFlag = false;
                  }

                  if (lerpFlag) {
                     lerpCounter++;
                  }

                  lerpCounter2++;
               }
            }
         }

         return lerpCounter2 == 0 ? 0.0F : (float)lerpCounter / lerpCounter2;
      } else {
         return 0.0F;
      }
   }

   public static boolean canRaycastVector(Vec3 vec, float raycastVectorValue, float yaw, Entity entity, double raycastVectorFactor) {
      if (entity != null && blockEntityMinecraftClient.player != null) {
         if (getMultiplySquared(vec, raycastVectorValue, yaw) instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() == entity) {
            AABB boundingBox = entity.getBoundingBox();
            if (boundingBox.contains(vec)) {
               return true;
            } else {
               Vec3 add = vec.add(blockEntityMinecraftClient.player.calculateViewVector(yaw, raycastVectorValue).scale(raycastVectorFactor));
               Optional raycast = boundingBox.clip(vec, add);
               return raycast.isPresent() && vec.distanceToSqr((Vec3)raycast.get()) < raycastVectorFactor * raycastVectorFactor && canSubtractRaycast(vec, (Vec3)raycast.get());
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   public static BlockEntityUtils.Predicted getInterpolatorInstance(LivingEntity entity, int interpolatorLimit, boolean interpolatorFlag, boolean interpolatorFlag2) {
      Vec3 entityPos = entity.position();
      double x = entityPos.x - entity.xo;
      double y = entityPos.y - entity.yo;
      double z = entityPos.z - entity.zo;
      if (x * x + y * y + z * z > 4.0) {
         x = 0.0;
         y = 0.0;
         z = 0.0;
      }

      if (interpolatorFlag && blockEntityMinecraftClient.player != null) {
         double deltaX = entityPos.x - blockEntityMinecraftClient.player.getX();
         double deltaZ = entityPos.z - blockEntityMinecraftClient.player.getZ();
         double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
         double interpolatorValue;
         double interpolatorValue2;
         if (distance > 1.0E-4) {
            interpolatorValue = deltaX / distance;
            interpolatorValue2 = deltaZ / distance;
         } else {
            interpolatorValue = 0.0;
            interpolatorValue2 = 0.0;
         }

         double[] interpolatorValues = getAmounts(x, y, z, interpolatorValue, interpolatorValue2, entity.onGround(), getMax(entity), 1);
         x = interpolatorValues[0];
         y = interpolatorValues[1];
         z = interpolatorValues[2];
      }

      AABB boundingBox = entity.getBoundingBox();
      if (interpolatorFlag2) {
         Vec3 vec3d = entity.getInterpolation() != null ? entity.getInterpolation().position() : entityPos;
         boundingBox = boundingBox.move(vec3d.subtract(entityPos));
      }

      for (int i = 0; i < interpolatorLimit; i++) {
         Vec3 vec3d2 = new Vec3(x, y, z);
         Vec3 vec3d3 = Entity.collideBoundingBox(entity, vec3d2, boundingBox, blockEntityMinecraftClient.level, List.of());
         boundingBox = boundingBox.move(vec3d3);
         boolean interpolatorFlag3 = Math.abs(vec3d3.y - vec3d2.y) > 1.0E-6;
         boolean interpolatorFlag4 = interpolatorFlag3 && vec3d2.y < 0.0;
         if (Math.abs(vec3d3.x - vec3d2.x) > 1.0E-6) {
            x = 0.0;
         }

         if (Math.abs(vec3d3.z - vec3d2.z) > 1.0E-6) {
            z = 0.0;
         }

         if (interpolatorFlag3) {
            y = 0.0;
         }

         y = (y - 0.08) * 0.98;
         double interpolatorValue3 = interpolatorFlag4 ? 0.546 : 0.91;
         x *= interpolatorValue3;
         z *= interpolatorValue3;
      }

      Vec3 vec3d4 = new Vec3((boundingBox.minX + boundingBox.maxX) / 2.0, boundingBox.minY, (boundingBox.minZ + boundingBox.maxZ) / 2.0);
      return new BlockEntityUtils.Predicted(vec3d4, boundingBox);
   }

   public static float getDistance(Vec3 vec, Vec3 vec2, AABB box, Entity entity, BlockPos pos, BlockPos pos2, float distanceValue) {
      double distanceTo = vec2.distanceTo(vec);
      return distanceTo > distanceValue * 2.0 ? 0.0F : (float)BoxLengthUtils.getAmount3(distanceTo, getLerpMin(vec, box, entity, pos, pos2), distanceValue);
   }

   public static Vec3 getRaycastVector(AABB box, Vec3 vec, float raycastVectorValue, float raycastVectorValue2, double raycastVectorValue3) {
      if (box != null && vec != null && blockEntityMinecraftClient.player != null) {
         Vec3 add = vec.add(blockEntityMinecraftClient.player.calculateViewVector(raycastVectorValue2, raycastVectorValue).scale(raycastVectorValue3));
         if (box.contains(vec)) {
            return add;
         } else {
            Optional raycast = box.clip(vec, add);
            return raycast.isPresent() && canSubtractRaycast(vec, (Vec3)raycast.get()) ? (Vec3)raycast.get() : null;
         }
      } else {
         return null;
      }
   }

   public static float getRegistryEquipped(LivingEntity livingEntity) {
      updateRegistryProtection();
      if (optionalEnchantment == null) {
         return 0.0F;
      } else {
         int registryEquipped = 0;

         for (EquipmentSlot equipmentSlot : equipmentSlots) {
            ItemStack equippedStack = livingEntity.getItemBySlot(equipmentSlot);
            if (!equippedStack.isEmpty()) {
               registryEquipped += EnchantmentHelper.getItemEnchantmentLevel(optionalEnchantment, equippedStack);
            }
         }

         return registryEquipped;
      }
   }

   static boolean canFlag(net.minecraft.world.level.block.Block block) {
      return block instanceof CraftingTableBlock
         || block instanceof NoteBlock
         || block instanceof RespawnAnchorBlock
         || block instanceof CartographyTableBlock
         || block instanceof LoomBlock
         || block instanceof TrapDoorBlock
         || block instanceof DoorBlock
         || block instanceof FenceGateBlock
         || block instanceof ButtonBlock
         || block instanceof LeverBlock
         || block instanceof AnvilBlock
         || block instanceof GrindstoneBlock
         || block instanceof StonecutterBlock
         || block instanceof DiodeBlock
         || block instanceof CakeBlock
         || block instanceof ComposterBlock
         || block instanceof DragonEggBlock;
   }

   public static int getDifficultyInstance(LivingEntity entity) {
      return entity instanceof Player && blockEntityMinecraftClient.level != null ? blockEntityMinecraftClient.level.getDifficulty().getId() : -1;
   }

   public static boolean canRaycastVector(AABB box, Vec3 vec, float raycastVectorValue, float raycastVectorValue2, double raycastVectorValue3) {
      if (box.contains(vec)) {
         return true;
      } else {
         Vec3 add = vec.add(blockEntityMinecraftClient.player.calculateViewVector(raycastVectorValue2, raycastVectorValue).scale(raycastVectorValue3));
         Optional raycast = box.clip(vec, add);
         return raycast.isPresent() && canSubtractRaycast(vec, (Vec3)raycast.get());
      }
   }

   static Vec3 getVec3d(BlockPos pos2, Direction direction, double vec3dValue, double vec3dValue2) {
      double x = pos2.getX();
      double y = pos2.getY();
      double z = pos2.getZ();

      return switch (direction) {
         case UP -> new Vec3(x + vec3dValue, y + 1.0, z + vec3dValue2);
         case DOWN -> new Vec3(x + vec3dValue, y, z + vec3dValue2);
         case NORTH -> new Vec3(x + vec3dValue, y + vec3dValue2, z);
         case SOUTH -> new Vec3(x + vec3dValue, y + vec3dValue2, z + 1.0);
         case WEST -> new Vec3(x, y + vec3dValue2, z + vec3dValue);
         case EAST -> new Vec3(x + 1.0, y + vec3dValue2, z + vec3dValue);
      };
   }

   public static float getRegistryLevel(LivingEntity livingEntity) {
      updateRegistryProtection();
      int registryLevel = 0;

      for (EquipmentSlot equipmentSlot : equipmentSlots) {
         ItemStack equippedStack = livingEntity.getItemBySlot(equipmentSlot);
         if (!equippedStack.isEmpty()) {
            if (optionalEnchantment != null) {
               registryLevel += EnchantmentHelper.getItemEnchantmentLevel(optionalEnchantment, equippedStack);
            }

            if (registryEntry != null) {
               registryLevel += 2 * EnchantmentHelper.getItemEnchantmentLevel(registryEntry, equippedStack);
            }
         }
      }

      return registryLevel;
   }

   private static Vec3 getLerpMin(AABB box, Direction direction, double delta, double delta2) {
      double lerp = Mth.lerp(delta, box.minX, box.maxX);
      double lerp2 = Mth.lerp(delta2, box.minZ, box.maxZ);
      double lerp3 = Mth.lerp(delta2, box.minY, box.maxY);
      double lerp4 = Mth.lerp(delta, box.minZ, box.maxZ);

      return switch (direction) {
         case UP -> new Vec3(lerp, box.maxY, lerp2);
         case DOWN -> new Vec3(lerp, box.minY, lerp2);
         case NORTH -> new Vec3(lerp, lerp3, box.minZ);
         case SOUTH -> new Vec3(lerp, lerp3, box.maxZ);
         case WEST -> new Vec3(box.minX, lerp3, lerp4);
         case EAST -> new Vec3(box.maxX, lerp3, lerp4);
      };
   }

   public static Vec3 getPointVector(AABB box, Entity entity, Vec3 vec, float pointVectorValue, float vec3dValue2, double pointVectorFactor, double pointVectorLimit) {
      if (box.contains(vec)) {
         return vec.add(blockEntityMinecraftClient.player.calculateViewVector(vec3dValue2, pointVectorValue));
      } else {
         ArrayList arrayList = new ArrayList();

         for (Direction direction : Direction.values()) {
            if (canMinMax(vec, box, direction)) {
               for (double pointVectorTableItem : pointVectorTable) {
                  for (double pointVectorValue4 : pointVectorTable) {
                     Vec3 lerpMin = getLerpMin(box, direction, pointVectorTableItem, pointVectorValue4);
                     if (!(vec.distanceToSqr(lerpMin) > pointVectorFactor * pointVectorFactor)) {
                        arrayList.add(getVecDataForVec3dFloat(vec, lerpMin, pointVectorValue, vec3dValue2));
                     }
                  }
               }
            }
         }

         arrayList.sort(Comparator.comparingDouble(BlockEntityUtils.Sample::angle));
         int pointVectorCounter = 0;

         for (BlockEntityUtils.Sample sample : (Iterable<com.matrix.client.inventory.BlockEntityUtils.Sample>) (arrayList)) {
            if (entity == null
               || !(pointVectorLimit > 0.0)
               || BoxLengthUtils.canLengthContract(box, vec, getVectorMultiply(vec, sample.yaw(), sample.pitch(), pointVectorFactor), pointVectorLimit)) {
               if (pointVectorCounter++ >= 16) {
                  break;
               }

               if (entity != null) {
                  if (getMultiplySquared(vec, sample.yaw(), sample.pitch()) instanceof EntityHitResult entityHitResult && entityHitResult.getEntity() == entity) {
                     return sample.point();
                  }
               } else if (canSubtractRaycast(vec, sample.point())) {
                  return sample.point();
               }
            }
         }

         return null;
      }
   }

   public static BlockPos getDown(EndCrystal endCrystalEntity) {
      return endCrystalEntity.blockPosition().below();
   }

   public record Predicted(Vec3 feet, AABB box) {
   }

   private record Sample(Vec3 point, float yaw, float pitch, double angle) {
   }

   public record Support(BlockPos pos, Direction face) {
   }
}

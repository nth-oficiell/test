package com.matrix.client.utils;

import com.matrix.client.world.MathClampUtils;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.core.Direction.AxisDirection;
import net.minecraft.core.Direction.Plane;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.AbstractCauldronBlock;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.AmethystClusterBlock;
import net.minecraft.world.level.block.AnvilBlock;
import net.minecraft.world.level.block.BarrelBlock;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.BellBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CakeBlock;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.CarvedPumpkinBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.ChiseledBookShelfBlock;
import net.minecraft.world.level.block.ComposterBlock;
import net.minecraft.world.level.block.CrafterBlock;
import net.minecraft.world.level.block.DaylightDetectorBlock;
import net.minecraft.world.level.block.DiodeBlock;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DropperBlock;
import net.minecraft.world.level.block.EndRodBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.FaceAttachedHorizontalDirectionalBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.HangingMossBlock;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LanternBlock;
import net.minecraft.world.level.block.LeverBlock;
import net.minecraft.world.level.block.LightningRodBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.ObserverBlock;
import net.minecraft.world.level.block.PowderSnowBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.RedstoneTorchBlock;
import net.minecraft.world.level.block.RedstoneWallTorchBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.ShelfBlock;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TorchBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.TripWireHookBlock;
import net.minecraft.world.level.block.TwistingVinesBlock;
import net.minecraft.world.level.block.TwistingVinesPlantBlock;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.WallTorchBlock;
import net.minecraft.world.level.block.WeepingVinesBlock;
import net.minecraft.world.level.block.WeepingVinesPlantBlock;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.AttachFace;
import net.minecraft.world.level.block.state.properties.BedPart;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.block.state.properties.RailShape;
import net.minecraft.world.level.block.state.properties.RedstoneSide;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import com.matrix.client.utils.PistonStickyUtils;
import com.matrix.client.utils.SouthNorthUtilsFormat;
import com.matrix.client.utils.MinecraftSculkUtils;

public final class BlockStateUtilsView {
   private static final double[][] FACE_SAMPLE_OFFSETS = new double[][]{
      null, {0.5, 0.3}, {0.5, 0.7}, {0.3, 0.5}, {0.7, 0.5}, {0.3, 0.3}, {0.3, 0.7}, {0.7, 0.3}, {0.7, 0.7}
   };
   private static final Direction[] ALL_DIRECTIONS = new Direction[]{
      Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
   };

   public static boolean canBlock(BlockState blockState) {
      return blockState != null && blockState.getBlock() instanceof MultifaceBlock;
   }

   public static BlockHitResult getHit(
      BlockGetter blockView,
      BlockPos pos,
      Vec3 vec,
      double hitValue,
      Direction direction,
      Direction placementFacing,
      Float float2,
      Axis axis,
      boolean hitFlag,
      CollisionContext shapeContext,
      BlockStateUtilsView.Policy policy
   ) {
      return getFaceChest(blockView, pos, vec, hitValue, direction, placementFacing, float2, axis, hitFlag, shapeContext, policy).hit();
   }

   public static Direction getOpposite(BlockState state) {
      Block block = state.getBlock();
      if (block instanceof HopperBlock) {
         return state.getValue(BlockStateProperties.FACING_HOPPER);
      } else if (isContains(state)) {
         Direction blockState = getFacingFromState(state);
         int[] oppositeValues = PistonStickyUtils.getValues(blockState.ordinal(), getDispenserObserver(block));
         return oppositeValues.length == 1 ? ALL_DIRECTIONS[oppositeValues[0]] : null;
      } else if ((
            block instanceof TripWireHookBlock
               || block instanceof LadderBlock
               || block instanceof WallTorchBlock
               || block instanceof RedstoneWallTorchBlock
               || block instanceof WallBannerBlock
         )
         && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
         return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
      } else if (block instanceof AmethystClusterBlock && state.hasProperty(BlockStateProperties.FACING)) {
         return state.getValue(BlockStateProperties.FACING).getOpposite();
      } else if (block instanceof ShulkerBoxBlock && state.hasProperty(BlockStateProperties.FACING)) {
         return state.getValue(BlockStateProperties.FACING).getOpposite();
      } else if ((block instanceof EndRodBlock || block instanceof LightningRodBlock) && state.hasProperty(BlockStateProperties.FACING)) {
         return state.getValue(BlockStateProperties.FACING).getOpposite();
      } else if (block instanceof TorchBlock) {
         return Direction.DOWN;
      } else if (block instanceof BedBlock
         && state.hasProperty(BedBlock.PART)
         && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
         && state.getValue(BedBlock.PART) == BedPart.HEAD) {
         return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getOpposite();
      } else if (block instanceof WallSignBlock && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
         return ALL_DIRECTIONS[SouthNorthUtilsFormat.getValue(SouthNorthUtilsFormat.SignMount.WALL, state.getValue(BlockStateProperties.HORIZONTAL_FACING).ordinal())];
      } else if (block instanceof StandingSignBlock) {
         return ALL_DIRECTIONS[SouthNorthUtilsFormat.getValue(SouthNorthUtilsFormat.SignMount.STANDING, Direction.NORTH.ordinal())];
      } else {
         return block instanceof CeilingHangingSignBlock ? ALL_DIRECTIONS[SouthNorthUtilsFormat.getValue(SouthNorthUtilsFormat.SignMount.HANGING, Direction.NORTH.ordinal())] : null;
      }
   }

   private BlockStateUtilsView() {
   }

   public static Vec3 getFacePoint(BlockGetter blockView, BlockState state, BlockPos pos2, Direction direction, double blockViewValue, double blockViewFactor) {
      VoxelShape shapeOutline = getShapeOutline(blockView, state, pos2);
      if (shapeOutline.isEmpty()) {
         return null;
      } else {
         AABB boundingBox = shapeOutline.bounds();
         double x = pos2.getX() + boundingBox.minX;
         double x2 = pos2.getX() + boundingBox.maxX;
         double y = pos2.getY() + boundingBox.minY;
         double y2 = pos2.getY() + boundingBox.maxY;
         double z = pos2.getZ() + boundingBox.minZ;
         double z2 = pos2.getZ() + boundingBox.maxZ;

         return switch (direction) {
            case UP -> new Vec3(lerp(x, x2, blockViewValue), y2, lerp(z, z2, blockViewFactor));
            case DOWN -> new Vec3(lerp(x, x2, blockViewValue), y, lerp(z, z2, blockViewFactor));
            case NORTH -> new Vec3(lerp(x, x2, blockViewValue), lerp(y, y2, blockViewFactor), z);
            case SOUTH -> new Vec3(lerp(x, x2, blockViewValue), lerp(y, y2, blockViewFactor), z2);
            case WEST -> new Vec3(x, lerp(y, y2, blockViewValue), lerp(z, z2, blockViewFactor));
            case EAST -> new Vec3(x2, lerp(y, y2, blockViewValue), lerp(z, z2, blockViewFactor));
         };
      }
   }

   public static BlockStateUtilsView.Requirements getDirectionAxisData(BlockGetter blockView, BlockPos pos, BlockState state) {
      return new BlockStateUtilsView.Requirements(
         getBlockDirection(blockView, pos, state), getAttachedDirection(state), getRotationBlock(state), getZ(state), isContains(state)
      );
   }

   private static double getShapeBoundOnAxis(VoxelShape voxelShape, Axis axis, Direction direction) {
      if (direction.getAxis() == axis) {
         return direction.getAxisDirection() == AxisDirection.POSITIVE ? voxelShape.max(axis) : voxelShape.min(axis);
      } else {
         return (voxelShape.min(axis) + voxelShape.max(axis)) / 2.0;
      }
   }

   public static Direction getDown(BlockState state) {
      Block block = state.getBlock();
      if (block instanceof HangingMossBlock || block instanceof WeepingVinesBlock || block instanceof WeepingVinesPlantBlock) {
         return Direction.UP;
      } else if (block instanceof TwistingVinesBlock || block instanceof TwistingVinesPlantBlock) {
         return Direction.DOWN;
      } else if (block instanceof CandleBlock) {
         return Direction.DOWN;
      } else if (block instanceof LanternBlock && state.hasProperty(BlockStateProperties.HANGING)) {
         return state.getValue(BlockStateProperties.HANGING) ? Direction.UP : Direction.DOWN;
      } else {
         return null;
      }
   }

   public static boolean canBlockState(BlockGetter blockView, BlockPos pos) {
      return blockView != null && blockView.getBlockState(pos).getBlock() instanceof HopperBlock;
   }

   public static Direction getDirections(int index) {
      return ALL_DIRECTIONS[index];
   }

   public static List<Vec3> getBoxesMax(BlockGetter blockView, BlockState state, BlockPos pos) {
      ArrayList arrayList = new ArrayList();
      double[][] doubles = new double[][]{{0.5, 0.5}, {0.5, 0.3}, {0.5, 0.7}, {0.3, 0.5}, {0.7, 0.5}};

      for (AABB box : state.getShape(blockView, pos).toAabbs()) {
         for (double[] boxesValues : doubles) {
            arrayList.add(
               new Vec3(pos.getX() + lerp(box.minX, box.maxX, boxesValues[0]), pos.getY() + box.maxY, pos.getZ() + lerp(box.minZ, box.maxZ, boxesValues[1]))
            );
         }
      }

      return arrayList;
   }

   public static VoxelShape getShapeOutline(BlockGetter blockView, BlockState state, BlockPos pos2) {
      VoxelShape collisionShape = state.getCollisionShape(blockView, pos2);
      return collisionShape.isEmpty() && canBlockOpen(state) ? state.getShape(blockView, pos2) : collisionShape;
   }

   public static Axis getZ(BlockState state) {
      if (state != null && state.getBlock() instanceof BaseRailBlock abstractRailBlock) {
         Property shapeProperty = abstractRailBlock.getShapeProperty();
         if (!state.hasProperty(shapeProperty)) {
            return null;
         } else {
            String formatAscendingSouth = SouthNorthUtilsFormat.formatAscendingSouth(state.<RailShape>getValue(shapeProperty).getSerializedName());
            return formatAscendingSouth == null ? null : ("x".equals(formatAscendingSouth) ? Axis.X : Axis.Z);
         }
      } else {
         return null;
      }
   }

   public static Direction[] getDirectionsCopy() {
      return (Direction[])ALL_DIRECTIONS.clone();
   }

   public static double[][] getOffsetsCopy() {
      return (double[][])FACE_SAMPLE_OFFSETS.clone();
   }

   private static boolean canReplaceableCollision(BlockGetter blockView, BlockPos pos) {
      BlockState blockState = blockView.getBlockState(pos);
      return !blockState.isAir() && !blockState.canBeReplaced() && !blockState.getCollisionShape(blockView, pos).isEmpty();
   }

   static Direction getOppositeOffset(BlockGetter blockView, BlockPos pos2, BlockState state) {
      Block block = state.getBlock();
      if ((block instanceof RotatedPillarBlock || block instanceof ChainBlock) && state.hasProperty(BlockStateProperties.AXIS)) {
         Axis want2 = state.getValue(BlockStateProperties.AXIS);
         Direction from = Direction.fromAxisAndDirection(want2, AxisDirection.NEGATIVE);
         if (canReplaceableCollision(blockView, pos2.relative(from))) {
            return from;
         } else {
            return canReplaceableCollision(blockView, pos2.relative(from.getOpposite())) ? from.getOpposite() : from;
         }
      } else {
         return null;
      }
   }

   public static Vec3 getAxisHorizontal(BlockGetter blockView, BlockState state, BlockPos pos, Direction direction) {
      VoxelShape shapeOutline = getShapeOutline(blockView, state, pos);
      if (shapeOutline.isEmpty()) {
         return null;
      } else {
         double minMax = getShapeBoundOnAxis(shapeOutline, Axis.X, direction);
         double shapeBoundOnAxis = getShapeBoundOnAxis(shapeOutline, Axis.Y, direction);
         double shapeBoundOnAxis3 = getShapeBoundOnAxis(shapeOutline, Axis.Z, direction);
         if (direction.getAxis().isHorizontal() && state.getBlock() instanceof HopperBlock) {
            shapeBoundOnAxis = 0.75;
         }

         return new Vec3(pos.getX() + minMax, pos.getY() + shapeBoundOnAxis, pos.getZ() + shapeBoundOnAxis3);
      }
   }

   private static double lerp(double blockViewValue, double x2, double blockViewFactor) {
      return blockViewValue + (x2 - blockViewValue) * blockViewFactor;
   }

   public static BlockHitResult getAbsentRaycast(
      BlockGetter blockView, CollisionContext shapeContext, Vec3 vec, float degrees, float f2, double absentRaycastValue, BlockStateUtilsView.Policy policy
   ) {
      if (policy != null) {
         policy.countRaycast();
      }

      double angle = Math.toRadians(degrees);
      double radians = Math.toRadians(f2);
      Vec3 vec3d = new Vec3(-Math.sin(angle) * Math.cos(radians), -Math.sin(radians), Math.cos(angle) * Math.cos(radians));
      Vec3 add = vec.add(vec3d.scale(absentRaycastValue));
      return blockView.clip(new ClipContext(vec, add, net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.NONE, shapeContext == null ? CollisionContext.empty() : shapeContext));
   }

   public static boolean isContains(BlockState state) {
      Block block = state.getBlock();
      if (block instanceof CrafterBlock) {
         return state.hasProperty(BlockStateProperties.ORIENTATION);
      } else {
         boolean containsFlag = block instanceof ObserverBlock || block instanceof DispenserBlock || block instanceof PistonBaseBlock || block instanceof BarrelBlock;
         return containsFlag && state.hasProperty(BlockStateProperties.FACING);
      }
   }

   public static boolean canWireIterator(BlockState state) {
      if (state != null && state.getBlock() instanceof RedStoneWireBlock) {
         int wireIteratorCounter = 0;

         for (Direction direction : Plane.HORIZONTAL) {
            if (state.getValue(RedStoneWireBlock.PROPERTY_BY_DIRECTION.get(direction)) != RedstoneSide.NONE) {
               wireIteratorCounter++;
            }
         }

         return wireIteratorCounter > 0 && wireIteratorCounter < 4;
      } else {
         return false;
      }
   }

   public static Direction getBlockDirection(BlockGetter blockView, BlockPos pos2, BlockState state) {
      Direction down = getDown(state);
      if (down != null && blockView instanceof LevelReader worldView && !state.canSurvive(worldView, pos2)) {
         return down;
      } else {
         Direction oppositeOffset = getOppositeOffset(blockView, pos2, state);
         if (oppositeOffset != null) {
            return oppositeOffset;
         } else if (state.getBlock() instanceof RedstoneTorchBlock && !(state.getBlock() instanceof RedstoneWallTorchBlock)) {
            return Direction.DOWN;
         } else if (!canBlock(state)) {
            return getOpposite(state);
         } else {
            BlockState blockState = blockView.getBlockState(pos2);
            Direction blockDirection = null;

            for (Direction blockDirection2 : Direction.values()) {
               if (MultifaceBlock.hasFace(state, blockDirection2) && (blockState.getBlock() != state.getBlock() || !MultifaceBlock.hasFace(blockState, blockDirection2))) {
                  if (MultifaceBlock.canAttachTo(blockView, pos2, blockDirection2)) {
                     return blockDirection2;
                  }

                  if (blockDirection == null) {
                     blockDirection = blockDirection2;
                  }
               }
            }

            return blockDirection;
         }
      }
   }

   public static PistonStickyUtils.Kind getDispenserObserver(Block block) {
      if (block instanceof ObserverBlock) {
         return PistonStickyUtils.Kind.OBSERVER;
      } else if (block instanceof DropperBlock) {
         return PistonStickyUtils.Kind.DROPPER;
      } else if (block instanceof DispenserBlock) {
         return PistonStickyUtils.Kind.DISPENSER;
      } else if (block instanceof PistonBaseBlock) {
         return PistonStickyUtils.Kind.PISTON;
      } else if (block instanceof BarrelBlock) {
         return PistonStickyUtils.Kind.BARREL;
      } else {
         return block instanceof CrafterBlock ? PistonStickyUtils.Kind.CRAFTER : null;
      }
   }

   public static List<Vec3> getAmountsBlock(BlockGetter blockView, BlockState state, BlockPos pos, Direction direction, Vec3 vec) {
      ArrayList arrayList = new ArrayList(FACE_SAMPLE_OFFSETS.length + 9);
      if (direction == Direction.UP && state.getBlock() instanceof HopperBlock) {
         arrayList.addAll(getItems(pos, vec));
      }

      for (double[] blockValues : FACE_SAMPLE_OFFSETS) {
         Vec3 vec3d = blockValues == null ? getAxisHorizontal(blockView, state, pos, direction) : getFacePoint(blockView, state, pos, direction, blockValues[0], blockValues[1]);
         if (vec3d != null) {
            arrayList.add(vec3d);
         }
      }

      return arrayList;
   }

   public static Direction getFacingFromState(BlockState state) {
      return state.getBlock() instanceof CrafterBlock && state.hasProperty(BlockStateProperties.ORIENTATION)
         ? state.getValue(BlockStateProperties.ORIENTATION).front()
         : state.getValue(BlockStateProperties.FACING);
   }

   private static BlockStateUtilsView.Reject pickWorseReject(BlockStateUtilsView.Reject reject, BlockStateUtilsView.Reject reject2) {
      return getRejectRank(reject2) > getRejectRank(reject) ? reject2 : reject;
   }

   public static boolean canPosBlock(BlockGetter blockView, BlockHitResult blockHitResult) {
      if (blockHitResult == null || blockHitResult.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK || blockHitResult.getDirection() != Direction.UP) {
         return true;
      } else if (!canBlockState(blockView, blockHitResult.getBlockPos())) {
         return true;
      } else {
         double deltaY = blockHitResult.getLocation().y - blockHitResult.getBlockPos().getY();
         return deltaY >= 0.999 || deltaY <= 0.6885;
      }
   }

   public static boolean hasDirectionalState(BlockState blockState) {
      return MinecraftSculkUtils.canSafe(getBlock(blockState));
   }

   public static BlockStateUtilsView.Result getFaceChest(
      BlockGetter blockView,
      BlockPos pos,
      Vec3 vec,
      double faceChestFactor,
      Direction direction,
      Direction placementFacing,
      Float float2,
      Axis axis,
      boolean faceChestFlag,
      CollisionContext shapeContext,
      BlockStateUtilsView.Policy policy
   ) {
      BlockStateUtilsView.Policy policy3 = policy == null ? BlockStateUtilsView.Policy.INSTANCE : policy;
      CollisionContext shapeContext2 = shapeContext == null ? CollisionContext.empty() : shapeContext;
      double faceChestValue = faceChestFactor * faceChestFactor;
      BlockHitResult blockHitResult = null;
      BlockHitResult blockHitResult2 = null;
      BlockStateUtilsView.Reject reject = BlockStateUtilsView.Reject.NO_SUPPORT;
      String faceChestText = null;

      for (Direction direction3 : Direction.values()) {
         if (direction == null || direction3 == direction) {
            if (policy3.isFaceCooldownActive(pos, direction3.getOpposite())) {
               faceChestText = "face_blacklisted";
            } else {
               BlockPos offset = pos.relative(direction3);
               BlockState blockState = blockView.getBlockState(offset);
               if (!blockState.isAir() && !blockState.canBeReplaced()) {
                  boolean faceChestFlag2 = direction == Direction.DOWN && canWireIterator(blockState);
                  if (!blockState.getCollisionShape(blockView, offset).isEmpty() || canBlockOpen(blockState) || faceChestFlag2) {
                     Direction opposite = direction3.getOpposite();
                     reject = pickWorseReject(reject, BlockStateUtilsView.Reject.DIRECTIONAL_STATE);
                     boolean directionalState3 = hasDirectionalState(blockState);
                     Vec3 vec3d = directionalState3 && !faceChestFlag ? vec.add(0.0, -0.3500000000000001, 0.0) : vec;
                     boolean autoBuilder = policy3.checkPositionPair(pos, offset);
                     Vec3 vec3d2 = null;

                     for (Vec3 vec3d3 : faceChestFlag2 ? getBoxesMax(blockView, blockState, offset) : getAmountsBlock(blockView, blockState, offset, opposite, vec3d)) {
                        if (vec3d3 != null) {
                           if (vec3d.distanceToSqr(vec3d3) > faceChestValue) {
                              reject = pickWorseReject(reject, BlockStateUtilsView.Reject.OUT_OF_REACH);
                           } else {
                              float[] wrapDegrees = MathClampUtils.getWrapDegrees(vec3d, vec3d3);
                              if ((autoBuilder || placementFacing == null || Direction.fromYRot(wrapDegrees[0]) == placementFacing)
                                 && (axis == null || Direction.fromYRot(wrapDegrees[0]).getAxis() == axis)
                                 && (autoBuilder || isYawMatching(wrapDegrees[0], float2))) {
                                 reject = pickWorseReject(reject, BlockStateUtilsView.Reject.NO_LOS);
                                 BlockHitResult absentRaycast = getAbsentRaycast(
                                    blockView, shapeContext2, vec3d, wrapDegrees[0], wrapDegrees[1], faceChestFactor, policy3, canBlockOpen(blockState) || faceChestFlag2
                                 );
                                 if (absentRaycast.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK
                                    && absentRaycast.getBlockPos().relative(absentRaycast.getDirection()).equals(pos)
                                    && (direction == null || absentRaycast.getBlockPos().equals(offset) && absentRaycast.getDirection() == opposite)
                                    && canPosBlock(blockView, absentRaycast)) {
                                    vec3d2 = vec3d3;
                                    break;
                                 }
                              }
                           }
                        }
                     }

                     if (vec3d2 != null) {
                        BlockHitResult blockHitResult3 = new BlockHitResult(vec3d2, opposite, offset, false);
                        if (!directionalState3) {
                           if (!policy3.isRoutePlanTargetPlaceable(pos)) {
                              return BlockStateUtilsView.Result.getNone(blockHitResult3);
                           }

                           reject = pickWorseReject(reject, BlockStateUtilsView.Reject.OTHER);
                           faceChestText = "chest_plain_click_merges_wrong";
                        } else if (policy3.isOrientedPlace()) {
                           reject = pickWorseReject(reject, BlockStateUtilsView.Reject.OTHER);
                           faceChestText = "interactive_face_no_sneak";
                        } else if (policy3.isRoutePlanTarget(pos)) {
                           if (blockHitResult2 == null && opposite.getAxis().isHorizontal() && policy3.checkPositionPair(pos, offset)) {
                              blockHitResult2 = blockHitResult3;
                           }

                           reject = pickWorseReject(reject, BlockStateUtilsView.Reject.OTHER);
                           faceChestText = "chest_merge_face_refused";
                        } else if (blockHitResult == null) {
                           blockHitResult = blockHitResult3;
                        }
                     }
                  }
               }
            }
         }
      }

      BlockHitResult hit = blockHitResult != null ? blockHitResult : blockHitResult2;
      if (hit != null) {
         return BlockStateUtilsView.Result.getNone(hit);
      } else {
         if (reject == BlockStateUtilsView.Reject.DIRECTIONAL_STATE && direction == null && placementFacing == null && float2 == null && axis == null) {
            reject = BlockStateUtilsView.Reject.NO_LOS;
         }

         return BlockStateUtilsView.Result.getHitBlockData(reject, faceChestText);
      }
   }

   private static int getRejectRank(BlockStateUtilsView.Reject reject) {
      return switch (reject) {
         case OUT_OF_REACH -> 2;
         case NO_LOS -> 3;
         case NO_SUPPORT -> 0;
         case DIRECTIONAL_STATE -> 1;
         default -> 4;
      };
   }

   public static Float getRotationBlock(BlockState state) {
      return (state.getBlock() instanceof StandingSignBlock || state.getBlock() instanceof CeilingHangingSignBlock) && state.hasProperty(BlockStateProperties.ROTATION_16)
         ? SouthNorthUtilsFormat.getAmount(state.getValue(BlockStateProperties.ROTATION_16))
         : null;
   }

   public static BlockHitResult getAbsentRaycast(
      BlockGetter blockView, CollisionContext shapeContext, Vec3 vec, float degrees, float f2, double absentRaycastValue, BlockStateUtilsView.Policy policy, boolean absentRaycastFlag
   ) {
      if (policy != null) {
         policy.countRaycast();
      }

      double angle = Math.toRadians(degrees);
      double radians = Math.toRadians(f2);
      Vec3 vec3d = new Vec3(-Math.sin(angle) * Math.cos(radians), -Math.sin(radians), Math.cos(angle) * Math.cos(radians));
      Vec3 add = vec.add(vec3d.scale(absentRaycastValue));
      return blockView.clip(
         new ClipContext(vec, add, absentRaycastFlag ? net.minecraft.world.level.ClipContext.Block.OUTLINE : net.minecraft.world.level.ClipContext.Block.COLLIDER, Fluid.NONE, shapeContext == null ? CollisionContext.empty() : shapeContext)
      );
   }

   public static boolean canFluidState(BlockState state) {
      return state != null && state.getBlock() instanceof LiquidBlock && state.getFluidState().isSource();
   }

   public static boolean isYawMatching(float blockViewValue, Float float2) {
      if (float2 == null) {
         return true;
      } else {
         int floorMod = SouthNorthUtilsFormat.getFloorMod(float2);
         return SouthNorthUtilsFormat.getFloorMod(blockViewValue) == floorMod;
      }
   }

   public static Direction getAttachedDirection(BlockState state) {
      Block block = state.getBlock();
      if (block instanceof FaceAttachedHorizontalDirectionalBlock
         && state.hasProperty(BlockStateProperties.ATTACH_FACE)
         && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
         && state.getValue(BlockStateProperties.ATTACH_FACE) != AttachFace.WALL) {
         int index = SouthNorthUtilsFormat.getValue(state.getValue(BlockStateProperties.HORIZONTAL_FACING).ordinal(), false);
         return index < 0 ? null : ALL_DIRECTIONS[index];
      } else if (block instanceof FenceGateBlock && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
         int index2 = SouthNorthUtilsFormat.getValue(state.getValue(BlockStateProperties.HORIZONTAL_FACING).ordinal(), false);
         return index2 < 0 ? null : ALL_DIRECTIONS[index2];
      } else if (block instanceof StairBlock && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
         int index3 = SouthNorthUtilsFormat.getValue(state.getValue(BlockStateProperties.HORIZONTAL_FACING).ordinal(), false);
         return index3 < 0 ? null : ALL_DIRECTIONS[index3];
      } else if (block instanceof AnvilBlock && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
         return state.getValue(BlockStateProperties.HORIZONTAL_FACING).getCounterClockWise();
      } else if (block instanceof BedBlock
         && state.hasProperty(BedBlock.PART)
         && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)
         && state.getValue(BedBlock.PART) == BedPart.FOOT) {
         int index4 = SouthNorthUtilsFormat.getValue(state.getValue(BlockStateProperties.HORIZONTAL_FACING).ordinal(), false);
         return index4 < 0 ? null : ALL_DIRECTIONS[index4];
      } else if (block instanceof CampfireBlock && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
         return state.getValue(BlockStateProperties.HORIZONTAL_FACING);
      } else {
         boolean blockFlag = block instanceof ChestBlock
            || block instanceof AbstractFurnaceBlock
            || block instanceof EnderChestBlock
            || block instanceof DiodeBlock
            || block instanceof ShelfBlock
            || block instanceof ChiseledBookShelfBlock
            || block instanceof CarvedPumpkinBlock;
         if (blockFlag && state.hasProperty(BlockStateProperties.HORIZONTAL_FACING)) {
            int index5 = SouthNorthUtilsFormat.getValue(state.getValue(BlockStateProperties.HORIZONTAL_FACING).ordinal(), true);
            return index5 < 0 ? null : ALL_DIRECTIONS[index5];
         } else {
            return null;
         }
      }
   }

   public static boolean canBlockOpen(BlockState state) {
      return state != null
         && (
            state.getBlock() instanceof BaseTorchBlock
               || state.getBlock() instanceof PowderSnowBlock
               || state.getBlock() instanceof TripWireHookBlock
               || state.getBlock() instanceof HangingMossBlock
               || state.getBlock() instanceof TwistingVinesBlock
               || state.getBlock() instanceof TwistingVinesPlantBlock
               || state.getBlock() instanceof WeepingVinesBlock
               || state.getBlock() instanceof WeepingVinesPlantBlock
               || state.getBlock() instanceof FenceGateBlock && state.getValue(BlockStateProperties.OPEN)
         );
   }

   public static MinecraftSculkUtils.Interaction getBlock(BlockState blockState) {
      Block block = blockState.getBlock();
      boolean blockFlag = block instanceof DiodeBlock
         || block instanceof DoorBlock
         || block instanceof TrapDoorBlock
         || block instanceof FenceGateBlock
         || block instanceof ButtonBlock
         || block instanceof LeverBlock
         || block instanceof NoteBlock
         || block instanceof DaylightDetectorBlock
         || block instanceof CakeBlock
         || block instanceof BellBlock
         || block instanceof BedBlock
         || block instanceof ComposterBlock
         || block instanceof AbstractCauldronBlock
         || block instanceof CampfireBlock;
      String blockText = BuiltInRegistries.BLOCK.getKey(block).toString();
      return MinecraftSculkUtils.getCauldronFence(blockText, block instanceof BaseEntityBlock, blockFlag);
   }

   public static List<Vec3> getItems(BlockPos pos, Vec3 vec) {
      double blockViewValue = 0.4375;
      double y = pos.getY() + 1.0;
      double blockViewValue2 = pos.getX() + 0.5;
      double blockViewValue3 = pos.getZ() + 0.5;
      ArrayList arrayList = new ArrayList(9);
      double blockViewValue4 = vec.x - blockViewValue2;
      double spotValue = vec.z - blockViewValue3;
      double maxAbs = Math.max(Math.abs(blockViewValue4), Math.abs(spotValue));
      if (maxAbs > 1.0E-6) {
         arrayList.add(new Vec3(blockViewValue2 + blockViewValue4 / maxAbs * 0.4375, y, blockViewValue3 + spotValue / maxAbs * 0.4375));
      }

      ArrayList supplier = new ArrayList(8);

      for (int i = -1; i <= 1; i++) {
         for (int j = -1; j <= 1; j++) {
            if (i != 0 || j != 0) {
               supplier.add(new Vec3(blockViewValue2 + i * 0.4375, y, blockViewValue3 + j * 0.4375));
            }
         }
      }

      supplier.sort(Comparator.comparingDouble(obj -> ((net.minecraft.world.phys.Vec3) obj).distanceToSqr(vec)));
      arrayList.addAll(supplier);
      return arrayList;
   }

   public interface Policy {
      BlockStateUtilsView.Policy INSTANCE = new BlockStateUtilsView.Policy() {};

      default boolean isOrientedPlace() {
         return false;
      }

      default boolean checkPositionPair(BlockPos pos, BlockPos pos2) {
         return false;
      }

      default boolean isFaceCooldownActive(BlockPos pos, Direction direction) {
         return false;
      }

      default void countRaycast() {
      }

      default boolean isRoutePlanTarget(BlockPos pos) {
         return false;
      }

      default boolean isRoutePlanTargetPlaceable(BlockPos pos) {
         return false;
      }
   }

   public static enum Reject {
      NONE,
      NO_STAND,
      OUT_OF_REACH,
      NO_LOS,
      NO_SUPPORT,
      DIRECTIONAL_STATE,
      ACCESS_RESERVED,
      DEPENDENCY,
      MATERIAL,
      OTHER;
   }

   public record Requirements(Direction supportDir, Direction lookDir, Float yaw, Axis axis, boolean sixWay) {
   }

   public record Result(BlockHitResult hit, BlockStateUtilsView.Reject reject, String detail) {
      public static BlockStateUtilsView.Result getNone(BlockHitResult hit) {
         return new BlockStateUtilsView.Result(hit, BlockStateUtilsView.Reject.NONE, null);
      }

      public boolean isHit() {
         return this.hit != null;
      }

      public static BlockStateUtilsView.Result getHitBlockData(BlockStateUtilsView.Reject detail, String r) {
         return new BlockStateUtilsView.Result(null, detail, r);
      }
   }
}

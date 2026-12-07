package com.matrix.client.categories.combat;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.FriendNameStore;
import com.matrix.client.render.MatrixEspUtils;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.render.VertexConsumerUtilsVector;
import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.categories.visuals.BlockOverlay;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class AutoTrap extends Module {
   private final BooleanSetting placeTopBlock;
   private final DoubleSetting rangeSetting = new DoubleSetting("Range", "Max distance to target player", 4.0, 1.0, 6.0, 0.1);
   private final BooleanSetting hitMarker;
   private Player targetPlayer;
   private final BooleanSetting rotateToPlacement;
   private final DoubleSetting hitboxExpand;
   private final IntegerSetting blocksPerTick = new IntegerSetting("Blocks/Tick", "How many blocks to place per tick", 4, 1, 8);

   @Override
   protected void onDisable() {
      this.targetPlayer = null;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (this.hitMarker.isEnabled()) {
         if (mc.player != null && mc.level != null) {
            if (this.targetPlayer != null && !this.targetPlayer.isDeadOrDying() && !this.targetPlayer.isRemoved()) {
               var lerpBlock = this.getOpenMarkerPositions(this.targetPlayer);
               if (!lerpBlock.isEmpty()) {
                  Camera camera = mc.getEntityRenderDispatcher().camera;
                  if (camera != null) {
                     Vec3 cameraPos = camera.position();
                     int releaseRightValue = MatrixEspUtils.releaseRightValue;
                     int red = releaseRightValue >> 16 & 0xFF;
                     int green = releaseRightValue >> 8 & 0xFF;
                     int blue = releaseRightValue & 0xFF;
                     Color color = new Color(red, green, blue, 220);

                     for (Vec3 vec3d : lerpBlock) {
                        float autoTrapValue = 0.12F;
                        VertexConsumerUtilsVector.handlePeekPosition(
                           queueCommand.matrices,
                           (float)(vec3d.x - autoTrapValue - cameraPos.x),
                           (float)(vec3d.y - autoTrapValue - cameraPos.y),
                           (float)(vec3d.z - autoTrapValue - cameraPos.z),
                           (float)(vec3d.x + autoTrapValue - cameraPos.x),
                           (float)(vec3d.y + autoTrapValue - cameraPos.y),
                           (float)(vec3d.z + autoTrapValue - cameraPos.z),
                           color
                        );
                        float autoTrapValue2 = autoTrapValue + 0.01F;
                        AABB box = new AABB(vec3d.x - autoTrapValue2, vec3d.y - autoTrapValue2, vec3d.z - autoTrapValue2, vec3d.x + autoTrapValue2, vec3d.y + autoTrapValue2, vec3d.z + autoTrapValue2);
                        BlockOverlay.handlePeekPosition(queueCommand.matrices, box, -1, 2.0);
                     }

                     VertexBuilderUtils.updateDrawImmediate();
                  }
               }
            }
         }
      }
   }

   @Override
   protected void onEnable() {
      this.targetPlayer = null;
   }

   private List<Vec3> getOpenMarkerPositions(Player player) {
      var arrayList = new ArrayList();
      float tickProgress = mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
      double lerp = Mth.lerp((double)tickProgress, player.xo, player.getX());
      double lerp2 = Mth.lerp((double)tickProgress, player.yo, player.getY());
      double lerp3 = Mth.lerp((double)tickProgress, player.zo, player.getZ());
      BlockPos blockPos = player.blockPosition();
      double widthScaled = player.getBbWidth() / 2.0;
      int[][] ints = new int[][]{{0, -1}, {0, 1}, {1, 0}, {-1, 0}, {1, -1}, {-1, -1}, {1, 1}, {-1, 1}};

      for (int i = 0; i <= 1; i++) {
         for (int[] lerpBlockValues : ints) {
            BlockPos add = blockPos.offset(lerpBlockValues[0], i, lerpBlockValues[1]);
            BlockState blockState = mc.level.getBlockState(add);
            if (blockState.canBeReplaced() || blockState.isAir()) {
               double x = lerp + (lerpBlockValues[0] != 0 ? Math.signum((float)lerpBlockValues[0]) * widthScaled : 0.0);
               double y = lerp2 + i + 0.5;
               double z = lerp3 + (lerpBlockValues[1] != 0 ? Math.signum((float)lerpBlockValues[1]) * widthScaled : 0.0);
               arrayList.add(new Vec3(x, y, z));
            }
         }
      }

      BlockPos up = blockPos.above(2);
      if (mc.level.getBlockState(up).canBeReplaced() || mc.level.getBlockState(up).isAir()) {
         arrayList.add(new Vec3(lerp, lerp2 + player.getBbHeight(), lerp3));
      }

      return arrayList;
   }

   public double getHitboxExpand() {
      return this.hitboxExpand.getValue();
   }

   public AutoTrap() {
      super("AutoTrap", IconsPngType.COMBAT);
      this.placeTopBlock = new BooleanSetting("Top Block", "Place obsidian above the target's head", true);
      this.rotateToPlacement = new BooleanSetting("Rotate", "Rotate towards placement position", true);
      this.hitMarker = new BooleanSetting("Hit Marker", "Show marker where the target's hitbox is exposed", true);
      this.hitboxExpand = new DoubleSetting("Hitbox Expand", "Slightly expand trapped player hitbox for easier hits", 0.08, 0.0, 0.2, 0.01);
      this.addSettings(new ConfigSetting[]{this.rangeSetting, this.blocksPerTick, this.placeTopBlock, this.rotateToPlacement, this.hitMarker, this.hitboxExpand});
   }

   private int findObsidianSlot() {
      for (int i = 0; i < 9; i++) {
         ItemStack stack = mc.player.getInventory().getItem(i);
         if (stack.getItem() instanceof BlockItem blockItem && blockItem.getBlock() == Blocks.OBSIDIAN) {
            return i;
         }
      }

      return -1;
   }

   private boolean tryPlaceAgainstNeighbor(BlockPos pos2) {
      for (Direction direction : Direction.values()) {
         BlockPos offset = pos2.relative(direction);
         if (!mc.level.getBlockState(offset).isAir() && !mc.level.getBlockState(offset).canBeReplaced()) {
            Direction opposite = direction.getOpposite();
            Vec3 add = Vec3.atCenterOf(offset).add(opposite.getStepX() * 0.5, opposite.getStepY() * 0.5, opposite.getStepZ() * 0.5);
            if (this.rotateToPlacement.isEnabled()) {
               float[] eyePos = this.computeRotationToward(add);
               mc.player
                  .connection
                  .send(new Rot(eyePos[0], eyePos[1], mc.player.onGround(), mc.player.horizontalCollision));
            }

            BlockHitResult blockHitResult = new BlockHitResult(add, opposite, offset, false);
            mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, blockHitResult);
            return true;
         }
      }

      return false;
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null) {
         this.targetPlayer = this.getNearestTarget();
         if (this.targetPlayer != null) {
            int inventoryStack = this.findObsidianSlot();
            if (inventoryStack != -1) {
               var northSouth = this.getTrapPositions(this.targetPlayer);
               northSouth.removeIf(pos -> !mc.level.getBlockState(pos).canBeReplaced());
               int selectedSlot = mc.player.getInventory().getSelectedSlot();
               mc.player.getInventory().setSelectedSlot(inventoryStack);
               int iIiCounter = 0;

               for (BlockPos blockPos : northSouth) {
                  if (iIiCounter >= this.blocksPerTick.getValue()) {
                     break;
                  }

                  if (this.tryPlaceAgainstNeighbor(blockPos)) {
                     iIiCounter++;
                  }
               }

               mc.player.getInventory().setSelectedSlot(selectedSlot);
            }
         }
      }
   }

   private float[] computeRotationToward(Vec3 vec) {
      Vec3 eyePos = mc.player.getEyePosition();
      double deltaX = vec.x - eyePos.x;
      double deltaY = vec.y - eyePos.y;
      double deltaZ = vec.z - eyePos.z;
      double distance = Math.sqrt(deltaX * deltaX + deltaZ * deltaZ);
      float eyePosValue = (float)Math.toDegrees(Math.atan2(deltaZ, deltaX)) - 90.0F;
      float degrees = (float)(-Math.toDegrees(Math.atan2(deltaY, distance)));
      return new float[]{eyePosValue, degrees};
   }

   private Player getNearestTarget() {
      double autoTrapLimit = this.rangeSetting.getValue();
      Player next = null;
      double maxValue = Double.MAX_VALUE;

      for (Player playerEntity : FrameSnapshot.players()) {
         if (playerEntity != mc.player && !playerEntity.isSpectator() && !playerEntity.isDeadOrDying() && !FriendNameStore.canFlag(playerEntity)) {
            double distanceTo = mc.player.distanceTo(playerEntity);
            if (distanceTo <= autoTrapLimit && distanceTo < maxValue) {
               maxValue = distanceTo;
               next = playerEntity;
            }
         }
      }

      return next;
   }

   private List<BlockPos> getTrapPositions(Player player) {
      BlockPos blockPos = player.blockPosition();
      var arrayList = new ArrayList();
      arrayList.add(blockPos.north());
      arrayList.add(blockPos.south());
      arrayList.add(blockPos.east());
      arrayList.add(blockPos.west());
      BlockPos up = blockPos.above();
      arrayList.add(up.north());
      arrayList.add(up.south());
      arrayList.add(up.east());
      arrayList.add(up.west());
      if (this.placeTopBlock.isEnabled()) {
         arrayList.add(blockPos.above(2).north());
         arrayList.add(blockPos.above(2));
      }

      return arrayList;
   }
}

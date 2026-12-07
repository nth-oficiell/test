package com.matrix.client.categories.combat;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.config.FriendNameStore;
import com.matrix.client.entity.FloorMathUtilsDirection;
import com.matrix.client.entity.FloorMathUtilsDirection.Result;
import com.matrix.client.inventory.SelectedInventoryUtils;
import com.matrix.client.world.MathClampUtils;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Rot;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;
import com.matrix.client.utils.MillisCooldownTimer;
import com.matrix.client.utils.IconsPngType;

public class AutoAggroPearl extends Module {
   private final DoubleSetting maxLandingDistance = new DoubleSetting("Max Landing Dist", "Ignore enemy pearls landing farther than this", 60.0, 10.0, 120.0, 5.0);
   private final DoubleSetting maxWallCollisionRisk;
   private final Set<Integer> answeredPearlIds;
   private final MillisCooldownTimer throwTimer;
   private final IntegerSetting throwDelayMs = new IntegerSetting("Delay", "Minimum ms between answering throws", 500, 100, 3000);
   private final BooleanSetting visibleCheck;
   private final BooleanSetting avoidWalls = new BooleanSetting(
      "Avoid Walls", "Skip the throw if the pearl would hit a wall/ceiling before reaching the target", true
   );

   private void throwPearlAt(float degrees, float iIiValue) {
      float yaw = mc.player.getYRot();
      float pitch = mc.player.getXRot();
      mc.player.setYRot(degrees);
      mc.player.setXRot(iIiValue);
      mc.player
         .connection
         .send(new Rot(degrees, iIiValue, mc.player.onGround(), mc.player.horizontalCollision));
      mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
      mc.player.swing(InteractionHand.MAIN_HAND);
      mc.player.setYRot(yaw);
      mc.player.setXRot(pitch);
   }

   @Override
   public void onEnable() {
      this.answeredPearlIds.clear();
   }

   private boolean hasClearPath(Vec3 vec, Vec3 vec2) {
      BlockHitResult raycast = mc.level.clip(new ClipContext(vec, vec2, Block.COLLIDER, Fluid.NONE, mc.player));
      return raycast.getType() != Type.BLOCK || raycast.getLocation().distanceTo(vec2) <= 2.0;
   }

   @Override
   public void onReset() {
      if (mc.player != null && mc.gameMode != null && mc.level != null) {
         if (mc.screen == null) {
            this.answeredPearlIds.removeIf(integer -> mc.level.getEntity(integer) == null);
            if (this.throwTimer.hasElapsed(this.throwDelayMs.getValue())) {
               ThrownEnderpearl next = this.findUnansweredPearl();
               if (next != null) {
                  Result vecDirection = FloorMathUtilsDirection.getVecDirectionForVec3dInt(next.position(), next.getDeltaMovement(), 300);
                  Vec3 vec3d3 = vecDirection.targetPos;
                  Vec3 eyePos = mc.player.getEyePosition();
                  if (eyePos.distanceTo(vec3d3) > this.maxLandingDistance.getValue()) {
                     this.answeredPearlIds.add(next.getId());
                  } else {
                     int selectedSlot = SelectedInventoryUtils.getValue(Items.ENDER_PEARL);
                     if (selectedSlot != -1) {
                        float iIiValue = FloorMathUtilsDirection.getAmount(eyePos, vec3d3, 1.5, 0.03);
                        if (Float.isNaN(iIiValue)) {
                           this.answeredPearlIds.add(next.getId());
                        } else {
                           float degrees = MathClampUtils.getWrapDegrees(eyePos, vec3d3)[0];
                           if (this.avoidWalls.isEnabled()) {
                              Result vecDirectionForVec3dInt = FloorMathUtilsDirection.getVecDirectionForVec3dInt(eyePos, this.getThrowVelocity(degrees, iIiValue), 300);
                              double distanceTo = vecDirectionForVec3dInt.targetPos.distanceTo(vec3d3);
                              if (vecDirectionForVec3dInt.movedFlag && distanceTo > this.maxWallCollisionRisk.getValue()) {
                                 return;
                              }
                           }

                           if (!this.visibleCheck.isEnabled() || this.hasClearPath(eyePos, vec3d3)) {
                              int selectedSlot2 = mc.player.getInventory().getSelectedSlot();
                              mc.player.getInventory().setSelectedSlot(selectedSlot);
                              this.throwPearlAt(degrees, iIiValue);
                              mc.player.getInventory().setSelectedSlot(selectedSlot2);
                              this.answeredPearlIds.add(next.getId());
                              this.throwTimer.restart();
                           }
                        }
                     }
                  }
               }
            }
         }
      }
   }

   private ThrownEnderpearl findUnansweredPearl() {
      for (Entity entity : FrameSnapshot.entities()) {
         if (entity instanceof ThrownEnderpearl next && !this.answeredPearlIds.contains(next.getId())) {
            Entity owner = next.getOwner();
            if (owner instanceof Player && owner != mc.player && !FriendNameStore.canFlag(owner)) {
               return next;
            }
         }
      }

      return null;
   }

   public AutoAggroPearl() {
      super("Auto Aggro Pearl", IconsPngType.COMBAT);
      this.visibleCheck = new BooleanSetting("Visible Check", "Also require line of sight to the landing spot", false);
      this.maxWallCollisionRisk = new DoubleSetting(
         "Max Wall Collision Risk", "How many blocks the simulated pearl may fall short of the target before it counts as blocked", 3.0, 0.5, 12.0, 0.5
      );
      this.throwTimer = new MillisCooldownTimer();
      this.answeredPearlIds = new HashSet<>();
      this.addSettings(new ConfigSetting[]{this.maxLandingDistance, this.throwDelayMs, this.avoidWalls, this.visibleCheck, this.maxWallCollisionRisk});
   }

   private Vec3 getThrowVelocity(float degrees, float iIiValue) {
      double angle = Math.toRadians(degrees);
      double radians = Math.toRadians(iIiValue);
      Vec3 normalize = new Vec3(-Math.sin(angle) * Math.cos(radians), -Math.sin(radians), Math.cos(angle) * Math.cos(radians)).normalize();
      return normalize.scale(1.5).add(mc.player.getDeltaMovement());
   }
}

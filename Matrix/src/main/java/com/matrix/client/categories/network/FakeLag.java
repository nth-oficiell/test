package com.matrix.client.categories.network;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.entity.EntityPlayerUtilsLiving;
import com.matrix.client.entity.EntityPlayerUtilsLiving.Options;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.world.MathClampUtils;
import java.util.ArrayDeque;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandPacket;
import net.minecraft.network.protocol.game.ServerboundChatCommandSignedPacket;
import net.minecraft.network.protocol.game.ServerboundChatPacket;
import net.minecraft.network.protocol.game.ServerboundCommandSuggestionPacket;
import net.minecraft.network.protocol.game.ServerboundContainerButtonClickPacket;
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket;
import net.minecraft.network.protocol.game.ServerboundEditBookPacket;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPickItemFromBlockPacket;
import net.minecraft.network.protocol.game.ServerboundPlaceRecipePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket;
import net.minecraft.network.protocol.game.ServerboundSignUpdatePacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.ClipContext.Block;
import net.minecraft.world.level.ClipContext.Fluid;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import com.matrix.client.categories.combat.SilentAim;
import ai.auth.Module;
import com.matrix.client.utils.WeakReferenceHelper;
import com.matrix.client.utils.InventoryPlayer;
import com.matrix.client.utils.ConnectionTimeUtils;
import com.matrix.client.utils.PlayerCrystalUtils;
import com.matrix.client.utils.LagFakeUtilsAmount;
import com.matrix.client.utils.LagFakeUtilsConst;
import com.matrix.client.utils.IconsPngType;

public class FakeLag extends Module {
   private int packetsHeldValue;
   private Vec3 heldPos;
   private long lagTimeMs;
   private final EnumSetting enumHelper = new EnumSetting(
      "Mode", "Latency: always lag by Delay. Dynamic: only lag while you walk toward the player or mob you aim at.", "Dynamic", "Latency", "Dynamic"
   );
   private long seesPacketsTime;
   private final WeakReferenceHelper iIiWeakReferenceHelper;
   private final ArrayDeque<FakeLag.Mark> arrayDeque;
   private long seesPacketsTimeIIi;
   private final BooleanSetting booleanBase;
   private Vec3 entityPos;
   private final IntegerSetting integerHelper = new IntegerSetting(
      "Delay", "How long your packets are held, in milliseconds. Higher = more lag.", 100, 10, 1000, 10
   );
   private long packetsValue;
   private static final Options ANIMALS_TEAMMATES = Options.INSTANCE.getAnimalsTeammates(true);

   private void handleDequeArray(InventoryPlayer inventoryPlayer, Vec3 entityPos) {
      if (entityPos != null && !inventoryPlayer.isInventoryPlayerActive()) {
         if (this.arrayDeque.isEmpty()) {
            this.entityPos = entityPos;
         } else {
            this.arrayDeque.addLast(new FakeLag.Mark(entityPos, 0L));
         }
      }
   }

   private void updatePacketsTime() {
      this.arrayDeque.clear();
      this.packetsHeldValue = -1;
      this.heldPos = null;
      this.entityPos = null;
      this.lagTimeMs = 0L;
      this.seesPacketsTime = Long.MIN_VALUE;
      this.packetsValue = 0L;
   }

   private static boolean canFlag(Packet<?> packet) {
      return packet instanceof ServerboundAttackPacket
         || packet instanceof ServerboundInteractPacket
         || packet instanceof ServerboundUseItemOnPacket
         || packet instanceof ServerboundUseItemPacket
         || packet instanceof ServerboundPlayerActionPacket
         || packet instanceof ServerboundChatPacket
         || packet instanceof ServerboundChatCommandPacket
         || packet instanceof ServerboundChatCommandSignedPacket
         || packet instanceof ServerboundCommandSuggestionPacket
         || packet instanceof ServerboundSetCreativeModeSlotPacket
         || packet instanceof ServerboundContainerButtonClickPacket
         || packet instanceof ServerboundSelectTradePacket
         || packet instanceof ServerboundPlaceRecipePacket
         || packet instanceof ServerboundSignUpdatePacket
         || packet instanceof ServerboundEditBookPacket
         || packet instanceof ServerboundPickItemFromBlockPacket;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (this.booleanBase.isEnabled() && mc.player != null) {
         this.handleDequeArray(ConnectionTimeUtils.getTimeTimeMillis());
         Vec3 entityPos = this.entityPos;
         if (entityPos != null && ConnectionTimeUtils.Outbound.canFlag(this)) {
            if (!(entityPos.distanceToSqr(mc.player.position()) < 0.0025)) {
               float widthScaled = mc.player.getBbWidth() / 2.0F;
               float height = mc.player.getBbHeight();
               if (!VertexBuilderUtils.canVector(entityPos.x, entityPos.y + height / 2.0, entityPos.z, height)) {
                  Matrix4f matrix = VertexBuilderUtils.getMatrix();
                  float fakeLagValue = VertexBuilderUtils.getAmountX(entityPos.x - widthScaled);
                  float f2 = VertexBuilderUtils.getAmount(entityPos.y);
                  float amountForDouble = VertexBuilderUtils.getAmountForDouble(entityPos.z - widthScaled);
                  float amountX = VertexBuilderUtils.getAmountX(entityPos.x + widthScaled);
                  float f5 = VertexBuilderUtils.getAmount(entityPos.y + height);
                  float amountForDouble6 = VertexBuilderUtils.getAmountForDouble(entityPos.z + widthScaled);
                  VertexBuilderUtils.handle(matrix, fakeLagValue, f2, amountForDouble, amountX, f5, amountForDouble6, 0.26666668F, 0.53333336F, 1.0F, 0.2509804F);
                  VertexBuilderUtils.handle(matrix, fakeLagValue, f2, amountForDouble, amountX, f5, amountForDouble6, -1438349057, 1.5F);
               }
            }
         }
      }
   }

   @Override
   protected void onEnable() {
      this.updatePacketsTime();
      this.iIiWeakReferenceHelper.handleWeakReference(mc.level);
      this.seesPacketsTimeIIi = ConnectionTimeUtils.getTime();
      this.entityPos = mc.player != null ? mc.player.position() : null;
   }

   private void updateTime() {
      this.lagTimeMs = 0L;
      if (ConnectionTimeUtils.Outbound.canFlag(this)) {
         ConnectionTimeUtils.Outbound.handle(this);
      }

      this.updateDequeArray();
   }

   private void updateDequeArray() {
      FakeLag.Mark peekLast = this.arrayDeque.peekLast();
      if (peekLast != null) {
         this.entityPos = peekLast.pos();
      }

      this.arrayDeque.clear();
   }

   private static boolean canOffhandAction(Packet<?> packet) {
      if (packet instanceof ServerboundAttackPacket) {
         return true;
      } else {
         return packet instanceof ServerboundContainerClickPacket ? true : packet instanceof ServerboundPlayerActionPacket playerActionC2SPacket && playerActionC2SPacket.getAction() == Action.SWAP_ITEM_WITH_OFFHAND;
      }
   }

   private boolean isEquals() {
      return "Dynamic".equals(this.enumHelper.getCurrentOption());
   }

   private boolean canPlayerPackets(long playerPacketsValue, Vec3 vec, Vec3 vec2) {
      if (playerPacketsValue < this.packetsValue) {
         return false;
      } else if (mc.player.isUsingItem() && !mc.player.isBlocking()) {
         return false;
      } else if (!mc.player.onGround() && mc.player.fallDistance > 3.0) {
         return false;
      } else if (!(
         (this.packetsHeldValue == -1 ? null : mc.level.getEntity(this.packetsHeldValue)) instanceof LivingEntity livingEntity
            && !livingEntity.isRemoved()
            && livingEntity.isAlive()
      )) {
         return false;
      } else if (vec2 != null && vec != null) {
         double playerPacketsValue2 = mc.player.getEyeY() - mc.player.getY();
         double widthScaled = livingEntity.getBbWidth() / 2.0;
         double height = livingEntity.getBbHeight();
         double currentValue = LagFakeUtilsAmount.getAmount(vec.x, vec.y + playerPacketsValue2, vec.z, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(), widthScaled, height);
         double thresholdValue = LagFakeUtilsAmount.getAmount(vec2.x, vec2.y + playerPacketsValue2, vec2.z, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(), widthScaled, height);
         return !LagFakeUtilsConst.canFlag(currentValue, thresholdValue);
      } else {
         return true;
      }
   }

   public FakeLag() {
      super("Fake Lag", IconsPngType.NETWORK);
      this.booleanBase = new BooleanSetting("Render", "Draws a box where the server still sees you while packets are held.", true);
      this.arrayDeque = new ArrayDeque<>();
      this.iIiWeakReferenceHelper = new WeakReferenceHelper();
      this.packetsHeldValue = -1;
      this.seesPacketsTime = Long.MIN_VALUE;
      this.seesPacketsTimeIIi = -1L;
      this.addSettings(new ConfigSetting[]{this.enumHelper, this.integerHelper, this.booleanBase});
   }

   private void handleDequeArray(long dequeArrayLimit) {
      if (!this.arrayDeque.isEmpty()) {
         if (!ConnectionTimeUtils.Outbound.canFlag(this)) {
            this.updateDequeArray();
         } else {
            while (!this.arrayDeque.isEmpty() && this.arrayDeque.peekFirst().until() <= dequeArrayLimit) {
               this.entityPos = this.arrayDeque.pollFirst().pos();
            }
         }
      }
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null) {
         if (!this.iIiWeakReferenceHelper.canWeakReference(mc.level)) {
            ConnectionTimeUtils.Outbound.handle(this);
            this.updatePacketsTime();
            this.iIiWeakReferenceHelper.handleWeakReference(mc.level);
            this.entityPos = mc.player.position();
         }

         long seesPacketsTime = ConnectionTimeUtils.getTime();
         if (seesPacketsTime != this.seesPacketsTimeIIi) {
            this.seesPacketsTimeIIi = seesPacketsTime;
            this.heldPos = null;
            this.lagTimeMs = 0L;
            this.arrayDeque.clear();
            this.entityPos = mc.player.position();
         }

         boolean equals = this.isEquals();
         this.packetsHeldValue = equals ? this.getRaycastPlayer() : -1;
         if (equals && this.packetsHeldValue == -1) {
            this.updateTime();
         }

         this.handleDequeArray(ConnectionTimeUtils.getTimeTimeMillis());
      }
   }

   @Override
   protected void onPacketSend(InventoryPlayer inventoryPlayer) {
      if (mc.isSameThread() && mc.player != null && this.iIiWeakReferenceHelper.canWeakReference(mc.level)) {
         if (!inventoryPlayer.isOpenedByClient()) {
            var packet = inventoryPlayer.packet;
            long llIValue = ConnectionTimeUtils.getTimeTimeMillis();
            long seesPacketsTime = ClientThreadUtils.getTime();
            Vec3 vec3d = this.heldPos;
            Vec3 vec3d2 = packet instanceof ServerboundMovePlayerPacket playerMoveC2SPacket && playerMoveC2SPacket.hasPosition() ? new Vec3(playerMoveC2SPacket.getX(0.0), playerMoveC2SPacket.getY(0.0), playerMoveC2SPacket.getZ(0.0)) : null;
            if (vec3d2 != null) {
               this.heldPos = vec3d2;
            }

            if (canOffhandAction(packet)) {
               this.updateTime();
               this.seesPacketsTime = seesPacketsTime;
               this.handleDequeArray(inventoryPlayer, vec3d2);
            } else if (this.seesPacketsTime != seesPacketsTime && !mc.player.isDeadOrDying()) {
               long time;
               if (this.isEquals()) {
                  if (canFlag(packet)) {
                     this.updateTime();
                     this.seesPacketsTime = seesPacketsTime;
                     if (packet instanceof ServerboundUseItemOnPacket) {
                        this.packetsValue = llIValue + 500L;
                     }

                     this.handleDequeArray(inventoryPlayer, vec3d2);
                     return;
                  }

                  if (!this.canPlayerPackets(llIValue, vec3d, vec3d2)) {
                     this.updateTime();
                     this.handleDequeArray(inventoryPlayer, vec3d2);
                     return;
                  }

                  time = LagFakeUtilsConst.getTime(llIValue, this.integerHelper.getValue(), this.lagTimeMs);
               } else {
                  time = llIValue + this.integerHelper.getValue();
               }

               if (time > llIValue && ConnectionTimeUtils.Outbound.canPacket(this, inventoryPlayer, time)) {
                  if (vec3d2 != null) {
                     this.lagTimeMs = time;
                     this.arrayDeque.addLast(new FakeLag.Mark(vec3d2, time));
                  }
               } else {
                  this.handleDequeArray(inventoryPlayer, vec3d2);
               }
            } else {
               this.handleDequeArray(inventoryPlayer, vec3d2);
            }
         }
      }
   }

   private int getRaycastPlayer() {
      Vec3 eyePos = mc.player.getEyePosition();
      Vec3 cosSin = MathClampUtils.getCosSin(SilentAim.getYawSilent(), SilentAim.getSilentPitch());
      Vec3 add = eyePos.add(cosSin.scale(10.0));
      BlockHitResult raycast = mc.level.clip(new ClipContext(eyePos, add, Block.COLLIDER, Fluid.NONE, mc.player));
      if (raycast != null && raycast.getType() != Type.MISS) {
         add = raycast.getLocation();
      }

      AABB expand = mc.player.getBoundingBox().expandTowards(add.subtract(eyePos)).inflate(1.0);
      EntityHitResult raycast2 = ProjectileUtil.getEntityHitResult(
         mc.player,
         eyePos,
         add,
         expand,
         entity -> entity != mc.player && !entity.isSpectator() && entity.isPickable() && EntityPlayerUtilsLiving.canSpectatorDead(entity, ANIMALS_TEAMMATES),
         eyePos.distanceToSqr(add)
      );
      return raycast2 != null && raycast2.getEntity() instanceof LivingEntity livingEntity ? livingEntity.getId() : -1;
   }

   @Override
   protected void onDisable() {
      ConnectionTimeUtils.Outbound.handle(this);
      this.updatePacketsTime();
      this.iIiWeakReferenceHelper.updateWeakReference();
   }

   private record Mark(Vec3 pos, long until) {
   }
}

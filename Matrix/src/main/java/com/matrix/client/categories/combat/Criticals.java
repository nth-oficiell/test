package com.matrix.client.categories.combat;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.utils.InventoryPlayer;
import com.matrix.client.utils.PlayerCrystalUtils;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket.Pos;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class Criticals extends Module {
   private boolean resendingAttack;
   private int resendDelayTicks;
   public final EnumSetting modeSetting = new EnumSetting("Mode", "Legit = jump, Minimal = tiny hop, Silent = no jump", "Legit", "Legit", "Minimal", "Silent");
   private ServerboundInteractPacket pendingAttackPacket;

   @Override
   protected void onDisable() {
      this.pendingAttackPacket = null;
      this.resendDelayTicks = 0;
      this.resendingAttack = false;
   }

   public Criticals() {
      super("Criticals", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.modeSetting});
   }

   @Override
   protected void onPacketSend(InventoryPlayer inventoryPlayer) {
      if (this.isEligibleForCrit() && !this.resendingAttack) {
         if (inventoryPlayer.packet instanceof ServerboundInteractPacket playerInteractEntityC2SP && PlayerCrystalUtils.canHandleFlag(playerInteractEntityC2SP)) {
            Entity entityById = mc.level.getEntity(PlayerCrystalUtils.getEntityId(playerInteractEntityC2SP));
            if (!(entityById instanceof Player)) {
               return;
            }

            if (this.modeSetting.getCurrentOption().equals("Silent")) {
               this.sendPositionOffsetPacket(0.0625F);
               this.sendPositionOffsetPacket(0.0F);
            } else {
               this.pendingAttackPacket = playerInteractEntityC2SP;
               if (this.modeSetting.getCurrentOption().equals("Legit")) {
                  mc.player.jumpFromGround();
               } else {
                  Vec3 velocity = mc.player.getDeltaMovement();
                  mc.player.setDeltaMovement(new Vec3(velocity.x, velocity.y + 0.15, velocity.z));
               }

               this.resendDelayTicks = this.modeSetting.getCurrentOption().equals("Legit") ? 6 : 1;
               inventoryPlayer.updateFlag();
            }
         }

         if (inventoryPlayer.packet instanceof ServerboundSwingPacket && !this.modeSetting.getCurrentOption().equals("Silent") && this.pendingAttackPacket != null) {
            inventoryPlayer.updateFlag();
         }
      }
   }

   private void sendPositionOffsetPacket(float playerPacketValue) {
      mc.player
         .connection
         .send(
            new Pos(
               mc.player.getX(), mc.player.getY() + playerPacketValue, mc.player.getZ(), false, mc.player.horizontalCollision
            )
         );
   }

   @Override
   protected void onReset() {
      if (this.pendingAttackPacket != null) {
         if (this.resendDelayTicks > 0) {
            this.resendDelayTicks--;
         } else {
            this.resendingAttack = true;
            HitResult crosshairTarget = mc.hitResult;
            if (crosshairTarget != null && crosshairTarget.getType() == Type.ENTITY && mc.player != null) {
               mc.player.connection.send(this.pendingAttackPacket);
               mc.player.swing(InteractionHand.MAIN_HAND);
            }

            this.resendingAttack = false;
            this.pendingAttackPacket = null;
         }
      }
   }

   private boolean isEligibleForCrit() {
      return mc.player != null
         && mc.level != null
         && mc.player.onGround()
         && !mc.player.isUnderWater()
         && !mc.player.isInLava()
         && !mc.player.onClimbable();
   }
}

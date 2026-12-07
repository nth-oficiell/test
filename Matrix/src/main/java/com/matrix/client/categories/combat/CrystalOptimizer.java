package com.matrix.client.categories.combat;

import com.matrix.client.utils.InventoryPlayer;
import com.matrix.client.utils.PlayerCrystalUtils;
import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Entity.RemovalReason;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class CrystalOptimizer extends Module {
   public CrystalOptimizer() {
      super("Crystal Optimizer", IconsPngType.COMBAT);
   }

   @Override
   public void onPacketSend(InventoryPlayer inventoryPlayer) {
      if (inventoryPlayer.packet instanceof ServerboundInteractPacket playerInteractEntityC2SPacke) {
         if (mc.level != null && mc.player != null) {
            if (PlayerCrystalUtils.canHandleFlag(playerInteractEntityC2SPacke)) {
               Entity entityById = mc.level.getEntity(PlayerCrystalUtils.getEntityId(playerInteractEntityC2SPacke));
               if (entityById instanceof EndCrystal) {
                  if (mc.player.getEffect(MobEffects.WEAKNESS) == null) {
                     entityById.setRemoved(RemovalReason.KILLED);
                     entityById.onClientRemoval();
                  }
               }
            }
         }
      }
   }
}

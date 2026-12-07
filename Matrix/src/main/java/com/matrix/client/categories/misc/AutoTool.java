package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.utils.ToolBreakerUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class AutoTool extends Module {
   private int selectedSlot;
   private final BooleanSetting booleanBase = new BooleanSetting("Swap Back", "Return to your previous slot when you stop mining", true);

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null && mc.gameMode != null) {
         BlockPos blockPos = this.getBlockPos();
         if (blockPos == null) {
            this.updateSelectedSlot();
         } else {
            BlockState blockState = mc.level.getBlockState(blockPos);
            if (blockState.isAir()) {
               this.updateSelectedSlot();
            } else {
               Inventory inventory = mc.player.getInventory();
               int selectedSlot = inventory.getSelectedSlot();
               float[] floats = new float[Inventory.getSelectionSize()];
               boolean[] booleans = new boolean[floats.length];

               for (int i = 0; i < floats.length; i++) {
                  ItemStack stack = inventory.getItem(i);
                  floats[i] = stack.getDestroySpeed(blockState);
                  booleans[i] = stack.isCorrectToolForDrops(blockState);
               }

               int selectBestToolIndex = ToolBreakerUtils.selectBestToolIndex(floats, booleans, selectedSlot);
               if (selectBestToolIndex != selectedSlot) {
                  if (this.selectedSlot < 0) {
                     this.selectedSlot = selectedSlot;
                  }

                  inventory.setSelectedSlot(selectBestToolIndex);
               }
            }
         }
      }
   }

   public AutoTool() {
      super("AutoTool", IconsPngType.MISC);
      this.selectedSlot = -1;
      this.addSettings(new ConfigSetting[]{this.booleanBase});
   }

   private void updateSelectedSlot() {
      if (!this.booleanBase.isEnabled()) {
         this.selectedSlot = -1;
      } else if (this.selectedSlot >= 0 && mc.player != null) {
         if (this.selectedSlot >= 0 && this.selectedSlot < Inventory.getSelectionSize()) {
            mc.player.getInventory().setSelectedSlot(this.selectedSlot);
         }

         this.selectedSlot = -1;
      }
   }

   private BlockPos getBlockPos() {
      if (!mc.options.keyAttack.isDown()) {
         return null;
      } else if (mc.hitResult instanceof BlockHitResult blockHitResult) {
         return blockHitResult.getType() != Type.BLOCK ? null : blockHitResult.getBlockPos();
      } else {
         return null;
      }
   }

   @Override
   protected void onDisable() {
      this.updateSelectedSlot();
   }
}

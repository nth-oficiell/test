package com.matrix.client.categories.combat;

import com.matrix.client.entity.ClientThreadUtils;
import org.lwjgl.glfw.GLFW;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult.Type;

public class ObsidianOptimizer extends Module {
   private int lastSelectedSlot = -1;

   public static void syncSelectedSlot(int selectedSlot) {
      if (selectedSlot >= 0 && selectedSlot <= 8) {
         if (ModuleRegistry.getModule(ObsidianOptimizer.class) instanceof ObsidianOptimizer obsidianOptimizer) {
            obsidianOptimizer.lastSelectedSlot = selectedSlot;
         }
      }
   }

   public ObsidianOptimizer() {
      super("Obsidian Optimizer", IconsPngType.COMBAT);
   }

   @Override
   public void onReset() {
      if (mc.player != null && mc.gameMode != null && mc.level != null) {
         if (mc.screen == null) {
            int selectedSlot = mc.player.getInventory().getSelectedSlot();
            int lastSelectedSlot2 = this.lastSelectedSlot;
            this.lastSelectedSlot = selectedSlot;
            if (!ClientThreadUtils.isFlag() && !ClientThreadUtils.isFlag6()) {
               if (selectedSlot != lastSelectedSlot2) {
                  if (mc.player.getInventory().getItem(selectedSlot).is(Items.OBSIDIAN)) {
                     if (GLFW.glfwGetMouseButton(mc.getWindow().handle(), 1) != 1) {
                        if (mc.hitResult instanceof BlockHitResult blockHitResult
                           && blockHitResult.getType() == Type.BLOCK
                           && mc.gameMode.useItemOn(mc.player, InteractionHand.MAIN_HAND, blockHitResult).consumesAction()) {
                           mc.player.swing(InteractionHand.MAIN_HAND);
                        }
                     }
                  }
               }
            }
         }
      }
   }

   @Override
   public void onEnable() {
      this.lastSelectedSlot = mc.player != null ? mc.player.getInventory().getSelectedSlot() : -1;
   }
}

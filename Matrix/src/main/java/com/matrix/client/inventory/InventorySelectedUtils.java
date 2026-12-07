package com.matrix.client.inventory;

import com.matrix.client.mixins.AccessorClientPlayerInteractionManager;
import net.minecraft.client.Minecraft;
import com.matrix.client.categories.combat.ObsidianOptimizer;

public final class InventorySelectedUtils {
   public static void handleSelectedSlot(int selectedSlot) {
      Minecraft instance = Minecraft.getInstance();
      if (instance.player != null && instance.gameMode != null && selectedSlot >= 0 && selectedSlot <= 8) {
         if (instance.player.getInventory().getSelectedSlot() != selectedSlot) {
            instance.player.getInventory().setSelectedSlot(selectedSlot);
            ObsidianOptimizer.syncSelectedSlot(selectedSlot);
            ((AccessorClientPlayerInteractionManager)instance.gameMode).matrixSyncSelectedSlot();
         }
      }
   }

   private InventorySelectedUtils() {
   }
}

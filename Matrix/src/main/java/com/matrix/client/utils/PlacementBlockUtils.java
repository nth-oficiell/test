package com.matrix.client.utils;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class PlacementBlockUtils {
   public static BlockState getPlacementState(Player playerEntity, InteractionHand hand, ItemStack itemStack, BlockHitResult blockHitResult, Block block) {
      if (playerEntity == null || itemStack == null || blockHitResult == null || block == null) {
         return null;
      } else if (!(itemStack.getItem() instanceof BlockItem)) {
         return null;
      } else {
         BlockPlaceContext itemPlacementContext = new BlockPlaceContext(playerEntity, hand, itemStack, blockHitResult);
         return block.getStateForPlacement(itemPlacementContext);
      }
   }

   public static BlockState getPlacementState(Player playerEntity, InteractionHand hand, ItemStack itemStack, BlockHitResult blockHitResult) {
      if (playerEntity != null && itemStack != null && blockHitResult != null) {
         if (itemStack.getItem() instanceof BlockItem blockItem) {
            BlockPlaceContext itemPlacementContext = new BlockPlaceContext(playerEntity, hand, itemStack, blockHitResult);
            Block block = blockItem.getBlock();
            return block.getStateForPlacement(itemPlacementContext);
         } else {
            return null;
         }
      } else {
         return null;
      }
   }

   private PlacementBlockUtils() {
   }
}

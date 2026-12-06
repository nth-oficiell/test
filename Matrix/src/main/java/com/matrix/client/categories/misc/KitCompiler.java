package com.matrix.client.categories.misc;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.utils.HotbarSlotUtils;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import net.minecraft.client.gui.screen.ingame.InventoryScreen;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.BlockItem;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.registry.Registries;
import net.minecraft.screen.slot.SlotActionType;

/**
 * Rearranges your inventory into a fixed fighting layout while the player inventory is open:
 * sword, pickaxe, blocks, gaps, totem, pearls, water bucket on known hotbar slots. It never
 * touches armour or the offhand and only swaps from the main inventory (slots 9..35).
 */
public class KitCompiler extends Module {
   private static final int[] TARGETS = new int[]{0, 1, 2, 4, 5, 7, 8};
   private final BooleanSetting auto = new BooleanSetting("Auto", "Sort once every time the inventory opens", false);
   private final IntegerSetting maxClicks = new IntegerSetting("Max Clicks", "Give up after this many swaps", 24, 1, 64, 1);
   private final ButtonBase sortNow = new ButtonBase("Sort Now", "Sort at the next inventory open", "Sort", () -> this.armed = true);
   private boolean armed;
   private boolean autoDone;
   private int clicks;
   private int delay;
   private Object world;

   public KitCompiler() {
      super("Kit Compiler", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.auto, this.maxClicks, this.sortNow});
   }

   @Override
   protected void onDisable() {
      this.armed = false;
      this.autoDone = false;
      this.clicks = 0;
      this.delay = 0;
   }

   @Override
   protected void onReset() {
      ClientPlayerEntity player = mc.player;
      if (player == null || mc.interactionManager == null || mc.world == null) {
         return;
      }

      if (this.world != mc.world) {
         this.world = mc.world;
         this.clicks = 0;
         this.armed = false;
      }

      if (!(mc.currentScreen instanceof InventoryScreen)) {
         this.autoDone = false;
         this.clicks = 0;
         this.delay = 0;
         return;
      }

      if (!this.armed && this.auto.isEnabled() && !this.autoDone) {
         this.armed = true;
         this.autoDone = true;
      }

      if (!this.armed || player.currentScreenHandler != player.playerScreenHandler) {
         return;
      }

      if (!player.playerScreenHandler.getCursorStack().isEmpty() || player.isUsingItem()) {
         return;
      }

      if (this.delay > 0) {
         this.delay--;
         return;
      }

      if (this.clicks >= this.maxClicks.getValue()) {
         this.armed = false;
         return;
      }

      int[] plan = this.plan(player);
      if (plan == null) {
         this.armed = false;
         return;
      }

      int target = plan[0];
      int source = plan[1];
      mc.interactionManager
         .clickSlot(player.playerScreenHandler.syncId, HotbarSlotUtils.toScreenSlot(source), target, SlotActionType.SWAP, player);
      this.clicks++;
      this.delay = 2;
   }

   /** @return {hotbar index to fill, inventory index to take} or null when the layout is done. */
   private int[] plan(ClientPlayerEntity player) {
      PlayerInventory inventory = player.getInventory();

      for (int target : TARGETS) {
         ItemStack current = inventory.getStack(target);
         int currentScore = this.score(target, current);
         int bestSource = -1;
         int bestScore = currentScore;

         for (int source = 9; source <= 35; source++) {
            ItemStack candidate = inventory.getStack(source);
            if (candidate.isEmpty()) {
               continue;
            }

            int score = this.score(target, candidate);
            if (score > bestScore) {
               bestScore = score;
               bestSource = source;
            }
         }

         if (bestSource != -1) {
            return new int[]{target, bestSource};
         }
      }

      return null;
   }

   private int score(int target, ItemStack stack) {
      if (stack.isEmpty()) {
         return 0;
      }

      String path = Registries.ITEM.getId(stack.getItem()).getPath();
      return switch (target) {
         case 0 -> weaponScore(stack, path);
         case 1 -> path.endsWith("_pickaxe") ? 20 + (stack.hasEnchantments() ? 6 : 0) : 0;
         case 2 -> stack.getItem() instanceof BlockItem ? (stack.isOf(Items.OBSIDIAN) ? 30 : 10) : 0;
         case 4 -> stack.isOf(Items.ENCHANTED_GOLDEN_APPLE) ? 50 : 0;
         case 5 -> stack.isOf(Items.TOTEM_OF_UNDYING) ? 50 : 0;
         case 7 -> stack.isOf(Items.ENDER_PEARL) ? 50 : 0;
         case 8 -> stack.isOf(Items.WATER_BUCKET) ? 50 : 0;
         default -> 0;
      };
   }

   private static int weaponScore(ItemStack stack, String path) {
      int base;
      if (path.endsWith("_sword")) {
         base = materialScore(path) + 20;
      } else if (path.endsWith("_axe")) {
         base = materialScore(path);
      } else {
         return 0;
      }

      return base + (stack.hasEnchantments() ? 8 : 0);
   }

   private static int materialScore(String path) {
      if (path.startsWith("netherite_")) {
         return 40;
      } else if (path.startsWith("diamond_")) {
         return 30;
      } else if (path.startsWith("iron_")) {
         return 20;
      } else if (path.startsWith("golden_")) {
         return 15;
      } else if (path.startsWith("stone_")) {
         return 10;
      } else {
         return 5;
      }
   }
}

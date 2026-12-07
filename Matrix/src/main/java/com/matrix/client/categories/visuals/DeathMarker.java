package com.matrix.client.categories.visuals;

import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.utils.IconsPngType;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class DeathMarker extends Module {
   private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
   private final BooleanSetting soundSetting;
   private final BooleanSetting lootSetting;
   private boolean wasDead;

   public DeathMarker() {
      super("DeathMarker", IconsPngType.VISUAL);
      this.soundSetting = new BooleanSetting("Ping", "Play a sound when a death marker is placed", true);
      this.lootSetting = new BooleanSetting("Loot Estimate", "Add the estimated value of what you dropped", true);
      this.addSettings(new ConfigSetting[]{this.soundSetting, this.lootSetting});
   }

   @Override
   protected void onEnable() {
      this.wasDead = mc.player != null && mc.player.isDeadOrDying();
   }

   @Override
   protected void onReset() {
      boolean dead = mc.player != null && mc.player.isDeadOrDying();
      if (dead && !this.wasDead) {
         Vec3 entityPos = mc.player.position();
         String deathText = "Death " + LocalTime.now().format(TIME_FORMAT);
         Waypoints waypoints = (Waypoints)ModuleRegistry.getModule(Waypoints.class);
         int[] loot = this.lootSetting.isEnabled() ? this.loot() : new int[]{0, 0};
         String label = loot[1] > 0 ? deathText + " · " + compact(loot[1]) : deathText;
         if (waypoints != null && waypoints.addExternalWaypoint(label, entityPos.x, entityPos.y, entityPos.z, 15737031)) {
            String detail = loot[0] == 0 ? "" : String.format(" · %d items · ~%s", loot[0], compact(loot[1]));
            DisabledEnabled.getInstance()
               .handleDisabledEnabled(
                  "Death Marker",
                  String.format("%s  %.0f %.0f %.0f%s", deathText, entityPos.x, entityPos.y, entityPos.z, detail),
                  false
               );
            if (this.soundSetting.isEnabled()) {
               mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.6F));
            }
         }
      }

      this.wasDead = dead;
   }

   private int[] loot() {
      if (mc.player == null) {
         return new int[]{0, 0};
      }

      Inventory inventory = mc.player.getInventory();
      int items = 0;
      int value = 0;

      for (int i = 0; i < inventory.getContainerSize(); i++) {
         ItemStack stack = inventory.getItem(i);
         if (stack.isEmpty()) {
            continue;
         }

         items += stack.getCount();
         value += valueOf(stack) * stack.getCount();
      }

      return new int[]{items, value};
   }

   private static int valueOf(ItemStack stack) {
      Item item = stack.getItem();
      if (item == Items.TOTEM_OF_UNDYING) {
         return 300;
      } else if (item == Items.ENCHANTED_GOLDEN_APPLE) {
         return 150;
      } else if (item == Items.ELYTRA) {
         return 400;
      } else if (item == Items.NETHERITE_INGOT) {
         return 100;
      } else if (item == Items.NETHERITE_SWORD
         || item == Items.NETHERITE_AXE
         || item == Items.NETHERITE_PICKAXE
         || item == Items.NETHERITE_CHESTPLATE
         || item == Items.NETHERITE_HELMET
         || item == Items.NETHERITE_LEGGINGS
         || item == Items.NETHERITE_BOOTS) {
         return 350;
      } else if (item == Items.DIAMOND_SWORD
         || item == Items.DIAMOND_AXE
         || item == Items.DIAMOND_PICKAXE
         || item == Items.DIAMOND_CHESTPLATE
         || item == Items.DIAMOND_HELMET
         || item == Items.DIAMOND_LEGGINGS
         || item == Items.DIAMOND_BOOTS) {
         return 90;
      } else if (item == Items.DIAMOND) {
         return 25;
      } else if (item == Items.END_CRYSTAL) {
         return 20;
      } else if (item == Items.ENDER_PEARL) {
         return 15;
      } else if (item == Items.GOLDEN_APPLE) {
         return 30;
      } else if (item == Items.OBSIDIAN) {
         return 2;
      } else {
         return stack.isEnchanted() ? 25 : 1;
      }
   }

   private static String compact(int value) {
      return value >= 1000 ? String.format("%.1fk", value / 1000.0) : Integer.toString(value);
   }
}

package com.matrix.client.inventory;

import com.matrix.client.config.ModulePresetList;
import com.matrix.client.config.ModulePresetList.Preset;
import com.matrix.client.gui.CrafterPresets;
import com.matrix.client.categories.bots.AutoBuilder;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.DisabledMaskData;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.CrafterMenu;

public final class CrafterToggledUtils {
   private static AutoBuilder getAutoBuilder() {
      try {
         return (AutoBuilder)ModuleRegistry.getModule(AutoBuilder.class);
      } catch (Throwable e) {
         return null;
      }
   }

   public static ModulePresetList getPresetsJson() {
      AutoBuilder autoBuilder = getAutoBuilder();
      return autoBuilder == null ? null : autoBuilder.getCrafterPresets();
   }

   public static int getEnabledSlot(CrafterMenu crafterScreenHandler, int enabledSlotValue) {
      int enabledSlot = 0;

      for (int getValuesItem : DisabledMaskData.getValues(getDisabledSlot(crafterScreenHandler), enabledSlotValue)) {
         boolean enabledSlotFlag = !DisabledMaskData.canFlag(enabledSlotValue, getValuesItem);
         AutoBuilder.handleInteractionChanged(crafterScreenHandler, getValuesItem, enabledSlotFlag);
         crafterScreenHandler.setSlotState(getValuesItem, enabledSlotFlag);
         enabledSlot++;
      }

      return enabledSlot;
   }

   public static void handleToggledCrafter(CrafterMenu crafterScreenHandler) {
      ModulePresetList presetsJson = getPresetsJson();
      if (presetsJson != null) {
         Preset presets = presetsJson.getSelectedPreset();
         Minecraft instance = Minecraft.getInstance();
         if (presets == null) {
            instance.setScreen(new CrafterPresets(instance.screen, presetsJson, null));
         } else {
            int enabledSlot = getEnabledSlot(crafterScreenHandler, presets.mask());
            if (instance.player != null) {
               instance.player
                  .displayClientMessage(
                     Component.literal(
                        "\u00a7b[CrafterPresets]\u00a7r loaded '"
                           + presets.name()
                           + "' "
                           + DisabledMaskData.formatText(presets.mask())
                           + " ("
                           + enabledSlot
                           + " slot"
                           + (enabledSlot == 1 ? "" : "s")
                           + " toggled)"
                     ),
                     true
                  );
            }
         }
      }
   }

   public static boolean isFlag() {
      return getPresetsJson() != null;
   }

   public static void handleScreenInstance(CrafterMenu crafterScreenHandler) {
      ModulePresetList presetsJson = getPresetsJson();
      if (presetsJson != null) {
         Minecraft instance = Minecraft.getInstance();
         instance.setScreen(new CrafterPresets(instance.screen, presetsJson, getDisabledSlot(crafterScreenHandler)));
      }
   }

   public static int getDisabledSlot(CrafterMenu crafterScreenHandler) {
      int disabledSlot = 0;

      for (int i = 0; i < 9; i++) {
         if (crafterScreenHandler.isSlotDisabled(i)) {
            disabledSlot |= 1 << i;
         }
      }

      return disabledSlot;
   }

   private CrafterToggledUtils() {
   }
}

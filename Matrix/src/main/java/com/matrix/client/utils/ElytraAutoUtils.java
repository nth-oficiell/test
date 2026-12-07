package com.matrix.client.utils;

import com.matrix.client.mixins.AccessorKeyBinding;
import net.minecraft.client.KeyMapping;

public final class ElytraAutoUtils {
   private ElytraAutoUtils() {
   }

   public static void handleRawPressed(KeyMapping keyBinding, boolean rawPressedFlag) {
      if (keyBinding != null) {
         ((AccessorKeyBinding)keyBinding).setPressedRaw(rawPressedFlag);
      }
   }
}

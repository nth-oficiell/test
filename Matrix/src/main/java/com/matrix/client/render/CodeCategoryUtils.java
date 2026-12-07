package com.matrix.client.render;

import com.matrix.client.mixins.AccessorKeyBinding;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import com.mojang.blaze3d.platform.Window;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

public final class CodeCategoryUtils {
   private CodeCategoryUtils() {
   }

   public static boolean canCategoryCode(KeyMapping keyBinding, int categoryCodeValue) {
      Key boundKey = getBoundKey(keyBinding);
      return boundKey != null && boundKey.getType() == Type.KEYSYM && boundKey.getValue() == categoryCodeValue;
   }

   public static boolean canCategoryCodeForKeyBindingInt(KeyMapping keyBinding, int categoryCodeValue) {
      Key boundKey = getBoundKey(keyBinding);
      return boundKey != null && boundKey.getType() == Type.MOUSE && boundKey.getValue() == categoryCodeValue;
   }

   public static boolean isKeyPressed(KeyMapping keyBinding) {
      Key boundKey = getBoundKey(keyBinding);
      if (boundKey == null) {
         return false;
      } else {
         Window window = Minecraft.getInstance().getWindow();
         if (window == null) {
            return false;
         } else if (boundKey.getType() == Type.MOUSE) {
            return GLFW.glfwGetMouseButton(window.handle(), boundKey.getValue()) == 1;
         } else {
            return boundKey.getType() == Type.KEYSYM ? InputConstants.isKeyDown(window, boundKey.getValue()) : false;
         }
      }
   }

   private static Key getBoundKey(KeyMapping keyBinding) {
      if (keyBinding == null) {
         return null;
      } else {
         Key boundKey = ((AccessorKeyBinding)keyBinding).getBoundKey();
         return boundKey != null && boundKey.getValue() >= 0 ? boundKey : null;
      }
   }
}

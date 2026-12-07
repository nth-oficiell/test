package com.matrix.client.utils;

import com.matrix.client.mixins.AccessorKeyBinding;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Map.Entry;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.ToggleKeyMapping;
import org.lwjgl.glfw.GLFW;

public final class WindowCode {
   private final Map<KeyMapping, Boolean> restoreCloseBooleanMap;
   private final Map<KeyMapping, Boolean> windowCodeBooleanMap = new LinkedHashMap<>();

   public double getAmount(KeyMapping keyBinding, KeyMapping keyBinding2) {
      return (this.canFlag(keyBinding) ? 1.0 : 0.0) - (this.canFlag(keyBinding2) ? 1.0 : 0.0);
   }

   public WindowCode() {
      this.restoreCloseBooleanMap = new LinkedHashMap<>();
   }

   public void update() {
      this.windowCodeBooleanMap.clear();
   }

   public void updateWindowCodeBooleanMap() {
      this.windowCodeBooleanMap.clear();
      this.update3();
   }

   public void updateRestoreClose() {
      for (Entry entry : this.restoreCloseBooleanMap.entrySet()) {
         KeyMapping keyBinding = (KeyMapping)entry.getKey();
         if (isValue(keyBinding)) {
            if (keyBinding instanceof ToggleKeyMapping stickyKeyBinding) {
               stickyKeyBinding.shouldRestoreStateOnScreenClosed();
            }

            ElytraAutoUtils.handleRawPressed(keyBinding, (Boolean)entry.getValue());
         }
      }

      this.windowCodeBooleanMap.clear();
      this.restoreCloseBooleanMap.clear();
   }

   private static boolean isValue(KeyMapping keyBinding) {
      Minecraft instance = Minecraft.getInstance();
      if (instance == null || instance.options == null) {
         return false;
      } else if (keyBinding == instance.options.keyShift) {
         return instance.options.toggleCrouch().get();
      } else {
         return keyBinding == instance.options.keySprint ? instance.options.toggleSprint().get() : false;
      }
   }

   private static boolean isKeyPressed(KeyMapping keyBinding) {
      Minecraft instance = Minecraft.getInstance();
      if (instance != null && instance.getWindow() != null && instance.isWindowActive()) {
         Key boundKey = ((AccessorKeyBinding)keyBinding).getBoundKey();
         if (boundKey != null && boundKey.getValue() >= 0) {
            if (boundKey.getType() == Type.KEYSYM) {
               return InputConstants.isKeyDown(instance.getWindow(), boundKey.getValue());
            } else {
               return boundKey.getType() == Type.MOUSE ? GLFW.glfwGetMouseButton(instance.getWindow().handle(), boundKey.getValue()) == 1 : false;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private static boolean isPressedRaw(KeyMapping keyBinding) {
      return ((AccessorKeyBinding)keyBinding).getPressedRaw();
   }

   public void handle(KeyMapping keyBinding, boolean windowCodeFlag) {
      if (keyBinding != null) {
         this.windowCodeBooleanMap.put(keyBinding, windowCodeFlag);
      }
   }

   public void update3() {
      for (Entry entry : this.windowCodeBooleanMap.entrySet()) {
         KeyMapping keyBinding = (KeyMapping)entry.getKey();
         if (!this.restoreCloseBooleanMap.containsKey(keyBinding)) {
            this.restoreCloseBooleanMap.put(keyBinding, isPressedRaw(keyBinding));
         }

         ElytraAutoUtils.handleRawPressed(keyBinding, (Boolean)entry.getValue());
      }

      Iterator iterator = this.restoreCloseBooleanMap.entrySet().iterator();

      while (iterator.hasNext()) {
         Entry next2 = (Entry)iterator.next();
         if (!this.windowCodeBooleanMap.containsKey(next2.getKey())) {
            ElytraAutoUtils.handleRawPressed(
               (KeyMapping)next2.getKey(), isValue((KeyMapping)next2.getKey()) ? (Boolean)next2.getValue() : isKeyPressed((KeyMapping)next2.getKey())
            );
            iterator.remove();
         }
      }

      this.windowCodeBooleanMap.clear();
   }

   public boolean canFlag(KeyMapping keyBinding) {
      if (keyBinding == null) {
         return false;
      } else if (isValue(keyBinding)) {
         Boolean boolean2 = this.restoreCloseBooleanMap.get(keyBinding);
         return boolean2 != null ? boolean2 : isPressedRaw(keyBinding);
      } else {
         return isKeyPressed(keyBinding);
      }
   }

   public boolean isFlag() {
      return !this.restoreCloseBooleanMap.isEmpty();
   }
}

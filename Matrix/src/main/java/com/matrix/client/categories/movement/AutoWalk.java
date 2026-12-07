package com.matrix.client.categories.movement;

import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;
public class AutoWalk extends Module {
   @Override
   protected void onDisable() {
      if (mc.player != null) {
         mc.options.keyUp.setDown(false);
      }
   }

   @Override
   protected void onReset() {
      if (mc.player != null) {
         mc.options.keyUp.setDown(true);
      }
   }

   public AutoWalk() {
      super("Auto Walk", IconsPngType.MOVEMENT);
   }
}

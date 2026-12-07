package com.matrix.client.mixins;

import com.matrix.client.gui.ScreenSoundsUtils;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.render.ClampMatrixUtils;
import com.matrix.client.render.MatrixRoundedUtils;
import com.matrix.client.categories.visuals.ShowHUD;
import ai.auth.ModuleRegistry;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** 26.1.2 port: the HUD entry point is Gui.extractRenderState. */
@Mixin({Gui.class})
public class MixinInGameHud {
   @Inject(
      at = {@At("HEAD")},
      method = {"extractRenderState"},
      cancellable = true,
      require = 0
   )
   private void matrix$renderHud(GuiGraphicsExtractor context, DeltaTracker ticks, CallbackInfo callbackInfo) {
      ShowHUD.updateTotemsHotbar();
      if (ScreenSoundsUtils.isScreenGuiApiOpen()) {
         ClampMatrixUtils.renderFlag(context, ticks.getGameTimeDeltaPartialTick(false));
         callbackInfo.cancel();
      } else if (ScreenSoundsUtils.isNoScreenOpen()) {
         TickProgress event = new TickProgress(context, ticks.getGameTimeDeltaPartialTick(false));
         MatrixRoundedUtils.update();

         try {
            ModuleRegistry.dispatchRender2D(event);
         } finally {
            MatrixRoundedUtils.updateBufferCloseCount();
         }
      }
   }
}

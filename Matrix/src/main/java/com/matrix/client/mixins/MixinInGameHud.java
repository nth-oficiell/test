package com.matrix.client.mixins;

import com.matrix.client.gui.ScreenSoundsUtils;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.render.ClampMatrixUtils;
import com.matrix.client.render.MatrixRoundedUtils;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.misc.CustomCrosshair;
import com.matrix.client.categories.movement.Freecam;
import com.matrix.client.utils.HotbarHud;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import com.matrix.client.categories.visuals.ShowHUD;
import ai.auth.Module;
import ai.auth.ModuleRegistry;

@Mixin({Gui.class})
public class MixinInGameHud {
   @Unique
   private boolean matrixTextLifted;

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1753(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRender(GuiGraphicsExtractor context, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      ShowHUD.updateTotemsHotbar();
      if (ScreenSoundsUtils.isScreenGuiApiOpen()) {
         ClampMatrixUtils.renderFlag(context, renderTickCounter.getGameTimeDeltaPartialTick(false));
         callbackInfo.cancel();
      } else if (ScreenSoundsUtils.isNoScreenOpen()) {
         TickProgress event = new TickProgress(context, renderTickCounter.getGameTimeDeltaPartialTick(false));
         MatrixRoundedUtils.update();

         try {
            ModuleRegistry.dispatchRender2D(event);
         } finally {
            MatrixRoundedUtils.updateBufferCloseCount();
         }
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_55802(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRenderChat(GuiGraphicsExtractor drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      if (ScreenSoundsUtils.isGuiClickApiOpen()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      cancellable = true,
      method = {"method_55803(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_70837(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_55800(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_55801(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_55804(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void onRenderServerHudLayer(GuiGraphicsExtractor drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      if (ScreenSoundsUtils.isGuiClickApiOpen()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1736(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRenderCrosshair(GuiGraphicsExtractor drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      if (Minecraft.getInstance().screen != null || CustomCrosshair.isFlag()) {
         callbackInfo.cancel();
      }
   }

   @ModifyExpressionValue(
      method = {"method_1736(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_5498;method_31034()Z"
      )}
   )
   private boolean matrixFreecamCrosshair(boolean matrixFreecamFlag) {
      return matrixFreecamFlag || Freecam.isBaseInstance();
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1765(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"},
      cancellable = true
   )
   private void onRenderStatusEffectOverlay(GuiGraphicsExtractor drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      Module m = ModuleRegistry.getModule(ShowHUD.class);
      if (m != null && m.isEnabled()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1735(Lnet/minecraft/class_332;Lnet/minecraft/class_1297;)V"},
      cancellable = true
   )
   private void onRenderVignetteOverlay(GuiGraphicsExtractor drawContext, Entity entity, CallbackInfo callbackInfo) {
      Module m = ModuleRegistry.getModule(ShowHUD.class);
      if (m != null && m.isEnabled()) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      cancellable = true,
      require = 0,
      method = {"method_1759(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void matrixCustomHotbar(GuiGraphicsExtractor context, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      if (ShowHUD.isSpectatorHidden() && HotbarHud.canInstanceFlag(context, renderTickCounter)) {
         callbackInfo.cancel();
      }
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1760(Lnet/minecraft/class_332;)V"},
      cancellable = true,
      require = 0
   )
   private void matrixHideStatusBars(GuiGraphicsExtractor drawContext, CallbackInfo callbackInfo) {
      if (ShowHUD.isKeybindsLevel()) {
         callbackInfo.cancel();
      }
   }

   @ModifyExpressionValue(
      method = {"method_55805(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V", "method_70842()Lnet/minecraft/class_329$class_11220;"},
      require = 0,
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_636;method_2913()Z"
      )}
   )
   private boolean matrixHideExperienceBar(boolean matrixHideFlag) {
      return matrixHideFlag && !ShowHUD.isKeybindsLevel();
   }

   @Inject(
      at = {@At("HEAD")},
      method = {"method_1749(Lnet/minecraft/class_332;)V"},
      require = 0
   )
   private void matrixLiftHeldItemTooltip(GuiGraphicsExtractor drawContext, CallbackInfo callbackInfo) {
      this.matrixLiftText(drawContext);
   }

   @Inject(
      at = {@At("RETURN")},
      method = {"method_1749(Lnet/minecraft/class_332;)V"},
      require = 0
   )
   private void matrixDropHeldItemTooltip(GuiGraphicsExtractor drawContext, CallbackInfo callbackInfo) {
      this.matrixDropText(drawContext);
   }

   @Inject(
      at = {@At("HEAD")},
      require = 0,
      method = {"method_55800(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void matrixLiftOverlayMessage(GuiGraphicsExtractor drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      if (!ScreenSoundsUtils.isGuiClickApiOpen()) {
         this.matrixLiftText(drawContext);
      }
   }

   @Inject(
      at = {@At("RETURN")},
      require = 0,
      method = {"method_55800(Lnet/minecraft/class_332;Lnet/minecraft/class_9779;)V"}
   )
   private void matrixDropOverlayMessage(GuiGraphicsExtractor drawContext, DeltaTracker renderTickCounter, CallbackInfo callbackInfo) {
      this.matrixDropText(drawContext);
   }

   @Unique
   private void matrixLiftText(GuiGraphicsExtractor drawContext) {
      Minecraft mc = Minecraft.getInstance();
      float lift = ShowHUD.getMax(mc.gameMode != null && mc.gameMode.canHurtPlayer());
      if (!(lift <= 0.0F)) {
         drawContext.pose().pushMatrix();
         drawContext.pose().translate(0.0F, -lift);
         this.matrixTextLifted = true;
      }
   }

   @Unique
   private void matrixDropText(GuiGraphicsExtractor drawContext) {
      if (this.matrixTextLifted) {
         this.matrixTextLifted = false;
         drawContext.pose().popMatrix();
      }
   }
}

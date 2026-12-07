package com.matrix.client.mixins;

import com.matrix.client.render.ClampMatrixUtils;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.CustomFlame;
import com.matrix.client.categories.visuals.NoFlame;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.MinimalSharpUtils;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.ScreenEffectRenderer;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

@Mixin({ScreenEffectRenderer.class})
public class MixinInGameOverlayRenderer {
   @Inject(
      method = {"method_23070(Lnet/minecraft/class_4587;Lnet/minecraft/class_4597;Lnet/minecraft/class_1058;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private static void onRenderFireOverlay(PoseStack matrixStack, MultiBufferSource vertexConsumerProvider, TextureAtlasSprite sprite, CallbackInfo callbackInfo) {
      NoFlame noFlame = (NoFlame)ModuleRegistry.getModule(NoFlame.class);
      CustomFlame customFlame = (CustomFlame)ModuleRegistry.getModule(CustomFlame.class);
      boolean firstPerson = true;
      Minecraft client = Minecraft.getInstance();
      if (client != null && client.options != null && client.options.getCameraType() != null) {
         firstPerson = client.options.getCameraType().isFirstPerson();
      }

      boolean cancel = MinimalSharpUtils.canFlag(
         customFlame != null && customFlame.isEnabled(), customFlame != null && customFlame.isBase(), firstPerson, noFlame != null && noFlame.isEnabled()
      );
      if (cancel) {
         callbackInfo.cancel();
      }
   }

   @ModifyExpressionValue(
      method = {"method_23067(ZFLnet/minecraft/class_11659;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_5498;method_31034()Z"
      )}
   )
   private boolean matrix$gui3dOverlays(boolean matrixgui3dOverlaysFlag) {
      return matrixgui3dOverlaysFlag && !ClampMatrixUtils.isFrameCamera();
   }
}

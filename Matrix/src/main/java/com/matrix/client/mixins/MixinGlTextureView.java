package com.matrix.client.mixins;

import com.matrix.client.render.MatrixRoundedUtils;
import com.mojang.blaze3d.opengl.GlTextureView;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin({GlTextureView.class})
public class MixinGlTextureView {
   @Inject(
      require = 0,
      at = {@At("HEAD")},
      method = {"close()V"}
   )
   private void matrix$flushBeforeClose(CallbackInfo callbackInfo) {
      MatrixRoundedUtils.updateRenderThread();
   }
}

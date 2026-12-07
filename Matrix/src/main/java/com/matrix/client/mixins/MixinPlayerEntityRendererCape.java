package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.utils.MatrixSubmitUtils;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.Avatar;

@Mixin({AvatarRenderer.class})
public class MixinPlayerEntityRendererCape {
   @Inject(
      method = {"method_62604(Lnet/minecraft/class_11890;Lnet/minecraft/class_10055;F)V"},
      at = {@At("TAIL")}
   )
   private void matrix$captureCape3d(Avatar playerLikeEntity, AvatarRenderState playerEntityRenderState, float matrixcaptureCape3dValue, CallbackInfo callbackInfo) {
      MatrixSubmitUtils.handleCaptureCape(playerLikeEntity, playerEntityRenderState, matrixcaptureCape3dValue);
   }
}

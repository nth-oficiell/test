package com.matrix.client.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.matrix.client.utils.RenderMatrixUtilsWarm;
import com.mojang.blaze3d.vertex.PoseStack;

@Mixin({LivingEntityRenderer.class})
public class MixinLivingEntityRendererBrainrot {
   @WrapOperation(
      method = {"method_4054(Lnet/minecraft/class_10042;Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_12075;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11659;method_73490(Lnet/minecraft/class_3879;Ljava/lang/Object;Lnet/minecraft/class_4587;Lnet/minecraft/class_1921;IIILnet/minecraft/class_1058;ILnet/minecraft/class_11683$class_11792;)V"
      )}
   )
   private void matrix$brainrotBody(
      SubmitNodeCollector orderedRenderCommandQueue,
      Model<?> model,
      Object obj,
      PoseStack matrixStack,
      RenderType renderLayer,
      int matrixbrainrotBodyValue,
      int matrixbrainrotBodyValue2,
      int matrixbrainrotBodyValue3,
      TextureAtlasSprite sprite,
      int vectorOutlineValue,
      CrumblingOverlay crumblingOverlayCommand,
      Operation<Void> operation
   ) {
      if (!(obj instanceof AvatarRenderState s && RenderMatrixUtilsWarm.canCustomSubmit(orderedRenderCommandQueue, s, matrixStack, renderLayer, matrixbrainrotBodyValue, matrixbrainrotBodyValue2, matrixbrainrotBodyValue3, vectorOutlineValue))) {
         operation.call(new Object[]{orderedRenderCommandQueue, model, obj, matrixStack, renderLayer, matrixbrainrotBodyValue, matrixbrainrotBodyValue2, matrixbrainrotBodyValue3, sprite, vectorOutlineValue, crumblingOverlayCommand});
      }
   }
}

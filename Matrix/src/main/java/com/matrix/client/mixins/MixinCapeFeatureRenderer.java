package com.matrix.client.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.layers.CapeLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.resources.model.EquipmentClientInfo.LayerType;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import com.matrix.client.utils.MatrixSubmitUtils;
import com.mojang.blaze3d.vertex.PoseStack;

@Mixin({CapeLayer.class})
public abstract class MixinCapeFeatureRenderer {
   @Shadow
   private boolean hasLayer(ItemStack itemStack, LayerType layerType) {
      throw new AssertionError();
   }

   @WrapOperation(
      method = {"method_4177(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;ILnet/minecraft/class_10055;FF)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11659;method_73489(Lnet/minecraft/class_3879;Ljava/lang/Object;Lnet/minecraft/class_4587;Lnet/minecraft/class_1921;IIILnet/minecraft/class_11683$class_11792;)V"
      )}
   )
   private void matrix$submitCape3d(
      SubmitNodeCollector orderedRenderCommandQueue,
      Model<?> model,
      Object obj,
      PoseStack matrixStack,
      RenderType renderLayer,
      int matrixsubmitCape3dValue,
      int matrixsubmitCape3dValue2,
      int matrixsubmitCape3dValue3,
      CrumblingOverlay crumblingOverlayCommand,
      Operation<Void> operation
   ) {
      if (!(
         obj instanceof AvatarRenderState s
            && MatrixSubmitUtils.canFlag(s)
            && MatrixSubmitUtils.canSubmitCustom(
               orderedRenderCommandQueue, model, s, matrixStack, renderLayer, matrixsubmitCape3dValue, matrixsubmitCape3dValue2, matrixsubmitCape3dValue3, this.hasLayer(s.chestEquipment, LayerType.HUMANOID)
            )
      )) {
         operation.call(new Object[]{orderedRenderCommandQueue, model, obj, matrixStack, renderLayer, matrixsubmitCape3dValue, matrixsubmitCape3dValue2, matrixsubmitCape3dValue3, crumblingOverlayCommand});
      }
   }
}

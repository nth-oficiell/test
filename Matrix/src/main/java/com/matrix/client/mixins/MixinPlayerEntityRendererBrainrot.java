package com.matrix.client.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.utils.RenderMatrixUtilsWarm;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.entity.Avatar;

@Mixin({AvatarRenderer.class})
public class MixinPlayerEntityRendererBrainrot {
   @Inject(
      method = {"method_62604(Lnet/minecraft/class_11890;Lnet/minecraft/class_10055;F)V"},
      at = {@At("TAIL")}
   )
   private void matrix$captureBrainrot(Avatar playerLikeEntity, AvatarRenderState playerEntityRenderState, float matrixcaptureBrainrotValue, CallbackInfo callbackInfo) {
      RenderMatrixUtilsWarm.handleProgressPose(playerLikeEntity, playerEntityRenderState);
   }

   @Inject(
      method = {"method_62606(Lnet/minecraft/class_10055;)Z"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$brainrotHidesFeatures(AvatarRenderState playerEntityRenderState, CallbackInfoReturnable<Boolean> callbackInfoReturnable) {
      if (RenderMatrixUtilsWarm.canInvisible(playerEntityRenderState)) {
         callbackInfoReturnable.setReturnValue(false);
      }
   }

   @WrapOperation(
      method = {"method_23205(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;ILnet/minecraft/class_2960;Lnet/minecraft/class_630;Z)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_11659;method_73491(Lnet/minecraft/class_630;Lnet/minecraft/class_4587;Lnet/minecraft/class_1921;IILnet/minecraft/class_1058;)V"
      )}
   )
   private void matrix$brainrotArm(
      SubmitNodeCollector orderedRenderCommandQueue, ModelPart modelPart, PoseStack matrixStack, RenderType renderLayer, int matrixbrainrotArmValue, int matrixbrainrotArmValue2, TextureAtlasSprite sprite, Operation<Void> operation
   ) {
      PlayerModel model = ((net.minecraft.client.model.player.PlayerModel) (Object) (((AvatarRenderer)((net.minecraft.client.renderer.entity.player.AvatarRenderer) (Object) (this))).getModel()));
      if (!RenderMatrixUtilsWarm.canPersonCustom(orderedRenderCommandQueue, modelPart, matrixStack, matrixbrainrotArmValue, modelPart == model.rightArm)) {
         operation.call(new Object[]{orderedRenderCommandQueue, modelPart, matrixStack, renderLayer, matrixbrainrotArmValue, matrixbrainrotArmValue2, sprite});
      }
   }
}

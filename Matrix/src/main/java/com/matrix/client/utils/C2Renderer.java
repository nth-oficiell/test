package com.matrix.client.utils;

import org.joml.Matrix4f;
import com.matrix.client.utils.C2Model;
import com.matrix.client.utils.KnifeFinishTextures;
import com.matrix.client.utils.C2Frame;
import com.matrix.client.utils.KnifeMesh;
import com.matrix.client.utils.KnifeFinish;
import com.matrix.client.utils.C2Animator;
import com.matrix.client.utils.C2Assets;
import com.matrix.client.utils.KnifeRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.ItemStack;
import com.matrix.client.utils.C2Butterfly;
import com.matrix.client.utils.C2Knife;
import com.matrix.client.utils.C2Surface;

public final class C2Renderer {
   private static Matrix4f[] invertMul;
   private static C2Model c2Model;

   private C2Renderer() {
   }

   private static boolean canCustomSubmit(
      C2Model c2Model, Matrix4f[] matrix4fs, PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, int customSubmitValue, KnifeFinishTextures.Skin skin2, boolean customSubmitFlag
   ) {
      int customSubmitSize = C2Frame.downBladeTexts.length;
      KnifeMesh[] knifeMeshes = new KnifeMesh[customSubmitSize];
      KnifeFinish.Skin[] skins = new KnifeFinish.Skin[customSubmitSize];

      for (int i = 0; i < customSubmitSize; i++) {
         knifeMeshes[i] = KnifeMesh.getTexturesKnife(C2Frame.downBladeTexts[i]);
         skins[i] = skin2.getSkins(i);
         if (knifeMeshes[i] == null || !knifeMeshes[i].canAmounts(skins[i]) || C2Frame.getBladeTexts(c2Model, i) < 0) {
            return false;
         }
      }

      Matrix4f[] matrixModel = getMatrixModel(c2Model);

      for (int j = 0; j < customSubmitSize; j++) {
         int bladeTexts = C2Frame.getBladeTexts(c2Model, j);
         if (matrixModel[j] != null && !(Math.abs(matrix4fs[bladeTexts].determinant3x3()) < 1.0E-10F)) {
            KnifeMesh knifeMesh = knifeMeshes[j];
            KnifeFinish.Skin skin3 = skins[j];
            matrixStack.pushPose();

            try {
               matrixStack.mulPose(new Matrix4f(matrix4fs[bladeTexts]).mul(matrixModel[j]));
               orderedRenderCommandQueue.submitCustomGeometry(
                  matrixStack, skin2.renderLayerMatrixrenderKnife, (lightx, entry) -> knifeMesh.handleAmountsLight(lightx, entry, customSubmitValue, OverlayTexture.NO_OVERLAY, skin3)
               );
               if (skin2.canLayerRender(j)) {
                  orderedRenderCommandQueue.order(1).submitCustomGeometry(matrixStack, skin2.renderLayer, (mesh, skin) -> knifeMesh.handleAmounts(mesh, skin, skin3));
               }

               if (customSubmitFlag) {
                  orderedRenderCommandQueue.submitCustomGeometry(matrixStack, RenderTypes.entityGlint(), (entry2, lightx) -> knifeMesh.handleAmountsLight(entry2, lightx, customSubmitValue, OverlayTexture.NO_OVERLAY));
               }
            } finally {
               matrixStack.popPose();
            }
         }
      }

      return true;
   }

   public static void handleModelPop(
      AbstractClientPlayer abstractClientPlayerEntity, PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, int modelPopValue, KnifeFinish.Finish finish, boolean modelPopFlag
   ) {
      float[] staticIdle = C2Animator.getStaticIdle();
      C2Assets.Loaded loaded = C2Animator.getLoaded();
      if (loaded != null && staticIdle != null) {
         C2Model model2 = loaded.model();
         Matrix4f[] bonesMesh = model2.getBonesMesh();
         model2.handlePivotParent(staticIdle, bonesMesh);
         matrixStack.pushPose();

         try {
            boolean modelPopFlag2 = abstractClientPlayerEntity.getMainArm() == HumanoidArm.LEFT;
            if (modelPopFlag2) {
               matrixStack.scale(-1.0F, 1.0F, 1.0F);
            }

            matrixStack.mulPose(model2.mulTranslationMatrix4f);
            KnifeFinishTextures.Skin skin = loaded.knife().isClassics() ? KnifeFinishTextures.getTimeRigs(KnifeRig.INSTANCE, finish) : null;
            if (skin == null || !canCustomSubmit(model2, bonesMesh, matrixStack, orderedRenderCommandQueue, modelPopValue, skin, modelPopFlag)) {
               RenderType noCull = getNoCull(loaded);
               orderedRenderCommandQueue.submitCustomGeometry(matrixStack, noCull, (entry2, entry) -> handlePeekDeterminant(model2, bonesMesh, entry2, entry, modelPopValue, -1, OverlayTexture.NO_OVERLAY));
               if (modelPopFlag) {
                  orderedRenderCommandQueue.submitCustomGeometry(
                     matrixStack,
                     RenderTypes.entityGlint(),
                     (lightx, model) -> handlePeekDeterminant(model2, bonesMesh, lightx, model, modelPopValue, -1, OverlayTexture.NO_OVERLAY)
                  );
               }
            }

            if (abstractClientPlayerEntity.isInvisible()) {
               return;
            }

            AvatarRenderer playerRenderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(abstractClientPlayerEntity);
            Identifier texturePath = abstractClientPlayerEntity.getSkin().body().texturePath();
            boolean modelPopFlag3 = abstractClientPlayerEntity.getSkin().model() == PlayerModelType.SLIM;

            for (int i = 0; i < model2.meshModelBones.length; i++) {
               int arm = model2.meshModelBones[i].arm();
               if (arm != 0 && !(Math.abs(bonesMesh[i].determinant3x3()) < 1.0E-10F) && (arm >= 0 || abstractClientPlayerEntity.getOffhandItem().isEmpty())) {
                  matrixStack.pushPose();

                  try {
                     matrixStack.mulPose(bonesMesh[i]);
                     float[] grip = model2.meshModelBones[i].grip();
                     if (grip != null && !loaded.knife().isClassics()) {
                        matrixStack.translate(grip[0] - arm * (modelPopFlag3 ? 5.5F : 6.0F) / 16.0F, grip[1], grip[2]);
                     }

                     matrixStack.mulPose(Axis.ZP.rotationDegrees(180.0F));
                     if (modelPopFlag2) {
                        matrixStack.scale(-1.0F, 1.0F, 1.0F);
                        arm = -arm;
                     }

                     if (arm > 0) {
                        playerRenderer.renderRightHand(matrixStack, orderedRenderCommandQueue, modelPopValue, texturePath, abstractClientPlayerEntity.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
                     } else {
                        playerRenderer.renderLeftHand(matrixStack, orderedRenderCommandQueue, modelPopValue, texturePath, abstractClientPlayerEntity.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));
                     }
                  } finally {
                     matrixStack.popPose();
                  }
               }
            }
         } finally {
            matrixStack.popPose();
         }
      }
   }

   public static void handle(AbstractClientPlayer abstractClientPlayerEntity, PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, int c2RendererValue) {
      handleModelPop(abstractClientPlayerEntity, matrixStack, orderedRenderCommandQueue, c2RendererValue, null, false);
   }

   public static boolean canRiptidePerspective(AbstractClientPlayer abstractClientPlayerEntity, InteractionHand hand, ItemStack itemStack) {
      Minecraft instance = Minecraft.getInstance();
      if (abstractClientPlayerEntity != null
         && abstractClientPlayerEntity == instance.player
         && instance.getCameraEntity() == abstractClientPlayerEntity
         && instance.options.getCameraType().isFirstPerson()
         && C2Butterfly.isC2ButterflyActive()
         && hand == InteractionHand.MAIN_HAND
         && itemStack != null
         && itemStack.is(ItemTags.SWORDS)
         && abstractClientPlayerEntity.isAlive()
         && !abstractClientPlayerEntity.isSpectator()
         && !abstractClientPlayerEntity.isUsingItem()
         && !abstractClientPlayerEntity.isAutoSpinAttack()) {
         C2Knife function = C2Butterfly.getFunction(abstractClientPlayerEntity, itemStack);
         if (function == null) {
            return false;
         } else {
            C2Assets.handleSupplyAsync(function);
            return C2Assets.getSupplyAsync(function) != null;
         }
      } else {
         return false;
      }
   }

   static void handlePeekDeterminant(C2Model c2Model, Matrix4f[] matrix4fs, Pose entry, VertexConsumer vertices, int peekDeterminantValue, int peekDeterminantValue2, int peekDeterminantValue3) {
      PoseStack matrixStack = new PoseStack();
      matrixStack.last().set(entry);

      for (int i = 0; i < matrix4fs.length; i++) {
         float[] vertices2 = c2Model.meshModelBones[i].vertices();
         if (vertices2.length != 0 && !(Math.abs(matrix4fs[i].determinant3x3()) < 1.0E-10F)) {
            matrixStack.pushPose();
            matrixStack.mulPose(matrix4fs[i]);
            Pose peek2 = matrixStack.last();

            for (int j = 0; j < vertices2.length; j += 8) {
               vertices.addVertex(peek2, vertices2[j], vertices2[j + 1], vertices2[j + 2])
                  .setColor(peekDeterminantValue2)
                  .setUv(vertices2[j + 3], vertices2[j + 4])
                  .setOverlay(peekDeterminantValue3)
                  .setLight(peekDeterminantValue)
                  .setNormal(peek2, vertices2[j + 5], vertices2[j + 6], vertices2[j + 7]);
            }

            matrixStack.popPose();
         }
      }
   }

   static Matrix4f[] getMatrixModel(C2Model c2Model2) {
      if (c2Model != c2Model2 || invertMul == null) {
         invertMul = C2Frame.getInvertMul(c2Model2);
         c2Model = c2Model2;
      }

      return invertMul;
   }

   static RenderType getNoCull(C2Assets.Loaded loaded) {
      return loaded.specular() != null ? C2Surface.getCutoutCull(loaded.texture(), loaded.specular()) : RenderTypes.entityCutoutNoCull(loaded.texture());
   }
}

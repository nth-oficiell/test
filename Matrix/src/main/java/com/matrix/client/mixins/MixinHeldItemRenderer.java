package com.matrix.client.mixins;

import java.lang.reflect.Method;
import java.util.function.IntToDoubleFunction;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.component.DataComponents;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShieldItem;
import org.joml.Matrix4f;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.HandCustomer;
import com.matrix.client.categories.visuals.SwordInspect;
import com.matrix.client.utils.AttachmentFramebuffer;
import com.matrix.client.utils.KnifeFinish;
import com.matrix.client.utils.KnifeFinishTextures;
import com.matrix.client.utils.KnifeMesh;
import com.matrix.client.utils.KnifeRig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.PoseStack.Pose;
import com.mojang.math.Axis;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.KnifeHold;

@Mixin({ItemInHandRenderer.class})
public abstract class MixinHeldItemRenderer {
   @Shadow
   private ItemStack offHandItem;
   @Shadow
   @Final
   private EntityRenderDispatcher entityRenderDispatcher;
   @Unique
   private Matrix4f matrix$knifeCorrection;
   @Unique
   private Pose matrix$knifeArmEntry;
   @Unique
   private static Method matrix$applySwingTransformsMethod;
   @Unique
   private static Method matrix$applyUseTransformsMethod;
   @Unique
   private static boolean matrix$lancingResolved;

   @Shadow
   public abstract void renderItem(LivingEntity entity, ItemStack stack, ItemDisplayContext itemDisplayContext, PoseStack matrices, SubmitNodeCollector orderedRenderCommandQueue, int mixinHeldValue);

   @Shadow
   protected abstract void swingArm(float swingArmValue, PoseStack matrices, int i, HumanoidArm arm);

   @Shadow
   protected abstract void applyItemArmTransform(PoseStack matrices, HumanoidArm arm, float equipOffsetValue);

   @Shadow
   protected abstract void applyEatTransform(PoseStack matrices, float eatOrValue, HumanoidArm arm, ItemStack stack, Player player);

   @Shadow
   protected abstract void applyBrushTransform(PoseStack matrices, float brushTransformationValue, HumanoidArm arm, Player player);

   @Shadow
   protected abstract void renderTwoHandedMap(PoseStack matrices, SubmitNodeCollector orderedRenderCommandQueue, int inBothValue, float inBothValue2, float equipOffsetValue, float swingArmValue);

   @Shadow
   protected abstract void renderOneHandedMap(PoseStack matrices, SubmitNodeCollector orderedRenderCommandQueue, int inOneValue, float equipOffsetValue, HumanoidArm arm, float swingArmValue, ItemStack stack);

   @Shadow
   protected abstract void renderPlayerArm(PoseStack matrices, SubmitNodeCollector orderedRenderCommandQueue, int armHoldingValue, float equipOffsetValue, float swingArmValue, HumanoidArm arm);

   @Inject(
      method = {"method_22976(FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_746;I)V"},
      at = {@At("HEAD")}
   )
   private void matrix$beforeHands(
      float matrixbeforeHandsValue, PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, LocalPlayer clientPlayerEntity, int matrixbeforeHandsValue2, CallbackInfo callbackInfo
   ) {
      AttachmentFramebuffer.getInstance().updatePostTextureTrailSamplerActive();
   }

   @Inject(
      method = {"method_22976(FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;Lnet/minecraft/class_746;I)V"},
      at = {@At("TAIL")}
   )
   private void matrix$afterHands(
      float matrixafterHandsValue, PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, LocalPlayer clientPlayerEntity, int matrixafterHandsValue2, CallbackInfo callbackInfo
   ) {
      AttachmentFramebuffer renderer = AttachmentFramebuffer.getInstance();
      renderer.updatePostTexture3();
      renderer.isAmountPost();
   }

   @Inject(
      method = {"method_3219(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;IFFLnet/minecraft/class_1306;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1007;method_4220(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;ILnet/minecraft/class_2960;Z)V"
      )}
   )
   private void matrix$knifeRightArm(
      PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, int matrixknifeRightValue, float matrixknifeRightValue2, float matrixknifeRightValue3, HumanoidArm arm, CallbackInfo callbackInfo
   ) {
      this.matrix$poseKnifeArm(matrixStack);
   }

   @Inject(
      method = {"method_3219(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;IFFLnet/minecraft/class_1306;)V"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_1007;method_4221(Lnet/minecraft/class_4587;Lnet/minecraft/class_11659;ILnet/minecraft/class_2960;Z)V"
      )}
   )
   private void matrix$knifeLeftArm(
      PoseStack matrixStack, SubmitNodeCollector orderedRenderCommandQueue, int matrixknifeLeftValue, float matrixknifeLeftValue2, float matrixknifeLeftValue3, HumanoidArm arm, CallbackInfo callbackInfo
   ) {
      this.matrix$poseKnifeArm(matrixStack);
   }

   @Unique
   private void matrix$poseKnifeArm(PoseStack matrixStack) {
      if (this.matrix$knifeCorrection != null) {
         matrixStack.mulPose(this.matrix$knifeCorrection);
         this.matrix$knifeArmEntry = matrixStack.last().copy();
      }
   }

   @Unique
   private boolean matrix$renderKnifeInHand(
      SwordInspect swordInspect,
      KnifeRig knifeRig,
      AbstractClientPlayer abstractClientPlayerEntity,
      HumanoidArm arm,
      ItemStack stack,
      float matrixrenderKnifeValue,
      float equipOffsetValue,
      PoseStack matrices,
      SubmitNodeCollector orderedRenderCommandQueue,
      int armHoldingValue
   ) {
      boolean meshes = KnifeMesh.canModel(knifeRig);
      if (!meshes && !swordInspect.canModelBaked(knifeRig)) {
         return false;
      } else {
         int side = arm == HumanoidArm.RIGHT ? 1 : -1;
         IntToDoubleFunction ch = KnifeHold.getIntToDoubleFunction(swordInspect.getSwishRound(matrixrenderKnifeValue), matrixrenderKnifeValue);
         this.matrix$knifeCorrection = matrix$matrix(KnifeHold.getAmounts(side, ch));
         this.matrix$knifeArmEntry = null;
         matrices.pushPose();

         try {
            this.renderPlayerArm(matrices, orderedRenderCommandQueue, armHoldingValue, equipOffsetValue, 0.0F, arm);
         } finally {
            matrices.popPose();
            this.matrix$knifeCorrection = null;
         }

         Pose armEntry = this.matrix$knifeArmEntry;
         this.matrix$knifeArmEntry = null;
         if (armEntry == null) {
            return false;
         } else {
            matrices.pushPose();

            try {
               matrices.last().set(armEntry);
               this.entityRenderDispatcher.getPlayerRenderer(abstractClientPlayerEntity).getModel().getArm(arm).translateAndRotate(matrices);
               matrices.mulPose(matrix$matrix(KnifeHold.getAmounts(side, 0.48, ch, abstractClientPlayerEntity.getSkin().model() == PlayerModelType.SLIM)));
               float[] pose = new float[3];
               ItemDisplayContext ctx = arm == HumanoidArm.RIGHT ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND;
               KnifeFinishTextures.Skin finish = meshes ? KnifeFinishTextures.getTimeRigs(knifeRig, KnifeFinish.getFinish(swordInspect.formatEnumKnifeFinish())) : null;

               for (int i = 0; i < knifeRig.getParentParts(); i++) {
                  matrices.pushPose();

                  try {
                     knifeRig.handlePivotParent(i, ch, pose);
                     matrices.translate(pose[1], pose[2], 0.0F);
                     matrices.mulPose(Axis.ZP.rotationDegrees(pose[0]));
                     KnifeMesh mesh = meshes ? KnifeMesh.getTexturesKnife(knifeRig.getParentParts(i).model()) : null;
                     KnifeFinish.Skin skin = finish != null ? finish.getSkins(i) : null;
                     if (mesh != null && mesh.canAmounts(skin)) {
                        orderedRenderCommandQueue.submitCustomGeometry(
                           matrices, finish.renderLayerMatrixrenderKnife, (entry, vertices) -> mesh.handleAmountsLight(entry, vertices, armHoldingValue, OverlayTexture.NO_OVERLAY, skin)
                        );
                        if (finish.canLayerRender(i)) {
                           orderedRenderCommandQueue.order(1).submitCustomGeometry(matrices, finish.renderLayer, (entry, vertices2) -> mesh.handleAmounts(entry, vertices2, skin));
                        }

                        if (stack.hasFoil()) {
                           orderedRenderCommandQueue.submitCustomGeometry(
                              matrices, RenderTypes.entityGlint(), (entry, vertices3) -> mesh.handleAmountsLight(entry, vertices3, armHoldingValue, OverlayTexture.NO_OVERLAY)
                           );
                        }
                     } else if (mesh != null) {
                        orderedRenderCommandQueue.submitCustomGeometry(
                           matrices, KnifeMesh.getCullCutout(), (entry, vertices4) -> mesh.handleAmountsLight(entry, vertices4, armHoldingValue, OverlayTexture.NO_OVERLAY)
                        );
                        if (stack.hasFoil()) {
                           orderedRenderCommandQueue.submitCustomGeometry(
                              matrices, RenderTypes.entityGlint(), (entry, vertices5) -> mesh.handleAmountsLight(entry, vertices5, armHoldingValue, OverlayTexture.NO_OVERLAY)
                           );
                        }
                     } else {
                        matrices.translate(8.0F, 8.0F, 8.0F);
                        matrices.scale(16.0F, 16.0F, 16.0F);
                        this.renderItem(abstractClientPlayerEntity, swordInspect.getModelProbe(stack, knifeRig, i), ctx, matrices, orderedRenderCommandQueue, armHoldingValue);
                     }
                  } finally {
                     matrices.popPose();
                  }
               }
            } finally {
               matrices.popPose();
            }

            return true;
         }
      }
   }

   @Unique
   private static Matrix4f matrix$matrix(double[] matrixmatrixValues) {
      return new Matrix4f(
         (float)matrixmatrixValues[0],
         (float)matrixmatrixValues[4],
         (float)matrixmatrixValues[8],
         (float)matrixmatrixValues[12],
         (float)matrixmatrixValues[1],
         (float)matrixmatrixValues[5],
         (float)matrixmatrixValues[9],
         (float)matrixmatrixValues[13],
         (float)matrixmatrixValues[2],
         (float)matrixmatrixValues[6],
         (float)matrixmatrixValues[10],
         (float)matrixmatrixValues[14],
         (float)matrixmatrixValues[3],
         (float)matrixmatrixValues[7],
         (float)matrixmatrixValues[11],
         (float)matrixmatrixValues[15]
      );
   }

   @Unique
   private HandCustomer matrix$handCustomer() {
      return (HandCustomer)ModuleRegistry.getModule(HandCustomer.class);
   }

   @Inject(
      method = {"method_3228(Lnet/minecraft/class_742;FFLnet/minecraft/class_1268;FLnet/minecraft/class_1799;FLnet/minecraft/class_4587;Lnet/minecraft/class_11659;I)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$renderFirstPersonItem(
      AbstractClientPlayer abstractClientPlayerEntity,
      float matrixrenderFirstValue,
      float matrixrenderFirstValue2,
      InteractionHand hand,
      float matrixrenderKnifeValue,
      ItemStack stack,
      float equipOffsetValue,
      PoseStack matrices,
      SubmitNodeCollector orderedRenderCommandQueue,
      int glintEnumValue,
      CallbackInfo callbackInfo
   ) {
      SwordInspect si = (SwordInspect)ModuleRegistry.getModule(SwordInspect.class);
      if (si != null && si.canSwappedSlot(abstractClientPlayerEntity, hand, stack)) {
         si.handleGlintEnum(abstractClientPlayerEntity, stack, matrices, orderedRenderCommandQueue, glintEnumValue);
         callbackInfo.cancel();
      } else {
         if (si != null && !abstractClientPlayerEntity.isScoping() && !abstractClientPlayerEntity.isInvisible()) {
            KnifeRig rig = si.getHand(abstractClientPlayerEntity, hand, stack);
            if (rig != null && (rig != KnifeRig.BUTTERFLY_TP || si.isSwappedButterfly()) && (!abstractClientPlayerEntity.isUsingItem() || abstractClientPlayerEntity.getUsedItemHand() != hand)) {
               HumanoidArm kArm = abstractClientPlayerEntity.getMainArm();
               if (this.matrix$renderKnifeInHand(si, rig, abstractClientPlayerEntity, kArm, stack, matrixrenderKnifeValue, equipOffsetValue, matrices, orderedRenderCommandQueue, glintEnumValue)) {
                  callbackInfo.cancel();
                  return;
               }
            }
         }

         if (si != null && si.canEmptyHand(hand, stack) && !abstractClientPlayerEntity.isScoping()) {
            callbackInfo.cancel();
            HumanoidArm iArm = hand == InteractionHand.MAIN_HAND ? abstractClientPlayerEntity.getMainArm() : abstractClientPlayerEntity.getMainArm().getOpposite();
            int iSide = iArm == HumanoidArm.RIGHT ? 1 : -1;
            matrices.pushPose();
            si.handleMultiplyAnim(matrices, iSide, iArm);
            if (!abstractClientPlayerEntity.isInvisible()) {
               matrices.pushPose();
               si.handleMultiplyTranslate(matrices, iSide, iArm);
               this.renderPlayerArm(matrices, orderedRenderCommandQueue, glintEnumValue, equipOffsetValue, 0.0F, iArm);
               matrices.popPose();
            }

            this.applyItemArmTransform(matrices, iArm, equipOffsetValue);
            si.handleAnimTranslate(matrices, iSide, iArm);
            si.handleAnimInspect(matrices, iSide, iArm);
            this.renderItem(
               abstractClientPlayerEntity,
               stack,
               iArm == HumanoidArm.RIGHT ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
               matrices,
               orderedRenderCommandQueue,
               glintEnumValue
            );
            matrices.popPose();
         } else {
            HandCustomer hc = this.matrix$handCustomer();
            if (hc != null && hc.isBase()) {
               if (!abstractClientPlayerEntity.isScoping()) {
                  callbackInfo.cancel();
                  this.matrix$renderFirstPersonItemInternal(
                     hc, abstractClientPlayerEntity, matrixrenderFirstValue, matrixrenderFirstValue2, hand, matrixrenderKnifeValue, stack, equipOffsetValue, matrices, orderedRenderCommandQueue, glintEnumValue
                  );
               }
            }
         }
      }
   }

   @Unique
   private void matrix$renderFirstPersonItemInternal(
      HandCustomer handCustomer,
      AbstractClientPlayer abstractClientPlayerEntity,
      float matrixrenderFirstValue,
      float matrixrenderFirstValue2,
      InteractionHand hand,
      float swingArmValue,
      ItemStack stack,
      float equipOffsetValue,
      PoseStack matrices,
      SubmitNodeCollector orderedRenderCommandQueue,
      int armHoldingValue
   ) {
      boolean isMainHand = hand == InteractionHand.MAIN_HAND;
      HumanoidArm arm = isMainHand ? abstractClientPlayerEntity.getMainArm() : abstractClientPlayerEntity.getMainArm().getOpposite();
      matrices.pushPose();
      if (stack.isEmpty()) {
         if (handCustomer.isBase()) {
            handCustomer.handleTranslateRight(matrices, arm);
         }

         if (isMainHand && !abstractClientPlayerEntity.isInvisible()) {
            this.renderPlayerArm(matrices, orderedRenderCommandQueue, armHoldingValue, equipOffsetValue, swingArmValue, arm);
         }
      } else if (stack.has(DataComponents.MAP_ID)) {
         if (handCustomer.isBase()) {
            handCustomer.handleTranslateRight(matrices, arm);
         }

         if (isMainHand && this.offHandItem.isEmpty()) {
            this.renderTwoHandedMap(matrices, orderedRenderCommandQueue, armHoldingValue, matrixrenderFirstValue2, equipOffsetValue, swingArmValue);
         } else {
            this.renderOneHandedMap(matrices, orderedRenderCommandQueue, armHoldingValue, equipOffsetValue, arm, swingArmValue, stack);
         }
      } else if (stack.is(Items.CROSSBOW)) {
         if (handCustomer.isBase()) {
            handCustomer.handleTranslateRight(matrices, arm);
         }

         this.applyItemArmTransform(matrices, arm, equipOffsetValue);
         boolean isCharged = CrossbowItem.isCharged(stack);
         boolean isRightArm = arm == HumanoidArm.RIGHT;
         int i = isRightArm ? 1 : -1;
         if (abstractClientPlayerEntity.isUsingItem() && abstractClientPlayerEntity.getUseItemRemainingTicks() > 0 && abstractClientPlayerEntity.getUsedItemHand() == hand && !isCharged) {
            matrices.translate(i * -0.4785682F, -0.094387F, 0.05731531F);
            matrices.mulPose(Axis.XP.rotationDegrees(-11.935F));
            matrices.mulPose(Axis.YP.rotationDegrees(i * 65.3F));
            matrices.mulPose(Axis.ZP.rotationDegrees(i * -9.785F));
            float f = stack.getUseDuration(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getUseItemRemainingTicks() - matrixrenderFirstValue + 1.0F);
            float g = f / CrossbowItem.getChargeDuration(stack, abstractClientPlayerEntity);
            float clamp = Mth.clamp(g, 0.0F, 1.0F);
            if (clamp > 0.1F) {
               float h = Mth.sin((f - 0.1F) * 1.3F);
               float k = h * (clamp - 0.1F);
               matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
            }

            matrices.translate(clamp * 0.0F, clamp * 0.0F, clamp * 0.04F);
            matrices.scale(1.0F, 1.0F, 1.0F + clamp * 0.2F);
            matrices.mulPose(Axis.YN.rotationDegrees(i * 45.0F));
         } else {
            this.swingArm(swingArmValue, matrices, i, arm);
            if (isCharged && swingArmValue < 0.001F && isMainHand) {
               matrices.translate(i * -0.641864F, 0.0F, 0.0F);
               matrices.mulPose(Axis.YP.rotationDegrees(i * 10.0F));
            }
         }

         this.renderItem(
            abstractClientPlayerEntity,
            stack,
            isRightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
            matrices,
            orderedRenderCommandQueue,
            armHoldingValue
         );
      } else {
         boolean isRightArm = arm == HumanoidArm.RIGHT;
         int side = isRightArm ? 1 : -1;
         if (abstractClientPlayerEntity.isUsingItem() && abstractClientPlayerEntity.getUseItemRemainingTicks() > 0 && abstractClientPlayerEntity.getUsedItemHand() == hand) {
            if (handCustomer.isBase()) {
               handCustomer.handleTranslateRight(matrices, arm);
            }

            ItemUseAnimation useAction = stack.getUseAnimation();
            if (!useAction.hasCustomArmTransform()) {
               this.applyItemArmTransform(matrices, arm, equipOffsetValue);
            }

            switch (useAction) {
               case NONE:
               default:
                  break;
               case EAT:
               case DRINK:
                  this.applyEatTransform(matrices, matrixrenderFirstValue, arm, stack, abstractClientPlayerEntity);
                  this.applyItemArmTransform(matrices, arm, equipOffsetValue);
                  break;
               case BLOCK:
                  if (!(stack.getItem() instanceof ShieldItem)) {
                     matrices.translate(side * -0.14142136F, 0.08F, 0.14142136F);
                     matrices.mulPose(Axis.XP.rotationDegrees(-102.25F));
                     matrices.mulPose(Axis.YP.rotationDegrees(side * 13.365F));
                     matrices.mulPose(Axis.ZP.rotationDegrees(side * 78.05F));
                  }
                  break;
               case BOW: {
                  matrices.translate(side * -0.2785682F, 0.18344387F, 0.15731531F);
                  matrices.mulPose(Axis.XP.rotationDegrees(-13.935F));
                  matrices.mulPose(Axis.YP.rotationDegrees(side * 35.3F));
                  matrices.mulPose(Axis.ZP.rotationDegrees(side * -9.785F));
                  float f = stack.getUseDuration(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getUseItemRemainingTicks() - matrixrenderFirstValue + 1.0F);
                  float gx = f / 20.0F;
                  float matrixrenderFirstLimit = (gx * gx + gx * 2.0F) / 3.0F;
                  if (matrixrenderFirstLimit > 1.0F) {
                     matrixrenderFirstLimit = 1.0F;
                  }

                  if (matrixrenderFirstLimit > 0.1F) {
                     float h = Mth.sin((f - 0.1F) * 1.3F);
                     float k = h * (matrixrenderFirstLimit - 0.1F);
                     matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                  }

                  matrices.translate(matrixrenderFirstLimit * 0.0F, matrixrenderFirstLimit * 0.0F, matrixrenderFirstLimit * 0.04F);
                  matrices.scale(1.0F, 1.0F, 1.0F + matrixrenderFirstLimit * 0.2F);
                  matrices.mulPose(Axis.YN.rotationDegrees(side * 45.0F));
                  break;
               }
               case TRIDENT: {
                  matrices.translate(side * -0.5F, 0.7F, 0.1F);
                  matrices.mulPose(Axis.XP.rotationDegrees(-55.0F));
                  matrices.mulPose(Axis.YP.rotationDegrees(side * 35.3F));
                  matrices.mulPose(Axis.ZP.rotationDegrees(side * -9.785F));
                  float f = stack.getUseDuration(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getUseItemRemainingTicks() - matrixrenderFirstValue + 1.0F);
                  float g = f / 10.0F;
                  if (g > 1.0F) {
                     g = 1.0F;
                  }

                  if (g > 0.1F) {
                     float h = Mth.sin((f - 0.1F) * 1.3F);
                     float k = h * (g - 0.1F);
                     matrices.translate(k * 0.0F, k * 0.004F, k * 0.0F);
                  }

                  matrices.translate(0.0F, 0.0F, g * 0.2F);
                  matrices.scale(1.0F, 1.0F, 1.0F + g * 0.2F);
                  matrices.mulPose(Axis.YN.rotationDegrees(side * 45.0F));
                  break;
               }
               case BRUSH:
                  this.applyBrushTransform(matrices, matrixrenderFirstValue, arm, abstractClientPlayerEntity);
                  break;
               case BUNDLE:
                  this.swingArm(swingArmValue, matrices, side, arm);
                  break;
               case SPEAR: {
                  matrices.translate(side * 0.56F, -0.52F, -0.72F);
                  float f = stack.getUseDuration(abstractClientPlayerEntity) - (abstractClientPlayerEntity.getUseItemRemainingTicks() - matrixrenderFirstValue + 1.0F);
                  matrix$invokeLancingUse(abstractClientPlayerEntity.getTicksSinceLastKineticHitFeedback(matrixrenderFirstValue), matrices, f, arm, stack);
               }
            }
         } else if (abstractClientPlayerEntity.isAutoSpinAttack()) {
            if (handCustomer.isBase()) {
               handCustomer.handleTranslateRight(matrices, arm);
            }

            this.applyItemArmTransform(matrices, arm, equipOffsetValue);
            matrices.translate(side * -0.4F, 0.8F, 0.3F);
            matrices.mulPose(Axis.YP.rotationDegrees(side * 65.0F));
            matrices.mulPose(Axis.ZP.rotationDegrees(side * -85.0F));
         } else {
            boolean handled = false;
            if (handCustomer.isBase()) {
               handled = handCustomer.canMultiplyDegrees(swingArmValue, equipOffsetValue, matrices, side, arm);
            }

            if (!handled) {
               if (handCustomer.isBase()) {
                  handCustomer.handleTranslateRight(matrices, arm);
               }

               this.applyItemArmTransform(matrices, arm, equipOffsetValue);
               switch (stack.getSwingAnimation().type()) {
                  case NONE:
                  default:
                     break;
                  case WHACK:
                     this.swingArm(swingArmValue, matrices, side, arm);
                     break;
                  case STAB:
                     matrix$invokeLancingSwing(swingArmValue, matrices, side, arm);
               }
            }
         }

         this.renderItem(
            abstractClientPlayerEntity,
            stack,
            isRightArm ? ItemDisplayContext.FIRST_PERSON_RIGHT_HAND : ItemDisplayContext.FIRST_PERSON_LEFT_HAND,
            matrices,
            orderedRenderCommandQueue,
            armHoldingValue
         );
      }

      matrices.popPose();
   }

   @Unique
   private static void matrix$resolveLancing() {
      if (!matrix$lancingResolved) {
         matrix$lancingResolved = true;

         try {
            Class<?> lancingClass = Class.forName("net.minecraft.client.render.entity.state.Lancing");

            for (Method m : lancingClass.getDeclaredMethods()) {
               if ((m.getName().equals("method_75391") || m.getName().equals("applySwingTransforms") || m.getName().equals("applySwingOffset"))
                  && m.getParameterCount() == 4) {
                  m.setAccessible(true);
                  matrix$applySwingTransformsMethod = m;
               }

               if ((m.getName().equals("method_75396") || m.getName().equals("applyUseTransforms") || m.getName().equals("applyUseOffset"))
                  && m.getParameterCount() == 5) {
                  m.setAccessible(true);
                  matrix$applyUseTransformsMethod = m;
               }
            }
         } catch (Exception e) {
         }
      }
   }

   @Unique
   private static void matrix$invokeLancingSwing(float matrixinvokeLancingValue, PoseStack matrixStack, int side, HumanoidArm arm) {
      matrix$resolveLancing();
      if (matrix$applySwingTransformsMethod != null) {
         try {
            matrix$applySwingTransformsMethod.invoke(null, matrixinvokeLancingValue, matrixStack, side, arm);
         } catch (Exception e) {
         }
      }
   }

   @Unique
   private static void matrix$invokeLancingUse(float matrixinvokeLancingValue, PoseStack matrixStack, float f, HumanoidArm arm, ItemStack stack) {
      matrix$resolveLancing();
      if (matrix$applyUseTransformsMethod != null) {
         try {
            matrix$applyUseTransformsMethod.invoke(null, matrixinvokeLancingValue, matrixStack, f, arm, stack);
         } catch (Exception e) {
         }
      }
   }
}

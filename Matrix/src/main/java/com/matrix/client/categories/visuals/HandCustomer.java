package com.matrix.client.categories.visuals;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.entity.EntityEyeUtils;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;
import com.matrix.client.utils.QuintBounceType;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;

public class HandCustomer extends Module {
   private final EnumSetting enumHelper;
   private final DoubleSetting doubleHelper;
   private final EnumSetting multiplyDegreesEnumHelper;
   private final DoubleSetting multiplyDegreesDoubleHelper;
   private final DoubleSetting handCustomerDoubleHelper;
   private final DoubleSetting translateRightDoubleHelper;
   private final DoubleSetting spinSpeedHelper;
   private final DoubleSetting rightXHelper;
   private final BooleanSetting booleanBase;
   private final DoubleSetting strengthHelper;
   private final DoubleSetting leftYHelper;
   private final DoubleSetting leftZHelper;
   private final BooleanSetting handCustomerBooleanBase = (BooleanSetting)new BooleanSetting("Only when target", "Only apply while you have a nearby player target.", false)
      .withGroupName("Check");
   private final EnumSetting handCustomerEnumHelper;
   private final EnumSetting swingModeHelper;
   private final DoubleSetting customSwingXHelper;
   private final BooleanSetting multiplyDegreesBooleanBase;
   private final DoubleSetting customSwingYHelper;
   private final BooleanSetting spinToggle = (BooleanSetting)new BooleanSetting(
         "Constant Spin", "Continuously spin the item around its X axis (needs Animation on).", false
      )
      .withGroupName("Check");
   private final DoubleSetting rightZHelper;
   private final DoubleSetting leftXHelper;

   public boolean isBase() {
      if (!this.isEnabled()) {
         return false;
      } else {
         return this.handCustomerBooleanBase.isEnabled() ? EntityEyeUtils.getNext(6.0) != null : true;
      }
   }

   private void handleMultiplyDegrees(PoseStack matrixStack, HumanoidArm arm, float multiplyDegreesFactor, float multiplyDegreesFactor2) {
      int multiplyDegreesFactor3 = arm == HumanoidArm.RIGHT ? 1 : -1;
      float sin = Mth.sin(multiplyDegreesFactor * multiplyDegreesFactor * (float) Math.PI);
      matrixStack.mulPose(Axis.YP.rotationDegrees(multiplyDegreesFactor3 * (45.0F + sin * -20.0F * multiplyDegreesFactor2)));
      float sin2 = Mth.sin(Mth.sqrt(multiplyDegreesFactor) * (float) Math.PI);
      matrixStack.mulPose(Axis.ZP.rotationDegrees(multiplyDegreesFactor3 * sin2 * -20.0F * multiplyDegreesFactor2));
      matrixStack.mulPose(Axis.XP.rotationDegrees(sin2 * -80.0F * multiplyDegreesFactor2));
      matrixStack.mulPose(Axis.YP.rotationDegrees(multiplyDegreesFactor3 * -45.0F));
   }

   public HandCustomer() {
      super("Swing Animation", IconsPngType.VISUAL);
      this.handCustomerEnumHelper = (EnumSetting)new EnumSetting("Hand Side", "Which hand(s) the constant spin applies to.", "All", "All", "Right", "Left").withGroupName("Check");
      this.multiplyDegreesEnumHelper = (EnumSetting)new EnumSetting("Spin Direction", "Direction of the constant spin.", "Backward", "Forward", "Backward").withGroupName("Check");
      this.spinSpeedHelper = (DoubleSetting)new DoubleSetting("Spin Speed", "Constant spin speed.", 5.0, 1.0, 20.0).withGroupName("Check");
      this.booleanBase = (BooleanSetting)new BooleanSetting("Animation", "Enable the custom swing animation (replaces the vanilla swing).", true)
         .withGroupName("Animation");
      this.doubleHelper = (DoubleSetting)new DoubleSetting("Speed", "Animation speed.", 10.0, 1.0, 20.0).withGroupName("Animation");
      this.strengthHelper = (DoubleSetting)new DoubleSetting("Strength", "Animation strength / amplitude.", 10.0, 1.0, 20.0).withGroupName("Animation");
      this.swingModeHelper = (EnumSetting)new EnumSetting(
            "Swing mode",
            "Custom swing style.",
            "Smooth",
            "None",
            "Custom",
            "Smooth",
            "Smooth2",
            "Stab",
            "Punch",
            "Self2",
            "Self",
            "Block",
            "Akrien",
            "Spin",
            "Touch",
            "Forward",
            "Down",
            "Down2",
            "Curt",
            "Pander",
            "BlockHit"
         )
         .withGroupName("Animation");
      this.enumHelper = (EnumSetting)new EnumSetting(
            "Progress animation",
            "Easing applied to the swing progress.",
            "Linear",
            "Linear",
            "Sine In",
            "Sine Out",
            "Sine In Out",
            "Cubic In",
            "Cubic Out",
            "Cubic In Out",
            "Quad In",
            "Quad Out",
            "Quad In Out"
         )
         .withGroupName("Animation");
      this.customSwingXHelper = (DoubleSetting)new DoubleSetting("Custom X", "Custom swing X (Swing mode = Custom).", 1.0, -3.0, 3.0, 0.1).withGroupName("Animation");
      this.customSwingYHelper = (DoubleSetting)new DoubleSetting("Custom Y", "Custom swing Y (Swing mode = Custom).", 1.0, -3.0, 3.0, 0.1).withGroupName("Animation");
      this.handCustomerDoubleHelper = (DoubleSetting)new DoubleSetting("Custom Z", "Custom swing Z (Swing mode = Custom).", 1.0, -3.0, 3.0, 0.1).withGroupName("Animation");
      this.multiplyDegreesDoubleHelper = (DoubleSetting)new DoubleSetting("Custom Rotation", "Custom swing base rotation (Swing mode = Custom).", 0.0, -180.0, 180.0, 5.0)
         .withGroupName("Animation");
      this.multiplyDegreesBooleanBase = (BooleanSetting)new BooleanSetting("Hands Position", "Enable the static per-hand position offsets below.", true).withGroupName("Hands Position");
      this.rightXHelper = (DoubleSetting)new DoubleSetting("Right X", "", 0.0, -2.0, 2.0, 0.1).withGroupName("Hands Position");
      this.translateRightDoubleHelper = (DoubleSetting)new DoubleSetting("Right Y", "", 0.0, -2.0, 2.0, 0.1).withGroupName("Hands Position");
      this.rightZHelper = (DoubleSetting)new DoubleSetting("Right Z", "", 0.0, -2.0, 2.0, 0.1).withGroupName("Hands Position");
      this.leftXHelper = (DoubleSetting)new DoubleSetting("Left X", "", 0.0, -2.0, 2.0, 0.1).withGroupName("Hands Position");
      this.leftYHelper = (DoubleSetting)new DoubleSetting("Left Y", "", 0.0, -2.0, 2.0, 0.1).withGroupName("Hands Position");
      this.leftZHelper = (DoubleSetting)new DoubleSetting("Left Z", "", 0.0, -2.0, 2.0, 0.1).withGroupName("Hands Position");
      this.addSettings(
         new ConfigSetting[]{
            this.handCustomerBooleanBase,
            this.spinToggle,
            this.handCustomerEnumHelper,
            this.multiplyDegreesEnumHelper,
            this.spinSpeedHelper,
            this.booleanBase,
            this.doubleHelper,
            this.strengthHelper,
            this.swingModeHelper,
            this.enumHelper,
            this.customSwingXHelper,
            this.customSwingYHelper,
            this.handCustomerDoubleHelper,
            this.multiplyDegreesDoubleHelper,
            this.multiplyDegreesBooleanBase,
            this.rightXHelper,
            this.translateRightDoubleHelper,
            this.rightZHelper,
            this.leftXHelper,
            this.leftYHelper,
            this.leftZHelper
         }
      );
   }

   public void handleTranslateRight(PoseStack matrixStack, HumanoidArm arm) {
      if (this.isBase() && this.multiplyDegreesBooleanBase.isEnabled()) {
         if (arm == HumanoidArm.RIGHT) {
            matrixStack.translate((float)this.rightXHelper.getValue(), (float)this.translateRightDoubleHelper.getValue(), (float)this.rightZHelper.getValue());
         } else {
            matrixStack.translate(-((float)this.leftXHelper.getValue()), (float)this.leftYHelper.getValue(), (float)this.leftZHelper.getValue());
         }
      }
   }

   public boolean canMultiplyDegrees(float multiplyDegreesValue, float multiplyDegreesFactor, PoseStack matrixStack, float side, HumanoidArm arm) {
      if (!this.isBase()) {
         return false;
      } else {
         boolean multiplyDegreesFlag = false;
         if (this.multiplyDegreesBooleanBase.isEnabled()) {
            this.handleTranslateRight(matrixStack, arm);
            boolean multiplyDegreesFlag2 = true;
         }

         if (!this.booleanBase.isEnabled()) {
            if (this.multiplyDegreesBooleanBase.isEnabled()) {
               this.handleMultiplyDegrees(matrixStack, arm, multiplyDegreesValue, 1.0F);
               return true;
            } else {
               return false;
            }
         } else {
            boolean multiplyDegrees = true;
            boolean multiplyDegreesFlag3 = arm == HumanoidArm.RIGHT;
            int multiplyDegreesFactor2 = multiplyDegreesFlag3 ? 1 : -1;
            HumanoidArm arm3 = Minecraft.getInstance().options.mainHand().get();
            boolean multiplyDegreesFlag4 = arm == arm3;
            matrixStack.translate(multiplyDegreesFactor2 * 0.56F, -0.52F, -0.72F);
            if (this.spinToggle.isEnabled()) {
               boolean multiplyDegreesFlag5 = false;
               if (this.handCustomerEnumHelper.getCurrentOption().equals("All")) {
                  multiplyDegreesFlag5 = true;
               } else if (this.handCustomerEnumHelper.getCurrentOption().equals("Right") && multiplyDegreesFlag3) {
                  multiplyDegreesFlag5 = true;
               } else if (this.handCustomerEnumHelper.getCurrentOption().equals("Left") && !multiplyDegreesFlag3) {
                  multiplyDegreesFlag5 = true;
               }

               if (multiplyDegreesFlag5) {
                  float seconds = (float)(System.currentTimeMillis() % 360000L) / 1000.0F;
                  float multiplyDegreesFactor3 = this.multiplyDegreesEnumHelper.getCurrentOption().equals("Backward") ? 1.0F : -1.0F;
                  float multiplyDegreesValue3 = seconds * ((float)this.spinSpeedHelper.getValue() / 5.0F) * multiplyDegreesFactor3;
                  matrixStack.mulPose(Axis.XP.rotationDegrees(360.0F * multiplyDegreesValue3));
               }
            }

            if (multiplyDegreesFlag4) {
               float unaryOperator = (float)getCubicSine(this.enumHelper.getCurrentOption()).getUnaryOperator(multiplyDegreesValue);
               float multiplyDegreesFactor4 = (float)(this.strengthHelper.getValue() / this.strengthHelper.getMaxValue());
               String formatText = this.swingModeHelper.getCurrentOption();
               switch (formatText) {
                  case "None":
                  default:
                     break;
                  case "Block":
                     matrixStack.mulPose(Axis.XP.rotationDegrees(multiplyDegreesFactor2 * -45));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees((float)(multiplyDegreesFactor2 * 45 + 90.0F * multiplyDegreesFactor4 * Math.sin(unaryOperator * Math.PI))));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(multiplyDegreesFactor2 * -90.0F));
                     break;
                  case "Smooth":
                     this.handleMultiplyDegrees(matrixStack, arm, unaryOperator, multiplyDegreesFactor4);
                     break;
                  case "Akrien":
                     if (unaryOperator > 0.0F) {
                        float sin = Mth.sin(Mth.sqrt(unaryOperator) * (float) Math.PI);
                        matrixStack.translate(0.0F, multiplyDegreesFactor * -0.2F + 0.02F, 0.02F);
                        matrixStack.mulPose(Axis.YP.rotationDegrees(45 * multiplyDegreesFactor2));
                        matrixStack.mulPose(Axis.XP.rotationDegrees(sin * -85.0F * multiplyDegreesFactor4));
                        matrixStack.translate(-0.1F * multiplyDegreesFactor2, 0.28F, 0.2F);
                        matrixStack.mulPose(Axis.XP.rotationDegrees(-85.0F));
                     } else {
                        this.handleMultiplyDegrees(matrixStack, arm, unaryOperator, multiplyDegreesFactor4);
                     }
                     break;
                  case "Stab":
                     float sin2 = (float)Math.sin(unaryOperator * (Math.PI / 2) * 2.0);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(90 * multiplyDegreesFactor2));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(-70 * multiplyDegreesFactor2));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-100.0F - 60.0F * multiplyDegreesFactor4 * sin2));
                     break;
                  case "Spin":
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-unaryOperator * 360.0F * multiplyDegreesFactor4 * 3.3F));
                     break;
                  case "Punch":
                     float sin3 = (float)Math.sin(unaryOperator * (Math.PI / 2) * 2.0);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(45.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(sin3 * -40.0F * multiplyDegreesFactor4));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(30.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-80.0F));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(60.0F));
                     break;
                  case "Down":
                     float sin4 = Mth.sin(unaryOperator * (float) Math.PI);
                     matrixStack.translate(0.0F, -sin4 * 0.8F * multiplyDegreesFactor4, 0.0F);
                     break;
                  case "Custom":
                     float sin5 = Mth.sin(Mth.sqrt(unaryOperator) * (float) Math.PI);
                     float multiplyDegreesFactor5 = (float)this.customSwingXHelper.getValue();
                     float multiplyDegreesFactor6 = (float)this.customSwingYHelper.getValue();
                     float multiplyDegreesFactor7 = (float)this.handCustomerDoubleHelper.getValue();
                     float multiplyDegreesValue4 = (float)this.multiplyDegreesDoubleHelper.getValue();
                     if (multiplyDegreesValue4 != 0.0F) {
                        matrixStack.mulPose(Axis.XP.rotationDegrees(multiplyDegreesValue4));
                     }

                     matrixStack.mulPose(Axis.YP.rotationDegrees(multiplyDegreesFactor2 * (45.0F + sin5 * -20.0F * multiplyDegreesFactor5)));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(multiplyDegreesFactor2 * sin5 * -20.0F * multiplyDegreesFactor6));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(sin5 * -80.0F * multiplyDegreesFactor7));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(multiplyDegreesFactor2 * -45.0F));
                     break;
                  case "Smooth2":
                     float multiplyDegreesValue5 = (float)this.strengthHelper.getValue() * 10.0F;
                     float sin6 = Mth.sin(unaryOperator * unaryOperator * (float) Math.PI);
                     float sin7 = Mth.sin(Mth.sqrt(unaryOperator) * (float) Math.PI);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(45.0F + sin6 * (-multiplyDegreesValue5 / 4.0F)));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(sin7 * -(multiplyDegreesValue5 / 4.0F)));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(sin7 * -multiplyDegreesValue5));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(-45.0F));
                     break;
                  case "Self":
                     float sin8 = Mth.sin(unaryOperator * (float) Math.PI);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(-30.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-45.0F - (float)this.strengthHelper.getValue() * 10.0F * sin8));
                     break;
                  case "Forward":
                     float sin9 = Mth.sin(Mth.sqrt(unaryOperator) * (float) Math.PI);
                     matrixStack.translate(0.0, 0.0, -0.3 * sin9);
                     matrixStack.mulPose(Axis.XP.rotationDegrees(sin9 * -35.0F));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(sin9 * 35.0F));
                     break;
                  case "Self2":
                     float sin10 = Mth.sin(unaryOperator * (float) Math.PI);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(-60.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-45.0F - (float)this.strengthHelper.getValue() * 10.0F * sin10));
                     break;
                  case "Down2":
                     float sin11 = Mth.sin(unaryOperator * (float) Math.PI);
                     matrixStack.translate(0.0F, -(sin11 * (float)this.strengthHelper.getValue() / 24.0F), 0.0F);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(90.0F));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(-30.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                     break;
                  case "Touch":
                     float sin12 = Mth.sin(unaryOperator * (float) Math.PI);
                     matrixStack.scale(1.0F, 1.0F, (float)(1.0 + sin12 * this.strengthHelper.getValue() / 4.0));
                     matrixStack.translate(0.0F, 0.0F, -0.265F);
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-100.0F));
                     break;
                  case "Curt":
                     float sqrt = Mth.sqrt(unaryOperator);
                     float sin13 = Mth.sin(sqrt * (float) Math.PI);
                     float sin14 = Mth.sin(unaryOperator * (float) Math.PI);
                     matrixStack.translate(0.4F - sin13 * 0.2F, -0.2F + sin13 * 0.3F, -0.5F - sin14 * 0.2F);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(91.0F));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(-40.0F + sin13 * -100.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-60.0F));
                     break;
                  case "Pander":
                     matrixStack.scale(0.8F, 0.8F, 0.8F);
                     float multiplyDegreesValue6 = 1.0F - multiplyDegreesFactor;
                     float sin15 = Mth.sin(unaryOperator * (float) Math.PI);
                     matrixStack.translate(0.3 - sin15 * 0.15F, (double)(0.2F - multiplyDegreesValue6 * 0.12F), (double)(-0.15F - sin15 * 0.13F));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(76.0F - 10.0F * sin15));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(-16.0F - 8.0F * sin15));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-83.0F - 26.0F * sin15));
                     break;
                  case "BlockHit":
                     float sin16 = Mth.sin((float)(unaryOperator * unaryOperator * Math.PI));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(45.0F));
                     float sin17 = Mth.sin((float)(Mth.sqrt(unaryOperator) * Math.PI));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(sin16 * -20.0F));
                     matrixStack.mulPose(Axis.ZP.rotationDegrees(sin17 * -20.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(sin17 * -80.0F));
                     matrixStack.translate(0.4F, 0.2F, 0.2F);
                     matrixStack.translate(-0.5F, 0.08F, 0.0F);
                     matrixStack.mulPose(Axis.YP.rotationDegrees(20.0F));
                     matrixStack.mulPose(Axis.XP.rotationDegrees(-80.0F));
                     matrixStack.mulPose(Axis.YP.rotationDegrees(20.0F));
               }
            } else {
               this.handleMultiplyDegrees(matrixStack, arm, multiplyDegreesValue, 1.0F);
            }

            return multiplyDegrees;
         }
      }
   }

   private static QuintBounceType getCubicSine(String cubicSineText) {
      return switch (cubicSineText) {
         case "Sine In" -> QuintBounceType.SINE_IN;
         case "Sine Out" -> QuintBounceType.SINE_OUT;
         case "Sine In Out" -> QuintBounceType.SINE_IN_OUT;
         case "Cubic In" -> QuintBounceType.CUBIC_IN;
         case "Cubic Out" -> QuintBounceType.CUBIC_OUT;
         case "Cubic In Out" -> QuintBounceType.CUBIC_IN_OUT;
         case "Quad In" -> QuintBounceType.QUAD_IN;
         case "Quad Out" -> QuintBounceType.QUAD_OUT;
         case "Quad In Out" -> QuintBounceType.QUAD_IN_OUT;
         default -> QuintBounceType.LINEAR;
      };
   }
}

package com.matrix.client.categories.visuals;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.render.ClampMatrixUtils;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import java.awt.Color;
import net.minecraft.client.Camera;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class HeatColor extends Module {
   private final BooleanSetting booleanBase;
   private final BooleanSetting playersOnly;
   private final DoubleSetting doubleHelper = new DoubleSetting("Range", "Max distance to tint", 24.0, 4.0, 64.0, 1.0);

   public HeatColor() {
      super("Heat Color", IconsPngType.VISUAL);
      this.playersOnly = new BooleanSetting("Players Only", "Only tint other players", true);
      this.booleanBase = new BooleanSetting("Filled", "Also draw a translucent fill", false);
      this.addSettings(new ConfigSetting[]{this.doubleHelper, this.playersOnly, this.booleanBase});
   }

   @Override
   public void onRender3D(QueueCommand queueCommand) {
      if (mc.level != null && mc.player != null) {
         Camera camera = mc.gameRenderer.getMainCamera();
         if (camera != null) {
            Vec3 cameraPos = camera.position();
            Vec3 eyePos = mc.player.getEyePosition();
            double heatColorValue = this.doubleHelper.getValue() * this.doubleHelper.getValue();
            float tickProgress = queueCommand.tickProgress;
            queueCommand.matrices.pushPose();
            queueCommand.matrices.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
            Matrix4f positionMatrix = queueCommand.matrices.last().pose();
            boolean heatColorFlag = false;

            for (Entity entity : FrameSnapshot.entities()) {
               if ((entity != mc.player || ClampMatrixUtils.isInstanceScreen())
                  && entity instanceof LivingEntity livingEntity
                  && livingEntity.isAlive()
                  && (!this.playersOnly.isEnabled() || entity instanceof Player)
                  && !(eyePos.distanceToSqr(livingEntity.getEyePosition()) > heatColorValue)) {
                  float heatColorValue2 = livingEntity.getMaxHealth() <= 0.0F ? 1.0F : Mth.clamp(livingEntity.getHealth() / livingEntity.getMaxHealth(), 0.0F, 1.0F);
                  Color hsbColor = Color.getHSBColor(heatColorValue2 * 0.333F, 1.0F, 1.0F);
                  int n2 = 0xFF000000 | hsbColor.getRGB() & 16777215;
                  Vec3 lerpedPos = livingEntity.getPosition(tickProgress);
                  float widthScaled = livingEntity.getBbWidth() / 2.0F;
                  float height = livingEntity.getBbHeight();
                  float vertexBuilderValue = (float)(lerpedPos.x - widthScaled);
                  float y = (float)lerpedPos.y;
                  float amountForDouble = (float)(lerpedPos.z - widthScaled);
                  float vertexColorValue = (float)(lerpedPos.x + widthScaled);
                  float f5 = (float)(lerpedPos.y + height);
                  float f6 = (float)(lerpedPos.z + widthScaled);
                  if (this.booleanBase.isEnabled()) {
                     VertexBuilderUtils.handle(
                        positionMatrix, vertexBuilderValue, y, amountForDouble, vertexColorValue, f5, f6, hsbColor.getRed() / 255.0F, hsbColor.getGreen() / 255.0F, hsbColor.getBlue() / 255.0F, 0.25F
                     );
                  }

                  VertexBuilderUtils.handle(positionMatrix, vertexBuilderValue, y, amountForDouble, vertexColorValue, f5, f6, n2, 1.5F);
                  heatColorFlag = true;
               }
            }

            queueCommand.matrices.popPose();
            if (heatColorFlag) {
               VertexBuilderUtils.updateDrawImmediate();
            }
         }
      }
   }
}

package com.matrix.client.utils;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import com.matrix.client.utils.WarmBrainrotBase;
import com.mojang.blaze3d.platform.NativeImage;
import com.matrix.client.utils.MatrixclientWarm;

public final class TextureMatrixclientUtils {
   private static final Map<String, Identifier> MATRIXCLIENT_MAP = new HashMap<>();

   public static Identifier getMatrixclientTexture(WarmBrainrotBase warmBrainrotBase, MatrixclientWarm matrixclientWarm) {
      Identifier matrixclient_map = MATRIXCLIENT_MAP.get(warmBrainrotBase.formatTungDin());
      if (matrixclient_map != null) {
         return matrixclient_map;
      } else {
         Identifier matrixclientTexture = Identifier.fromNamespaceAndPath("matrixclient", "brainrot/" + warmBrainrotBase.formatTungDin());
         NativeImage nativeImage = new NativeImage(matrixclientWarm.matrixclientValue, matrixclientWarm.matrixclientTextureValue, false);
         int[] matrixclientValues = matrixclientWarm.matrixclientValues;

         for (int i = 0; i < matrixclientWarm.matrixclientTextureValue; i++) {
            for (int j = 0; j < matrixclientWarm.matrixclientValue; j++) {
               nativeImage.setPixel(j, i, matrixclientValues[i * matrixclientWarm.matrixclientValue + j]);
            }
         }

         String matrixclientTextureText = "matrix_brainrot_" + warmBrainrotBase.formatTungDin();
         Minecraft.getInstance().getTextureManager().register(matrixclientTexture, new DynamicTexture(() -> matrixclientTextureText, nativeImage));
         MATRIXCLIENT_MAP.put(warmBrainrotBase.formatTungDin(), matrixclientTexture);
         return matrixclientTexture;
      }
   }

   private TextureMatrixclientUtils() {
   }
}

package com.matrix.client.utils;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public final class C2Surface {
   public static final RenderPipeline register = RenderPipelines.register(
      RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
         .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/c2_knife_surface"))
         .withVertexShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_knife_surface"))
         .withFragmentShader(Identifier.fromNamespaceAndPath("matrixclient", "core/matrix_knife_surface"))
         .withSampler("Sampler0")
         .withSampler("Sampler1")
         .withSampler("Sampler2")
         .withVertexFormat(DefaultVertexFormat.NEW_ENTITY, Mode.QUADS)
         .withCull(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withDepthWrite(true)
         .build()
   );
   private static boolean cutoutCullActive;
   private static final Map<C2Surface.Key, RenderType> SAMPLER_CORE_MAP = new HashMap<>();

   private C2Surface() {
   }

   public static RenderType getCutoutCull(Identifier id, Identifier id2) {
      if (id2 != null && !cutoutCullActive) {
         try {
            return SAMPLER_CORE_MAP.computeIfAbsent(
               new C2Surface.Key(id, id2),
               key -> RenderType.create(
                  "matrix_c2_knife_surface",
                  RenderSetup.builder(register)
                     .withTexture("Sampler0", key.color())
                     .withTexture("Sampler1", key.specular())
                     .useLightmap()
                     .bufferSize(262144)
                     .createRenderSetup()
               )
            );
         } catch (RuntimeException e) {
            cutoutCullActive = true;
            System.err.println("[C" + e);
            return RenderTypes.entityCutoutNoCull(id);
         }
      } else {
         return RenderTypes.entityCutoutNoCull(id);
      }
   }

   private record Key(Identifier color, Identifier specular) {
   }
}

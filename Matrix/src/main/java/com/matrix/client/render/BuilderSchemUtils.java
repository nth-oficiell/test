package com.matrix.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.matrix.client.compat.PipelineBuilder;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.resources.Identifier;

public final class BuilderSchemUtils {
   public static final RenderPipeline registerSamplerTransforms = RenderPipelines.register(getVertexFormat("solid").build());
   public static final RenderPipeline builderSchemRenderPipeline = RenderPipelines.register(getVertexFormat("cutout").withShaderDefine("ALPHA_CUTOUT", 0.5F).build());
   public static final RenderPipeline samplerTransformsRenderPipel = RenderPipelines.register(
      getVertexFormat("translucent").withShaderDefine("ALPHA_CUTOUT", 0.01F).withDepthWrite(false).build()
   );
   public static final RenderPipeline register = RenderPipelines.register(
      com.matrix.client.compat.PipelineBuilder.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
         .withLocation(getIdentifier("overlay_quads_through"))
         .withVertexShader(getIdentifierForString("matrix_schem_overlay"))
         .withFragmentShader(getIdentifierForString("matrix_schem_overlay"))
         .withUniform("MatrixGhostData", UniformType.UNIFORM_BUFFER)
         .withVertexFormat(DefaultVertexFormat.POSITION_COLOR, Mode.QUADS)
         
         .withCull(false)
         
         .withDepthWrite(false)
         .build()
   );
   public static final RenderPipeline renderPipeline = RenderPipelines.register(
      com.matrix.client.compat.PipelineBuilder.builder(RenderPipelines.LINES_SNIPPET)
         .withLocation(getIdentifier("outline_through"))
         
         .withCull(false)
         
         .withDepthWrite(false)
         .build()
   );

   public static void update() {
   }

   private static Identifier getIdentifier(String identifierText) {
      return Identifier.fromNamespaceAndPath("matrixclient", "pipeline/schem_lit_" + identifierText);
   }

   private BuilderSchemUtils() {
   }

   private static Identifier getIdentifierForString(String identifierText) {
      return Identifier.fromNamespaceAndPath("matrixclient", "core/" + identifierText);
   }

   private static PipelineBuilder getVertexFormat(String vertexFormatText) {
      return com.matrix.client.compat.PipelineBuilder.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
         .withLocation(getIdentifier(vertexFormatText))
         .withVertexShader(getIdentifierForString("matrix_schem_lit"))
         .withFragmentShader(getIdentifierForString("matrix_schem_lit"))
         .withUniform("Fog", UniformType.UNIFORM_BUFFER)
         .withSampler("Sampler0")
         .withSampler("Sampler2")
         .withVertexFormat(DefaultVertexFormat.BLOCK, Mode.QUADS);
   }
}

package com.matrix.client.render;

import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.platform.DepthTestFunction;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import java.util.function.Function;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Util;

public final class TexBuilderUtils {
   public static final Identifier identifier = Identifier.fromNamespaceAndPath("matrixclient", "textures/world/bloom.png");
   public static final RenderPipeline register = RenderPipelines.register(
      RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
         .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/gw_particles"))
         .withVertexShader("core/position_tex_color")
         .withFragmentShader("core/position_tex_color")
         .withSampler("Sampler0")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.LEQUAL_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
         .build()
   );
   public static final Function<Identifier, RenderType> memoize = Util.memoize(
      texture -> RenderType.create("gw_wparticles", RenderSetup.builder(TexBuilderUtils.register).withTexture("Sampler0", texture).bufferSize(1536).createRenderSetup())
   );
   public static final RenderPipeline texBuilderRenderPipeline = RenderPipelines.register(
      RenderPipeline.builder(RenderPipelines.MATRICES_PROJECTION_SNIPPET)
         .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/gw_target_esp"))
         .withVertexShader("core/position_tex_color")
         .withFragmentShader("core/position_tex_color")
         .withSampler("Sampler0")
         .withBlend(BlendFunction.LIGHTNING)
         .withDepthWrite(false)
         .withDepthTestFunction(DepthTestFunction.NO_DEPTH_TEST)
         .withCull(false)
         .withVertexFormat(DefaultVertexFormat.POSITION_TEX_COLOR, Mode.QUADS)
         .build()
   );
   public static final Function<Identifier, RenderType> texBuilderFunction = Util.memoize(
      texture -> RenderType.create("gw_target_esp", RenderSetup.builder(TexBuilderUtils.texBuilderRenderPipeline).withTexture("Sampler0", texture).bufferSize(4096).createRenderSetup())
   );

   private TexBuilderUtils() {
   }

   public static void update() {
   }
}

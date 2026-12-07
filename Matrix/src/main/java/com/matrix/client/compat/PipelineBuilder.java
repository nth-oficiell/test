package com.matrix.client.compat;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.pipeline.BlendFunction;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Optional;
import net.minecraft.resources.Identifier;

/**
 * Experimental 26.1.2 build: 26.x moved depth/blend state into {@code DepthStencilState} and
 * colour targets. The custom effect pipelines are disabled in this build, so the state chain is
 * accepted and dropped while the rest of the builder is delegated.
 */
public final class PipelineBuilder {
   private final RenderPipeline.Builder inner;

   private PipelineBuilder(RenderPipeline.Builder inner) {
      this.inner = inner;
   }

   public static PipelineBuilder builder() {
      return new PipelineBuilder(RenderPipeline.builder());
   }

   public static PipelineBuilder builder(RenderPipeline.Snippet... snippets) {
      return new PipelineBuilder(RenderPipeline.builder(snippets));
   }

   public PipelineBuilder withLocation(String location) {
      inner.withLocation(location);
      return this;
   }

   public PipelineBuilder withLocation(Identifier location) {
      inner.withLocation(location);
      return this;
   }

   public PipelineBuilder withCull(boolean cull) {
      inner.withCull(cull);
      return this;
   }

   public PipelineBuilder withVertexFormat(VertexFormat format, VertexFormat.Mode mode) {
      inner.withVertexFormat(format, mode);
      return this;
   }

   public PipelineBuilder withSampler(String sampler) {
      inner.withSampler(sampler);
      return this;
   }

   public PipelineBuilder withVertexShader(String shader) {
      inner.withVertexShader(shader);
      return this;
   }

   public PipelineBuilder withVertexShader(Identifier shader) {
      inner.withVertexShader(shader);
      return this;
   }

   public PipelineBuilder withFragmentShader(String shader) {
      inner.withFragmentShader(shader);
      return this;
   }

   public PipelineBuilder withFragmentShader(Identifier shader) {
      inner.withFragmentShader(shader);
      return this;
   }

   public PipelineBuilder withUniform(String name, UniformType type) {
      inner.withUniform(name, type);
      return this;
   }

   public PipelineBuilder withShaderDefine(String name) {
      inner.withShaderDefine(name);
      return this;
   }

   public PipelineBuilder withShaderDefine(String name, int value) {
      inner.withShaderDefine(name, value);
      return this;
   }

   public PipelineBuilder withShaderDefine(String name, float value) {
      inner.withShaderDefine(name, value);
      return this;
   }

   public PipelineBuilder withDepthWrite(boolean depthWrite) {
      return this;
   }

   public PipelineBuilder withDepthTestFunction(DepthTestFunction depthTest) {
      return this;
   }

   public PipelineBuilder withBlend(BlendFunction blend) {
      return this;
   }

   public PipelineBuilder withDepthBias(float constant, float slope) {
      return this;
   }

   public RenderPipeline build() {
      return inner.build();
   }
}

package com.matrix.client.mixins;

import com.mojang.blaze3d.opengl.GlCommandEncoder;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({GlCommandEncoder.class})
public interface AccessorGlCommandEncoder {
   @Accessor("inRenderPass")
   boolean matrixRenderPassOpen();
}

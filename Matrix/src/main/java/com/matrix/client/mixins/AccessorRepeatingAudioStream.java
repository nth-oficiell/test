package com.matrix.client.mixins;

import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.LoopingAudioStream;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({LoopingAudioStream.class})
public interface AccessorRepeatingAudioStream {
   @Accessor("stream")
   AudioStream matrixDelegate();
}

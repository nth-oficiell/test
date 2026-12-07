package com.matrix.client.mixins;

import java.util.Map;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.ChannelAccess.ChannelHandle;
import net.minecraft.client.sounds.SoundEngine;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({SoundEngine.class})
public interface AccessorSoundSystem {
   @Accessor("instanceToChannel")
   Map<SoundInstance, ChannelHandle> matrixSources();

   @Invoker("calculateVolume")
   float matrixAdjustedVolume(SoundInstance soundInstance);
}

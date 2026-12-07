package com.matrix.client.mixins;

import com.matrix.client.config.ThemeMusicPlayer;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.sounds.AudioStream;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin({SoundBufferLibrary.class})
public class MixinSoundLoaderThemeMusic {
   @Inject(
      method = {"method_19744(Lnet/minecraft/class_2960;Z)Ljava/util/concurrent/CompletableFuture;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void matrix$seekThemeSong(Identifier id2, boolean matrixseekThemeFlag, CallbackInfoReturnable<CompletableFuture<AudioStream>> callbackInfoReturnable) {
      CompletableFuture<AudioStream> seeking = ThemeMusicPlayer.hookVoiceStreamLoad(id2, (CompletableFuture<AudioStream>)callbackInfoReturnable.getReturnValue());
      if (seeking != null) {
         callbackInfoReturnable.setReturnValue(seeking);
      }
   }
}

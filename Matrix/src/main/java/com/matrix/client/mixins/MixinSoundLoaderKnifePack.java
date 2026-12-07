package com.matrix.client.mixins;

import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.sounds.SoundBufferLibrary;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.utils.C2PackAudio;
import com.mojang.blaze3d.audio.SoundBuffer;

@Mixin({SoundBufferLibrary.class})
public class MixinSoundLoaderKnifePack {
   @Shadow
   @Final
   private Map<Identifier, CompletableFuture<SoundBuffer>> cache;

   @Inject(
      method = {"method_19743(Lnet/minecraft/class_2960;)Ljava/util/concurrent/CompletableFuture;"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$knifePackSound(Identifier id2, CallbackInfoReturnable<CompletableFuture<SoundBuffer>> callbackInfoReturnable) {
      if (C2PackAudio.canSoundsPack(id2)) {
         callbackInfoReturnable.setReturnValue(this.cache.computeIfAbsent(id2, C2PackAudio::getSupplyAsync));
      }
   }

   @Inject(
      method = {"method_19738()V"},
      at = {@At("HEAD")}
   )
   private void matrix$knifePackReleased(CallbackInfo callbackInfo) {
      C2PackAudio.updateMuchPack();
   }
}

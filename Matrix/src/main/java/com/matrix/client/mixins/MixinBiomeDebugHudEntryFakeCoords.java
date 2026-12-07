package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.misc.FakeCoordinates;
import net.minecraft.client.gui.components.debug.DebugEntryBiome;
import net.minecraft.client.gui.components.debug.DebugScreenDisplayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;

@Mixin({DebugEntryBiome.class})
public abstract class MixinBiomeDebugHudEntryFakeCoords {
   @Inject(
      method = {"method_72751(Lnet/minecraft/class_11630;Lnet/minecraft/class_1937;Lnet/minecraft/class_2818;Lnet/minecraft/class_2818;)V"},
      at = {@At("HEAD")},
      cancellable = true
   )
   private void matrix$hideBiome(DebugScreenDisplayer debugHudLines, Level world, LevelChunk worldChunk, LevelChunk worldChunk2, CallbackInfo callbackInfo) {
      if (FakeCoordinates.isBaseInstance()) {
         callbackInfo.cancel();
      }
   }
}

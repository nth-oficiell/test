package com.matrix.client.mixins;

import net.minecraft.client.multiplayer.ClientPacketListener;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ClientPacketListener.class})
public interface AccessorClientPlayNetworkHandler {
   @Accessor("serverChunkRadius")
   int getChunkLoadDistance();
}

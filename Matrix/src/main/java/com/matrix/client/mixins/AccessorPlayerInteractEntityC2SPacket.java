package com.matrix.client.mixins;

import net.minecraft.network.protocol.game.ServerboundInteractPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ServerboundInteractPacket.class})
public interface AccessorPlayerInteractEntityC2SPacket {
   @Accessor("entityId")
   int getEntityId();
}

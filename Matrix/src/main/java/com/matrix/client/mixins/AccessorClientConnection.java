package com.matrix.client.mixins;

import io.netty.channel.Channel;
import net.minecraft.network.Connection;
import net.minecraft.network.PacketListener;
import net.minecraft.network.protocol.Packet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({Connection.class})
public interface AccessorClientConnection {
   @Accessor("channel")
   Channel matrixChannel();

   @Invoker("genericsFtw")
   static void matrixHandlePacket(Packet<?> packet, PacketListener packetListener) {
      throw new AssertionError();
   }
}

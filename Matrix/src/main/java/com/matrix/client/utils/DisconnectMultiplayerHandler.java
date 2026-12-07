package com.matrix.client.utils;

import net.minecraft.network.protocol.Packet;

public interface DisconnectMultiplayerHandler {
   long getKnockbackWater(Packet<?> packet, boolean knockbackWaterFlag, long knockbackWaterValue);
}

package com.matrix.client.world;

import net.minecraft.world.phys.Vec3;

public interface ThreadClientHandlerHandle {
   void handlePlayerReduction(Vec3 vec, boolean playerReductionFlag);
}

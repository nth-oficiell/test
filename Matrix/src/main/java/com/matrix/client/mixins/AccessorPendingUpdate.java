package com.matrix.client.mixins;

import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(
   targets = {"net/minecraft/client/multiplayer/prediction/BlockStatePredictionHandler$ServerVerifiedState"}
)
public interface AccessorPendingUpdate {
   @Accessor("blockState")
   BlockState matrixServerState();

   @Accessor("sequence")
   int matrixSequence();
}

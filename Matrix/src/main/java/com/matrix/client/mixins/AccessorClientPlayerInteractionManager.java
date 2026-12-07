package com.matrix.client.mixins;

import net.minecraft.client.multiplayer.MultiPlayerGameMode;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({MultiPlayerGameMode.class})
public interface AccessorClientPlayerInteractionManager {
   @Accessor("destroyDelay")
   void setBlockBreakingCooldown(int blockBreakingValue);

   @Accessor("destroyDelay")
   int getBlockBreakingCooldown();

   @Accessor("destroyProgress")
   float matrixBreakingProgress();

   @Invoker("ensureHasSentCarriedItem")
   void matrixSyncSelectedSlot();
}

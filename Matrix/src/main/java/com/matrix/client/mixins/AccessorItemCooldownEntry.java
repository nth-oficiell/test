package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(
   targets = {"net/minecraft/world/item/ItemCooldowns$CooldownInstance"}
)
public interface AccessorItemCooldownEntry {
   @Accessor("startTime")
   int matrixStartTick();

   @Accessor("endTime")
   int matrixEndTick();
}

package com.matrix.client.mixins;

import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin({Minecraft.class})
public interface AccessorMinecraftClient {
   @Invoker("startAttack")
   boolean matrixDoAttack();

   @Accessor("missTime")
   void matrixSetAttackCooldown(int matrixAttackValue);

   @Accessor("missTime")
   int matrixGetAttackCooldown();
}

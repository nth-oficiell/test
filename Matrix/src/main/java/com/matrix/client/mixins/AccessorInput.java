package com.matrix.client.mixins;

import net.minecraft.client.player.ClientInput;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({ClientInput.class})
public interface AccessorInput {
   @Accessor("keyPresses")
   Input getPlayerInput();

   @Accessor("keyPresses")
   void setPlayerInput(Input playerInput);

   @Accessor("moveVector")
   void setMovementVector(Vec2 vec2f);
}

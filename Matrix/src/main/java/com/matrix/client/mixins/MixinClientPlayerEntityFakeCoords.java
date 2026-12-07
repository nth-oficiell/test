package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import com.matrix.client.categories.misc.FakeCoordinates;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;

@Mixin({LocalPlayer.class})
public abstract class MixinClientPlayerEntityFakeCoords {
   @ModifyVariable(
      method = {"method_7353(Lnet/minecraft/class_2561;Z)V"},
      at = @At("HEAD"),
      argsOnly = true
   )
   private Component matrix$fakeCoordsInClientChat(Component text) {
      return FakeCoordinates.getLiteral(text);
   }
}

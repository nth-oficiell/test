package com.matrix.client.mixins;

import com.matrix.client.categories.misc.OpSec;
import net.minecraft.client.multiplayer.ClientHandshakePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

@Mixin({ClientHandshakePacketListenerImpl.class})
public abstract class MixinClientLoginNetworkHandler {
   @WrapOperation(
      require = 0,
      method = {"handleLoginFinished"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/ClientBrandRetriever;getClientModName()Ljava/lang/String;"
      )
   )
   private static String matrix$spoofBrand(Operation<String> original) {
      OpSec opSec = OpSec.getInstance();
      if (opSec != null && opSec.isVanillaBrand()) {
         return "vanilla";
      }

      return original.call();
   }
}

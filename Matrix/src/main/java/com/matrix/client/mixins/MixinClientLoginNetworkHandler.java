package com.matrix.client.mixins;

import com.matrix.client.categories.misc.OpSec;
import net.minecraft.client.ClientBrandRetriever;
import net.minecraft.client.network.ClientLoginNetworkHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Mixin({ClientLoginNetworkHandler.class})
public abstract class MixinClientLoginNetworkHandler {
   @Redirect(
      method = {"onSuccess"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/client/ClientBrandRetriever;getClientModName()Ljava/lang/String;"
      )
   )
   private static String matrix$spoofBrand() {
      OpSec opSec = OpSec.getInstance();
      if (opSec != null && opSec.isVanillaBrand()) {
         return "vanilla";
      }

      return ClientBrandRetriever.getClientModName();
   }
}

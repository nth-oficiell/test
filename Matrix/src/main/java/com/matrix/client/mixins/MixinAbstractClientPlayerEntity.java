package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import com.matrix.client.categories.misc.Capes;
import com.matrix.client.categories.misc.SkinProtect;
import com.matrix.client.categories.visuals.SkinChanger;
import com.matrix.client.utils.EmitVertex;
import com.matrix.client.utils.SubmitMatrixApi;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset.Texture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;

@Mixin({AbstractClientPlayer.class})
public class MixinAbstractClientPlayerEntity implements SubmitMatrixApi {
   @Unique
   private EmitVertex matrix$capeFrame;

   @Override
   public EmitVertex matrix$capeFrame() {
      return this.matrix$capeFrame;
   }

   @Override
   public void matrix$capeFrame(EmitVertex matrixcapeFrame) {
      this.matrix$capeFrame = matrixcapeFrame;
   }

   @Inject(
      method = {"method_52814()Lnet/minecraft/class_8685;"},
      at = {@At("RETURN")},
      cancellable = true
   )
   private void matrixCosmeticsOverride(CallbackInfoReturnable<PlayerSkin> callbackInfoReturnable) {
      AbstractClientPlayer self = (AbstractClientPlayer)((net.minecraft.client.player.AbstractClientPlayer) (Object) (this));
      PlayerSkin orig = (PlayerSkin)callbackInfoReturnable.getReturnValue();
      if (orig != null) {
         PlayerSkin skin = SkinProtect.getMatrixclientInstance(self);
         if (skin == null) {
            skin = SkinChanger.getOverride(self);
         }

         Identifier cape = Capes.getIdentifierInstance(self);
         if (skin != null || cape != null) {
            Texture body = skin != null ? skin.body() : orig.body();
            PlayerModelType model = skin != null ? skin.model() : orig.model();
            Texture capeAsset = cape != null ? Capes.getIfAbsent(cape) : orig.cape();
            callbackInfoReturnable.setReturnValue(PlayerSkin.insecure(body, capeAsset, orig.elytra(), model));
         }
      }
   }
}

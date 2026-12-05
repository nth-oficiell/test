package com.matrix.client.mixins;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.resource.server.ServerResourcePackLoader;
import net.minecraft.text.Text;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * "Failed to download the server's resource pack" alone says nothing: the real cause (bad URL,
 * HTTP status, timeout, rejected pack) is only in the log. This prints it in chat so the player
 * can send the line instead of guessing whether the mod is involved.
 */
@Mixin({ServerResourcePackLoader.class})
public class MixinServerResourcePackLoader {
   @Inject(
      method = {"onReloadFailure()V"},
      at = {@At("HEAD")}
   )
   private void matrixReportPackFailure(CallbackInfo callbackInfo) {
      report("le pack de ressources du serveur a echoue");
   }

   @Inject(
      method = {"onForcedReloadFailure()V"},
      at = {@At("HEAD")}
   )
   private void matrixReportForcedPackFailure(CallbackInfo callbackInfo) {
      report("le pack de ressources du serveur a echoue (rechargement force)");
   }

   private static void report(String line) {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client != null && client.player != null) {
         client.player.sendMessage(
            Text.literal("\u00a7b[Matrix]\u00a7r "
               + line
               + " \u2014 la cause exacte (URL, code HTTP, timeout) est dans le log ; elle ne vient pas des modules du client"),
            false
         );
      }
   }
}

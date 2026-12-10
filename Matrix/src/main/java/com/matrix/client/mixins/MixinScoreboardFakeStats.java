package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.donutsmp.FakeStats;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.scores.Objective;
import ai.auth.ModuleRegistry;

@Mixin({Gui.class})
public class MixinScoreboardFakeStats {
   private static final String SIDEBAR = "renderScoreboardSidebar(Lnet/minecraft/client/gui/DrawContext;Lnet/minecraft/scoreboard/ScoreboardObjective;)V";

   @Inject(
      method = {"method_1757(Lnet/minecraft/class_332;Lnet/minecraft/class_266;)V"},
      at = {@At("HEAD")}
   )
   private void matrix_beginSidebar(GuiGraphicsExtractor drawContext, Objective scoreboardObjective, CallbackInfo callbackInfo) {
      FakeStats fs = fakeStats();
      if (fs != null) {
         fs.resetLineCounters();
      }
   }

   @WrapOperation(
      method = {"method_1757(Lnet/minecraft/class_332;Lnet/minecraft/class_266;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_327;method_27525(Lnet/minecraft/class_5348;)I",
         ordinal = 1
      ),
      require = 0
   )
   private int matrix_lineWidth(Font textRenderer, FormattedText stringVisitable, Operation<Integer> original) {
      FakeStats fs = fakeStats();
      if (fs != null && stringVisitable instanceof Component t) {
         try {
            return textRenderer.width(fs.rewriteLineFirstPass(t));
         } catch (Exception e) {
         }
      }

      return original.call(textRenderer, stringVisitable);
   }

   @ModifyArg(
      method = {"method_1757(Lnet/minecraft/class_332;Lnet/minecraft/class_266;)V"},
      at = @At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_332;method_51439(Lnet/minecraft/class_327;Lnet/minecraft/class_2561;IIIZ)V",
         ordinal = 1
      ),
      index = 1,
      require = 0
   )
   private Component matrix_lineText(Component matrix_lineText) {
      FakeStats fs = fakeStats();
      if (fs != null) {
         try {
            return fs.rewriteLineSecondPass(matrix_lineText);
         } catch (Exception e) {
         }
      }

      return matrix_lineText;
   }

   private static FakeStats fakeStats() {
      FakeStats fs = (FakeStats)ModuleRegistry.getModule(FakeStats.class);
      return fs != null && fs.isEnabled() ? fs : null;
   }
}

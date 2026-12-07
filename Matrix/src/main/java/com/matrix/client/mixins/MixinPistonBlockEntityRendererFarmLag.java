package com.matrix.client.mixins;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import com.matrix.client.categories.visuals.NoFarmLag;
import net.minecraft.client.renderer.blockentity.PistonHeadRenderer;
import net.minecraft.client.renderer.blockentity.state.PistonHeadRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer.CrumblingOverlay;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.phys.Vec3;

@Mixin({PistonHeadRenderer.class})
public class MixinPistonBlockEntityRendererFarmLag {
   @Inject(
      method = {"method_74380(Lnet/minecraft/class_2669;Lnet/minecraft/class_11968;FLnet/minecraft/class_243;Lnet/minecraft/class_11683$class_11792;)V"},
      at = {@At("TAIL")}
   )
   private void matrix$noFarmLagSnapPiston(
      PistonMovingBlockEntity pistonBlockEntity, PistonHeadRenderState pistonBlockEntityRenderState, float matrixnoFarmValue, Vec3 vec, CrumblingOverlay crumblingOverlayCommand, CallbackInfo callbackInfo
   ) {
      NoFarmLag module = NoFarmLag.getNoFarmLag();
      if (module != null && module.isPistons()) {
         pistonBlockEntityRenderState.xOffset = 0.0F;
         pistonBlockEntityRenderState.yOffset = 0.0F;
         pistonBlockEntityRenderState.zOffset = 0.0F;
      }
   }
}

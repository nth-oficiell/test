package com.matrix.client.mixins;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import com.matrix.client.categories.visuals.NoFarmLag;
import net.minecraft.client.renderer.chunk.SectionCompiler;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;

@Mixin({SectionCompiler.class})
public class MixinSectionBuilderFarmLag {
   @WrapOperation(
      method = {"method_60904(Lnet/minecraft/class_4076;Lnet/minecraft/class_853;Lnet/minecraft/class_8251;Lnet/minecraft/class_750;)Lnet/minecraft/class_9810$class_9811;"},
      at = {@At(
         value = "INVOKE",
         target = "Lnet/minecraft/class_2680;method_26217()Lnet/minecraft/class_2464;"
      )}
   )
   private RenderShape matrix$noFarmLagRedstone(BlockState blockState, Operation<RenderShape> operation) {
      return NoFarmLag.canRedstoneTorch(blockState) ? RenderShape.INVISIBLE : (RenderShape)operation.call(new Object[]{blockState});
   }
}

package com.matrix.client.mixins;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({AbstractContainerScreen.class})
public interface AccessorHandledScreen {
   @Accessor("leftPos")
   int matrixX();

   @Accessor("topPos")
   int matrixY();

   @Accessor("imageWidth")
   int matrixBackgroundWidth();
}

package com.matrix.client.mixins;

import com.mojang.blaze3d.platform.InputConstants.Key;
import net.minecraft.client.KeyMapping;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin({KeyMapping.class})
public interface AccessorKeyBinding {
   @Accessor("key")
   Key getBoundKey();

   @Accessor("isDown")
   void setPressedRaw(boolean pressedRawFlag);

   @Accessor("isDown")
   boolean getPressedRaw();

   @Accessor("clickCount")
   int matrixGetTimesPressed();

   @Accessor("clickCount")
   void matrixSetTimesPressed(int matrixPressedValue);
}

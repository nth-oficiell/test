package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import net.minecraft.client.gui.DrawContext;

/**
 * Cinematic mode: animated letterbox bars, an eased field of view, the HUD out of the
 * shot and vanilla smooth camera, so kills can be recorded straight to a clip.
 */
public class Cinematic extends Module {
   private final DoubleSetting bars = new DoubleSetting("Bar Height", "Letterbox thickness in pixels", 18.0, 0.0, 48.0, 1.0);
   private final BooleanSetting fovOn = new BooleanSetting("Cinematic FOV", "Ease the field of view instead of the vanilla one", true);
   private final DoubleSetting fovTarget = new DoubleSetting("FOV", "Field of view while cinematic is on", 70.0, 30.0, 140.0, 1.0);
   private final BooleanSetting hideHud = new BooleanSetting("Hide HUD", "Hide the HUD while cinematic is on", true);
   private final BooleanSetting smoothCamera = new BooleanSetting("Smooth Camera", "Vanilla smooth camera while cinematic is on", true);
   private float open;
   private float fov = -1.0F;
   private long lastNanos;
   private long lastFovNanos;
   private boolean savedHud;
   private boolean savedSmooth;

   public Cinematic() {
      super("Cinematic", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.bars, this.fovOn, this.fovTarget, this.hideHud, this.smoothCamera});
   }

   @Override
   protected void onEnable() {
      this.savedHud = mc.options.hudHidden;
      this.savedSmooth = mc.options.smoothCameraEnabled;
      mc.options.hudHidden = this.hideHud.isEnabled() || this.savedHud;
      mc.options.smoothCameraEnabled = this.smoothCamera.isEnabled() || this.savedSmooth;
      this.open = 0.0F;
      this.fov = -1.0F;
      this.lastNanos = 0L;
      this.lastFovNanos = 0L;
   }

   @Override
   protected void onDisable() {
      mc.options.hudHidden = this.savedHud;
      mc.options.smoothCameraEnabled = this.savedSmooth;
      this.open = 0.0F;
      this.fov = -1.0F;
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      long now = System.nanoTime();
      float delta = this.lastNanos == 0L ? 0.016F : Math.min(0.05F, (now - this.lastNanos) / 1.0E9F);
      this.lastNanos = now;
      this.open = this.open + (1.0F - this.open) * (1.0F - (float)Math.exp(-9.0F * delta));
      mc.options.hudHidden = this.hideHud.isEnabled() || this.savedHud;
      int height = Math.round((float)this.bars.getValue() * this.open);
      if (height <= 0) {
         return;
      }

      DrawContext context = tickProgress.drawContext;
      int width = mc.getWindow().getScaledWidth();
      int screenHeight = mc.getWindow().getScaledHeight();
      context.fill(0, 0, width, height, 0xFF000000);
      context.fill(0, screenHeight - height, width, screenHeight, 0xFF000000);
   }

   /** Called from the FOV mixin, after the vanilla value is computed. */
   public float applyFov(float base) {
      if (!this.fovOn.isEnabled()) {
         this.fov = base;
         return base;
      }

      long now = System.nanoTime();
      float delta = this.lastFovNanos == 0L ? 0.016F : Math.min(0.05F, (now - this.lastFovNanos) / 1.0E9F);
      this.lastFovNanos = now;
      if (this.fov <= 0.0F) {
         this.fov = base;
      }

      this.fov = this.fov + ((float)this.fovTarget.getValue() - this.fov) * (1.0F - (float)Math.exp(-7.0F * delta));
      return this.fov;
   }
}

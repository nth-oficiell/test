package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import ai.auth.Module;

/**
 * Tells you when a hit will actually land: the attack cooldown is ready, the target is in
 * reach, and (with Ping Lead) it will still be in reach when your hit reaches the server.
 */
public class HitWindow extends Module {
   private final BooleanSetting bar = new BooleanSetting("Bar", "Cooldown bar under the crosshair", true);
   private final BooleanSetting pingText = new BooleanSetting("Ping", "Show your latency next to the bar", true);
   private final BooleanSetting lead = new BooleanSetting("Ping Lead", "Judge the hit where the target will be after your ping", true);
   private final DoubleSetting range = new DoubleSetting("Range", "Reach used to judge the window", 3.0, 2.0, 6.0, 0.1);
   private float progress;
   private int ping;
   private boolean open;
   private double distance;

   public HitWindow() {
      super("Hit Window", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.bar, this.pingText, this.lead, this.range});
   }

   @Override
   protected void onReset() {
      this.progress = 0.0F;
      this.open = false;
      this.distance = 0.0;
      if (mc.player == null || mc.level == null) {
         return;
      }

      this.progress = mc.player.getAttackStrengthScale(0.5F);
      this.ping = this.latency();
      if (mc.crosshairPickEntity instanceof LivingEntity target && target != mc.player && target.isAlive()) {
         AABB box = target.getBoundingBox();
         if (this.lead.isEnabled() && this.ping > 0) {
            box = box.move(target.getDeltaMovement().scale(this.ping / 50.0));
         }

         Vec3 eye = mc.player.getEyePosition();
         double x = Mth.clamp(eye.x, box.minX, box.maxX);
         double y = Mth.clamp(eye.y, box.minY, box.maxY);
         double z = Mth.clamp(eye.z, box.minZ, box.maxZ);
         this.distance = eye.distanceTo(new Vec3(x, y, z));
         this.open = this.progress >= 0.92F && this.distance <= this.range.getValue();
      }
   }

   private int latency() {
      if (mc.getConnection() == null || mc.player == null) {
         return 0;
      }

      PlayerInfo entry = mc.getConnection().getPlayerInfo(mc.player.getUUID());
      return entry == null ? 0 : Math.max(0, entry.getLatency());
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (mc.player == null || mc.getWindow() == null) {
         return;
      }

      GuiGraphicsExtractor context = tickProgress.drawContext;
      int centerX = mc.getWindow().getGuiScaledWidth() / 2;
      int centerY = mc.getWindow().getGuiScaledHeight() / 2;
      int width = 44;
      int height = 3;

      if (this.bar.isEnabled()) {
         int x = centerX - width / 2;
         int y = centerY + 13;
         context.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0x99120B14);
         int fill = Mth.floor(Mth.clamp(this.progress, 0.0F, 1.0F) * width);
         context.fill(x, y, x + fill, y + height, this.open ? 0xFF3BE07A : 0xFFE0B13B);
         if (this.open) {
            String text = "HIT";
            context.text(
               mc.font, text, centerX - mc.font.width(text) / 2, centerY - 20, 0xFF3BE07A, true
            );
         }

         if (this.pingText.isEnabled()) {
            String text = this.ping + "ms";
            context.text(mc.font, text, x + width + 4, y - 3, 0xFF9C8F8F, false);
         }
      }
   }
}

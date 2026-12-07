package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.player.PlayerInventory;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;

/**
 * Counts the consumables that keep you alive in a fight (totems, enchanted gaps, pearls) and
 * tells you whether you are actually ready to take one.
 */
public class FightReady extends Module {
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Readiness line above the hotbar", true);
   private final DoubleSetting minTotems = new DoubleSetting("Min Totems", "Totems needed to be ready", 2.0, 1.0, 9.0, 1.0);
   private final DoubleSetting minGaps = new DoubleSetting("Min Gaps", "Enchanted golden apples needed to be ready", 8.0, 1.0, 64.0, 1.0);
   private int totems;
   private int gaps;
   private int pearls;

   public FightReady() {
      super("Fight Ready", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.hud, this.minTotems, this.minGaps});
   }

   @Override
   protected void onReset() {
      this.totems = 0;
      this.gaps = 0;
      this.pearls = 0;
      if (mc.player == null) {
         return;
      }

      PlayerInventory inventory = mc.player.getInventory();

      // 36 main slots only: the offhand is counted below, and size() already includes it.
      for (int i = 0; i < 36; i++) {
         ItemStack stack = inventory.getStack(i);
         if (stack.isEmpty()) {
            continue;
         }

         if (stack.isOf(Items.TOTEM_OF_UNDYING)) {
            this.totems += stack.getCount();
         } else if (stack.isOf(Items.ENCHANTED_GOLDEN_APPLE)) {
            this.gaps += stack.getCount();
         } else if (stack.isOf(Items.ENDER_PEARL)) {
            this.pearls += stack.getCount();
         }
      }

      if (mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING)) {
         this.totems++;
      }
   }

   private boolean ready() {
      return this.totems >= this.minTotems.getValue() && this.gaps >= this.minGaps.getValue();
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || mc.player == null) {
         return;
      }

      DrawContext context = tickProgress.drawContext;
      boolean ready = this.ready();
      String status = ready ? "READY" : this.totems < this.minTotems.getValue() ? "LOW TOTEMS" : "LOW GAPS";
      int accent = ready ? 0xFF3BE07A : this.totems < this.minTotems.getValue() ? 0xFFE0574B : 0xFFE0B13B;
      String counts = this.totems + " totems · " + this.gaps + " gaps · " + this.pearls + " pearls";
      int width = 22 + mc.textRenderer.getWidth(status) + 8 + mc.textRenderer.getWidth(counts);
      int x = mc.getWindow().getScaledWidth() / 2 - width / 2;
      int y = mc.getWindow().getScaledHeight() - 60;
      context.fill(x, y, x + width, y + 13, 0xCC160B0B);
      context.drawText(mc.textRenderer, status, x + 6, y + 3, accent, false);
      context.drawText(mc.textRenderer, counts, x + 14 + mc.textRenderer.getWidth(status), y + 3, 0xFFD7DCE2, false);
   }
}

package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.HudCard;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import ai.auth.Module;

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

      Inventory inventory = mc.player.getInventory();

      // 36 main slots only: the offhand is counted below, and size() already includes it.
      for (int i = 0; i < 36; i++) {
         ItemStack stack = inventory.getItem(i);
         if (stack.isEmpty()) {
            continue;
         }

         if (stack.is(Items.TOTEM_OF_UNDYING)) {
            this.totems += stack.getCount();
         } else if (stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
            this.gaps += stack.getCount();
         } else if (stack.is(Items.ENDER_PEARL)) {
            this.pearls += stack.getCount();
         }
      }

      if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) {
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

      GuiGraphicsExtractor context = tickProgress.drawContext;
      boolean ready = this.ready();
      String status = ready ? "READY" : this.totems < this.minTotems.getValue() ? "LOW TOTEMS" : "LOW GAPS";
      int accent = ready ? HudCard.READY : this.totems < this.minTotems.getValue() ? HudCard.BAD : HudCard.WARN;
      String counts = this.totems + " totems · " + this.gaps + " gaps · " + this.pearls + " pearls";
      int width = Math.max(176, HudCard.textWidth(counts) + 14);
      int height = 38;
      int x = mc.getWindow().getGuiScaledWidth() / 2 - width / 2;
      int y = mc.getWindow().getGuiScaledHeight() - 62;
      HudCard.panel(context, x, y, width, height, accent);
      HudCard.header(context, x, y, width, "FIGHT READY", status, accent);
      HudCard.value(context, x + 7, y + 21, counts, HudCard.TEXT);
      float totemProgress = this.minTotems.getValue() <= 0 ? 1.0F : (float)(this.totems / this.minTotems.getValue());
      float gapProgress = this.minGaps.getValue() <= 0 ? 1.0F : (float)(this.gaps / this.minGaps.getValue());
      HudCard.bar(context, x + 7, y + 32, width - 14, Math.min(totemProgress, gapProgress), accent);
   }
}

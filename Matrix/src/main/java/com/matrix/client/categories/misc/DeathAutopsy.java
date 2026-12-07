package com.matrix.client.categories.misc;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.entity.Entity;
import net.minecraft.entity.damage.DamageSource;
import net.minecraft.item.Items;
import net.minecraft.text.Text;

/**
 * Keeps the last five seconds of your health events and, when you die, shows what actually
 * happened: every hit with its attacker, your heals, totem pops, and a one-line summary.
 */
public class DeathAutopsy extends Module {
   private static final long WINDOW_MS = 5000L;
   private final BooleanSetting hud = new BooleanSetting("HUD", "Show the timeline after your death", true);
   private final BooleanSetting chat = new BooleanSetting("Chat Summary", "Print a one-line summary when you die", true);
   private final List<Event> events = new ArrayList<>();
   private final List<Event> frozen = new ArrayList<>();
   private float lastHealth = -1.0F;
   private boolean lastTotem;
   private boolean wasDead;
   private long deathAt;
   private int hits;
   private double damage;
   private int pops;

   public DeathAutopsy() {
      super("Death Autopsy", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.hud, this.chat});
   }

   @Override
   protected void onDisable() {
      this.events.clear();
      this.frozen.clear();
      this.deathAt = 0L;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         return;
      }

      long now = System.currentTimeMillis();
      float health = mc.player.getHealth();
      boolean dead = mc.player.isDead() || health <= 0.0F;
      boolean totem = mc.player.getOffHandStack().isOf(Items.TOTEM_OF_UNDYING) || mc.player.getMainHandStack().isOf(Items.TOTEM_OF_UNDYING);
      if (this.lastHealth < 0.0F) {
         // First tick after enable/world change: no previous value, so the full health is not a heal.
         this.lastHealth = health;
         this.lastTotem = totem;
         this.wasDead = dead;
         return;
      }


      if (!this.wasDead) {
         float delta = health - this.lastHealth;
         if (delta <= -0.4F) {
            this.events.add(new Event(now, Type.DAMAGE, -delta, attacker()));
         } else if (delta >= 0.4F) {
            this.events.add(new Event(now, Type.HEAL, delta, ""));
         }

         if (this.lastTotem && !totem) {
            this.events.add(new Event(now, Type.TOTEM, 0.0, ""));
         }
      }

      if (dead && !this.wasDead) {
         this.freeze(now);
      }

      if (!dead) {
         this.trim(now);
         if (this.deathAt > 0L && now - this.deathAt > 12000L) {
            this.frozen.clear();
            this.deathAt = 0L;
         }
      }

      this.wasDead = dead;
      this.lastHealth = health;
      this.lastTotem = totem;
   }

   private String attacker() {
      DamageSource source = mc.player.getRecentDamageSource();
      if (source == null) {
         return "";
      }

      Entity entity = source.getAttacker();
      return entity == null ? "" : entity.getName().getString();
   }

   private void freeze(long now) {
      this.frozen.clear();
      this.deathAt = now;
      this.hits = 0;
      this.damage = 0.0;
      this.pops = 0;

      for (Event event : this.events) {
         if (now - event.ms <= WINDOW_MS) {
            this.frozen.add(event);
            if (event.type == Type.DAMAGE) {
               this.hits++;
               this.damage += event.amount;
            } else if (event.type == Type.TOTEM) {
               this.pops++;
            }
         }
      }

      if (this.chat.isEnabled()) {
         String last = "";
         for (int i = this.frozen.size() - 1; i >= 0; i--) {
            if (this.frozen.get(i).type == Type.DAMAGE && !this.frozen.get(i).who.isEmpty()) {
               last = this.frozen.get(i).who;
               break;
            }
         }

         String summary = String.format(
            "§7%d coup%s · §c%.1f dmg§7 · §e%d pop§7%s",
            this.hits,
            this.hits == 1 ? "" : "s",
            this.damage,
            this.pops,
            last.isEmpty() ? "" : " · §f" + last
         );
         mc.inGameHud.getChatHud().addMessage(Text.literal("§8[§cAutopsie§8] " + summary));
      }
   }

   private void trim(long now) {
      this.events.removeIf(event -> now - event.ms > WINDOW_MS);
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || this.deathAt == 0L || this.frozen.isEmpty() || mc.player == null) {
         return;
      }

      DrawContext context = tickProgress.drawContext;
      int width = 214;
      int rows = Math.min(8, this.frozen.size());
      int height = 30 + rows * 11;
      int x = 6;
      int y = 80;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFFE0574B);
      context.drawText(mc.textRenderer, "AUTOPSIE", x + 6, y + 5, 0xFFE0574B, false);
      String summary = String.format("%d coups · %.1f dmg · %d pop", this.hits, this.damage, this.pops);
      context.drawText(mc.textRenderer, summary, x + width - 6 - mc.textRenderer.getWidth(summary), y + 5, 0xFF9AA3AD, false);
      context.drawText(mc.textRenderer, "5 dernières secondes", x + 6, y + 17, 0xFF9C8F8F, false);

      for (int i = 0; i < rows; i++) {
         Event event = this.frozen.get(this.frozen.size() - rows + i);
         String time = String.format("%.1fs", (event.ms - this.deathAt) / 1000.0);
         context.drawText(mc.textRenderer, time, x + 6, y + 30 + i * 11, 0xFF9C8F8F, false);
         String text;
         int color;
         switch (event.type) {
            case DAMAGE:
               text = String.format("-%.1f  %s", event.amount, event.who);
               color = 0xFFE0574B;
               break;
            case HEAL:
               text = String.format("+%.1f  heal", event.amount);
               color = 0xFF3BE07A;
               break;
            default:
               text = "TOTEM POP";
               color = 0xFFF2C14E;
         }

         context.drawText(mc.textRenderer, text, x + 48, y + 30 + i * 11, color, false);
      }
   }

   private enum Type {
      DAMAGE,
      HEAL,
      TOTEM;
   }

   private static final class Event {
      private final long ms;
      private final Type type;
      private final double amount;
      private final String who;

      Event(long ms, Type type, double amount, String who) {
         this.ms = ms;
         this.type = type;
         this.amount = amount;
         this.who = who;
      }
   }
}

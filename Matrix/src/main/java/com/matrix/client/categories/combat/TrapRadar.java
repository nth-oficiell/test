package com.matrix.client.categories.combat;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;

/**
 * Watches the blocks around you for anything new: obsidian on your head, blocks closing a
 * hole, a wall going up behind you. It names the direction, the block and the player most
 * likely to have placed it, and warns in chat.
 */
public class TrapRadar extends Module {
   private final DoubleSetting radius = new DoubleSetting("Radius", "Horizontal blocks watched around you", 4.0, 2.0, 6.0, 1.0);
   private final DoubleSetting window = new DoubleSetting("Window", "Seconds a placed block stays in the alert", 2.0, 0.5, 5.0, 0.5);
   private final BooleanSetting chat = new BooleanSetting("Chat Alert", "Print the alert in chat", true);
   private final BooleanSetting hud = new BooleanSetting("HUD", "Show the alert card at the top of the screen", true);
   private final Map<BlockPos, Block> snapshot = new HashMap<>();
   private final ArrayDeque<Placed> placed = new ArrayDeque<>();
   private long lastScan;
   private long lastChat;
   private Object world;

   public TrapRadar() {
      super("Trap Radar", IconsPngType.COMBAT);
      this.addSettings(new ConfigSetting[]{this.radius, this.window, this.chat, this.hud});
   }

   @Override
   protected void onDisable() {
      this.snapshot.clear();
      this.placed.clear();
      this.world = null;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.level == null) {
         this.snapshot.clear();
         this.placed.clear();
         return;
      }

      if (this.world != mc.level) {
         this.world = mc.level;
         this.snapshot.clear();
         this.placed.clear();
      }

      long now = System.currentTimeMillis();
      this.prune(now);
      if (now - this.lastScan < 100L) {
         return;
      }

      this.lastScan = now;
      this.scan(now);
   }

   private void scan(long now) {
      BlockPos origin = mc.player.blockPosition();
      int r = (int)this.radius.getValue();
      Map<BlockPos, Block> current = new HashMap<>();

      for (int dx = -r; dx <= r; dx++) {
         for (int dy = -2; dy <= 3; dy++) {
            for (int dz = -r; dz <= r; dz++) {
               BlockPos pos = origin.offset(dx, dy, dz);
               Block block = mc.level.getBlockState(pos).getBlock();
               current.put(pos, block);
               if (block == Blocks.AIR) {
                  continue;
               }

               Block previous = this.snapshot.get(pos);
               if (previous == Blocks.AIR && !this.isOwnBlock(pos, dy)) {
                  this.placed.addLast(new Placed(pos.immutable(), block, direction(pos, dy), now));
               }
            }
         }
      }

      this.snapshot.clear();
      this.snapshot.putAll(current);

      if (!this.placed.isEmpty() && now - this.lastChat > 1200L) {
         this.lastChat = now;
         if (this.chat.isEnabled()) {
            Placed last = this.placed.peekLast();
            String who = this.nearbyPlayer(pos(last));
            mc.gui
               .getChat()
               .addClientSystemMessage(
                  Component.literal("§8[§cTrap Radar§8] §7" + (this.placed.size() >= 3 ? "§cTRAP §7" : "") + last.direction + " · " + name(last.block) + (who == null ? "" : " · " + who))
               );
         }
      }
   }

   private boolean isOwnBlock(BlockPos pos, int dy) {
      return mc.player.swinging && pos.distToCenterSqr(mc.player.position()) < 6.25;
   }

   private void prune(long now) {
      long lifetime = (long)(this.window.getValue() * 1000.0);
      Iterator<Placed> iterator = this.placed.iterator();

      while (iterator.hasNext()) {
         if (now - iterator.next().ms > lifetime) {
            iterator.remove();
         }
      }
   }

   private String nearbyPlayer(BlockPos pos) {
      AbstractClientPlayer nearest = null;
      double best = 64.0;

      for (AbstractClientPlayer player : mc.level.players()) {
         if (player == mc.player) {
            continue;
         }

         double distance = player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
         if (distance < best) {
            best = distance;
            nearest = player;
         }
      }

      return nearest == null ? null : nearest.getName().getString();
   }

   private static BlockPos pos(Placed placed) {
      return placed.pos;
   }

   private static String direction(BlockPos pos, int dy) {
      double dx = pos.getX() + 0.5 - mc.player.getX();
      double dz = pos.getZ() + 0.5 - mc.player.getZ();
      double yaw = Math.toRadians(mc.player.getYRot());
      double forward = dx * -Math.sin(yaw) + dz * Math.cos(yaw);
      double right = dx * Math.cos(yaw) + dz * Math.sin(yaw);
      if (dy >= 2) {
         return "above";
      }

      if (dy <= -2) {
         return "below";
      }

      return Math.abs(forward) >= Math.abs(right) ? (forward > 0.0 ? "front" : "back") : (right > 0.0 ? "right" : "left");
   }

   private static String name(Block block) {
      String path = BuiltInRegistries.BLOCK.getKey(block).getPath();
      return path.replace('_', ' ');
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || this.placed.isEmpty() || mc.player == null) {
         return;
      }

      GuiGraphicsExtractor context = tickProgress.drawContext;
      int width = 210;
      int rows = Math.min(3, this.placed.size());
      int height = 16 + rows * 11;
      int x = mc.getWindow().getGuiScaledWidth() / 2 - width / 2;
      int y = 6;
      boolean trap = this.placed.size() >= 3;
      int accent = trap ? 0xFFE0574B : 0xFFE0B13B;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, accent);
      context.text(mc.font, trap ? "TRAP" : "BLOCK PLACED", x + 6, y + 5, accent, false);
      String count = this.placed.size() + "×";
      context.text(mc.font, count, x + width - 6 - mc.font.width(count), y + 5, 0xFF9C8F8F, false);

      int i = 0;

      for (Placed placed : this.placed) {
         if (i >= rows) {
            break;
         }

         String who = this.nearbyPlayer(placed.pos);
         String line = placed.direction + " · " + name(placed.block) + (who == null ? "" : " · " + who);
         context.text(mc.font, line, x + 6, y + 16 + i * 11, 0xFFF2F7FA, false);
         i++;
      }
   }

   private static final class Placed {
      private final BlockPos pos;
      private final Block block;
      private final String direction;
      private final long ms;

      Placed(BlockPos pos, Block block, String direction, long ms) {
         this.pos = pos;
         this.block = block;
         this.direction = direction;
         this.ms = ms;
      }
   }
}

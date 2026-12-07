package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.utils.CrystalDamage;
import com.matrix.client.utils.IconsPngType;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.entity.LivingEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

/**
 * Crystal damage field: for every obsidian or bedrock spot around you, estimates the damage a
 * crystal placed there would deal to the closest enemy and to you, and paints the spot with the
 * result. It only shows numbers: nothing is placed.
 */
public class CrystalField extends Module {
   private final DoubleSetting radius = new DoubleSetting("Radius", "Blocks around you scanned for crystal spots", 5.0, 3.0, 8.0, 1.0);
   private final DoubleSetting enemyRange = new DoubleSetting("Enemy Range", "Closest enemy searched for", 10.0, 4.0, 20.0, 1.0);
   private final DoubleSetting minNet = new DoubleSetting("Min Net", "Damage advantage needed to paint a spot green", 4.0, 1.0, 12.0, 0.5);
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "List the best spots", true);
   private final IntegerSetting rows = new IntegerSetting("Rows", "Spots listed in the card", 3, 1, 6, 1);
   private final List<Spot> spots = new ArrayList<>();
   private int counter;
   private LivingEntity target;

   public CrystalField() {
      super("Crystal Field", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.radius, this.enemyRange, this.minNet, this.hud, this.rows});
   }

   @Override
   protected void onDisable() {
      this.spots.clear();
      this.counter = 0;
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         this.spots.clear();
         return;
      }

      if (this.counter++ % 10 != 0) {
         return;
      }

      this.target = this.findTarget();
      this.spots.clear();
      BlockPos origin = mc.player.getBlockPos();
      int r = (int)this.radius.getValue();

      for (int dx = -r; dx <= r; dx++) {
         for (int dy = -2; dy <= 3; dy++) {
            for (int dz = -r; dz <= r; dz++) {
               BlockPos pos = origin.add(dx, dy, dz);
               BlockState state = mc.world.getBlockState(pos);
               if (!state.isOf(Blocks.OBSIDIAN) && !state.isOf(Blocks.BEDROCK)) {
                  continue;
               }

               if (!mc.world.getBlockState(pos.up()).isAir()) {
                  continue;
               }

               Vec3d center = Vec3d.ofBottomCenter(pos.up());
               float self = CrystalDamage.estimate(center, mc.player);
               float enemy = this.target == null ? 0.0F : CrystalDamage.estimate(center, this.target);
               this.spots.add(new Spot(center, self, enemy, this.target == null ? "" : this.target.getName().getString()));
            }
         }
      }

      this.spots.sort(Comparator.comparingDouble(spot -> -(spot.enemy - spot.self)));
      while (this.spots.size() > 16) {
         this.spots.remove(this.spots.size() - 1);
      }
   }

   private LivingEntity findTarget() {
      LivingEntity best = null;
      double bestDistance = this.enemyRange.getValue() * this.enemyRange.getValue();

      for (AbstractClientPlayerEntity player : mc.world.getPlayers()) {
         if (player == mc.player || !player.isAlive() || com.matrix.client.config.FriendNameStore.canFlag(player)) {
            continue;
         }

         double distance = mc.player.getEntityPos().squaredDistanceTo(player.getEntityPos());
         if (distance < bestDistance) {
            bestDistance = distance;
            best = player;
         }
      }

      return best;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.player == null || mc.world == null || this.spots.isEmpty()) {
         return;
      }

      Camera camera = mc.gameRenderer.getCamera();
      if (camera == null) {
         return;
      }

      Vec3d cameraPos = camera.getCameraPos();
      Matrix4f matrix = queueCommand.matrices.peek().getPositionMatrix();
      VertexConsumer buffer = VertexBuilderUtils.getBufferIMMEDIATE();

      for (Spot spot : this.spots) {
         int color = this.color(spot);
         float x = (float)(spot.center.x - cameraPos.x);
         float y = (float)(spot.center.y - cameraPos.y) + 0.03F;
         float z = (float)(spot.center.z - cameraPos.z);
         float size = 0.42F;
         VertexBuilderUtils.handleVertexColor(
            buffer, matrix, x - size, y, z - size, color, x + size, y, z - size, color, x + size, y, z + size, color, x - size, y, z + size, color
         );
      }
   }

   private int color(Spot spot) {
      double net = spot.enemy - spot.self;
      if (net >= this.minNet.getValue() && spot.self <= 6.0F) {
         return 0xB03BE07A;
      }

      return net > 0.0 ? 0xB0E0B13B : 0xB0E0574B;
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || mc.player == null || this.spots.isEmpty()) {
         return;
      }

      DrawContext context = tickProgress.drawContext;
      int count = Math.min(this.rows.getValue(), this.spots.size());
      int width = 206;
      int height = 16 + count * 11;
      int x = mc.getWindow().getScaledWidth() - width - 6;
      int y = 250;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFF3BE0FF);
      context.drawText(mc.textRenderer, "CRYSTAL FIELD", x + 6, y + 5, 0xFF3BE0FF, false);
      String target = this.spots.get(0).name;
      if (target.isEmpty()) {
         target = "no target";
      }
      context.drawText(mc.textRenderer, target, x + width - 6 - mc.textRenderer.getWidth(target), y + 5, 0xFF9C8F8F, false);

      for (int i = 0; i < count; i++) {
         Spot spot = this.spots.get(i);
         int rowY = y + 16 + i * 11;
         String hit = String.format("%.1f", spot.enemy);
         String self = String.format("%.1f self", spot.self);
         String distance = Math.round(mc.player.getEntityPos().distanceTo(spot.center)) + "m";
         context.drawText(mc.textRenderer, hit, x + 6, rowY, 0xFFE0574B, false);
         context.drawText(mc.textRenderer, self, x + 34, rowY, 0xFF9C8F8F, false);
         context.drawText(mc.textRenderer, distance, x + width - 6 - mc.textRenderer.getWidth(distance), rowY, 0xFFA39A8E, false);
      }
   }

   private static final class Spot {
      private final Vec3d center;
      private final float self;
      private final float enemy;
      private final String name;

      Spot(Vec3d center, float self, float enemy, String name) {
         this.center = center;
         this.self = self;
         this.enemy = enemy;
         this.name = name;
      }
   }
}

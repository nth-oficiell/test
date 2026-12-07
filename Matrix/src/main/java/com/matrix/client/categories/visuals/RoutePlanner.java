package com.matrix.client.categories.visuals;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.gui.TickProgress;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.utils.IconsPngType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import ai.auth.Module;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Camera;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

/**
 * Draws a route through the saved Waypoints: the stops are ordered as a nearest-neighbour
 * tour from your position, and the path is drawn on the terrain as a glowing line with the
 * legs and walking time in a small card.
 */
public class RoutePlanner extends Module {
   private static final int LINE = 0xC83BE0FF;
   private static final int STOP = 0xD9F2C14E;
   private final BooleanSetting showLine = new BooleanSetting("Line", "Draw the route on the ground", true);
   private final BooleanSetting followTerrain = new BooleanSetting("Follow Terrain", "Hug the surface instead of a straight line", true);
   private final BooleanSetting hud = new BooleanSetting("Show HUD", "Legs and walking time in the top-right corner", true);
   private final DoubleSetting width = new DoubleSetting("Line Width", "Width of the route line in blocks", 0.09, 0.02, 0.4, 0.01);
   private final DoubleSetting lift = new DoubleSetting("Lift", "Height above the ground", 0.06, 0.0, 1.0, 0.01);
   private final List<Vec3> route = new ArrayList<>();
   private final List<String> legs = new ArrayList<>();
   private double total;
   private long lastBuild;

   public RoutePlanner() {
      super("Route Planner", IconsPngType.VISUAL);
      this.addSettings(new ConfigSetting[]{this.showLine, this.followTerrain, this.hud, this.width, this.lift});
   }

   @Override
   protected void onReset() {
      this.build();
   }

   private void build() {
      long now = System.currentTimeMillis();
      if (now - this.lastBuild < 400L) {
         return;
      }

      this.lastBuild = now;
      this.route.clear();
      this.legs.clear();
      this.total = 0.0;
      if (mc.player == null || mc.level == null) {
         return;
      }

      List<Waypoints.Waypoint> remaining = new ArrayList<>(Waypoints.snapshot());
      Vec3 from = mc.player.position();

      while (!remaining.isEmpty()) {
         int best = 0;
         double bestDistance = Double.MAX_VALUE;

         for (int i = 0; i < remaining.size(); i++) {
            double distance = from.distanceToSqr(remaining.get(i).getVec3d());
            if (distance < bestDistance) {
               bestDistance = distance;
               best = i;
            }
         }

         Waypoints.Waypoint next = remaining.remove(best);
         double distance = Math.sqrt(bestDistance);
         this.total += distance;
         this.legs.add(next.name() + "  " + Math.round(distance) + "m");
         this.route.add(new Vec3(next.x(), next.y(), next.z()));
         from = next.getVec3d();
      }
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (!this.showLine.isEnabled() || mc.player == null || mc.level == null || this.route.isEmpty()) {
         return;
      }

      Camera camera = mc.gameRenderer.getMainCamera();
      if (camera == null) {
         return;
      }

      Vec3 cameraPos = camera.position();
      Matrix4f matrix = queueCommand.matrices.last().pose();
      VertexConsumer buffer = VertexBuilderUtils.getBufferIMMEDIATE();
      Vec3 previous = mc.player.position();

      for (Vec3 point : this.route) {
         this.drawSegment(buffer, matrix, cameraPos, previous, point, LINE);
         previous = point;
      }

      for (Vec3 point : this.route) {
         float x = (float)(point.x - cameraPos.x);
         float y = (float)(this.terrainY(point.x, point.z) - cameraPos.y);
         float z = (float)(point.z - cameraPos.z);
         float size = 0.22F;
         VertexBuilderUtils.handleVertexColor(
            buffer, matrix, x - size, y, z - size, STOP, x + size, y, z - size, STOP, x + size, y, z + size, STOP, x - size, y, z + size, STOP
         );
      }
   }

   private void drawSegment(VertexConsumer buffer, Matrix4f matrix, Vec3 cameraPos, Vec3 from, Vec3 to, int color) {
      double dx = to.x - from.x;
      double dz = to.z - from.z;
      double length = Math.sqrt(dx * dx + dz * dz);
      int steps = Math.max(1, (int)Math.ceil(length / 2.0));
      Vec3 previous = null;

      for (int i = 0; i <= steps; i++) {
         double t = (double)i / steps;
         double x = from.x + dx * t;
         double z = from.z + dz * t;
         double y = this.followTerrain.isEnabled()
            ? this.terrainY(x, z)
            : from.y + (to.y - from.y) * t + this.lift.getValue();
         Vec3 point = new Vec3(x, y, z);
         if (previous != null) {
            this.drawQuad(buffer, matrix, cameraPos, previous, point, color);
         }

         previous = point;
      }
   }

   private void drawQuad(VertexConsumer buffer, Matrix4f matrix, Vec3 cameraPos, Vec3 from, Vec3 to, int color) {
      double dx = to.x - from.x;
      double dz = to.z - from.z;
      double length = Math.sqrt(dx * dx + dz * dz);
      if (length < 1.0E-6) {
         return;
      }

      double half = this.width.getValue();
      float nx = (float)(-dz / length * half);
      float nz = (float)(dx / length * half);
      float ax = (float)(from.x - cameraPos.x);
      float ay = (float)(from.y - cameraPos.y);
      float az = (float)(from.z - cameraPos.z);
      float bx = (float)(to.x - cameraPos.x);
      float by = (float)(to.y - cameraPos.y);
      float bz = (float)(to.z - cameraPos.z);
      VertexBuilderUtils.handleVertexColor(
         buffer,
         matrix,
         ax + nx,
         ay,
         az + nz,
         color,
         ax - nx,
         ay,
         az - nz,
         color,
         bx - nx,
         by,
         bz - nz,
         color,
         bx + nx,
         by,
         bz + nz,
         color
      );
   }

   private double terrainY(double x, double z) {
      if (mc.level == null) {
         return 0.0;
      }

      int top = mc.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, Mth.floor(x), Mth.floor(z));
      return top + this.lift.getValue();
   }

   @Override
   protected void onRender2D(TickProgress tickProgress) {
      if (!this.hud.isEnabled() || this.legs.isEmpty() || mc.player == null) {
         return;
      }

      GuiGraphics context = tickProgress.drawContext;
      int width = 200;
      int rows = Math.min(6, this.legs.size());
      int height = 16 + rows * 11;
      int x = mc.getWindow().getGuiScaledWidth() - width - 6;
      int y = 78;
      context.fill(x, y, x + width, y + height, 0xE6160B0B);
      context.fill(x, y, x + width, y + 1, 0xFF3BE0FF);
      context.drawString(mc.font, "ROUTE", x + 6, y + 5, 0xFF3BE0FF, false);
      String eta = Math.round(this.total / 4.317) + "s";
      context.drawString(mc.font, eta, x + width - 6 - mc.font.width(eta), y + 5, 0xFF9AA3AD, false);

      for (int i = 0; i < rows; i++) {
         context.drawString(mc.font, (i + 1) + ".", x + 6, y + 16 + i * 11, 0xFF9C8F8F, false);
         context.drawString(mc.font, this.legs.get(i), x + 20, y + 16 + i * 11, 0xFFF2F7FA, false);
      }
   }

   @Override
   protected void onDisable() {
      this.route.clear();
      this.legs.clear();
   }
}

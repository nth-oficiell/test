package com.matrix.client.render;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.function.DoubleUnaryOperator;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public final class DonutBeams {
   private static final long START = System.nanoTime();
   private static final int INK = -16315614;
   private static final int BLUE = -14059009;
   private static final int BLUE_DARK = -15250999;
   private static final int DOUGH = -2121116;
   private static final int DOUGH_DARK = -4688325;
   private static final int WHITE = -1;
   private static final int[] SPRINKLE_COLORS = new int[]{-41846, -11205, -9505868, -1};
   private static final int[] DONUT_PALETTE = new int[]{-14059009, -41846, -11205, -9505868};
   private static final int[] FIRE_PALETTE = new int[]{-3152, -16338, -38400, -2878444, -10876406};
   private static final int[] GALAXY_PALETTE = new int[]{-9815041, -45096, -13187585, -14017649};
   private static final int[] ICE_PALETTE = new int[]{-1, -4656641, -12138241, -13931521};
   private final Map<Integer, long[]> seen = new HashMap<>();
   private VertexConsumer buf;
   private Matrix4f matrix;
   private double camX;
   private double camY;
   private double camZ;
   private Style st;
   private double t;

   public record Beam(int id, double x, double z) {
   }

   public static final class Style {
      public String shape = "Cylinder";
      public double width = 0.6;
      public double bottom = -64.0;
      public double top = 320.0;
      public double speed = 1.0;
      public String colorMode = "Static";
      public int color = -603979776 | 0xFF3232;
      public int color2 = -603979776 | 0xFF9A3C;
      public double colorLength = 40.0;
      public boolean pulse = true;
      public boolean fade = true;
      public boolean distanceScale = true;
      public double glowSize = 2.5;
      public String ringShape = "Circle";
      public int ringCount = 5;
      public double ringSize = 2.2;
      public double ringSpeed = 1.0;
      public double ringTilt = 0.25;
      public int spiralStrands = 2;
      public double spiralRadius = 1.6;
      public int sparkles = 24;
      public double effectHeight = 28.0;
      public double effectOpacity = 1.0;
      public String anchor = "Surface";
      public boolean intro = true;
      public boolean throughWalls = true;
      public String icons = "Logo";
      public int iconCount = 6;
      public double iconSize = 1.7;
      public double iconRadius = 3.8;
      public double iconSpeed = 1.0;
      public String iconMotion = "Spiral";
      public String iconFacing = "Camera";
      public boolean iconTrail = true;
      public boolean iconGlow = true;
      public String hologram = "Logo";
      public double hologramSize = 4.5;
      public double hologramHeight = 9.0;
      public boolean hologramCone = true;
      public boolean hologramSprinkles = true;
      public String plate = "Donut";
      public double plateSize = 7.0;
      public double plateSpeed = 1.0;
      public double plateOpacity = 1.0;
      public int plateLayers = 1;
      public double plateSpacing = 1.1;
      public int crystals = 6;
      public double crystalSize = 1.0;
      public boolean arcs = true;
      public double groundY = 64.0;
      public long seed = 0L;
   }

   public void clear() {
      this.seen.clear();
   }

   public void render(Collection<Beam> beams, Style style, double yLevel) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if (mc.player == null || mc.world == null || beams.isEmpty()) {
         return;
      }
      long now = System.nanoTime();
      this.t = (now - START) / 1.0E9;
      this.st = style;
      Vec3d cam = mc.gameRenderer.getCamera().getCameraPos();
      this.camX = cam.x;
      this.camY = cam.y;
      this.camZ = cam.z;
      this.matrix = VertexBuilderUtils.getMatrix();
      this.buf = style.throughWalls ? VertexBuilderUtils.getBufferIMMEDIATE() : VertexBuilderUtils.getBuffer();
      for (Beam beam : beams) {
         long[] s = this.seen.computeIfAbsent(beam.id(), k -> new long[]{now, now});
         if (now - s[1] > 3000000000L) {
            s[0] = now;
         }
         s[1] = now;
         double grow = style.intro ? Math.min(1.0, (now - s[0]) / 1.6E9) : 1.0;
         double groundY = ground(beam, style, yLevel);
         this.st.groundY = groundY;
         this.st.seed = beam.id();
         double span = (style.top - groundY) * grow;
         if (span <= 1.0) {
            continue;
         }
         double top = groundY + span;
         double dist = Math.hypot(beam.x() - this.camX, beam.z() - this.camZ);
         boolean detail = dist <= 160.0;
         double scale = style.distanceScale && dist > 32.0 ? Math.min(3.0, 1.0 + (dist - 32.0) / 96.0) : 1.0;
         double pulse = style.pulse ? 1.0 + 0.22 * Math.sin(this.t * style.speed * 3.141592653589793) : 1.0;
         double width = style.width * scale * pulse;
         this.plates(beam, grow, detail);
         this.renderPrism(beam.x(), beam.z(), groundY, top, width, 1.0F);
         if (style.glowSize > 0.0) {
            this.renderPrism(beam.x(), beam.z(), groundY, top, width + style.glowSize * 2.0 * scale, 0.18F);
         }
         this.renderRings(beam, groundY, top, grow);
         this.renderSpirals(beam, groundY, top, grow);
         this.renderSparkles(beam, groundY, top, grow);
         this.crystals(beam, grow, detail, scale);
         this.icons(beam, grow);
         this.hologram(beam, grow, detail, scale);
      }
   }

   private void renderPrism(double x, double z, double y0, double y1, double width, float alphaMul) {
      Style style = this.st;
      int sides = sides(style);
      double r0 = width / 2.0;
      double r1 = r0 * topRadius(style, y1 - y0);
      double twist = twist(style, y1 - y0);
      for (int k = 0; k < sides; k++) {
         double a0 = 6.283185307179586 * k / sides;
         double a1 = 6.283185307179586 * (k + 1) / sides;
         double m0 = sideMul(style, k);
         double m1 = sideMul(style, k + 1);
         double j0 = jitter(style, k, this.t);
         double j1 = jitter(style, k + 1, this.t);
         double bx0 = x + Math.cos(a0) * r0 * m0 + j0;
         double bz0 = z + Math.sin(a0) * r0 * m0 + j0 * 0.4;
         double bx1 = x + Math.cos(a1) * r0 * m1 + j1;
         double bz1 = z + Math.sin(a1) * r0 * m1 + j1 * 0.4;
         double tx0 = x + Math.cos(a0 + twist) * r1 * m0 + j0;
         double tz0 = z + Math.sin(a0 + twist) * r1 * m0 + j0 * 0.4;
         double tx1 = x + Math.cos(a1 + twist) * r1 * m1 + j1;
         double tz1 = z + Math.sin(a1 + twist) * r1 * m1 + j1 * 0.4;
         int c0 = this.beamColor(y0, y0, alphaMul);
         int c1 = this.beamColor(y1, y0, alphaMul);
         this.quad(bx0, y0, bz0, bx1, y0, bz1, tx1, y1, tz1, tx0, y1, tz0, c0, c0, c1, c1);
      }
   }

   private void renderRings(Beam beam, double groundY, double top, double grow) {
      Style style = this.st;
      if ("Off".equals(style.ringShape) || style.ringCount <= 0 || style.effectOpacity <= 0.0) {
         return;
      }
      int seg = segments(style.ringShape);
      double height = Math.min(style.effectHeight, top - groundY);
      for (int i = 0; i < style.ringCount; i++) {
         double phase = frac(this.t * style.ringSpeed * 0.35 + (double)i / style.ringCount);
         double y = groundY + phase * height;
         double alpha = Math.sin(phase * 3.141592653589793) * style.effectOpacity;
         if (alpha <= 0.01) {
            continue;
         }
         double radius = style.ringSize * (1.0 + style.ringTilt * 0.3 * Math.sin(this.t * style.ringSpeed * 2.0 + i));
         int color = this.beamColor(y, groundY, (float)alpha);
         double prevX = 0.0;
         double prevZ = 0.0;
         for (int k = 0; k <= seg; k++) {
            double a = 6.283185307179586 * k / seg;
            double m = "Star".equals(style.ringShape) && (k & 1) == 1 ? 0.5 : 1.0;
            double px = beam.x() + Math.cos(a) * radius * m;
            double pz = beam.z() + Math.sin(a) * radius * m;
            if (k > 0) {
               this.quad(prevX, y, prevZ, px, y, pz, px, y + 0.14, pz, prevX, y + 0.14, prevZ, color, color, color, color);
            }
            prevX = px;
            prevZ = pz;
         }
      }
   }

   private void renderSpirals(Beam beam, double groundY, double top, double grow) {
      Style style = this.st;
      if (style.spiralStrands <= 0 || style.effectOpacity <= 0.0) {
         return;
      }
      double height = Math.min(style.effectHeight, top - groundY);
      int color = this.beamColor(groundY + height * 0.5, groundY, (float)(0.85 * style.effectOpacity));
      for (int strand = 0; strand < style.spiralStrands; strand++) {
         double prevX = 0.0;
         double prevZ = 0.0;
         double prevY = 0.0;
         for (int j = 0; j <= 14; j++) {
            double phase = (double)j / 14.0;
            double y = groundY + phase * height;
            double ang = this.t * style.speed * 2.2 + strand * 6.283185307179586 / style.spiralStrands + phase * 12.566370614359172;
            double px = beam.x() + Math.cos(ang) * style.spiralRadius;
            double pz = beam.z() + Math.sin(ang) * style.spiralRadius;
            if (j > 0) {
               this.ribbon(prevX, prevY, prevZ, px, y, pz, 0.06, 0.06, color, color);
            }
            prevX = px;
            prevZ = pz;
            prevY = y;
         }
      }
   }

   private void renderSparkles(Beam beam, double groundY, double top, double grow) {
      Style style = this.st;
      if (style.sparkles <= 0 || style.effectOpacity <= 0.0) {
         return;
      }
      double height = Math.min(style.effectHeight, top - groundY);
      Random rng = new Random(beam.id() * 31L + 7L);
      for (int i = 0; i < style.sparkles; i++) {
         double ang0 = rng.nextDouble() * 6.283185307179586;
         double rad = style.spiralRadius * (0.6 + rng.nextDouble() * 0.9);
         double spd = 0.5 + rng.nextDouble();
         double phase = frac(rng.nextDouble() + this.t * spd * 0.12);
         double y = groundY + phase * height;
         double ang = ang0 + this.t * spd;
         double tw = 0.5 + 0.5 * Math.sin(this.t * 3.0 + i * 2.1);
         double alpha = style.effectOpacity * tw;
         if (alpha <= 0.02) {
            continue;
         }
         int color = this.beamColor(y, groundY, (float)alpha);
         double px = beam.x() + Math.cos(ang) * rad;
         double pz = beam.z() + Math.sin(ang) * rad;
         double s = 0.1 + 0.08 * tw;
         this.quad(px - s, y, pz, px, y, pz - s, px + s, y, pz, px, y, pz + s, color, color, color, color);
      }
   }

   private void plates(Beam beam, double grow, boolean detail) {
      Style style = this.st;
      double cx = beam.x();
      double cz = beam.z();
      if (grow > 0.02 && grow < 1.0 && style.plateOpacity > 0.0) {
         double rr = Math.max(4.0, style.plateSize) * 3.0 * ease(grow);
         double a = 1.0 - grow;
         double y = style.groundY + 0.08;
         this.annulus(cx, y, cz, rr * 0.75, rr, 56, 0.0, v -> 1.0, v -> alphaOf(palette(v / 6.283185307179586, this.t), 0), v -> scaleAlpha(hot(palette(v / 6.283185307179586, this.t), 0.4), a));
         this.annulus(cx, y, cz, rr, rr * 1.06, 56, 0.0, v -> 1.0, v -> scaleAlpha(hot(palette(v / 6.283185307179586, this.t), 0.4), a), v -> alphaOf(palette(v / 6.283185307179586, this.t), 0));
      }
      if ("Off".equals(style.plate) || style.plateOpacity <= 0.0) {
         return;
      }
      int layers = Math.max(1, style.plateLayers);
      for (int k = 0; k < layers; k++) {
         double g = pop(grow * 1.4 - k * 0.12);
         if (g > 0.02) {
            double size = style.plateSize * g * (1.0 - 0.17 * k);
            double pt = this.t * style.plateSpeed * (k % 2 == 0 ? 1 : -1);
            double y = style.groundY + 0.06 + k * style.plateSpacing + (k == 0 ? 0.0 : Math.sin(this.t * 1.3 + k) * 0.18);
            double o = style.plateOpacity * (1.0 - 0.1 * k);
            switch (style.plate) {
               case "Donut" -> this.plateDonut(cx, cz, y, size, pt, o);
               case "Logo" -> this.plateLogo(cx, cz, y, size, pt, o);
               case "Radar" -> this.plateRadar(beam, cx, cz, y, size, pt, o);
               case "Runes" -> this.plateRunes(cx, cz, y, size, pt, o);
               case "Hexagons" -> this.plateHexagons(cx, cz, y, size, pt, o);
               case "Shockwave" -> this.plateShockwave(cx, cz, y, size, pt, o);
               case "Vortex" -> this.plateVortex(cx, cz, y, size, pt, o);
               case "Equalizer" -> this.plateEqualizer(cx, cz, y, size, pt, o);
               default -> this.plateRings(cx, cz, y, size, pt, o);
            }
         }
      }
   }

   private void plateDonut(double cx, double cz, double y, double r, double pt, double o) {
      double rot = pt * 0.35;
      double e = 0.012;
      DoubleUnaryOperator round = ax -> 1.0;
      DoubleUnaryOperator drip = ax -> 1.0 + 0.07 * Math.sin(ax * 5.0 + pt * 0.6) + 0.035 * Math.sin(ax * 9.0 - pt * 0.4);
      int glow = scaleAlpha(palette(0.0, this.t), 0.45 * o);
      this.ring(cx, cz, y + e * 0.0, r, r * 1.35, rot, glow, alphaOf(glow, 0));
      int ink = scaleAlpha(INK, o);
      int dough = scaleAlpha(DOUGH, o);
      int dark = scaleAlpha(DOUGH_DARK, o);
      int blue = scaleAlpha(BLUE, o);
      int deep = scaleAlpha(BLUE_DARK, o);
      int shine = scaleAlpha(-7553281, o);
      double hole = 0.3;
      this.ring(cx, cz, y + e * 0.0, r * hole * 0.82, r, rot, ink, ink);
      this.ring(cx, cz, y + e * 1.0, r * hole * 0.94, r * 0.94, rot, dark, dough);
      this.ringFn(cx, cz, y + e * 2.0, r * 0.36, r * 0.83, rot, drip, ink, ink);
      this.ringFn(cx, cz, y + e * 3.0, r * 0.41, r * 0.78, rot, drip, blue, deep);
      this.ring(cx, cz, y + e * 4.0, r * 0.43, r * 0.5, rot, shine, alphaOf(shine, 0));
      for (int i = 0; i < 26; i++) {
         double a = i * 2.399 + rot;
         double d = r * (0.5 + 0.2 * hash(i, 41L));
         double hop = Math.max(0.0, Math.sin(this.t * 3.0 - i * 2.399 * 0.5));
         double dir = hash(i, 42L) * Math.PI + rot;
         double len = r * 0.045;
         double w = r * 0.016;
         double x = cx + Math.cos(a) * d;
         double z = cz + Math.sin(a) * d;
         double px = Math.cos(dir) * len;
         double pz = Math.sin(dir) * len;
         double yy = y + e * 6.0 + hop * r * 0.05;
         this.strokeFlat(cx, cz, x - px * 1.25, z - pz * 1.25, x + px * 1.25, z + pz * 1.25, yy, w * 1.9, scaleAlpha(INK, o));
         this.strokeFlat(cx, cz, x - px, z - pz, x + px, z + pz, yy + e, w, scaleAlpha(SPRINKLE_COLORS[i % 4], o));
      }
   }

   private void plateLogo(double cx, double cz, double y, double r, double pt, double o) {
      int c = scaleAlpha(palette(0.0, this.t), 0.7 * o);
      this.ring(cx, cz, y, r * 0.9, r * 1.4, 0.0, c, alphaOf(c, 0));
      this.flatSprite(DonutSprite.logo(r * 2.0, Math.hypot(this.camX - cx, this.camZ - cz)), cx, y + 0.02, cz, r * 2.0, pt * 0.3, o);
      for (int k = 0; k < 2; k++) {
         double rr = r * (1.1 + 0.16 * k);
         double rot = pt * (k == 0 ? 0.8 : -0.6);
         for (int i = 0; i < 24; i++) {
            double a = i * (Math.PI * 2) / 24.0 + rot;
            double b = a + 0.1439896632895322;
            int col = scaleAlpha(palette(i / 24.0, this.t), o);
            this.quad(
               cx + Math.cos(a) * rr, y, cz + Math.sin(a) * rr,
               cx + Math.cos(b) * rr, y, cz + Math.sin(b) * rr,
               cx + Math.cos(b) * (rr + r * 0.07), y, cz + Math.sin(b) * (rr + r * 0.07),
               cx + Math.cos(a) * (rr + r * 0.07), y, cz + Math.sin(a) * (rr + r * 0.07),
               col, col, col, col
            );
         }
      }
   }

   private void plateRadar(Beam beam, double cx, double cz, double y, double r, double pt, double o) {
      double sweep = pt * 1.6;
      int base = palette(0.1, this.t);
      this.annulus(cx, y, cz, 0.0, r, 48, 0.0, v -> 1.0, v -> tail(v, sweep, o), v -> tail(v, sweep, o));
      for (int i = 1; i <= 4; i++) {
         double rr = r * i / 4.0;
         double w = r * (i == 4 ? 0.02 : 0.008);
         this.annulus(cx, y, cz, rr - w, rr + w, 56, 0.0, v -> 1.0, v -> scaleAlpha(base, 0.8 * o), v -> scaleAlpha(base, 0.8 * o));
      }
      for (int i = 0; i < 4; i++) {
         double a = i * Math.PI / 4.0;
         this.strokeFlat3D(cx, cz, cx - Math.cos(a) * r, cz - Math.sin(a) * r, cx + Math.cos(a) * r, cz + Math.sin(a) * r, y, r * 0.006, scaleAlpha(base, 0.45 * o));
      }
      this.strokeFlat3D(cx, cz, cx, cz, cx + Math.cos(sweep) * r, cz + Math.sin(sweep) * r, y, r * 0.014, scaleAlpha(hot(base, 0.5), o));
      for (int i = 0; i < 7; i++) {
         double a = hash(this.st.seed + i, 61L) * (Math.PI * 2);
         double d = r * (0.25 + 0.65 * hash(this.st.seed + i, 62L));
         double lit = Math.pow(1.0 - frac((sweep - a) / (Math.PI * 2)), 2.2);
         this.flatSprite(i % 2 == 0 ? DonutSprite.BASE : DonutSprite.DONUT, cx + Math.cos(a) * d, y + 0.02, cz + Math.sin(a) * d, r * 0.26, 0.0, lit * o);
      }
   }

   private void plateRunes(double cx, double cz, double y, double r, double pt, double o) {
      int base = scaleAlpha(palette(0.0, this.t), 0.16 * o);
      this.ring(cx, cz, y, 0.0, r, 0.0, scaleAlpha(base, 2), base);
      double[] radii = new double[]{1.0, 0.94, 0.74, 0.7, 0.3};
      for (int i = 0; i < radii.length; i++) {
         double rr = r * radii[i];
         double w = r * (i == 0 ? 0.022 : 0.012);
         this.annulus(cx, y, cz, rr - w, rr + w, 60, 0.0, v -> 1.0, v -> scaleAlpha(palette(v / 6.283185307179586, this.t), o), v -> scaleAlpha(palette(v / 6.283185307179586, this.t), o));
      }
      for (int tri = 0; tri < 2; tri++) {
         double rot = pt * 0.4 + tri * Math.PI / 3.0;
         for (int k = 0; k < 3; k++) {
            double a = rot + k * (Math.PI * 2) / 3.0;
            double b = a + Math.PI * 2.0 / 3.0;
            this.strokeFlat3D(cx, cz, cx + Math.cos(a) * r * 0.7, cz + Math.sin(a) * r * 0.7, cx + Math.cos(b) * r * 0.7, cz + Math.sin(b) * r * 0.7, y, r * 0.016, scaleAlpha(palette(k / 3.0 + tri * 0.5, this.t), o));
            int hotC = scaleAlpha(hot(palette(k / 3.0, this.t), 0.5), o);
            this.sparkle(cx + Math.cos(a) * r * 0.7, y + 0.3, cz + Math.sin(a) * r * 0.7, r * 0.11 * (0.8 + 0.3 * Math.sin(this.t * 5.0 + k)), hotC);
         }
      }
   }

   private void plateHexagons(double cx, double cz, double y, double r, double pt, double o) {
      for (int k = 0; k < 2; k++) {
         double rr = r * (0.55 + 0.45 * k);
         double rot = pt * (k == 0 ? 0.7 : -0.5);
         for (int i = 0; i < 6; i++) {
            double a = rot + i * Math.PI / 3.0;
            double b = a + 0.42;
            int col = scaleAlpha(palette(i / 6.0, this.t), 0.8 * o);
            this.quad(
               cx + Math.cos(a) * rr, y, cz + Math.sin(a) * rr,
               cx + Math.cos(b) * rr, y, cz + Math.sin(b) * rr,
               cx + Math.cos(b) * rr * 1.12, y, cz + Math.sin(b) * rr * 1.12,
               cx + Math.cos(a) * rr * 1.12, y, cz + Math.sin(a) * rr * 1.12,
               col, col, col, col
            );
         }
      }
   }

   private void plateShockwave(double cx, double cz, double y, double r, double pt, double o) {
      double p = frac(pt * 0.35);
      double rr = r * (0.3 + 0.7 * p);
      int c = scaleAlpha(palette(0.0, this.t), (1.0 - p) * o);
      this.annulus(cx, y, cz, rr * 0.92, rr, 48, 0.0, v -> 1.0, v -> scaleAlpha(c, 0.5), v -> alphaOf(c, 0));
      this.ring(cx, cz, y, r * 0.28, r * 0.32, pt * 0.6, scaleAlpha(palette(0.0, this.t), 0.7 * o), alphaOf(palette(0.0, this.t), 0));
   }

   private void plateVortex(double cx, double cz, double y, double r, double pt, double o) {
      for (int strand = 0; strand < 3; strand++) {
         double prevX = 0.0;
         double prevZ = 0.0;
         for (int j = 0; j <= 20; j++) {
            double u = (double)j / 20.0;
            double a = pt + strand * 2.0943951023931953 + u * 7.0;
            double rr = r * u;
            double px = cx + Math.cos(a) * rr;
            double pz = cz + Math.sin(a) * rr;
            if (j > 0) {
               this.strokeFlat(cx, cz, prevX, prevZ, px, pz, y, r * 0.012, scaleAlpha(palette(u, this.t), o * (1.0 - u * 0.4)));
            }
            prevX = px;
            prevZ = pz;
         }
      }
   }

   private void plateEqualizer(double cx, double cz, double y, double r, double pt, double o) {
      int n = 16;
      for (int i = 0; i < n; i++) {
         double a = i * Math.PI * 2.0 / n;
         double h = r * (0.12 + 0.16 * Math.abs(Math.sin(this.t * 2.4 + i * 1.7)));
         double x = cx + Math.cos(a) * r * 0.8;
         double z = cz + Math.sin(a) * r * 0.8;
         int c = scaleAlpha(palette(i / (double)n, this.t), o);
         double nx = -Math.sin(a) * r * 0.03;
         double nz = Math.cos(a) * r * 0.03;
         this.quad(
            x - nx, y, z - nz,
            x + nx, y, z + nz,
            x + nx, y + h, z + nz,
            x - nx, y + h, z - nz,
            alphaOf(c, 0), alphaOf(c, 0), c, c
         );
      }
   }

   private void plateRings(double cx, double cz, double y, double r, double pt, double o) {
      int c = scaleAlpha(palette(0.0, this.t), 0.8 * o);
      this.ring(cx, cz, y, r * 0.8, r * 1.1, pt * 0.4, c, alphaOf(c, 0));
   }

   private void crystals(Beam beam, double grow, boolean detail, double scale) {
      Style style = this.st;
      if (style.crystals <= 0 || !detail || style.effectOpacity <= 0.0) {
         return;
      }
      for (int i = 0; i < style.crystals; i++) {
         double a = Math.PI * 2.0 * i / style.crystals + this.t * 0.22;
         double r = Math.max(3.0, style.plateSize * 0.8);
         double x = beam.x() + Math.cos(a) * r;
         double z = beam.z() + Math.sin(a) * r;
         double h = style.crystalSize * (0.7 + 0.6 * hash(this.st.seed + i, 71L)) * pop(grow * 1.3 - i * 0.05);
         if (h <= 0.02) {
            continue;
         }
         double y = style.groundY + h * 1.5 + Math.sin(this.t * 1.8 + i * 1.4) * 0.3;
         double rot = this.t * 1.4 + i;
         int c = scaleAlpha(palette((double)i / style.crystals, this.t), 0.85 * style.effectOpacity);
         int top = hot(c, 0.75);
         this.ribbon(x, style.groundY, z, x, y + h * 3.4, z, h * 0.75, h * 0.2, scaleAlpha(c, 0.4F), alphaOf(c, 0));
         for (int k = 0; k < 4; k++) {
            double p = k * (Math.PI * 2) / 4.0 + rot;
            double q = p + Math.PI / 2;
            double w = h * 0.42;
            double px = x + Math.cos(p) * w;
            double pz = z + Math.sin(p) * w;
            double qx = x + Math.cos(q) * w;
            double qz = z + Math.sin(q) * w;
            int lit = mix(c, top, 0.5 + 0.5 * Math.cos(p + Math.PI / 4 - Math.atan2(this.camZ - z, this.camX - x)));
            this.quad(x, y + h * 1.15, z, px, y, pz, qx, y, qz, x, y + h * 1.15, z, top, lit, lit, top);
            this.quad(x, y - h * 0.75, z, px, y, pz, qx, y, qz, x, y - h * 0.75, z, c, lit, lit, c);
         }
         if (style.arcs && !(hash(this.st.seed + i, (long)Math.floor(this.t * 3.0)) < 0.55)) {
            long tick = (long)Math.floor(this.t * 14.0);
            double px = x;
            double py = y + h * 1.1;
            double pz = z;
            double ty = style.groundY + style.effectHeight * 0.2;
            for (int k = 1; k <= 8; k++) {
               double u = k / 8.0;
               double j = k == 8 ? 0.0 : 0.9;
               double qx = x + (beam.x() - x) * u + (hash(this.st.seed + i * 8L + k, tick) - 0.5) * j;
               double qz = z + (beam.z() - z) * u + (hash(this.st.seed + i * 8L + k, tick + 1L) - 0.5) * j;
               double qy = y + h * 1.1 + (ty - y - h * 1.1) * u + (hash(this.st.seed + i * 8L + k, tick + 2L) - 0.5) * j;
               this.bolt(px, py, pz, qx, qy, qz, 0.18, scaleAlpha(c, 0.95));
               px = qx;
               py = qy;
               pz = qz;
            }
         }
      }
   }

   private void bolt(double ax, double ay, double az, double bx, double by, double bz, double w, int color) {
      this.ribbon(ax, ay, az, bx, by, bz, w, w, color, color);
      this.ribbon(ax, ay, az, bx, by, bz, w * 2.4, w * 2.4, scaleAlpha(color, 0.3F), scaleAlpha(color, 0.3F));
   }

   private void icons(Beam beam, double grow) {
      Style style = this.st;
      if ("Off".equals(style.icons) || style.iconCount <= 0) {
         return;
      }
      int n = style.iconCount;
      for (int i = 0; i < n; i++) {
         double it = this.t * style.iconSpeed;
         double[] p = this.iconAt(beam, i, n, it);
         double size = style.iconSize * p[3] * pop(grow * 1.6 - 0.5 - i * 0.06);
         if (size > 0.02) {
            if (style.iconTrail) {
               double[] a = p;
               for (int k = 0; k < 10; k++) {
                  double[] b = this.iconAt(beam, i, n, it - (k + 1) * 0.09);
                  if (sq(a[0] - b[0]) + sq(a[1] - b[1]) + sq(a[2] - b[2]) > 4.0) {
                     break;
                  }
                  double fa = 1.0 - k / 10.0;
                  double fb = 1.0 - (k + 1) / 10.0;
                  this.ribbon(a[0], a[1], a[2], b[0], b[1], b[2], size * 0.34 * fa, size * 0.34 * fb,
                     scaleAlpha(palette(i * 0.21 + k * 0.05, this.t), 0.65 * fa * a[4]),
                     scaleAlpha(palette(i * 0.21 + (k + 1) * 0.05, this.t), 0.65 * fb * b[4]));
                  a = b;
               }
            }
            double d = Math.sqrt(sq(this.camX - p[0]) + sq(this.camY - p[1]) + sq(this.camZ - p[2]));
            if (style.iconGlow) {
               this.glowBehind(p[0], p[1], p[2], size, p[4], i);
            }
            this.sprite(this.icon(style.icons, i, size, d), p[0], p[1], p[2], size, p[5], it * 1.6 + i, "Camera".equals(style.iconFacing), p[4], p[6]);
         }
      }
   }

   private double[] iconAt(Beam beam, int i, int n, double it) {
      Style style = this.st;
      double r = style.iconRadius;
      double f = 1.0;
      double alpha = 1.0;
      double roll = Math.sin(it * 1.7 + i) * 0.14;
      double squash = 1.0;
      double a;
      double y;
      switch (style.iconMotion) {
         case "Spiral" -> {
            double p = frac((double)i / n + it * 0.05);
            a = p * (Math.PI * 2) * 2.0 + it * 0.6;
            y = style.groundY + 1.0 + p * style.effectHeight;
            r *= 1.15 - 0.45 * p;
            f = 1.0 - 0.35 * p;
            alpha = Math.min(1.0, Math.min(p * 9.0, (1.0 - p) * 5.0));
         }
         case "Rain" -> {
            double life = it * (0.14 + 0.1 * hash(style.seed + i, 21L)) + hash(style.seed + i, 22L);
            double p = frac(life);
            long k = (long)Math.floor(life);
            a = hash(style.seed + i, k + 23L) * (Math.PI * 2);
            r *= 0.35 + 1.1 * Math.sqrt(hash(style.seed + i, k + 24L));
            y = style.groundY + (1.0 - p) * style.effectHeight;
            roll = it * 6.0 * (hash(style.seed + i, 25L) - 0.5);
            alpha = Math.min(1.0, Math.min(p * 6.0, (1.0 - p) * 8.0));
         }
         case "Bounce" -> {
            double hop = Math.abs(Math.sin(it * 2.4 + i * 0.9));
            a = it * 0.45 + i * (Math.PI * 2) / n;
            y = style.groundY + style.iconSize * 0.5 + hop * 2.6;
            squash = 0.72 + 0.28 * Math.min(1.0, hop * 4.0);
         }
         case "Crown" -> {
            a = it * 0.9 + i * (Math.PI * 2) / n;
            y = style.groundY + style.effectHeight * 0.7 + Math.cos(a - it * 0.3) * r * 0.4;
         }
         case "Swarm" -> {
            double v = 1.0 + 0.4 * hash(style.seed + i, 31L);
            a = it * 0.7 * v + i * 2.4;
            r *= 0.7 + 0.4 * Math.sin(it * 0.9 * v + i * 3.1);
            y = style.groundY + style.effectHeight * (0.32 + 0.26 * Math.sin(it * 0.6 * v + i * 1.9));
         }
         default -> {
            a = it * 0.8 + i * (Math.PI * 2) / n;
            y = style.groundY + style.effectHeight * 0.28 + Math.sin(it * 1.5 + i * 1.3) * 0.7;
         }
      }
      return new double[]{beam.x() + Math.cos(a) * r, y, beam.z() + Math.sin(a) * r, f, alpha, roll, squash};
   }

   private DonutSprite icon(String set, int i, double size, double distance) {
      return switch (set) {
         case "Logo" -> DonutSprite.logo(size, distance);
         case "Donuts" -> DonutSprite.DONUT;
         case "Sprinkles" -> DonutSprite.SPRINKLES[i % 4];
         case "Binoculars" -> DonutSprite.BINOCULARS;
         case "Bases" -> DonutSprite.BASE;
         case "Stars" -> DonutSprite.STAR;
         case "Hearts" -> DonutSprite.HEART;
         case "Gems" -> DonutSprite.GEM;
         case "Eyes" -> DonutSprite.EYE;
         default -> switch (i % 5) {
            case 0 -> DonutSprite.logo(size, distance);
            case 1 -> DonutSprite.DONUT;
            case 2 -> DonutSprite.BINOCULARS;
            case 3 -> DonutSprite.BASE;
            default -> DonutSprite.GEM;
         };
      };
   }

   private void glowBehind(double x, double y, double z, double size, double alpha, int i) {
      double h = size * 0.95;
      double dx = x - this.camX;
      double dz = z - this.camZ;
      double l = Math.max(0.001, Math.hypot(dx, dz));
      double bx = x + dx / l * 0.15;
      double bz = z + dz / l * 0.15;
      int c = scaleAlpha(palette(i * 0.21, this.t), 0.5 * alpha);
      int e = alphaOf(c, 0);
      double[] f = this.frame(x, y, z);
      for (int k = 0; k < 12; k += 2) {
         double p = k * (Math.PI * 2) / 12.0;
         double q = p + Math.PI / 6;
         double w = q + Math.PI / 6;
         double pc = Math.cos(p) * h;
         double ps = Math.sin(p) * h;
         double qc = Math.cos(q) * h;
         double qs = Math.sin(q) * h;
         double wc = Math.cos(w) * h;
         double ws = Math.sin(w) * h;
         this.quad(
            bx, y, bz,
            bx + f[0] * pc + f[3] * ps, y + f[1] * pc + f[4] * ps, bz + f[2] * pc + f[5] * ps,
            bx + f[0] * qc + f[3] * qs, y + f[1] * qc + f[4] * qs, bz + f[2] * qc + f[5] * qs,
            bx + f[0] * wc + f[3] * ws, y + f[1] * wc + f[4] * ws, bz + f[2] * wc + f[5] * ws,
            c, e, e, e
         );
      }
   }

   private void hologram(Beam beam, double grow, boolean detail, double scale) {
      Style style = this.st;
      if ("Off".equals(style.hologram)) {
         return;
      }
      double g = pop(grow * 1.5 - 0.5);
      double size = style.hologramSize * g * (detail ? 1.0 : Math.min(4.0, scale));
      if (size <= 0.05) {
         return;
      }
      double y = style.groundY + style.hologramHeight + size * 0.5 + Math.sin(this.t * 1.4) * 0.35;
      double dx = this.camX - beam.x();
      double dz = this.camZ - beam.z();
      double l = Math.max(0.001, Math.hypot(dx, dz));
      double push = Math.min(l * 0.5, style.width * scale + 0.8);
      double x = beam.x() + dx / l * push;
      double z = beam.z() + dz / l * push;
      double d = Math.sqrt(sq(this.camX - x) + sq(this.camY - y) + sq(this.camZ - z));
      if (detail && style.hologramCone) {
         int n = 20;
         double r1 = size * 0.12;
         double r2 = size * 0.5;
         double top = y - size * 0.3;
         for (int i = 0; i < n; i++) {
            double a = i * (Math.PI * 2) / n + this.t * 0.4;
            double b = (i + 1) * (Math.PI * 2) / n + this.t * 0.4;
            double f = 0.16 + 0.09 * Math.sin(i * 1.9 + this.t * 4.0);
            int c = scaleAlpha(palette((double)i / n, this.t), f);
            this.quad(
               beam.x() + Math.cos(a) * r1, style.groundY, beam.z() + Math.sin(a) * r1,
               beam.x() + Math.cos(a) * r2, top, beam.z() + Math.sin(a) * r2,
               beam.x() + Math.cos(b) * r2, top, beam.z() + Math.sin(b) * r2,
               beam.x() + Math.cos(b) * r1, style.groundY, beam.z() + Math.sin(b) * r1,
               scaleAlpha(c, 2.2), alphaOf(c, 0), alphaOf(c, 0), scaleAlpha(c, 2.2)
            );
         }
         this.glowBehind(x, y, z, size, 0.9, 0);
      }
      if (detail && style.hologramSprinkles) {
         for (int i = 0; i < 12; i++) {
            double a = i * (Math.PI * 2) / 12.0 + this.t * 0.9;
            double rr = size * 0.72;
            double px = beam.x() + Math.cos(a) * rr;
            double pz = beam.z() + Math.sin(a) * rr;
            double py = y + Math.sin(a * 2.0 + this.t) * size * 0.1;
            this.sprite(DonutSprite.SPRINKLES[i % 4], px, py, pz, size * 0.13, a * 2.0 + this.t, 0.0, true, 1.0, 1.0);
         }
      }
      double turn = this.t * 0.4;
      boolean mixed = "Mixed".equals(style.hologram) || "Sprinkles".equals(style.hologram);
      double fresh = mixed ? pop(frac(turn) * 6.0) : 1.0;
      this.sprite(
         this.icon(style.hologram, (int)Math.floorMod((long)Math.floor(turn), 20L), size, d),
         x, y, z, size * fresh, Math.sin(this.t * 1.1) * 0.08, 0.0, true, 1.0, 1.0
      );
   }

   private void quad(double x1, double y1, double z1, double x2, double y2, double z2, double x3, double y3, double z3, double x4, double y4, double z4, int c1, int c2, int c3, int c4) {
      VertexBuilderUtils.handleVertexColor(
         this.buf, this.matrix,
         (float)(x1 - this.camX), (float)(y1 - this.camY), (float)(z1 - this.camZ), c1,
         (float)(x2 - this.camX), (float)(y2 - this.camY), (float)(z2 - this.camZ), c2,
         (float)(x3 - this.camX), (float)(y3 - this.camY), (float)(z3 - this.camZ), c3,
         (float)(x4 - this.camX), (float)(y4 - this.camY), (float)(z4 - this.camZ), c4
      );
   }

   private void ribbon(double ax, double ay, double az, double bx, double by, double bz, double wa, double wb, int ca, int cb) {
      double dx = bx - ax;
      double dy = by - ay;
      double dz = bz - az;
      double vx = this.camX - (ax + bx) / 2.0;
      double vy = this.camY - (ay + by) / 2.0;
      double vz = this.camZ - (az + bz) / 2.0;
      double sx = dy * vz - dz * vy;
      double sy = dz * vx - dx * vz;
      double sz = dx * vy - dy * vx;
      double len = Math.sqrt(sx * sx + sy * sy + sz * sz);
      if (len >= 1.0E-6) {
         sx /= len;
         sy /= len;
         sz /= len;
         this.quad(
            ax - sx * wa, ay - sy * wa, az - sz * wa,
            bx - sx * wb, by - sy * wb, bz - sz * wb,
            bx + sx * wb, by + sy * wb, bz + sz * wb,
            ax + sx * wa, ay + sy * wa, az + sz * wa,
            ca, cb, cb, ca
         );
      }
   }

   private void annulus(double cx, double y, double cz, double r1, double r2, int n, double rot, DoubleUnaryOperator shape, DoubleUnaryOperator inner, DoubleUnaryOperator outer) {
      for (int i = 0; i < n; i++) {
         double a = i * Math.PI * 2.0 / n;
         double b = (i + 1) * Math.PI * 2.0 / n;
         double fa = shape.applyAsDouble(a);
         double fb = shape.applyAsDouble(b);
         double ca = Math.cos(a + rot);
         double sa = Math.sin(a + rot);
         double cb = Math.cos(b + rot);
         double sb = Math.sin(b + rot);
         this.quad(
            cx + ca * r1 * fa, y, cz + sa * r1 * fa,
            cx + cb * r1 * fb, y, cz + sb * r1 * fb,
            cx + cb * r2 * fb, y, cz + sb * r2 * fb,
            cx + ca * r2 * fa, y, cz + sa * r2 * fa,
            (int)inner.applyAsDouble(a), (int)inner.applyAsDouble(b), (int)outer.applyAsDouble(b), (int)outer.applyAsDouble(a)
         );
      }
   }

   private void ring(double cx, double cz, double y, double r1, double r2, double rot, int inner, int outer) {
      this.annulus(cx, y, cz, r1, r2, 56, rot, v -> 1.0, v -> inner, v -> outer);
   }

   private void ringFn(double cx, double cz, double y, double r1, double r2, double rot, DoubleUnaryOperator fn, int inner, int outer) {
      this.annulus(cx, y, cz, r1, r2, 56, rot, fn, v -> inner, v -> outer);
   }

   private void strokeFlat(double cx, double cz, double ax, double az, double bx, double bz, double y, double w, int color) {
      double dx = bx - ax;
      double dz = bz - az;
      double len = Math.max(1.0E-6, Math.sqrt(dx * dx + dz * dz));
      double nx = -dz / len * w;
      double nz = dx / len * w;
      this.quad(ax - nx, y, az - nz, bx - nx, y, bz - nz, bx + nx, y, bz + nz, ax + nx, y, az + nz, color, color, color, color);
   }

   private void strokeFlat3D(double cx, double cz, double ax, double az, double bx, double bz, double y, double w, int color) {
      this.ribbon(ax, y, az, bx, y, bz, w, w, color, color);
   }

   private void sparkle(double x, double y, double z, double s, int color) {
      this.quad(x - s, y, z, x, y, z - s, x + s, y, z, x, y, z + s, color, color, color, color);
      this.quad(x - s, y - s, z, x, y, z, x + s, y - s, z, x, y - 2.0 * s, z, color, color, color, color);
   }

   private void flatSprite(DonutSprite sprite, double x, double y, double z, double size, double angle, double alpha) {
      double c = Math.cos(angle);
      double n = Math.sin(angle);
      this.drawSprite(sprite, x, y, z, c, 0.0, n, n, 0.0, -c, size, alpha, 1.0);
   }

   private void sprite(DonutSprite sprite, double x, double y, double z, double size, double roll, double yaw, boolean faceCamera, double alpha, double squash) {
      double[] f = faceCamera ? this.frame(x, y, z) : new double[]{Math.cos(yaw), 0.0, Math.sin(yaw), 0.0, 1.0, 0.0};
      double cr = Math.cos(roll);
      double sr = Math.sin(roll);
      double ux = f[0] * cr + f[3] * sr;
      double uy = f[1] * cr + f[4] * sr;
      double uz = f[2] * cr + f[5] * sr;
      double vx = f[3] * cr - f[0] * sr;
      double vy = f[4] * cr - f[1] * sr;
      double vz = f[5] * cr - f[2] * sr;
      this.drawSprite(sprite, x, y, z, ux, uy, uz, vx, vy * squash, vz, size, alpha, squash);
   }

   private void drawSprite(DonutSprite sprite, double x, double y, double z, double ux, double uy, double uz, double vx, double vy, double vz, double size, double alpha, double squash) {
      double px = size / sprite.size();
      double half = sprite.size() / 2.0;
      int[] r = sprite.rects();
      int[] c = sprite.colors();
      for (int i = 0; i < c.length; i++) {
         double a1 = (r[i * 4] - half) * px;
         double b1 = (half - r[i * 4 + 1]) * px;
         double a2 = a1 + r[i * 4 + 2] * px;
         double b2 = b1 - r[i * 4 + 3] * px;
         int color = scaleAlpha(c[i], alpha);
         this.quad(
            x + ux * a1 + vx * b1, y + uy * a1 + vy * b1, z + uz * a1 + vz * b1,
            x + ux * a2 + vx * b1, y + uy * a2 + vy * b1, z + uz * a2 + vz * b1,
            x + ux * a2 + vx * b2, y + uy * a2 + vy * b2, z + uz * a2 + vz * b2,
            x + ux * a1 + vx * b2, y + uy * a1 + vy * b2, z + uz * a1 + vz * b2,
            color, color, color, color
         );
      }
   }

   private double[] frame(double x, double y, double z) {
      double fx = this.camX - x;
      double fy = this.camY - y;
      double fz = this.camZ - z;
      double h = Math.sqrt(fx * fx + fz * fz);
      double l = Math.sqrt(h * h + fy * fy);
      if (h < 1.0E-6) {
         return new double[]{1.0, 0.0, 0.0, 0.0, 0.0, 1.0};
      }
      double rx = fz / h;
      double rz = -fx / h;
      return new double[]{rx, 0.0, rz, -fx * fy / (h * l), h / l, -fz * fy / (h * l)};
   }

   private int beamColor(double y, double groundY, float alphaMul) {
      Style style = this.st;
      double u = (y - groundY) / style.colorLength;
      int palette = palette(u, this.t);
      double fadeF = style.fade ? Math.max(0.0, 1.0 - (y - groundY) / 240.0) : 1.0;
      int alpha = (int)Math.min(255.0, (palette >>> 24) * alphaMul * fadeF);
      return alpha << 24 | palette & 0xFFFFFF;
   }

   private int palette(double u, double t) {
      Style s = this.st;
      return switch (s.colorMode) {
         case "Gradient" -> mix(s.color, s.color2, 0.5 - 0.5 * Math.cos((u + t * 0.06) * Math.PI * 2.0));
         case "Rainbow" -> hsv(u + t * 0.12, 0.75, 1.0);
         case "Donut" -> cycle(DONUT_PALETTE, u + t * 0.07);
         case "Fire" -> ramp(FIRE_PALETTE, 0.4 - 0.4 * Math.cos(u * Math.PI * 2.0 - t * 2.2) + 0.1 * Math.sin(t * 7.0 + Math.floor(u * 4.0) * 2.1));
         case "Galaxy" -> cycle(GALAXY_PALETTE, u + t * 0.05);
         case "Ice" -> ramp(ICE_PALETTE, 0.5 - 0.5 * Math.cos((u * 2.0 + t * 0.15) * Math.PI * 2.0));
         default -> s.color;
      };
   }

   private static double tail(double a, double sweep, double o) {
      return Math.pow(1.0 - frac((sweep - a) / (Math.PI * 2)), 1.5) * 0.55 * o;
   }

   private static int hot(int c, double f) {
      return mix(c, alphaOf(-1, c >>> 24), f);
   }

   private static int alphaOf(int c, int a) {
      return Math.max(0, Math.min(255, a)) << 24 | c & 0xFFFFFF;
   }

   private static int scaleAlpha(int c, double f) {
      return alphaOf(c, (int)Math.round((c >>> 24) * f));
   }

   private static int scaleAlpha(int c, float f) {
      return alphaOf(c, (int)Math.round((c >>> 24) * f));
   }

   private static int mix(int a, int b, double f) {
      f = Math.max(0.0, Math.min(1.0, f));
      int r = 0;
      for (int s = 0; s <= 24; s += 8) {
         r |= (int)Math.round((a >>> s & 0xFF) + ((b >>> s & 0xFF) - (a >>> s & 0xFF)) * f) << s;
      }
      return r;
   }

   private static int cycle(int[] p, double u) {
      double v = (u - Math.floor(u)) * p.length;
      int i = (int)v % p.length;
      double f = v - Math.floor(v);
      return mix(p[i], p[(i + 1) % p.length], f * f * (3.0 - 2.0 * f));
   }

   private static int ramp(int[] p, double u) {
      double v = Math.max(0.0, Math.min(1.0, u)) * (p.length - 1);
      int i = Math.min(p.length - 2, (int)v);
      return mix(p[i], p[i + 1], v - i);
   }

   private static int hsv(double h, double s, double v) {
      double k = (h - Math.floor(h)) * 6.0;
      double r = clamp(Math.abs(k - 3.0) - 1.0);
      double g = clamp(2.0 - Math.abs(k - 2.0));
      double b = clamp(2.0 - Math.abs(k - 4.0));
      return -16777216 | (int)(255.0 * v * (1.0 - s + s * r)) << 16 | (int)(255.0 * v * (1.0 - s + s * g)) << 8 | (int)(255.0 * v * (1.0 - s + s * b));
   }

   private static double clamp(double v) {
      return Math.max(0.0, Math.min(1.0, v));
   }

   private static double ground(Beam beam, Style style, double yLevel) {
      MinecraftClient mc = MinecraftClient.getInstance();
      if ("Player".equals(style.anchor) && mc.player != null) {
         return mc.player.getY();
      }
      if ("Surface".equals(style.anchor) && mc.world != null) {
         try {
            int bx = (int)Math.floor(beam.x());
            int bz = (int)Math.floor(beam.z());
            int y = mc.world.getChunk(bx >> 4, bz >> 4).sampleHeightmap(net.minecraft.world.Heightmap.Type.WORLD_SURFACE, bx & 15, bz & 15);
            if (y > mc.world.getBottomY()) {
               return y + 1;
            }
         } catch (Throwable ignored) {
         }
      }
      return yLevel;
   }

   private static int sides(Style style) {
      return switch (style.shape) {
         case "Square", "DNA" -> 4;
         case "Hexagon", "Crystal" -> 6;
         default -> 10;
      };
   }

   private static double topRadius(Style style, double span) {
      return switch (style.shape) {
         case "Tornado" -> Math.min(3.0, 1.0 + span / 60.0);
         case "Crystal" -> 0.45;
         default -> 1.0;
      };
   }

   private static double twist(Style style, double span) {
      return switch (style.shape) {
         case "Tornado", "DNA" -> Math.min(3.0, span / 45.0);
         default -> 0.0;
      };
   }

   private static double sideMul(Style style, int k) {
      return "Crystal".equals(style.shape) && (k & 1) == 1 ? 0.55 : 1.0;
   }

   private static double jitter(Style style, int k, double t) {
      if (!"Lightning".equals(style.shape)) {
         return 0.0;
      }
      long step = (long)Math.floor(t * 12.0);
      Random rng = new Random(k * 92837111L + step);
      return (rng.nextDouble() - 0.5) * 0.9;
   }

   private static int segments(String shape) {
      return switch (shape) {
         case "Square" -> 4;
         case "Hexagon" -> 6;
         case "Star" -> 10;
         default -> 16;
      };
   }

   private static double frac(double v) {
      return v - Math.floor(v);
   }

   private static double ease(double v) {
      return 1.0 - Math.pow(1.0 - Math.max(0.0, Math.min(1.0, v)), 3.0);
   }

   private static double pop(double v) {
      if (v <= 0.0) {
         return 0.0;
      }
      if (v >= 1.0) {
         return 1.0;
      }
      double u = v - 1.0;
      return 1.0 + 2.2 * u * u * u + 1.2 * u * u;
   }

   private static double hash(long a, long b) {
      long h = a * -7046029254386353131L ^ b * -4417276706812531889L;
      h = (h ^ h >>> 31) * -4658895280553007687L;
      h ^= h >>> 29;
      return (h >>> 11) / 9.007199254740992E15;
   }

   private static double sq(double v) {
      return v * v;
   }
}

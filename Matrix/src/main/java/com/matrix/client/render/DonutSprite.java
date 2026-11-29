package com.matrix.client.render;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

public record DonutSprite(int size, int[] rects, int[] colors) {
   private static final DonutSprite EMPTY = new DonutSprite(1, new int[0], new int[0]);
   public static final DonutSprite LOGO_HIGH = load("logo64");
   public static final DonutSprite LOGO_MID = load("logo44");
   public static final DonutSprite LOGO_LOW = load("logo24");
   public static final DonutSprite DONUT = load("donut");
   public static final DonutSprite BINOCULARS = load("binoculars");
   public static final DonutSprite BASE = load("base");
   public static final DonutSprite STAR = load("star");
   public static final DonutSprite HEART = load("heart");
   public static final DonutSprite GEM = load("gem");
   public static final DonutSprite EYE = load("eye");
   public static final DonutSprite[] SPRINKLES = new DonutSprite[]{load("sprinkle1"), load("sprinkle2"), load("sprinkle3"), load("sprinkle4")};

   public static DonutSprite logo(double size, double distance) {
      double s = size / Math.max(0.1, distance);
      return s > 0.14 ? LOGO_HIGH : (s > 0.05 ? LOGO_MID : LOGO_LOW);
   }

   private static DonutSprite load(String name) {
      try (InputStream raw = DonutSprite.class.getResourceAsStream("/assets/matrixclient/sprites/" + name + ".spr")) {
         if (raw == null) {
            return EMPTY;
         }
         DataInputStream in = new DataInputStream(new BufferedInputStream(raw));
         if (in.readInt() != 1397772849) {
            return EMPTY;
         }
         int w = in.readUnsignedByte();
         int h = in.readUnsignedByte();
         int n = in.readUnsignedShort();
         int[] rects = new int[n * 4];
         int[] colors = new int[n];
         for (int i = 0; i < n; i++) {
            for (int k = 0; k < 4; k++) {
               rects[i * 4 + k] = in.readUnsignedByte();
            }
            int r = in.readUnsignedByte();
            int g = in.readUnsignedByte();
            int b = in.readUnsignedByte();
            int a = in.readUnsignedByte();
            colors[i] = a << 24 | r << 16 | g << 8 | b;
         }
         return new DonutSprite(Math.max(w, h), rects, colors);
      } catch (IOException e) {
         return EMPTY;
      }
   }
}

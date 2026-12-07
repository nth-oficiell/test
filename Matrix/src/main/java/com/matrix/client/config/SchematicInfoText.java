package com.matrix.client.config;

/** Text of the Auto Builder "Schematic Info" control. Pure so it can be checked offline. */
public final class SchematicInfoText {
   private SchematicInfoText() {
   }

   /** Short label for the button: size, rotation, mirror and block count on one line. */
   public static String compact(int sizeX, int sizeY, int sizeZ, String rotation, String mirror, int blocks) {
      return sizeX + "x" + sizeY + "x" + sizeZ + " " + rotation + "deg " + mirrorCode(mirror) + " " + blocks;
   }

   /** Full summary printed in chat and in the toast. */
   public static String detail(
      String name, int sizeX, int sizeY, int sizeZ, String rotation, String mirror, int blocks, int blockTypes, int unsupported
   ) {
      String text = name
         + ": size "
         + sizeX
         + " x "
         + sizeY
         + " x "
         + sizeZ
         + ", rotation "
         + rotation
         + " degrees, mirror "
         + (mirror == null || "None".equalsIgnoreCase(mirror) ? "none" : mirror)
         + ", "
         + blocks
         + " blocks, "
         + blockTypes
         + " block types";
      return unsupported > 0 ? text + ", " + unsupported + " unsupported" : text;
   }

   /** MX / MZ / -- so the compact label stays readable on a button. */
   public static String mirrorCode(String mirror) {
      if ("X".equalsIgnoreCase(mirror)) {
         return "MX";
      }

      if ("Z".equalsIgnoreCase(mirror)) {
         return "MZ";
      }

      return "--";
   }
}

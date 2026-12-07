package com.matrix.client.utils;

import net.minecraft.resources.Identifier;

public enum IconsPngType {
   COMBAT("Combat", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/combat.png")),
   MOVEMENT("Movement", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/movement.png")),
   DONUTSMP("DonutSMP", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/donutsmp.png")),
   VISUAL("Visuals", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/visual.png")),
   MISC("Misc", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/misc.png")),
   NETWORK("Network", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/network.png")),
   BOTS("Bots", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/bots.png")),
   SETTING("Settings", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/settings.png")),
   CONFIGS("Configs", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/configs.png")),
   THEME("Theme", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/theme.png")),
   SOCIALS("Socials", Identifier.fromNamespaceAndPath("matrixclient", "textures/gui/icons/socials.png"));
   private final Identifier identifier;
   private final String iconsPngText;

   private IconsPngType(String text, Identifier identifier) {
      this.iconsPngText = text;
      this.identifier = identifier;
   }

   public String getText() {
      return this.iconsPngText;
   }

   public Identifier getIdentifier() {
      return this.identifier;
   }
}

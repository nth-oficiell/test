package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.gui.RotateQuaternionfApi;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.core.ClientAsset.Texture;
import net.minecraft.resources.Identifier;
import com.matrix.client.utils.QuaternionfRotateIdentifier;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.IconsPngType;

public class Capes extends Module implements RotateQuaternionfApi {
   private static final String MATRIXCLIENT = "matrixclient";
   private final EnumSetting enumHelper = new EnumSetting("Selected Cape", "Which bundled cape to wear (None = off)", "None", getClassicNone());
   private static final Map<Identifier, Capes.CapeAsset> CAKE_MOJANG_MAP = new HashMap<>();
   public static Identifier identifier = null;
   public final QuaternionfRotateIdentifier quaternionfRotate;
   private static Capes singleton;
   private final BooleanSetting booleanBase = new BooleanSetting("Show On Self", "Render the cape on your own player", true);
   private static final String TEXTURES_CAPES = "textures/capes/";
   public static final String NONE = "None";
   private static final Map<String, Identifier> MATRIX_CLASSIC_MAP = new LinkedHashMap<>();
   private final BooleanSetting capesBooleanBase = new BooleanSetting("3D Cape", "A real cloth cape that moves with you. Off uses the flat vanilla cape", true);

   public Capes() {
      super("Capes Library", IconsPngType.MISC);
      this.quaternionfRotate = new QuaternionfRotateIdentifier();
      this.addSettings(new ConfigSetting[]{this.enumHelper, this.booleanBase, this.capesBooleanBase});
      singleton = this;
   }

   public static Texture getIfAbsent(Identifier id) {
      return CAKE_MOJANG_MAP.computeIfAbsent(id, Capes.CapeAsset::new);
   }

   public Identifier getNoneClassic() {
      String formatText = this.enumHelper.getCurrentOption();
      return "None".equals(formatText) ? null : MATRIX_CLASSIC_MAP.get(formatText);
   }

   public static boolean isBaseInstance() {
      Capes singleton2 = singleton;
      return singleton2 == null || singleton2.capesBooleanBase.isEnabled();
   }

   @Override
   public void handleQuaternionfRotate(double quaternionfRotateValue, double quaternionfRotateValue2) {
      this.quaternionfRotate.handleAmountMin(quaternionfRotateValue, quaternionfRotateValue2);
   }

   @Override
   public void updateQuaternionfRotate() {
      this.quaternionfRotate.updateFlagMin();
   }

   public static Identifier getIdentifierInstance(AbstractClientPlayer abstractClientPlayerEntity) {
      if (Minecraft.getInstance().player != abstractClientPlayerEntity) {
         return null;
      } else if (identifier != null) {
         return identifier;
      } else if (!(ModuleRegistry.getModule(Capes.class) instanceof Capes capes && capes.isEnabled())) {
         return null;
      } else {
         return !capes.booleanBase.isEnabled() ? null : capes.getNoneClassic();
      }
   }

   public Identifier getIdentifier() {
      return this.getNoneClassic();
   }

   private static Identifier getIdentifier(String identifierText) {
      return Identifier.fromNamespaceAndPath("matrixclient", "textures/capes/" + identifierText + ".png");
   }

   static {
      MATRIX_CLASSIC_MAP.put("MATRIX V1 ", getIdentifier("obsidian_silver"));
      MATRIX_CLASSIC_MAP.put("MATRIX V2", getIdentifier("carbon_gold"));
      MATRIX_CLASSIC_MAP.put("MATRIX V3 CLASSIC", getIdentifier("midnight_cobalt"));
      MATRIX_CLASSIC_MAP.put("MATRIX V4", getIdentifier("crimson_core"));
      MATRIX_CLASSIC_MAP.put("MATRIX V5", getIdentifier("void_amethyst"));
      MATRIX_CLASSIC_MAP.put("GreenEven", getIdentifier("green_even"));
      MATRIX_CLASSIC_MAP.put("Minecon 2013", getIdentifier("minecon_2013"));
      MATRIX_CLASSIC_MAP.put("IronGolem", getIdentifier("iron_golem"));
      MATRIX_CLASSIC_MAP.put("Mojang Classic", getIdentifier("mojang_classic"));
      MATRIX_CLASSIC_MAP.put("Cake", getIdentifier("birthday_cake"));
   }

   public static boolean canCapesTextures(Identifier id) {
      return id != null && "matrixclient".equals(id.getNamespace()) && id.getPath().startsWith("textures/capes/");
   }

   @Override
   public void renderQuaternionfRotate(GuiGraphicsExtractor context, int quaternionfRotateValue, int matrixStackValue, int quaternionfRotateValue3, int materialFactor) {
      this.quaternionfRotate.renderIdentifierScale(context, quaternionfRotateValue, matrixStackValue, quaternionfRotateValue3, materialFactor, this.getIdentifier());
   }

   @Override
   public boolean canQuaternionfRotate(double quaternionfRotateValue, double quaternionfRotateValue2, int quaternionfRotateValue3, int quaternionfRotateValue4, int quaternionfRotateValue5, int quaternionfRotateValue6, int quaternionfRotateValue7) {
      return this.quaternionfRotate.canAmountMin(quaternionfRotateValue, quaternionfRotateValue2, quaternionfRotateValue3, quaternionfRotateValue4, quaternionfRotateValue5, quaternionfRotateValue6, quaternionfRotateValue7);
   }

   private static String[] getClassicNone() {
      String[] strings = new String[MATRIX_CLASSIC_MAP.size() + 1];
      strings[0] = "None";
      int classicNoneCounter = 1;

      for (String classicNoneText : MATRIX_CLASSIC_MAP.keySet()) {
         strings[classicNoneCounter++] = classicNoneText;
      }

      return strings;
   }

   private record CapeAsset(Identifier tex) implements Texture {
      @Override
      public Identifier texturePath() {
         return this.tex;
      }

      @Override
      public Identifier id() {
         return this.tex;
      }
   }
}

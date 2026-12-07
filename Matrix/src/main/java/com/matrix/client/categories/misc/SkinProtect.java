package com.matrix.client.categories.misc;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.gui.RotateQuaternionfApi;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ThreadLocalRandom;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.core.ClientAsset;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.QuaternionfRotateMatrixclient;
import com.matrix.client.utils.IconsPngType;

public class SkinProtect extends Module implements RotateQuaternionfApi {
   private static final Map<Identifier, PlayerSkin> MATRIXCLIENT_PONK_MAP;
   private final ButtonBase buttonBase;
   public static int matrixclientValue;
   private static final List<Identifier> TECHNOBLADE_MATRIXCLIENT_ITEMS = new ArrayList<>();
   public final QuaternionfRotateMatrixclient quaternionfRotateQuaternionf;
   private int skinShuffleValue = getNextInt();

   private void updateShuffleSkin() {
      if (TECHNOBLADE_MATRIXCLIENT_ITEMS.size() > 1) {
         int skinShuffleValue = this.skinShuffleValue;

         while (this.skinShuffleValue == skinShuffleValue) {
            this.skinShuffleValue = getNextInt();
         }
      }
   }

   private PlayerSkin getIfAbsent(int ifAbsentValue) {
      Identifier identifier = TECHNOBLADE_MATRIXCLIENT_ITEMS.get(Math.floorMod(ifAbsentValue, TECHNOBLADE_MATRIXCLIENT_ITEMS.size()));
      return MATRIXCLIENT_PONK_MAP.computeIfAbsent(identifier, id -> PlayerSkin.insecure(new SkinProtect.SkinAsset(id), null, null, PlayerModelType.WIDE));
   }

   static {
      for (String skinProtectText : new String[]{
         "technoblade",
         "dream",
         "georgenotfound",
         "sapnap",
         "skeppy",
         "fundy",
         "purpled",
         "ph1lza",
         "wilbursoot",
         "tommyinnit",
         "foolish_gamers",
         "grian",
         "mumbojumbo",
         "iskall85",
         "xisumavoid",
         "zombiecleo",
         "docm77",
         "impulsesv",
         "bdoubleo100",
         "falsesymmetry",
         "cubfan135",
         "geminitay",
         "smajor1995",
         "etho",
         "tubbo",
         "quackity",
         "captainpuffy",
         "nihachu",
         "eret",
         "hbomb94",
         "vurb",
         "slimecicle",
         "ponk"
      }) {
         TECHNOBLADE_MATRIXCLIENT_ITEMS.add(Identifier.fromNamespaceAndPath("matrixclient", "textures/skinprotect/" + skinProtectText + ".png"));
      }

      MATRIXCLIENT_PONK_MAP = new HashMap<>();
      matrixclientValue = -1;
   }

   @Override
   public void updateQuaternionfRotate() {
      this.quaternionfRotateQuaternionf.updateFlag();
   }

   @Override
   public void renderQuaternionfRotate(GuiGraphicsExtractor context, int quaternionfRotateValue, int editValue, int releaseRightLimit, int n4) {
      this.quaternionfRotateQuaternionf.renderMatrixclientScale(context, quaternionfRotateValue, editValue, releaseRightLimit, n4, this.skinShuffleValue);
   }

   public int getSkinShuffleValue() {
      return this.skinShuffleValue;
   }

   @Override
   public void handleQuaternionfRotate(double quaternionfRotateValue, double quaternionfRotateValue2) {
      this.quaternionfRotateQuaternionf.handleAmountFlag(quaternionfRotateValue, quaternionfRotateValue2);
   }

   public PlayerSkin getShuffleSkin() {
      return this.getIfAbsent(this.skinShuffleValue);
   }

   public static PlayerSkin getMatrixclientInstance(AbstractClientPlayer abstractClientPlayerEntity) {
      if (Minecraft.getInstance().player != abstractClientPlayerEntity) {
         return null;
      } else if (ModuleRegistry.getModule(SkinProtect.class) instanceof SkinProtect skinProtect) {
         if (matrixclientValue >= 0) {
            return skinProtect.getIfAbsent(matrixclientValue);
         } else {
            return !skinProtect.isEnabled() ? null : skinProtect.getShuffleSkin();
         }
      } else {
         return null;
      }
   }

   private static int getNextInt() {
      return TECHNOBLADE_MATRIXCLIENT_ITEMS.isEmpty() ? 0 : ThreadLocalRandom.current().nextInt(TECHNOBLADE_MATRIXCLIENT_ITEMS.size());
   }

   @Override
   protected void onEnable() {
      this.skinShuffleValue = getNextInt();
   }

   public SkinProtect() {
      super("SkinProtect", IconsPngType.MISC);
      this.buttonBase = new ButtonBase("Shuffle Skin", "Roll a new random trendy skin", "Shuffle", this::updateShuffleSkin);
      this.quaternionfRotateQuaternionf = new QuaternionfRotateMatrixclient();
      this.addSettings(new ConfigSetting[]{this.buttonBase});
   }

   @Override
   public boolean canQuaternionfRotate(double quaternionfRotateValue, double quaternionfRotateValue2, int quaternionfRotateValue3, int quaternionfRotateValue4, int quaternionfRotateValue5, int quaternionfRotateValue6, int quaternionfRotateValue7) {
      return this.quaternionfRotateQuaternionf.canAmountFlag(quaternionfRotateValue, quaternionfRotateValue2, quaternionfRotateValue3, quaternionfRotateValue4, quaternionfRotateValue5, quaternionfRotateValue6, quaternionfRotateValue7);
   }

   private record SkinAsset(Identifier tex) implements ClientAsset.Texture {
      @Override
      public Identifier id() {
         return this.tex;
      }

      @Override
      public Identifier texturePath() {
         return this.tex;
      }
   }
}

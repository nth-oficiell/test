package com.matrix.client.categories.misc;

import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.FriendNameStore;
import com.matrix.client.config.StringBase;
import com.matrix.client.utils.ProtectTexts.Builder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentContents;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.contents.PlainTextContents;
import net.minecraft.network.chat.contents.TranslatableContents;
import com.matrix.client.utils.ProtectTexts;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.YouUtils;
import com.matrix.client.utils.IconsPngType;

public class NameProtect extends Module {
   private final BooleanSetting booleanBase;
   private final Map<String, Integer> hideFriendMap;
   private final BooleanSetting hideFriends;
   private int hideFriendValue;
   private final StringBase stringBase = new StringBase("Alias", "Name to show instead of yours", "You");
   private long lastNanoTime;
   public static final String FRIEND = "Friend";
   public static final String PLAYER = "Player";
   private volatile ProtectTexts profileGame;
   private int hideFriendValueFriend;

   private static ComponentContents getMatrixFallback(ComponentContents matrixFallback, String matrixFallbackText, String builderText, ProtectTexts protectTexts) {
      if (matrixFallback instanceof PlainTextContents plainTextContent) {
         String nameProtectText = plainTextContent.text();
         String formatText2 = formatText(nameProtectText, matrixFallbackText, builderText, protectTexts);
         return (ComponentContents)(formatText2.equals(nameProtectText) ? matrixFallback : PlainTextContents.create(formatText2));
      } else if (matrixFallback instanceof TranslatableContents translatableTextContent) {
         Object[] matrixArgs = translatableTextContent.getArgs();
         if (matrixArgs != null && matrixArgs.length != 0) {
            Object[] objs = null;

            for (int i = 0; i < matrixArgs.length; i++) {
               Object obj = matrixArgs[i];
               Object obj2 = obj;
               if (obj instanceof Component text) {
                  obj2 = getStyleSiblings(text, matrixFallbackText, builderText, protectTexts);
               } else if (obj instanceof String matrixFallbackText4) {
                  obj2 = formatText(matrixFallbackText4, matrixFallbackText, builderText, protectTexts);
               }

               if (obj2 != obj) {
                  if (objs == null) {
                     objs = (Object[])matrixArgs.clone();
                  }

                  objs[i] = obj2;
               }
            }

            return (ComponentContents)(objs == null ? matrixFallback : new TranslatableContents(translatableTextContent.getKey(), translatableTextContent.getFallback(), objs));
         } else {
            return matrixFallback;
         }
      } else {
         return matrixFallback;
      }
   }

   public static boolean canFlag(String nameProtectText) {
      return YouUtils.canFlag(nameProtectText, getUsername());
   }

   public static String getString(String stringText) {
      NameProtect nameProtect = getNameProtect();
      if (nameProtect != null && nameProtect.isEnabled()) {
         String username = getUsername();
         if (YouUtils.canFlag(stringText, username)) {
            return nameProtect.formatYouBase();
         } else {
            String formatText = nameProtect.getHideFriend().formatText(stringText);
            return formatText != null ? formatText : stringText;
         }
      } else {
         return stringText;
      }
   }

   public static boolean isFlag() {
      NameProtect nameProtect = getNameProtect();
      return nameProtect != null && nameProtect.isEnabled() && nameProtect.getBase() != 0;
   }

   public NameProtect() {
      super("Name Protect", IconsPngType.MISC);
      this.booleanBase = new BooleanSetting("Hide Others", "Also hide other players' names. They show as Player1, Player2...", false);
      this.hideFriends = new BooleanSetting("Hide Friends", "Also hide your friends' names. They show as Friend1, Friend2...", false);
      this.profileGame = ProtectTexts.INSTANCE;
      this.hideFriendValueFriend = -1;
      this.hideFriendValue = -1;
      this.hideFriendMap = new HashMap<>();
      this.addSettings(new ConfigSetting[]{this.stringBase, this.booleanBase, this.hideFriends});
   }

   public String formatYouBase() {
      String youText = this.stringBase.getCurrentText();
      return youText != null && !youText.isEmpty() ? youText : "You";
   }

   public static Component getDisplayName(Component displayName) {
      if (displayName == null) {
         return displayName;
      } else {
         NameProtect nameProtect = getNameProtect();
         if (nameProtect != null && nameProtect.isEnabled()) {
            String username = getUsername();
            ProtectTexts hideFriend = nameProtect.getHideFriend();
            return username == null && hideFriend.isFlag() ? displayName : getStyleSiblings(displayName, username, nameProtect.formatYouBase(), hideFriend);
         } else {
            return displayName;
         }
      }
   }

   public static boolean isFlag5() {
      NameProtect nameProtect = getNameProtect();
      return nameProtect != null && nameProtect.isEnabled();
   }

   private ProtectTexts getProfileGame(Minecraft client, int profileGameValue) {
      String username = getUsername();
      var linkedHash = FriendNameStore.getFriendNames();
      var hashSet = new HashSet();

      for (String profileGameText : linkedHash) {
         hashSet.add(profileGameText.toLowerCase(Locale.ROOT));
      }

      PipelineBuilder builder = new Builder();
      if ((profileGameValue & 2) != 0) {
         for (int i = 0; i < linkedHash.size(); i++) {
            String youText = (String)linkedHash.get(i);
            if (!YouUtils.canFlag(youText, username)) {
               builder.put(youText, "Friend" + (i + 1));
            }
         }
      }

      if ((profileGameValue & 1) != 0) {
         ClientPacketListener networkHandler = client.getConnection();
         if (networkHandler != null) {
            for (PlayerInfo playerListEntry : networkHandler.getOnlinePlayers()) {
               if (playerListEntry != null && playerListEntry.getProfile() != null) {
                  this.handleHideFriend(builder, playerListEntry.getProfile().name(), username, hashSet);
               }
            }
         }

         if (client.level != null) {
            for (AbstractClientPlayer abstractClientPlayerEntity : FrameSnapshot.players()) {
               if (abstractClientPlayerEntity != null && abstractClientPlayerEntity.getGameProfile() != null) {
                  this.handleHideFriend(builder, abstractClientPlayerEntity.getGameProfile().name(), username, hashSet);
               }
            }
         }
      }

      return builder.build();
   }

   public static String getUsername() {
      try {
         Minecraft instance = Minecraft.getInstance();
         if (instance != null && instance.getUser() != null) {
            String username = instance.getUser().getName();
            return username != null && !username.isEmpty() ? username : null;
         } else {
            return null;
         }
      } catch (Exception e) {
         return null;
      }
   }

   private static NameProtect getNameProtect() {
      return (NameProtect)ModuleRegistry.getModule(NameProtect.class);
   }

   ProtectTexts getHideFriend() {
      int hideFriendValue = this.getBase();
      if (hideFriendValue == 0) {
         return ProtectTexts.INSTANCE;
      } else {
         Minecraft instance = Minecraft.getInstance();
         if (instance != null && instance.isSameThread()) {
            long nanoTime = System.nanoTime();
            int playersNetwork = getPlayersNetwork(instance);
            if (hideFriendValue != this.hideFriendValueFriend || playersNetwork != this.hideFriendValue || nanoTime - this.lastNanoTime >= 500000000L) {
               this.hideFriendValueFriend = hideFriendValue;
               this.hideFriendValue = playersNetwork;
               this.lastNanoTime = nanoTime;
               this.profileGame = this.getProfileGame(instance, hideFriendValue);
            }
         }

         return this.profileGame;
      }
   }

   public static String formatYou() {
      NameProtect nameProtect = getNameProtect();
      return nameProtect == null ? "You" : nameProtect.formatYouBase();
   }

   static Component getStyleSiblings(Component styleSiblings, String styleSiblingsText, String builderText, ProtectTexts protectTexts) {
      ComponentContents content = styleSiblings.getContents();
      ComponentContents matrixFallback = getMatrixFallback(content, styleSiblingsText, builderText, protectTexts);
      var siblings = styleSiblings.getSiblings();
      Component[] texts = null;

      for (int i = 0; i < siblings.size(); i++) {
         Component text2 = (Component)siblings.get(i);
         Component styleSiblings2 = getStyleSiblings(text2, styleSiblingsText, builderText, protectTexts);
         if (styleSiblings2 != text2 && texts == null) {
            texts = siblings.toArray(new Component[0]);
         }

         if (texts != null) {
            texts[i] = styleSiblings2;
         }
      }

      if (matrixFallback == content && texts == null) {
         return styleSiblings;
      } else {
         MutableComponent setStyle = MutableComponent.create(matrixFallback).setStyle(styleSiblings.getStyle());

         for (Component text3 : texts != null ? List.of(texts) : siblings) {
            setStyle.append(text3);
         }

         return setStyle;
      }
   }

   private static String formatText(String nameProtectText, String asciiLowerText, String builderText, ProtectTexts protectTexts) {
      return YouUtils.formatAsciiLower(protectTexts.getString(nameProtectText), asciiLowerText, builderText);
   }

   private int getBase() {
      return (this.booleanBase.isEnabled() ? 1 : 0) | (this.hideFriends.isEnabled() ? 2 : 0);
   }

   private static int getPlayersNetwork(Minecraft client) {
      ClientPacketListener networkHandler = client.getConnection();
      int playersNetworkValue = networkHandler == null ? 0 : networkHandler.getOnlinePlayers().size();
      int playersNetworkValue2 = client.level == null ? 0 : FrameSnapshot.players().size();
      return playersNetworkValue * 65537 + playersNetworkValue2;
   }

   private void handleHideFriend(PipelineBuilder builder, String friendText, String username, Set<String> set) {
      if (ProtectTexts.canFlag(friendText) && !YouUtils.canFlag(friendText, username) && !builder.has(friendText)) {
         String lowerCase = friendText.toLowerCase(Locale.ROOT);
         if (!set.contains(lowerCase)) {
            Integer hidefriendmap = this.hideFriendMap.get(lowerCase);
            if (hidefriendmap == null) {
               if (this.hideFriendMap.size() >= 4096) {
                  this.hideFriendMap.clear();
               }

               hidefriendmap = this.hideFriendMap.size() + 1;
               this.hideFriendMap.put(lowerCase, hidefriendmap);
            }

            builder.put(friendText, "Player" + hidefriendmap);
         }
      }
   }

   public static String getSubstring(String substringText) {
      NameProtect nameProtect = getNameProtect();
      return nameProtect != null && nameProtect.isEnabled() ? YouUtils.formatAsciiLower(nameProtect.getHideFriend().getString(substringText), getUsername(), nameProtect.formatYouBase()) : substringText;
   }
}

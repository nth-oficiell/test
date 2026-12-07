package com.matrix.client.categories.donutsmp;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ColorSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.EnumSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.categories.misc.FakeCoordinates;
import com.matrix.client.render.DonutBeams;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import org.joml.Matrix4f;
import ai.auth.Module;
import com.matrix.client.utils.DonutBaseStore;
import com.matrix.client.utils.IconsPngType;

public class SusChunkFinderV2 extends Module {
   private final BooleanSetting toastSetting = new BooleanSetting("Toast", "Shows a toast message when a base chunk is found.", true);
   private final BooleanSetting chatSetting = new BooleanSetting("Chat Message", "Also writes the found chunk into the chat.", true);
   private final BooleanSetting soundSetting = new BooleanSetting("Sound", "Plays a sound when a base chunk is found.", true);
   private final IntegerSetting maxDistance = new IntegerSetting("Max Distance", "Only render base chunks within this many chunks.", 32, 1, 64);
   private final IntegerSetting yLevel = new IntegerSetting("Y Level", "Height the golden chunk is rendered at.", 64, -64, 320);
   private final IntegerSetting height = new IntegerSetting("Height", "Thickness of the golden chunk in blocks.", 1, 0, 64);
   private final ColorSetting sideColor = new ColorSetting("Side Color", "Fill color of the chunk", 0x46FFC400);
   private final ColorSetting lineColor = new ColorSetting("Line Color", "Outline color of the chunk", 0xFFFFD700);
   private final EnumSetting renderMode = new EnumSetting("Render Mode", "Chunk = golden chunk, Beam = beam into the sky in the middle of the chunk, Both.", "Chunk", "Chunk", "Beam", "Both");
   private final EnumSetting beamShape = new EnumSetting("Beam Shape", "Shape of the beam.", "Cylinder", "Cylinder", "Square", "Hexagon", "Crystal", "Tornado", "Lightning", "DNA");
   private final DoubleSetting beamWidth = new DoubleSetting("Beam Width", "Width of the beam in blocks.", 0.6, 0.1, 4.0);
   private final IntegerSetting beamBottom = new IntegerSetting("Beam Bottom", "Lowest Y of the beam.", -64, -64, 320);
   private final IntegerSetting beamTop = new IntegerSetting("Beam Top", "Highest Y of the beam.", 320, -64, 320);
   private final BooleanSetting beamGlow = new BooleanSetting("Beam Glow", "Draws a wider transparent glow around the beam.", true);
   private final DoubleSetting glowSize = new DoubleSetting("Glow Size", "How wide the glow is.", 2.5, 0.5, 8.0);
   private final EnumSetting colorMode = new EnumSetting("Beam Color Mode", "Static and Gradient use your colors, the others are animated color themes.", "Donut", "Static", "Gradient", "Rainbow", "Donut", "Fire", "Galaxy", "Ice");
   private final ColorSetting beamColor = new ColorSetting("Beam Color", "Main color. Its alpha is the transparency of the beam.", (int)0xC82979FFL);
   private final ColorSetting beamColor2 = new ColorSetting("Beam Color 2", "Second color of the Gradient mode.", (int)0xC8FF5C8AL);
   private final DoubleSetting colorLength = new DoubleSetting("Color Length", "Blocks until the colors repeat along the beam.", 40.0, 4.0, 200.0);
   private final DoubleSetting beamSpeed = new DoubleSetting("Beam Speed", "Speed of all animations (0 = still).", 1.0, 0.0, 4.0);
   private final BooleanSetting beamPulse = new BooleanSetting("Beam Pulse", "The beam pulses in width and brightness.", true);
   private final BooleanSetting beamFade = new BooleanSetting("Beam Fade", "The beam fades out towards the top.", true);
   private final BooleanSetting distanceScale = new BooleanSetting("Distance Scale", "Beams far away get wider so you can still see them.", true);
   private final EnumSetting ringShape = new EnumSetting("Rings", "Shape of the rings that rise along the beam.", "Circle", "Off", "Circle", "Square", "Hexagon", "Star");
   private final IntegerSetting ringCount = new IntegerSetting("Ring Count", "Number of rings.", 5, 0, 20);
   private final DoubleSetting ringSize = new DoubleSetting("Ring Size", "Radius of the rings.", 2.2, 0.5, 12.0);
   private final DoubleSetting ringSpeed = new DoubleSetting("Ring Speed", "Speed of the rings.", 1.0, 0.0, 5.0);
   private final DoubleSetting ringTilt = new DoubleSetting("Ring Tilt", "How much the rings wobble.", 0.25, 0.0, 1.0);
   private final IntegerSetting spiralStrands = new IntegerSetting("Spiral Strands", "Light strands that wind up around the beam.", 2, 0, 8);
   private final DoubleSetting spiralRadius = new DoubleSetting("Spiral Radius", "Radius of the strands and sparkles.", 1.6, 0.5, 10.0);
   private final IntegerSetting sparkles = new IntegerSetting("Sparkles", "Number of twinkling sparkles.", 24, 0, 150);
   private final DoubleSetting effectHeight = new DoubleSetting("Effect Height", "How high the effects reach above the ground.", 28.0, 4.0, 100.0);
   private final DoubleSetting effectOpacity = new DoubleSetting("Effect Opacity", "Opacity of rings, spirals and sparkles.", 1.0, 0.0, 1.0);
   private final EnumSetting anchor = new EnumSetting("Anchor", "Where the beam stands: Surface = on the ground, YLevel = at y-level, Player = at your height.", "Surface", "Surface", "YLevel", "Player");
   private final BooleanSetting throughWalls = new BooleanSetting("Through Walls", "Shows the beam and its effects through blocks.", true);
   private final EnumSetting iconsSetting = new EnumSetting("Icons", "What flies around the beam.", "Logo", "Off", "Logo", "Donuts", "Sprinkles", "Binoculars", "Bases", "Stars", "Hearts", "Gems", "Eyes", "Mixed");
   private final IntegerSetting iconCount = new IntegerSetting("Icon Count", "Number of icons.", 6, 0, 24);
   private final DoubleSetting iconSize = new DoubleSetting("Icon Size", "Size of the icons in blocks.", 1.7, 0.3, 8.0);
   private final DoubleSetting iconRadius = new DoubleSetting("Icon Radius", "Distance of the icons to the beam.", 3.8, 0.5, 20.0);
   private final DoubleSetting iconSpeed = new DoubleSetting("Icon Speed", "Speed of the icons.", 1.0, 0.0, 5.0);
   private final EnumSetting iconMotion = new EnumSetting("Icon Motion", "How the icons move.", "Spiral", "Orbit", "Spiral", "Rain", "Bounce", "Crown", "Swarm");
   private final EnumSetting iconFacing = new EnumSetting("Icon Facing", "Camera = always look at you, Spin = turn around like items.", "Camera", "Camera", "Spin");
   private final BooleanSetting iconTrail = new BooleanSetting("Icon Trail", "Icons leave a glowing trail.", true);
   private final BooleanSetting iconGlow = new BooleanSetting("Icon Glow", "Soft glow behind the icons.", true);
   private final EnumSetting hologram = new EnumSetting("Hologram", "Big floating picture above the base. Mixed changes every few seconds.", "Logo", "Off", "Logo", "Donuts", "Sprinkles", "Binoculars", "Bases", "Stars", "Hearts", "Gems", "Eyes", "Mixed");
   private final DoubleSetting hologramSize = new DoubleSetting("Hologram Size", "Size of the hologram in blocks.", 4.5, 0.5, 20.0);
   private final DoubleSetting hologramHeight = new DoubleSetting("Hologram Height", "Height of the hologram above the ground.", 9.0, 0.0, 60.0);
   private final BooleanSetting hologramCone = new BooleanSetting("Hologram Cone", "Light cone from the ground up to the hologram.", true);
   private final BooleanSetting hologramSprinkles = new BooleanSetting("Hologram Sprinkles", "Sprinkles circle around the hologram.", true);
   private final EnumSetting plate = new EnumSetting("Ground Plate", "Animated plate on the ground.", "Donut", "Off", "Donut", "Logo", "Runes", "Radar", "Hexagons", "Shockwave", "Vortex", "Equalizer");
   private final DoubleSetting plateSize = new DoubleSetting("Plate Size", "Radius of the plate in blocks.", 7.0, 1.0, 30.0);
   private final DoubleSetting plateSpeed = new DoubleSetting("Plate Speed", "Speed of the plate and the crystals.", 1.0, 0.0, 5.0);
   private final DoubleSetting plateOpacity = new DoubleSetting("Plate Opacity", "Opacity of the plate.", 1.0, 0.0, 1.0);
   private final IntegerSetting plateLayers = new IntegerSetting("Plate Layers", "Number of plates floating above each other.", 1, 1, 8);
   private final DoubleSetting plateSpacing = new DoubleSetting("Plate Spacing", "Distance between the floating plates.", 1.1, 0.2, 6.0);
   private final IntegerSetting crystals = new IntegerSetting("Crystals", "Floating crystals around the plate.", 6, 0, 16);
   private final DoubleSetting crystalSize = new DoubleSetting("Crystal Size", "Size of the crystals.", 1.0, 0.3, 5.0);
   private final BooleanSetting arcs = new BooleanSetting("Crystal Lightning", "Lightning jumps from the crystals to the beam.", true);
   private final DonutBeams beams = new DonutBeams();

   public SusChunkFinderV2() {
      super("SusChunkFinderV2", IconsPngType.DONUTSMP);
      this.addSettings(
         new ConfigSetting[]{this.toastSetting, this.chatSetting, this.soundSetting, this.maxDistance, this.renderMode, this.beamShape, this.beamWidth, this.beamBottom, this.beamTop, this.beamGlow, this.glowSize, this.colorMode, this.beamColor, this.beamColor2, this.colorLength, this.beamSpeed, this.beamPulse, this.beamFade, this.distanceScale, this.ringShape, this.ringCount, this.ringSize, this.ringSpeed, this.ringTilt, this.spiralStrands, this.spiralRadius, this.sparkles, this.effectHeight, this.effectOpacity, this.anchor, this.throughWalls, this.iconsSetting, this.iconCount, this.iconSize, this.iconRadius, this.iconSpeed, this.iconMotion, this.iconFacing, this.iconTrail, this.iconGlow, this.hologram, this.hologramSize, this.hologramHeight, this.hologramCone, this.hologramSprinkles, this.plate, this.plateSize, this.plateSpeed, this.plateOpacity, this.plateLayers, this.plateSpacing, this.crystals, this.crystalSize, this.arcs, this.yLevel, this.height, this.sideColor, this.lineColor}
      );
      DonutBaseStore.onNewBase(base -> {
         if (this.isEnabled()) {
            this.announce(base);
         }
      });
   }

   private void announce(DonutBaseStore.Base base) {
      int bx = base.chunkX() * 16 + 8;
      int bz = base.chunkZ() * 16 + 8;
      if (this.toastSetting.isEnabled()) {
         DisabledEnabled.getInstance().handleDisabledEnabled("Base Chunk Found!", "X " + bx + ", Z " + bz, true);
      }
      if (this.chatSetting.isEnabled() && mc.gui != null) {
         mc.gui.getChat().addClientSystemMessage(FakeCoordinates.getLiteral(Component.literal("\u00a78[\u00a7eSusChunkFinderV2\u00a78] \u00a77Golden chunk found at \u00a7eX " + bx + "\u00a77, \u00a7eZ " + bz)));
      }
      if (this.soundSetting.isEnabled() && mc.player != null) {
         mc.player.playSound(SoundEvents.PLAYER_LEVELUP, 0.6F, 1.2F);
      }
   }

   @Override
   protected void onEnable() {
      this.beams.clear();
      if (mc.gui != null) {
         int size = DonutBaseStore.size();
         mc.gui.getChat().addClientSystemMessage(Component.literal(size == 0 ? "\u00a78[\u00a7eSusChunkFinderV2\u00a78] \u00a77Waiting for base data from the server..." : "\u00a78[\u00a7eSusChunkFinderV2\u00a78] \u00a77" + size + " base chunk" + (size == 1 ? "" : "s") + " known."));
      }
   }

   @Override
   protected void onDisable() {
      this.beams.clear();
   }

   private DonutBeams.Style style() {
      DonutBeams.Style s = new DonutBeams.Style();
      s.shape = this.beamShape.getCurrentOption();
      s.width = this.beamWidth.getValue();
      s.bottom = this.beamBottom.getValue();
      s.top = this.beamTop.getValue();
      s.speed = this.beamSpeed.getValue();
      s.colorMode = this.colorMode.getCurrentOption();
      s.color = this.beamColor.getColor();
      s.color2 = this.beamColor2.getColor();
      s.colorLength = this.colorLength.getValue();
      s.pulse = this.beamPulse.isEnabled();
      s.fade = this.beamFade.isEnabled();
      s.distanceScale = this.distanceScale.isEnabled();
      s.glowSize = this.beamGlow.isEnabled() ? this.glowSize.getValue() : 0.0;
      s.ringShape = this.ringShape.getCurrentOption();
      s.ringCount = this.ringCount.getValue();
      s.ringSize = this.ringSize.getValue();
      s.ringSpeed = this.ringSpeed.getValue();
      s.ringTilt = this.ringTilt.getValue();
      s.spiralStrands = this.spiralStrands.getValue();
      s.spiralRadius = this.spiralRadius.getValue();
      s.sparkles = this.sparkles.getValue();
      s.effectHeight = this.effectHeight.getValue();
      s.effectOpacity = this.effectOpacity.getValue();
      s.anchor = this.anchor.getCurrentOption();
      s.throughWalls = this.throughWalls.isEnabled();
      s.icons = this.iconsSetting.getCurrentOption();
      s.iconCount = this.iconCount.getValue();
      s.iconSize = this.iconSize.getValue();
      s.iconRadius = this.iconRadius.getValue();
      s.iconSpeed = this.iconSpeed.getValue();
      s.iconMotion = this.iconMotion.getCurrentOption();
      s.iconFacing = this.iconFacing.getCurrentOption();
      s.iconTrail = this.iconTrail.isEnabled();
      s.iconGlow = this.iconGlow.isEnabled();
      s.hologram = this.hologram.getCurrentOption();
      s.hologramSize = this.hologramSize.getValue();
      s.hologramHeight = this.hologramHeight.getValue();
      s.hologramCone = this.hologramCone.isEnabled();
      s.hologramSprinkles = this.hologramSprinkles.isEnabled();
      s.plate = this.plate.getCurrentOption();
      s.plateSize = this.plateSize.getValue();
      s.plateSpeed = this.plateSpeed.getValue();
      s.plateOpacity = this.plateOpacity.getValue();
      s.plateLayers = this.plateLayers.getValue();
      s.plateSpacing = this.plateSpacing.getValue();
      s.crystals = this.crystals.getValue();
      s.crystalSize = this.crystalSize.getValue();
      s.arcs = this.arcs.isEnabled();
      return s;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.player == null || mc.level == null) {
         return;
      }
      String mode = this.renderMode.getCurrentOption();
      int pcx = mc.player.getBlockX() >> 4;
      int pcz = mc.player.getBlockZ() >> 4;
      int max = this.maxDistance.getValue();
      int color = this.lineColor.getColor();
      int sc = this.sideColor.getColor();
      float sr = (sc >> 16 & 0xFF) / 255.0F;
      float sg = (sc >> 8 & 0xFF) / 255.0F;
      float sb = (sc & 0xFF) / 255.0F;
      float sa = (sc >>> 24 & 0xFF) / 255.0F;
      double y1 = this.yLevel.getValue();
      double y2 = y1 + Math.max(0.02, this.height.getValue());
      float ry1 = VertexBuilderUtils.getAmount(y1);
      float ry2 = VertexBuilderUtils.getAmount(y2);
      Matrix4f matrix = VertexBuilderUtils.getMatrix();
      List<DonutBeams.Beam> beamList = mode.equals("Chunk") ? null : new ArrayList<>();
      Collection<DonutBaseStore.Base> bases = DonutBaseStore.all();

      for (DonutBaseStore.Base base : bases) {
         int cx = base.chunkX();
         int cz = base.chunkZ();
         if (Math.abs(cx - pcx) > max || Math.abs(cz - pcz) > max) {
            continue;
         }
         if (beamList != null) {
            beamList.add(new DonutBeams.Beam(base.id(), cx * 16.0 + 8.0, cz * 16.0 + 8.0));
         }
         if (mode.equals("Beam")) {
            continue;
         }
         double x1 = cx * 16.0;
         double z1 = cz * 16.0;
         float ax1 = VertexBuilderUtils.getAmountX(x1);
         float ax2 = VertexBuilderUtils.getAmountX(x1 + 16.0);
         float az1 = VertexBuilderUtils.getAmountForDouble(z1);
         float az2 = VertexBuilderUtils.getAmountForDouble(z1 + 16.0);
         if (!VertexBuilderUtils.canVector(x1 + 8.0, y1, z1 + 8.0, 32.0F)) {
            VertexBuilderUtils.handle(matrix, ax1, ry1, az1, ax2, ry2, az2, sr, sg, sb, sa);
            VertexBuilderUtils.handle(matrix, ax1, ry1, az1, ax2, ry2, az2, color, 2.0F);
         }
      }

      if (beamList != null) {
         this.beams.render(beamList, this.style(), y1);
      }
      VertexBuilderUtils.updateDrawImmediate();
   }

   public String getCountText() {
      return String.valueOf(DonutBaseStore.size());
   }
}

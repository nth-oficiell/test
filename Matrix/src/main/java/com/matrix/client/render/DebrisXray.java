package com.matrix.client.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.builders.UVPair;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.MultiBufferSource.BufferSource;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.rendertype.RenderSetup;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.joml.Matrix4f;
import org.joml.Vector3fc;

public final class DebrisXray {
   private static final float[] xrayNetheriteTable = new float[]{0.55F, 1.0F, 0.82F, 0.82F, 0.68F, 0.68F};
   private static BlockStateModel model;
   private static final Direction[] xrayNetheriteDirections = new Direction[]{
      Direction.DOWN, Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null
   };
   private static final BlockState defaultState = Blocks.ANCIENT_DEBRIS.defaultBlockState();
   private static final RenderPipeline register = RenderPipelines.register(
      RenderPipeline.builder(RenderPipelines.GUI_TEXTURED_SNIPPET)
         .withLocation(Identifier.fromNamespaceAndPath("matrixclient", "pipeline/netherite_xray"))
         .withCull(true)
         .withDepthWrite(false)
         .build()
   );
   private static final RenderType renderLayer = RenderType.create(
      "matrix_netherite_xray", RenderSetup.builder(DebrisXray.register).withTexture("Sampler0", TextureAtlas.LOCATION_BLOCKS).createRenderSetup()
   );
   private static float[] xrayNetheriteAmounts = new float[0];
   private static BufferSource immediate;

   public static int getLayerRender(List<BlockPos> list, int layerRenderBound) {
      if (list.isEmpty()) {
         return 0;
      } else {
         float[] xrayNetherite = getXrayNetherite();
         if (xrayNetherite.length == 0) {
            return 0;
         } else {
            Matrix4f matrix = VertexBuilderUtils.getMatrix();
            BufferSource immediate = getImmediate();
            VertexConsumer buffer = immediate.getBuffer(renderLayer);
            int layerRenderValue = Math.max(0, Math.min(255, layerRenderBound)) << 24;
            int layerRender = 0;

            for (int i = list.size() - 1; i >= 0; i--) {
               BlockPos blockPos = (BlockPos)list.get(i);
               if (!VertexBuilderUtils.canVector(blockPos.getX() + 0.5, blockPos.getY() + 0.5, blockPos.getZ() + 0.5, 1.0F)) {
                  float amountX = VertexBuilderUtils.getAmountX(blockPos.getX());
                  float layerRenderValue3 = VertexBuilderUtils.getAmount(blockPos.getY());
                  float amountForDouble = VertexBuilderUtils.getAmountForDouble(blockPos.getZ());

                  for (int j = 0; j < xrayNetherite.length; j += 6) {
                     int round = Math.round(255.0F * xrayNetherite[j + 5]);
                     buffer.addVertex(matrix, amountX + xrayNetherite[j], layerRenderValue3 + xrayNetherite[j + 1], amountForDouble + xrayNetherite[j + 2])
                        .setUv(xrayNetherite[j + 3], xrayNetherite[j + 4])
                        .setColor(layerRenderValue | round << 16 | round << 8 | round);
                  }

                  layerRender++;
               }
            }

            immediate.endBatch(renderLayer);
            return layerRender;
         }
      }
   }

   private static BufferSource getImmediate() {
      if (immediate == null) {
         immediate = MultiBufferSource.immediate(new ByteBufferBuilder(262144));
      }

      return immediate;
   }

   private DebrisXray() {
   }

   private static float[] getXrayNetherite() {
      BlockStateModel model2 = Minecraft.getInstance().getBlockRenderer().getBlockModel(defaultState);
      if (model2 == null) {
         return new float[0];
      } else if (model2 == model) {
         return xrayNetheriteAmounts;
      } else {
         List parts = model2.collectParts(RandomSource.create(42L));
         int xrayNetheriteTotal = 0;

         for (BlockModelPart blockModelPart : (Iterable<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>) (parts)) {
            for (Direction direction : xrayNetheriteDirections) {
               xrayNetheriteTotal += blockModelPart.getQuads(direction).size();
            }
         }

         float[] xrayNetheriteAmounts2 = new float[xrayNetheriteTotal * 4 * 6];
         int xrayNetheriteCounter = 0;

         for (BlockModelPart blockModelPart2 : (Iterable<net.minecraft.client.renderer.block.dispatch.BlockStateModelPart>) (parts)) {
            for (Direction xrayNetheriteDirectionsItem : xrayNetheriteDirections) {
               for (BakedQuad bakedQuad : blockModelPart2.getQuads(xrayNetheriteDirectionsItem)) {
                  float xrayNetheriteValue = bakedQuad.shade() && bakedQuad.direction() != null ? xrayNetheriteTable[bakedQuad.direction().ordinal()] : 1.0F;

                  for (int i = 0; i < 4; i++) {
                     Vector3fc position = bakedQuad.position(i);
                     long texcoords = bakedQuad.packedUV(i);
                     xrayNetheriteAmounts2[xrayNetheriteCounter++] = position.x();
                     xrayNetheriteAmounts2[xrayNetheriteCounter++] = position.y();
                     xrayNetheriteAmounts2[xrayNetheriteCounter++] = position.z();
                     xrayNetheriteAmounts2[xrayNetheriteCounter++] = UVPair.unpackU(texcoords);
                     xrayNetheriteAmounts2[xrayNetheriteCounter++] = UVPair.unpackV(texcoords);
                     xrayNetheriteAmounts2[xrayNetheriteCounter++] = xrayNetheriteValue;
                  }
               }
            }
         }

         model = model2;
         xrayNetheriteAmounts = xrayNetheriteAmounts2;
         return xrayNetheriteAmounts2;
      }
   }
}

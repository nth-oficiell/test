package com.matrix.client.render;

import com.matrix.client.inventory.ConstLitematicaUtils;
import com.matrix.client.world.BlockStateType;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.ByteBufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat.Mode;
import com.mojang.math.Axis;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.Long2ByteOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.object.chest.ChestModel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.Sheets;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelDispatcher;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.renderer.blockentity.state.ChestRenderState.ChestMaterialType;
import net.minecraft.client.renderer.chunk.ChunkSectionLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.core.BlockPos.MutableBlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.ARGB;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.CopperChestBlock;
import net.minecraft.world.level.block.EnderChestBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.TrappedChestBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3fc;

final class BlockBuffer implements AutoCloseable {
   private BufferBuilder bufferBuilder;
   private static final BlockStateType[] offsetMutableBlockStateTypes = BlockStateType.values();
   private final PoseStack matrixStack;
   private static final Direction[] offsetMutableDirections = Direction.values();
   private ModelPart model;
   private ModelPart modelModelTextured;
   private final ByteBufferBuilder bufferAllocator;
   private final ByteBufferBuilder bufferAllocatorBufferAllocat;
   private static final ChunkSectionLayer[] bufferCloseBlockRenderLayers = ChunkSectionLayer.values();
   private ModelPart modelTexturedModelPart;
   private final ByteBufferBuilder blockBufferBufferAllocator;
   private int indexCount;
   private BufferBuilder bufferCloseBufferBuilder;
   private final MutableBlockPos mutable;
   private final LongOpenHashSet longOpenHashSet;
   private final BlockBuffer.ShadedVertexConsumer vertexColorConsumer;
   private final RandomSource random;
   private final int[] offsetMutableTable;
   private final ByteBufferBuilder[] bufferAllocators = new ByteBufferBuilder[ChunkSectionLayer.values().length];
   private final float[] bufferCloseTable;
   private final IntArrayList intArrayList;
   private BufferBuilder bufferAllocatorBufferBuilder;
   private final BufferBuilder[] bufferBuilders;

   private static void handle(int[] blockBufferValues, int blockBufferValue, int blockBufferValue2, int blockBufferValue3, int blockBufferValue4, int blockBufferValue5, int blockBufferValue6, int blockBufferValue7, int blockBufferValue8, int blockBufferValue9, int blockBufferValue10, int blockBufferValue11, int dirOffset) {
      blockBufferValues[0] = blockBufferValue;
      blockBufferValues[1] = blockBufferValue2;
      blockBufferValues[2] = blockBufferValue3;
      blockBufferValues[3] = blockBufferValue4;
      blockBufferValues[4] = blockBufferValue5;
      blockBufferValues[5] = blockBufferValue6;
      blockBufferValues[6] = blockBufferValue7;
      blockBufferValues[7] = blockBufferValue8;
      blockBufferValues[8] = blockBufferValue9;
      blockBufferValues[9] = blockBufferValue10;
      blockBufferValues[10] = blockBufferValue11;
      blockBufferValues[11] = dirOffset;
   }

   private boolean canArray(BlockStateModelDispatcher blockRenderManager, ChunkSectionLayer blockRenderLayer, SchemMatrix schemMatrix, BlockPos pos2, BlockState state, BlockBuffer.Context context, int arrayValue) {
      BufferBuilder bufferBuilders = this.getBufferBuilders(blockRenderLayer.ordinal());
      if (this.canMatrixStack(blockRenderManager, bufferBuilders, schemMatrix, pos2, state, context)) {
         return true;
      } else {
         int arrayLimit = 0;
         if (canBlock(state)) {
            arrayLimit = this.getMatrixStack(this.getBufferAllocator(), schemMatrix, pos2, state);
         }

         boolean array;
         if (arrayLimit > 0) {
            array = true;
            this.indexCount += arrayLimit;
         } else {
            array = this.canMinSprite(blockRenderManager, bufferBuilders, schemMatrix, pos2, state, context);
            if (array) {
               this.indexCount += 6;
            }
         }

         this.intArrayList.add(arrayValue);
         return array;
      }
   }

   private static void handleNormalLine(BufferBuilder buffer, float normalLineValue, float normalLineValue2, float normalLineValue3, float normalLineValue4, float normalLineValue5, float normalLineValue6, int normalLineValue7, int normalLineValue8, int normalLineValue9, int round, float wallsThrough) {
      float normalLineFactor = normalLineValue4 - normalLineValue;
      float normalLineFactor2 = normalLineValue5 - normalLineValue2;
      float normalLineFactor3 = normalLineValue6 - normalLineValue3;
      float distance = (float)Math.sqrt(normalLineFactor * normalLineFactor + normalLineFactor2 * normalLineFactor2 + normalLineFactor3 * normalLineFactor3);
      float normalLineValue12;
      float normalLineValue13;
      float normalLineValue14;
      if (distance > 1.0E-6F) {
         normalLineValue12 = normalLineFactor / distance;
         normalLineValue13 = normalLineFactor2 / distance;
         normalLineValue14 = normalLineFactor3 / distance;
      } else {
         normalLineValue12 = 0.0F;
         normalLineValue13 = 1.0F;
         normalLineValue14 = 0.0F;
      }

      buffer.addVertex(normalLineValue, normalLineValue2, normalLineValue3).setColor(normalLineValue7, normalLineValue8, normalLineValue9, round).setNormal(normalLineValue12, normalLineValue13, normalLineValue14).setLineWidth(wallsThrough);
      buffer.addVertex(normalLineValue4, normalLineValue5, normalLineValue6).setColor(normalLineValue7, normalLineValue8, normalLineValue9, round).setNormal(normalLineValue12, normalLineValue13, normalLineValue14).setLineWidth(wallsThrough);
   }

   private static void handle(Direction direction, int blockBufferValue, int blockBufferValue2, int blockBufferValue3, int[] blockBufferValues) {
      int blockBufferValue4 = blockBufferValue + 1;
      int blockBufferValue5 = blockBufferValue2 + 1;
      int dirOffset = blockBufferValue3 + 1;
      switch (direction) {
         case DOWN:
            handle(blockBufferValues, blockBufferValue, blockBufferValue2, blockBufferValue3, blockBufferValue4, blockBufferValue2, blockBufferValue3, blockBufferValue4, blockBufferValue2, dirOffset, blockBufferValue, blockBufferValue2, dirOffset);
            break;
         case UP:
            handle(blockBufferValues, blockBufferValue, blockBufferValue5, blockBufferValue3, blockBufferValue4, blockBufferValue5, blockBufferValue3, blockBufferValue4, blockBufferValue5, dirOffset, blockBufferValue, blockBufferValue5, dirOffset);
            break;
         case NORTH:
            handle(blockBufferValues, blockBufferValue, blockBufferValue2, blockBufferValue3, blockBufferValue4, blockBufferValue2, blockBufferValue3, blockBufferValue4, blockBufferValue5, blockBufferValue3, blockBufferValue, blockBufferValue5, blockBufferValue3);
            break;
         case SOUTH:
            handle(blockBufferValues, blockBufferValue, blockBufferValue2, dirOffset, blockBufferValue4, blockBufferValue2, dirOffset, blockBufferValue4, blockBufferValue5, dirOffset, blockBufferValue, blockBufferValue5, dirOffset);
            break;
         case WEST:
            handle(blockBufferValues, blockBufferValue, blockBufferValue2, blockBufferValue3, blockBufferValue, blockBufferValue2, dirOffset, blockBufferValue, blockBufferValue5, dirOffset, blockBufferValue, blockBufferValue5, blockBufferValue3);
            break;
         case EAST:
            handle(blockBufferValues, blockBufferValue4, blockBufferValue2, blockBufferValue3, blockBufferValue4, blockBufferValue2, dirOffset, blockBufferValue4, blockBufferValue5, dirOffset, blockBufferValue4, blockBufferValue5, blockBufferValue3);
      }
   }

   @Override
   public void close() {
      for (ByteBufferBuilder bufferAllocator : this.bufferAllocators) {
         bufferAllocator.close();
      }

      this.bufferAllocator.close();
      this.blockBufferBufferAllocator.close();
   }

   private BufferBuilder getBufferBuilders(int index) {
      if (this.bufferBuilders[index] == null) {
         this.bufferAllocators[index].discard();
         this.bufferBuilders[index] = new BufferBuilder(
            this.bufferAllocators[index], Mode.QUADS, DefaultVertexFormat.BLOCK
         );
      }

      return this.bufferBuilders[index];
   }

   private ModelPart getModelTextured(ChestType chestType) {
      switch (chestType) {
         case LEFT:
            if (this.model == null) {
               this.model = ChestModel.createDoubleBodyLeftLayer().bakeRoot();
            }

            return this.model;
         case RIGHT:
            if (this.modelModelTextured == null) {
               this.modelModelTextured = ChestModel.createDoubleBodyRightLayer().bakeRoot();
            }

            return this.modelModelTextured;
         default:
            if (this.modelTexturedModelPart == null) {
               this.modelTexturedModelPart = ChestModel.createSingleBodyLayer().bakeRoot();
            }

            return this.modelTexturedModelPart;
      }
   }

   private static boolean canBlock(BlockState blockState) {
      Block block = blockState.getBlock();
      return block instanceof ChestBlock || block instanceof EnderChestBlock;
   }

   private static int getRgbScale(int rgbScaleValue, float rgbScaleValue2) {
      return ARGB.scaleRGB(rgbScaleValue, rgbScaleValue2);
   }

   private void handleSeedQuads(BufferBuilder buffer, BlockStateModelDispatcher blockRenderManager, SchemMatrix schemMatrix, BlockPos pos2, BlockState state, int seedQuadsValue, float wallsThrough) {
      List list;
      try {
         this.random.setSeed(state.getSeed(pos2));
         list = blockRenderManager.getBlockModel(state).collectParts(this.random);
      } catch (Throwable e) {
         this.handleForBufferBuilderSchemMatrix(buffer, schemMatrix, pos2.getX(), pos2.getY(), pos2.getZ(), seedQuadsValue, wallsThrough);
         return;
      }

      float positionValue = pos2.getX() - schemMatrix.schemMatrixValue;
      float seedQuadsValue4 = pos2.getY() - schemMatrix.matrixStackValue;
      float seedQuadsValue5 = pos2.getZ() - schemMatrix.arrayHashValue;
      int seedQuadsValue6 = seedQuadsValue >> 16 & 0xFF;
      int seedQuadsValue7 = seedQuadsValue >> 8 & 0xFF;
      int seedQuadsValue8 = seedQuadsValue & 0xFF;
      int round = Math.round(255.0F);

      for (int i = 0; i < list.size(); i++) {
         BlockStateModelPart blockModelPart = (BlockStateModelPart)list.get(i);
         this.handlePosition(buffer, blockModelPart.getQuads(null), positionValue, seedQuadsValue4, seedQuadsValue5, seedQuadsValue6, seedQuadsValue7, seedQuadsValue8, round, wallsThrough);

         for (Direction direction : offsetMutableDirections) {
            this.handlePosition(buffer, blockModelPart.getQuads(direction), positionValue, seedQuadsValue4, seedQuadsValue5, seedQuadsValue6, seedQuadsValue7, seedQuadsValue8, round, wallsThrough);
         }
      }
   }

   private void handleUnpackExtra(SchemMatrix schemMatrix, BlockBuffer.Context context, BlockStateModelDispatcher blockRenderManager) {
      OpacityColorData config = context.config;
      float wallsThrough = config.getWallsThrough();

      for (int i = 0; i < schemMatrix.hashOpenTable.length; i++) {
         BlockStateType blockStateType = offsetMutableBlockStateTypes[schemMatrix.unpackExtraTable[i]];
         if (blockStateType != BlockStateType.UNKNOWN) {
            int index = schemMatrix.hashOpenTable[i];
            BlockPos position = context.positions.get(index);
            BlockState expected = context.expected.get(index);
            if (expected != null && !expected.isAir() && config.canPlayerForInt(position.getY())) {
               boolean unpackExtraFlag = expected.getRenderShape() != RenderShape.INVISIBLE;
               boolean ghostDrawn = false;
               if (config.canModeMissing(blockStateType)) {
                  FluidState fluidState = expected.getFluidState();
                  if (!fluidState.isEmpty()) {
                     this.handleFluidRender(blockRenderManager, this.getBufferBuilders(ItemBlockRenderTypes.getRenderLayer(fluidState).ordinal()), position, expected, context);
                     ghostDrawn = true;
                  }

                  if (unpackExtraFlag) {
                     ghostDrawn |= this.canArray(blockRenderManager, ItemBlockRenderTypes.getChunkRenderType(expected), schemMatrix, position, expected, context, index);
                  }
               }

               if (config.canModeRender(blockStateType)) {
                  int unpackExtraValue = ConstLitematicaUtils.getValueForBlockStateType(blockStateType);
                  float correctMissing = config.getCorrectMissing(blockStateType, ghostDrawn);
                  if (correctMissing > 0.002F) {
                     this.handle(this.getBufferAllocatorBufferAllocatorBufferBuilder(), schemMatrix, position.getX(), position.getY(), position.getZ(), unpackExtraValue, correctMissing);
                  }

                  if (config.outlines()) {
                     boolean unpackExtraFlag3 = blockStateType == BlockStateType.MISSING && unpackExtraFlag;
                     if (unpackExtraFlag3) {
                        this.handleSeedQuads(this.getBufferAllocatorBufferCloseBufferBuilder(), blockRenderManager, schemMatrix, position, expected, unpackExtraValue, wallsThrough);
                     } else {
                        this.handleForBufferBuilderSchemMatrix(this.getBufferAllocatorBufferCloseBufferBuilder(), schemMatrix, position.getX(), position.getY(), position.getZ(), unpackExtraValue, wallsThrough);
                     }
                  }
               }
            }
         }
      }

      if (config.canModeRender(BlockStateType.EXTRA) && schemMatrix.longArray.length > 0) {
         int valueForBlockStateType = ConstLitematicaUtils.getValueForBlockStateType(BlockStateType.EXTRA);
         float blockBufferBound = config.getCorrectMissing(BlockStateType.EXTRA, false);

         for (long unpackExtraValue3 : schemMatrix.longArray) {
            int unpackLongX = BlockPos.getX(unpackExtraValue3);
            int unpackLongY = BlockPos.getY(unpackExtraValue3);
            int unpackLongZ = BlockPos.getZ(unpackExtraValue3);
            if (config.canPlayerForInt(unpackLongY)) {
               if (blockBufferBound > 0.002F) {
                  this.handle(this.getBufferAllocatorBufferAllocatorBufferBuilder(), schemMatrix, unpackLongX, unpackLongY, unpackLongZ, valueForBlockStateType, blockBufferBound);
               }

               if (config.outlines()) {
                  this.handleForBufferBuilderSchemMatrix(this.getBufferAllocatorBufferCloseBufferBuilder(), schemMatrix, unpackLongX, unpackLongY, unpackLongZ, valueForBlockStateType, wallsThrough);
               }
            }
         }
      }
   }

   private void handle(BufferBuilder buffer, SchemMatrix schemMatrix, int blockBufferValue, int unpackLongY, int unpackLongZ, int unpackExtraValue, float blockBufferBound) {
      float blockBufferValue5 = blockBufferValue - schemMatrix.schemMatrixValue;
      float blockBufferValue6 = unpackLongY - schemMatrix.matrixStackValue;
      float blockBufferValue7 = unpackLongZ - schemMatrix.arrayHashValue;
      float vertexColorValue = blockBufferValue5 + 1.0F;
      float blockBufferValue9 = blockBufferValue6 + 1.0F;
      float blockBufferValue10 = blockBufferValue7 + 1.0F;
      int blockBufferValue11 = unpackExtraValue >> 16 & 0xFF;
      int blockBufferValue12 = unpackExtraValue >> 8 & 0xFF;
      int blockBufferValue13 = unpackExtraValue & 0xFF;
      int blockBufferLimit = Math.round(Math.min(1.0F, Math.max(0.0F, blockBufferBound)) * 255.0F);
      if (blockBufferLimit > 0) {
         handleVertexColor(buffer, blockBufferValue5, blockBufferValue6, blockBufferValue7, vertexColorValue, blockBufferValue6, blockBufferValue7, vertexColorValue, blockBufferValue6, blockBufferValue10, blockBufferValue5, blockBufferValue6, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferLimit);
         handleVertexColor(buffer, blockBufferValue5, blockBufferValue9, blockBufferValue10, vertexColorValue, blockBufferValue9, blockBufferValue10, vertexColorValue, blockBufferValue9, blockBufferValue7, blockBufferValue5, blockBufferValue9, blockBufferValue7, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferLimit);
         handleVertexColor(buffer, vertexColorValue, blockBufferValue6, blockBufferValue7, blockBufferValue5, blockBufferValue6, blockBufferValue7, blockBufferValue5, blockBufferValue9, blockBufferValue7, vertexColorValue, blockBufferValue9, blockBufferValue7, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferLimit);
         handleVertexColor(buffer, blockBufferValue5, blockBufferValue6, blockBufferValue10, vertexColorValue, blockBufferValue6, blockBufferValue10, vertexColorValue, blockBufferValue9, blockBufferValue10, blockBufferValue5, blockBufferValue9, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferLimit);
         handleVertexColor(buffer, blockBufferValue5, blockBufferValue6, blockBufferValue7, blockBufferValue5, blockBufferValue6, blockBufferValue10, blockBufferValue5, blockBufferValue9, blockBufferValue10, blockBufferValue5, blockBufferValue9, blockBufferValue7, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferLimit);
         handleVertexColor(buffer, vertexColorValue, blockBufferValue6, blockBufferValue10, vertexColorValue, blockBufferValue6, blockBufferValue7, vertexColorValue, blockBufferValue9, blockBufferValue7, vertexColorValue, blockBufferValue9, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferLimit);
      }
   }

   private static int getColorWrong(BlockStateType blockStateType, BlockBuffer.Context context) {
      return switch (blockStateType) {
         case MISSING -> context.missingColor;
         case WRONG_BLOCK -> context.wrongBlockColor;
         case WRONG_STATE -> context.wrongStateColor;
         case EXTRA -> context.extraColor;
         case CORRECT -> context.correctColor;
         case UNKNOWN -> context.accentColor;
      };
   }

   void handleBufferClose(SchemMatrix schemMatrix, BlockBuffer.Context context) {
      Minecraft instance = Minecraft.getInstance();
      BlockStateModelDispatcher blockRenderManager = instance.getBlockRenderer();
      this.longOpenHashSet.clear();
      this.intArrayList.clear();
      this.indexCount = 0;

      for (Direction direction : offsetMutableDirections) {
         this.bufferCloseTable[direction.ordinal()] = context.view.getShade(direction, true);
      }

      Arrays.fill(this.bufferBuilders, null);
      this.bufferBuilder = null;
      this.bufferAllocatorBufferBuilder = null;
      this.bufferCloseBufferBuilder = null;
      if (context.config.isLitematicaStyle()) {
         this.handleUnpackExtra(schemMatrix, context, blockRenderManager);
      } else {
         this.handleConfigFluid(schemMatrix, context, blockRenderManager);
      }

      for (int i = 0; i < this.bufferBuilders.length; i++) {
         MeshData builtBuffer = this.bufferBuilders[i] == null ? null : this.bufferBuilders[i].build();
         BufferGpu gpusTransforms = schemMatrix.getGpusTransforms(bufferCloseBlockRenderLayers[i]);

         try {
            gpusTransforms.handleBufferDevice(builtBuffer);
         } finally {
            if (builtBuffer != null) {
               builtBuffer.close();
            }
         }
      }

      MeshData builtBuffer2 = this.bufferBuilder == null ? null : this.bufferBuilder.build();

      try {
         schemMatrix.getGhostSchem().handleBufferDevice(builtBuffer2);
      } finally {
         if (builtBuffer2 != null) {
            builtBuffer2.close();
         }
      }

      MeshData builtBuffer3 = this.bufferAllocatorBufferBuilder == null ? null : this.bufferAllocatorBufferBuilder.build();

      try {
         schemMatrix.getSchemOverlay().handleBufferDevice(builtBuffer3);
      } finally {
         if (builtBuffer3 != null) {
            builtBuffer3.close();
         }
      }

      schemMatrix.intArray = this.intArrayList.isEmpty() ? new int[0] : this.intArrayList.toIntArray();
      schemMatrix.bufferCloseValue = this.indexCount;
      MeshData builtBuffer4 = this.bufferCloseBufferBuilder == null ? null : this.bufferCloseBufferBuilder.build();

      try {
         schemMatrix.getSchemOutline().handleBufferDevice(builtBuffer4);
      } finally {
         if (builtBuffer4 != null) {
            builtBuffer4.close();
         }
      }
   }

   BlockBuffer() {
      this.bufferAllocatorBufferAllocat = new ByteBufferBuilder(262144);
      this.bufferAllocator = new ByteBufferBuilder(262144);
      this.blockBufferBufferAllocator = new ByteBufferBuilder(131072);
      this.matrixStack = new PoseStack();
      this.random = RandomSource.create();
      this.mutable = new MutableBlockPos();
      this.longOpenHashSet = new LongOpenHashSet();
      this.offsetMutableTable = new int[12];
      this.intArrayList = new IntArrayList();
      this.bufferBuilders = new BufferBuilder[ChunkSectionLayer.values().length];
      this.bufferCloseTable = new float[6];
      this.vertexColorConsumer = new BlockBuffer.ShadedVertexConsumer(this.bufferCloseTable);

      for (int i = 0; i < this.bufferAllocators.length; i++) {
         this.bufferAllocators[i] = new ByteBufferBuilder(bufferCloseBlockRenderLayers[i].bufferSize());
      }
   }

   private void handlePosition(BufferBuilder buffer, List<BakedQuad> list, float positionValue, float positionValue2, float positionValue3, int positionValue4, int positionValue5, int positionValue6, int round, float wallsThrough) {
      for (int i = 0; i < list.size(); i++) {
         BakedQuad bakedQuad = (BakedQuad)list.get(i);

         for (int j = 0; j < 4; j++) {
            Vector3fc position = bakedQuad.position(j);
            Vector3fc position2 = bakedQuad.position(j + 1 & 3);
            handleNormalLine(buffer, positionValue + position.x(), positionValue2 + position.y(), positionValue3 + position.z(), positionValue + position2.x(), positionValue2 + position2.y(), positionValue3 + position2.z(), positionValue4, positionValue5, positionValue6, round, wallsThrough);
         }
      }
   }

   private static void handleVertexColor(
      BufferBuilder buffer,
      float vertexColorValue,
      float vertexColorValue2,
      float vertexColorValue3,
      float vertexColorValue4,
      float vertexColorValue5,
      float vertexColorValue6,
      float vertexColorValue7,
      float vertexColorValue8,
      float vertexColorValue9,
      float vertexColorValue10,
      float vertexColorValue11,
      float vertexColorValue12,
      int vertexColorValue13,
      int vertexColorValue14,
      int vertexColorValue15,
      int blockBufferLimit
   ) {
      buffer.addVertex(vertexColorValue, vertexColorValue2, vertexColorValue3).setColor(vertexColorValue13, vertexColorValue14, vertexColorValue15, blockBufferLimit);
      buffer.addVertex(vertexColorValue4, vertexColorValue5, vertexColorValue6).setColor(vertexColorValue13, vertexColorValue14, vertexColorValue15, blockBufferLimit);
      buffer.addVertex(vertexColorValue7, vertexColorValue8, vertexColorValue9).setColor(vertexColorValue13, vertexColorValue14, vertexColorValue15, blockBufferLimit);
      buffer.addVertex(vertexColorValue10, vertexColorValue11, vertexColorValue12).setColor(vertexColorValue13, vertexColorValue14, vertexColorValue15, blockBufferLimit);
   }

   private int getMatrixStack(BufferBuilder buffer, SchemMatrix schemMatrix, BlockPos pos2, BlockState state) {
      try {
         ChestType chestType = state.hasProperty(ChestBlock.TYPE) ? state.getValue(ChestBlock.TYPE) : ChestType.SINGLE;
         ModelPart modelTextured = this.getModelTextured(chestType);
         if (modelTextured == null) {
            return 0;
         } else {
            TextureAtlasSprite copperChest = getCopperChest(state, chestType);
            if (copperChest == null) {
               return 0;
            } else {
               Direction direction = state.hasProperty(ChestBlock.FACING) ? state.getValue(ChestBlock.FACING) : Direction.NORTH;
               this.matrixStack.pushPose();

               try {
                  this.matrixStack.translate((float)(pos2.getX() - schemMatrix.schemMatrixValue), (float)(pos2.getY() - schemMatrix.matrixStackValue), (float)(pos2.getZ() - schemMatrix.arrayHashValue));
                  this.matrixStack.translate(0.5F, 0.5F, 0.5F);
                  this.matrixStack.mulPose(Axis.YP.rotationDegrees(-direction.toYRot()));
                  this.matrixStack.translate(-0.5F, -0.5F, -0.5F);
                  modelTextured.render(
                     this.matrixStack,
                     this.vertexColorConsumer.getConsumerVertex(copperChest.wrap(buffer)),
                     15728880,
                     OverlayTexture.NO_OVERLAY
                  );
               } finally {
                  this.matrixStack.popPose();
               }

               return 18;
            }
         }
      } catch (Throwable e) {
         return 0;
      }
   }

   private boolean canMinSprite(BlockStateModelDispatcher blockRenderManager, BufferBuilder buffer, SchemMatrix schemMatrix, BlockPos pos2, BlockState state, BlockBuffer.Context context) {
      TextureAtlasSprite sprite = null;

      try {
         sprite = blockRenderManager.getBlockModel(state).particleIcon();
      } catch (Throwable e) {
      }

      if (sprite == null) {
         try {
            sprite = blockRenderManager.getBlockModelShaper().getParticleIcon(state);
         } catch (Throwable e2) {
         }
      }

      if (sprite == null) {
         return false;
      } else {
         double spriteValue = 0.0;
         double spriteValue2 = 0.0;
         double spriteValue3 = 0.0;
         double spriteValue4 = 1.0;
         double spriteValue5 = 1.0;
         double spriteValue6 = 1.0;

         double minX7;
         double minY8;
         double minZ9;
         double maxX10;
         double maxY11;
         double maxZ12;
         try {
            VoxelShape outlineShape = state.getShape(context.view, pos2);
            if (outlineShape != null && !outlineShape.isEmpty()) {
               AABB boundingBox = outlineShape.bounds();
               minX7 = boundingBox.minX;
               minY8 = boundingBox.minY;
               minZ9 = boundingBox.minZ;
               maxX10 = boundingBox.maxX;
               maxY11 = boundingBox.maxY;
               maxZ12 = boundingBox.maxZ;
            } else {
               minZ9 = 0.0;
               minY8 = 0.0;
               minX7 = 0.0;
               maxZ12 = 1.0;
               maxY11 = 1.0;
               maxX10 = 1.0;
            }
         } catch (Throwable e3) {
            minZ9 = 0.0;
            minY8 = 0.0;
            minX7 = 0.0;
            maxZ12 = 1.0;
            maxY11 = 1.0;
            maxX10 = 1.0;
         }

         double spriteValue13 = 0.0625;
         if (maxX10 - minX7 < 0.0625) {
            double spriteValue14 = (minX7 + maxX10) * 0.5;
            minX7 = spriteValue14 - 0.03125;
            maxX10 = spriteValue14 + 0.03125;
         }

         if (maxY11 - minY8 < 0.0625) {
            double spriteValue15 = (minY8 + maxY11) * 0.5;
            minY8 = spriteValue15 - 0.03125;
            maxY11 = spriteValue15 + 0.03125;
         }

         if (maxZ12 - minZ9 < 0.0625) {
            double spriteValue16 = (minZ9 + maxZ12) * 0.5;
            minZ9 = spriteValue16 - 0.03125;
            maxZ12 = spriteValue16 + 0.03125;
         }

         float spriteValue17 = pos2.getX() - schemMatrix.schemMatrixValue;
         float spriteValue18 = pos2.getY() - schemMatrix.matrixStackValue;
         float spriteValue19 = pos2.getZ() - schemMatrix.arrayHashValue;
         float lightNormalValue = spriteValue17 + (float)minX7;
         float spriteValue21 = spriteValue18 + (float)minY8;
         float spriteValue22 = spriteValue19 + (float)minZ9;
         float spriteValue23 = spriteValue17 + (float)maxX10;
         float spriteValue24 = spriteValue18 + (float)maxY11;
         float spriteValue25 = spriteValue19 + (float)maxZ12;
         float minU = sprite.getU0();
         float maxU = sprite.getU1();
         float minV = sprite.getV0();
         float maxV = sprite.getV1();
         this.handleLightNormal(
            buffer, lightNormalValue, spriteValue21, spriteValue22, spriteValue23, spriteValue21, spriteValue22, spriteValue23, spriteValue21, spriteValue25, lightNormalValue, spriteValue21, spriteValue25, minU, minV, maxU, maxV, 0.0F, -1.0F, 0.0F
         );
         this.handleLightNormal(
            buffer, lightNormalValue, spriteValue24, spriteValue25, spriteValue23, spriteValue24, spriteValue25, spriteValue23, spriteValue24, spriteValue22, lightNormalValue, spriteValue24, spriteValue22, minU, minV, maxU, maxV, 0.0F, 1.0F, 0.0F
         );
         this.handleLightNormal(
            buffer, spriteValue23, spriteValue21, spriteValue22, lightNormalValue, spriteValue21, spriteValue22, lightNormalValue, spriteValue24, spriteValue22, spriteValue23, spriteValue24, spriteValue22, minU, minV, maxU, maxV, 0.0F, 0.0F, -1.0F
         );
         this.handleLightNormal(
            buffer, lightNormalValue, spriteValue21, spriteValue25, spriteValue23, spriteValue21, spriteValue25, spriteValue23, spriteValue24, spriteValue25, lightNormalValue, spriteValue24, spriteValue25, minU, minV, maxU, maxV, 0.0F, 0.0F, 1.0F
         );
         this.handleLightNormal(
            buffer, lightNormalValue, spriteValue21, spriteValue22, lightNormalValue, spriteValue21, spriteValue25, lightNormalValue, spriteValue24, spriteValue25, lightNormalValue, spriteValue24, spriteValue22, minU, minV, maxU, maxV, -1.0F, 0.0F, 0.0F
         );
         this.handleLightNormal(
            buffer, spriteValue23, spriteValue21, spriteValue25, spriteValue23, spriteValue21, spriteValue22, spriteValue23, spriteValue24, spriteValue22, spriteValue23, spriteValue24, spriteValue25, minU, minV, maxU, maxV, 1.0F, 0.0F, 0.0F
         );
         return true;
      }
   }

   private void handleLightNormal(
      BufferBuilder buffer,
      float lightNormalValue,
      float lightNormalValue2,
      float lightNormalValue3,
      float lightNormalValue4,
      float lightNormalValue5,
      float lightNormalValue6,
      float lightNormalValue7,
      float lightNormalValue8,
      float lightNormalValue9,
      float lightNormalValue10,
      float lightNormalValue11,
      float lightNormalValue12,
      float minU,
      float minV,
      float maxU,
      float maxV,
      float lightNormalValue17,
      float lightNormalValue18,
      float lightNormalValue19
   ) {
      int rgbScale = getRgbScale(-1, this.bufferCloseTable[Direction.getApproximateNearest(lightNormalValue17, lightNormalValue18, lightNormalValue19).ordinal()]);
      buffer.addVertex(lightNormalValue, lightNormalValue2, lightNormalValue3).setColor(rgbScale).setUv(minU, maxV).setLight(15728880).setNormal(lightNormalValue17, lightNormalValue18, lightNormalValue19);
      buffer.addVertex(lightNormalValue4, lightNormalValue5, lightNormalValue6).setColor(rgbScale).setUv(maxU, maxV).setLight(15728880).setNormal(lightNormalValue17, lightNormalValue18, lightNormalValue19);
      buffer.addVertex(lightNormalValue7, lightNormalValue8, lightNormalValue9).setColor(rgbScale).setUv(maxU, minV).setLight(15728880).setNormal(lightNormalValue17, lightNormalValue18, lightNormalValue19);
      buffer.addVertex(lightNormalValue10, lightNormalValue11, lightNormalValue12).setColor(rgbScale).setUv(minU, minV).setLight(15728880).setNormal(lightNormalValue17, lightNormalValue18, lightNormalValue19);
   }

   private BufferBuilder getBufferAllocator() {
      if (this.bufferBuilder == null) {
         this.bufferAllocatorBufferAllocat.discard();
         this.bufferBuilder = new BufferBuilder(this.bufferAllocatorBufferAllocat, Mode.QUADS, DefaultVertexFormat.BLOCK);
      }

      return this.bufferBuilder;
   }

   private void handleConfigFluid(SchemMatrix schemMatrix, BlockBuffer.Context context, BlockStateModelDispatcher blockRenderManager) {
      for (int i = 0; i < schemMatrix.hashOpenTable.length; i++) {
         BlockStateType blockStateType = offsetMutableBlockStateTypes[schemMatrix.unpackExtraTable[i]];
         int index = schemMatrix.hashOpenTable[i];
         BlockPos position = context.positions.get(index);
         BlockState expected = context.expected.get(index);
         if (context.config.canPlayerForInt(position.getY())) {
            boolean configFluidFlag = false;
            if (context.config.canModeMissing(blockStateType) && expected != null && !expected.isAir()) {
               boolean configFluidFlag2 = !expected.getFluidState().isEmpty() && expected.getBlock() instanceof LiquidBlock;
               ChunkSectionLayer blockRenderLayer = configFluidFlag2 ? ItemBlockRenderTypes.getRenderLayer(expected.getFluidState()) : ItemBlockRenderTypes.getChunkRenderType(expected);
               if (configFluidFlag2) {
                  this.handleFluidRender(blockRenderManager, this.getBufferBuilders(blockRenderLayer.ordinal()), position, expected, context);
                  configFluidFlag = true;
               } else {
                  configFluidFlag = this.canArray(blockRenderManager, blockRenderLayer, schemMatrix, position, expected, context, index);
               }
            }

            if (context.config.canModeRender(blockStateType) && blockStateType != BlockStateType.UNKNOWN) {
               int colorWrong = getColorWrong(blockStateType, context);
               float correctMissing = context.config.getCorrectMissing(blockStateType, configFluidFlag);
               if (correctMissing > 0.002F) {
                  this.handleOffsetMutable(this.getBufferAllocatorBufferAllocatorBufferBuilder(), schemMatrix, position, blockStateType, colorWrong, correctMissing, context);
               }

               if (context.config.outlines()) {
                  this.handleOffsetMutable(this.getBufferAllocatorBufferCloseBufferBuilder(), schemMatrix, position, blockStateType, colorWrong, context.config.getOpacityOutline(), context.config.outlineWidth(), context);
               }
            }
         }
      }
   }

   private static boolean canQuads(List<BlockStateModelPart> list) {
      for (int i = 0; i < list.size(); i++) {
         BlockStateModelPart part = (BlockStateModelPart)list.get(i);
         if (!part.getQuads(null).isEmpty()) {
            return true;
         }

         for (Direction direction : offsetMutableDirections) {
            if (!part.getQuads(direction).isEmpty()) {
               return true;
            }
         }
      }

      return false;
   }

   private void handleForBufferBuilderSchemMatrix(BufferBuilder buffer, SchemMatrix schemMatrix, int blockBufferValue, int unpackLongY, int unpackLongZ, int seedQuadsValue, float wallsThrough) {
      float normalLineValue = blockBufferValue - schemMatrix.schemMatrixValue;
      float blockBufferValue7 = unpackLongY - schemMatrix.matrixStackValue;
      float blockBufferValue8 = unpackLongZ - schemMatrix.arrayHashValue;
      float blockBufferValue9 = normalLineValue + 1.0F;
      float blockBufferValue10 = blockBufferValue7 + 1.0F;
      float blockBufferValue11 = blockBufferValue8 + 1.0F;
      int blockBufferValue12 = seedQuadsValue >> 16 & 0xFF;
      int blockBufferValue13 = seedQuadsValue >> 8 & 0xFF;
      int blockBufferValue14 = seedQuadsValue & 0xFF;
      int round = Math.round(255.0F);
      handleNormalLine(buffer, normalLineValue, blockBufferValue7, blockBufferValue8, blockBufferValue9, blockBufferValue7, blockBufferValue8, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, normalLineValue, blockBufferValue10, blockBufferValue8, blockBufferValue9, blockBufferValue10, blockBufferValue8, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, normalLineValue, blockBufferValue7, blockBufferValue11, blockBufferValue9, blockBufferValue7, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, normalLineValue, blockBufferValue10, blockBufferValue11, blockBufferValue9, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, normalLineValue, blockBufferValue7, blockBufferValue8, normalLineValue, blockBufferValue10, blockBufferValue8, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, blockBufferValue9, blockBufferValue7, blockBufferValue8, blockBufferValue9, blockBufferValue10, blockBufferValue8, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, normalLineValue, blockBufferValue7, blockBufferValue11, normalLineValue, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, blockBufferValue9, blockBufferValue7, blockBufferValue11, blockBufferValue9, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, normalLineValue, blockBufferValue7, blockBufferValue8, normalLineValue, blockBufferValue7, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, blockBufferValue9, blockBufferValue7, blockBufferValue8, blockBufferValue9, blockBufferValue7, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, normalLineValue, blockBufferValue10, blockBufferValue8, normalLineValue, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
      handleNormalLine(buffer, blockBufferValue9, blockBufferValue10, blockBufferValue8, blockBufferValue9, blockBufferValue10, blockBufferValue11, blockBufferValue12, blockBufferValue13, blockBufferValue14, round, wallsThrough);
   }

   private BufferBuilder getBufferAllocatorBufferAllocatorBufferBuilder() {
      if (this.bufferAllocatorBufferBuilder == null) {
         this.bufferAllocator.discard();
         this.bufferAllocatorBufferBuilder = new BufferBuilder(this.bufferAllocator, Mode.QUADS, DefaultVertexFormat.POSITION_COLOR);
      }

      return this.bufferAllocatorBufferBuilder;
   }

   private void handleOffsetMutable(BufferBuilder buffer, SchemMatrix schemMatrix, BlockPos pos2, BlockStateType blockStateType, int offsetMutableValue, float offsetMutableBound, BlockBuffer.Context context) {
      float vertexColorValue = pos2.getX() - schemMatrix.schemMatrixValue;
      float offsetMutableValue3 = pos2.getY() - schemMatrix.matrixStackValue;
      float offsetMutableValue4 = pos2.getZ() - schemMatrix.arrayHashValue;
      float offsetMutableValue5 = vertexColorValue + 1.0F;
      float offsetMutableValue6 = offsetMutableValue3 + 1.0F;
      float offsetMutableValue7 = offsetMutableValue4 + 1.0F;
      int offsetMutableValue8 = offsetMutableValue >> 16 & 0xFF;
      int offsetMutableValue9 = offsetMutableValue >> 8 & 0xFF;
      int offsetMutableValue10 = offsetMutableValue & 0xFF;
      int offsetMutableLimit = Math.round(Math.min(1.0F, Math.max(0.0F, offsetMutableBound)) * 255.0F);
      if (offsetMutableLimit > 0) {
         for (Direction direction : offsetMutableDirections) {
            this.mutable.set(pos2.getX() + direction.getStepX(), pos2.getY() + direction.getStepY(), pos2.getZ() + direction.getStepZ());
            byte orDefault = context.classByCell.getOrDefault(this.mutable.asLong(), (byte)-1);
            if (orDefault < 0 || offsetMutableBlockStateTypes[orDefault] != blockStateType) {
               switch (direction) {
                  case DOWN:
                     handleVertexColor(buffer, vertexColorValue, offsetMutableValue3, offsetMutableValue4, offsetMutableValue5, offsetMutableValue3, offsetMutableValue4, offsetMutableValue5, offsetMutableValue3, offsetMutableValue7, vertexColorValue, offsetMutableValue3, offsetMutableValue7, offsetMutableValue8, offsetMutableValue9, offsetMutableValue10, offsetMutableLimit);
                     break;
                  case UP:
                     handleVertexColor(buffer, vertexColorValue, offsetMutableValue6, offsetMutableValue7, offsetMutableValue5, offsetMutableValue6, offsetMutableValue7, offsetMutableValue5, offsetMutableValue6, offsetMutableValue4, vertexColorValue, offsetMutableValue6, offsetMutableValue4, offsetMutableValue8, offsetMutableValue9, offsetMutableValue10, offsetMutableLimit);
                     break;
                  case NORTH:
                     handleVertexColor(buffer, offsetMutableValue5, offsetMutableValue3, offsetMutableValue4, vertexColorValue, offsetMutableValue3, offsetMutableValue4, vertexColorValue, offsetMutableValue6, offsetMutableValue4, offsetMutableValue5, offsetMutableValue6, offsetMutableValue4, offsetMutableValue8, offsetMutableValue9, offsetMutableValue10, offsetMutableLimit);
                     break;
                  case SOUTH:
                     handleVertexColor(buffer, vertexColorValue, offsetMutableValue3, offsetMutableValue7, offsetMutableValue5, offsetMutableValue3, offsetMutableValue7, offsetMutableValue5, offsetMutableValue6, offsetMutableValue7, vertexColorValue, offsetMutableValue6, offsetMutableValue7, offsetMutableValue8, offsetMutableValue9, offsetMutableValue10, offsetMutableLimit);
                     break;
                  case WEST:
                     handleVertexColor(buffer, vertexColorValue, offsetMutableValue3, offsetMutableValue4, vertexColorValue, offsetMutableValue3, offsetMutableValue7, vertexColorValue, offsetMutableValue6, offsetMutableValue7, vertexColorValue, offsetMutableValue6, offsetMutableValue4, offsetMutableValue8, offsetMutableValue9, offsetMutableValue10, offsetMutableLimit);
                     break;
                  case EAST:
                     handleVertexColor(buffer, offsetMutableValue5, offsetMutableValue3, offsetMutableValue7, offsetMutableValue5, offsetMutableValue3, offsetMutableValue4, offsetMutableValue5, offsetMutableValue6, offsetMutableValue4, offsetMutableValue5, offsetMutableValue6, offsetMutableValue7, offsetMutableValue8, offsetMutableValue9, offsetMutableValue10, offsetMutableLimit);
               }
            }
         }
      }
   }

   private void handleOffsetMutable(
      BufferBuilder buffer, SchemMatrix schemMatrix, BlockPos pos2, BlockStateType blockStateType, int offsetMutableValue, float offsetMutableBound, float wallsThrough, BlockBuffer.Context context
   ) {
      if (!(offsetMutableBound <= 0.002F)) {
         int blockBufferValue = pos2.getX() - schemMatrix.schemMatrixValue;
         int offsetMutableValue4 = pos2.getY() - schemMatrix.matrixStackValue;
         int dirOffset = pos2.getZ() - schemMatrix.arrayHashValue;
         int offsetMutableValue6 = offsetMutableValue >> 16 & 0xFF;
         int offsetMutableValue7 = offsetMutableValue >> 8 & 0xFF;
         int offsetMutableValue8 = offsetMutableValue & 0xFF;
         int round = Math.round(Math.min(1.0F, Math.max(0.0F, offsetMutableBound)) * 255.0F);

         for (Direction direction : offsetMutableDirections) {
            this.mutable.set(pos2.getX() + direction.getStepX(), pos2.getY() + direction.getStepY(), pos2.getZ() + direction.getStepZ());
            byte orDefault = context.classByCell.getOrDefault(this.mutable.asLong(), (byte)-1);
            if (orDefault < 0 || offsetMutableBlockStateTypes[orDefault] != blockStateType) {
               handle(direction, blockBufferValue, offsetMutableValue4, dirOffset, this.offsetMutableTable);

               for (int i = 0; i < 4; i++) {
                  int offsetMutableValue10 = i + 1 & 3;
                  if (this.longOpenHashSet.add(getTime(this.offsetMutableTable, i, offsetMutableValue10, blockStateType))) {
                     handleNormalLine(
                        buffer,
                        this.offsetMutableTable[i * 3],
                        this.offsetMutableTable[i * 3 + 1],
                        this.offsetMutableTable[i * 3 + 2],
                        this.offsetMutableTable[offsetMutableValue10 * 3],
                        this.offsetMutableTable[offsetMutableValue10 * 3 + 1],
                        this.offsetMutableTable[offsetMutableValue10 * 3 + 2],
                        offsetMutableValue6,
                        offsetMutableValue7,
                        offsetMutableValue8,
                        round,
                        wallsThrough
                     );
                  }
               }
            }
         }
      }
   }

   private static long getTime(int[] blockBufferValues, int blockBufferValue, int blockBufferValue2, BlockStateType blockStateType) {
      long blockBufferValue3 = (long)blockBufferValues[blockBufferValue * 3] << 10 | (long)blockBufferValues[blockBufferValue * 3 + 1] << 5 | blockBufferValues[blockBufferValue * 3 + 2];
      long blockBufferLimit = (long)blockBufferValues[blockBufferValue2 * 3] << 10 | (long)blockBufferValues[blockBufferValue2 * 3 + 1] << 5 | blockBufferValues[blockBufferValue2 * 3 + 2];
      long blockBufferValue4 = blockBufferValue3 <= blockBufferLimit ? blockBufferValue3 << 15 | blockBufferLimit : blockBufferLimit << 15 | blockBufferValue3;
      return blockBufferValue4 << 3 | blockStateType.ordinal();
   }

   private static TextureAtlasSprite getCopperChest(BlockState state, ChestType chestType) {
      Block block = state.getBlock();
      ChestMaterialType variant;
      if (block instanceof EnderChestBlock) {
         variant = ChestMaterialType.ENDER_CHEST;
      } else if (block instanceof CopperChestBlock copperChestBlock) {
         variant = switch (copperChestBlock.getState()) {
            case EXPOSED -> ChestMaterialType.COPPER_EXPOSED;
            case WEATHERED -> ChestMaterialType.COPPER_WEATHERED;
            case OXIDIZED -> ChestMaterialType.COPPER_OXIDIZED;
            default -> ChestMaterialType.COPPER_UNAFFECTED;
         };
      } else if (block instanceof TrappedChestBlock) {
         variant = ChestMaterialType.TRAPPED;
      } else {
         variant = ChestMaterialType.REGULAR;
      }

      if (variant == ChestMaterialType.ENDER_CHEST) {
         chestType = ChestType.SINGLE;
      }

      return Minecraft.getInstance().getAtlasManager().get(Sheets.chooseMaterial(variant, chestType));
   }

   private void handleFluidRender(BlockStateModelDispatcher blockRenderManager, BufferBuilder buffer, BlockPos pos2, BlockState state, BlockBuffer.Context context) {
      try {
         blockRenderManager.renderLiquid(pos2, context.view, buffer, state, state.getFluidState());
      } catch (Throwable e) {
      }
   }

   private BufferBuilder getBufferAllocatorBufferCloseBufferBuilder() {
      if (this.bufferCloseBufferBuilder == null) {
         this.blockBufferBufferAllocator.discard();
         this.bufferCloseBufferBuilder = new BufferBuilder(this.blockBufferBufferAllocator, Mode.LINES, DefaultVertexFormat.POSITION_COLOR_NORMAL_LINE_WIDTH);
      }

      return this.bufferCloseBufferBuilder;
   }

   private boolean canMatrixStack(BlockStateModelDispatcher blockRenderManager, BufferBuilder buffer, SchemMatrix schemMatrix, BlockPos pos2, BlockState state, BlockBuffer.Context context) {
      List list;
      try {
         this.random.setSeed(state.getSeed(pos2));
         list = blockRenderManager.getBlockModel(state).collectParts(this.random);
      } catch (Throwable e) {
         return false;
      }

      boolean matrixStackFlag;
      try {
         matrixStackFlag = canQuads(list);
      } catch (Throwable e2) {
         matrixStackFlag = false;
      }

      if (!matrixStackFlag) {
         return false;
      } else {
         this.matrixStack.pushPose();

         try {
            this.matrixStack.translate((float)(pos2.getX() - schemMatrix.schemMatrixValue), (float)(pos2.getY() - schemMatrix.matrixStackValue), (float)(pos2.getZ() - schemMatrix.arrayHashValue));
            blockRenderManager.renderBatched(state, pos2, context.view, this.matrixStack, buffer, true, list);
         } catch (Throwable e3) {
         } finally {
            this.matrixStack.popPose();
         }

         return true;
      }
   }

   record Context(
      List<BlockPos> positions,
      List<BlockState> expected,
      Long2ByteOpenHashMap classByCell,
      BlockRenderViewHelper view,
      OpacityColorData config,
      int accentColor,
      int correctColor,
      int missingColor,
      int wrongBlockColor,
      int wrongStateColor,
      int extraColor
   ) {
   }

   private static final class ShadedVertexConsumer implements VertexConsumer {
      private final float[] vertexTable;
      private VertexConsumer vertexConsumer;

      @Override
      public VertexConsumer setUv1(int overlayValue, int overlayValue2) {
         return this.vertexConsumer.setUv1(overlayValue, overlayValue2);
      }

      @Override
      public VertexConsumer addVertex(float vertexValue, float vertexValue2, float vertexValue3) {
         return this.vertexConsumer.addVertex(vertexValue, vertexValue2, vertexValue3);
      }

      @Override
      public VertexConsumer setUv2(int lightValue, int lightValue2) {
         return this.vertexConsumer.setUv2(lightValue, lightValue2);
      }

      BlockBuffer.ShadedVertexConsumer getConsumerVertex(VertexConsumer vertexConsumer) {
         this.vertexConsumer = vertexConsumer;
         return this;
      }

      @Override
      public VertexConsumer setUv(float textureValue, float textureValue2) {
         return this.vertexConsumer.setUv(textureValue, textureValue2);
      }

      ShadedVertexConsumer(float[] amounts) {
         this.vertexTable = amounts;
      }

      @Override
      public void addVertex(float vertexValue, float vertexValue2, float vertexValue3, int rgbScaleValue, float vertexValue5, float vertexValue6, int vertexValue7, int vertexValue8, float vertexValue9, float vertexValue10, float vertexValue11) {
         float vertexValue12 = this.vertexTable[Direction.getApproximateNearest(vertexValue9, vertexValue10, vertexValue11).ordinal()];
         this.vertexConsumer.addVertex(vertexValue, vertexValue2, vertexValue3, BlockBuffer.getRgbScale(rgbScaleValue, vertexValue12), vertexValue5, vertexValue6, vertexValue7, vertexValue8, vertexValue9, vertexValue10, vertexValue11);
      }

      @Override
      public VertexConsumer setNormal(float normalValue, float normalValue2, float normalValue3) {
         return this.vertexConsumer.setNormal(normalValue, normalValue2, normalValue3);
      }

      @Override
      public VertexConsumer setColor(int colorValue, int colorValue2, int colorValue3, int colorValue4) {
         return this.vertexConsumer.setColor(colorValue, colorValue2, colorValue3, colorValue4);
      }

      @Override
      public VertexConsumer setColor(int colorValue) {
         return this.vertexConsumer.setColor(colorValue);
      }

      @Override
      public VertexConsumer setLineWidth(float lineWidthValue) {
         return this.vertexConsumer.setLineWidth(lineWidthValue);
      }
   }
}

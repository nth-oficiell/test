package com.matrix.client.config;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.GZIPOutputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Client side of the op paste wire format (channel matrixclient:paste).
 *
 * Every frame starts with a kind byte: 0 is the status request, 1 is one chunk
 * of the gzipped schematic. The gzipped body holds the origin, the dimension,
 * a palette of block data strings, then every cell (absolute position + palette
 * index), then the block entities (absolute position + SNBT of their NBT, id and
 * coordinates stripped) so chests and crafters keep their contents.
 */
public final class SchematicPasteCodec {
   public static final int CHUNK_BYTES = 30000;
   public static final int MAX_BLOCKS = 1000000;
   public static final int MAX_BYTES = 128 * 1024 * 1024;
   public static final int KEEP_PALETTE_MAX = 8192;

   private SchematicPasteCodec() {
   }

   public static byte[] statusRequestFrame() {
      return new byte[]{0};
   }

   public static List<byte[]> encode(
      String dimension,
      int originX,
      int originY,
      int originZ,
      List<BlockPos> positions,
      List<BlockState> states,
      Map<Long, CompoundTag> blockEntities
   ) throws IOException {
      int count = Math.min(positions.size(), states.size());
      if (count <= 0) {
         throw new IOException("schematic has no blocks");
      }
      if (count > MAX_BLOCKS) {
         throw new IOException(count + " blocks is over the " + MAX_BLOCKS + " block limit");
      }

      int[] paletteIndex = new int[count];
      LinkedHashMap<String, Integer> palette = new LinkedHashMap<>();
      List<String> paletteNames = new ArrayList<>();
      for (int i = 0; i < count; i++) {
         String text = blockStateText(states.get(i));
         Integer index = palette.get(text);
         if (index == null) {
            index = paletteNames.size();
            palette.put(text, index);
            paletteNames.add(text);
         }
         paletteIndex[i] = index;
      }

      ByteArrayOutputStream rawBytes = new ByteArrayOutputStream(count * 16);
      DataOutputStream raw = new DataOutputStream(rawBytes);
      raw.writeInt(originX);
      raw.writeInt(originY);
      raw.writeInt(originZ);
      byte[] dimensionBytes = (dimension == null ? "" : dimension).getBytes(StandardCharsets.UTF_8);
      writeVarInt(raw, dimensionBytes.length);
      raw.write(dimensionBytes);
      writeVarInt(raw, paletteNames.size());
      for (String name : paletteNames) {
         byte[] nameBytes = name.getBytes(StandardCharsets.UTF_8);
         writeVarInt(raw, nameBytes.length);
         raw.write(nameBytes);
      }
      writeVarInt(raw, count);
      for (int i = 0; i < count; i++) {
         BlockPos pos = positions.get(i);
         raw.writeInt(pos.getX());
         raw.writeInt(pos.getY());
         raw.writeInt(pos.getZ());
         writeVarInt(raw, paletteIndex[i]);
      }

      Map<Long, CompoundTag> entities = blockEntities == null ? Map.of() : blockEntities;
      writeVarInt(raw, entities.size());
      for (Map.Entry<Long, CompoundTag> entry : entities.entrySet()) {
         BlockPos pos = BlockPos.of(entry.getKey());
         byte[] snbt = entry.getValue().toString().getBytes(StandardCharsets.UTF_8);
         raw.writeInt(pos.getX());
         raw.writeInt(pos.getY());
         raw.writeInt(pos.getZ());
         writeVarInt(raw, snbt.length);
         raw.write(snbt);
      }
      raw.flush();

      ByteArrayOutputStream compressedBytes = new ByteArrayOutputStream(Math.max(1024, rawBytes.size() / 2));
      try (GZIPOutputStream gzip = new GZIPOutputStream(compressedBytes, 65536)) {
         rawBytes.writeTo(gzip);
      }

      byte[] payload = compressedBytes.toByteArray();
      if (payload.length > MAX_BYTES) {
         throw new IOException("compressed size " + payload.length + " is over the " + MAX_BYTES + " byte limit");
      }

      int chunks = (payload.length + CHUNK_BYTES - 1) / CHUNK_BYTES;
      List<byte[]> frames = new ArrayList<>(chunks);
      for (int i = 0; i < chunks; i++) {
         int start = i * CHUNK_BYTES;
         int length = Math.min(CHUNK_BYTES, payload.length - start);
         ByteArrayOutputStream chunkBytes = new ByteArrayOutputStream(length + 16);
         DataOutputStream chunk = new DataOutputStream(chunkBytes);
         chunk.writeByte(1);
         writeVarInt(chunk, chunks);
         writeVarInt(chunk, i);
         writeVarInt(chunk, length);
         chunk.write(payload, start, length);
         chunk.flush();
         frames.add(chunkBytes.toByteArray());
      }
      return frames;
   }

   public static String blockStateText(BlockState state) {
      StringBuilder builder = new StringBuilder(BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
      Map<Property<?>, Comparable<?>> entries = state.getValues();
      if (!entries.isEmpty()) {
         builder.append('[');
         boolean first = true;
         for (Map.Entry<Property<?>, Comparable<?>> entry : entries.entrySet()) {
            if (!first) {
               builder.append(',');
            }
            first = false;
            builder.append(entry.getKey().getName()).append('=').append(propertyValueName(entry.getKey(), entry.getValue()));
         }
         builder.append(']');
      }
      return builder.toString();
   }

   @SuppressWarnings({"rawtypes", "unchecked"})
   private static String propertyValueName(Property property, Comparable value) {
      return property.getName(value);
   }

   public static void writeVarInt(DataOutputStream out, int value) throws IOException {
      while ((value & -128) != 0) {
         out.writeByte(value & 127 | 128);
         value >>>= 7;
      }
      out.writeByte(value);
   }
}

package com.matrix.client.world;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.GZIPInputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Reader for the vanilla structure block format (.nbt, big endian NBT):
 * size: [x, y, z], palette: [{Name, Properties}], blocks: [{state, pos: [x, y, z], nbt?}].
 *
 * Also holds the minimal tag tree + reader/writer shared with BedrockStructureUtils
 * (.mcstructure is the same NBT grammar, little endian). The tree is only used
 * while parsing: block entity compounds are converted back to a real NbtCompound
 * through NbtIo so vanilla keeps their exact types.
 */
public final class StructureNbtUtils {
   private static final int MAX_DEPTH = 512;
   private static final long MAX_CELLS = 16_777_216L;

   private StructureNbtUtils() {
   }

   public static ElseBuilder getStructure(Path path) throws IOException {
      byte[] bytes = readAllDecompressed(path);
      Object rootTag = readNbt(bytes, false);
      Map<String, Object> root = asCompound(rootTag, "root");
      int[] size = asVector(root.get("size"), "size", "structure");
      int sizeX = size[0];
      int sizeY = size[1];
      int sizeZ = size[2];
      if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) {
         throw new IOException("invalid structure size " + sizeX + "x" + sizeY + "x" + sizeZ);
      }
      long cellCount = (long)sizeX * sizeY * sizeZ;
      if (cellCount > MAX_CELLS) {
         throw new IOException(cellCount + " cells is over the " + MAX_CELLS + " cell limit");
      }

      List<Object> palette = asList(root.get("palette"), "palette");
      BlockState[] blockStates = new BlockState[palette.size()];
      List<String> unsupported = new ArrayList<>();

      for (int index = 0; index < palette.size(); index++) {
         Map<String, Object> entry = asCompound(palette.get(index), "palette[" + index + "]");
         String blockName = asString(entry.get("Name"), "palette[" + index + "].Name");
         String stateText = castStateText(blockName, entry.get("Properties"));
         BlockState state = parseState(blockName, stateText);
         blockStates[index] = state;
         if (state == null && !"minecraft:air".equals(blockName) && !unsupported.contains(blockName)) {
            unsupported.add(blockName);
         }
      }

      int[] table = new int[(int)cellCount];
      java.util.Arrays.fill(table, -1);
      HashMap<Integer, CompoundTag> blockEntities = new HashMap<>();

      List<Object> blocks = asList(root.get("blocks"), "blocks");
      for (int index = 0; index < blocks.size(); index++) {
         Map<String, Object> block = asCompound(blocks.get(index), "blocks[" + index + "]");
         int paletteIndex = asInt(block.get("state"), "blocks[" + index + "].state");
         int[] pos = asVector(block.get("pos"), "pos", "blocks[" + index + "]");
         if (pos[0] < 0 || pos[0] >= sizeX || pos[1] < 0 || pos[1] >= sizeY || pos[2] < 0 || pos[2] >= sizeZ) {
            continue;
         }

         int cell = (pos[1] * sizeZ + pos[2]) * sizeX + pos[0];
         if (paletteIndex >= 0 && paletteIndex < blockStates.length) {
            table[cell] = paletteIndex;
         }

         Object rawNbt = block.get("nbt");
         if (rawNbt instanceof Map) {
            CompoundTag blockEntity;
            try {
               blockEntity = toCompound(rawNbt);
            } catch (IOException e) {
               // A container we can't rebuild must not sink the whole schematic.
               blockEntity = null;
            }
            if (blockEntity != null) {
               stripCoordinates(blockEntity);
               addItemSlots(blockEntity);
               if (!blockEntity.keySet().isEmpty()) {
                  blockEntities.put(cell, blockEntity);
               }
            }
         }
      }

      ElseBuilder.Region region = new ElseBuilder.Region(0, 0, 0, sizeX, sizeY, sizeZ, blockStates, table, Map.of(), blockEntities);
      ArrayList<ElseBuilder.Region> regions = new ArrayList<>(1);
      regions.add(region);

      LinkedHashMap<Block, Integer> materials = new LinkedHashMap<>();
      int placed = 0;
      for (int y = 0; y < sizeY; y++) {
         for (int z = 0; z < sizeZ; z++) {
            for (int x = 0; x < sizeX; x++) {
               BlockState state = region.getStatesBlock(x, y, z);
               if (state != null && !state.isAir()) {
                  materials.merge(state.getBlock(), 1, Integer::sum);
                  placed++;
               }
            }
         }
      }

      String name = path.getFileName().toString().replaceFirst("\\.nbt$", "");
      return new ElseBuilder(name, sizeX, sizeY, sizeZ, regions, materials, placed, unsupported);
   }

   private static BlockState parseState(String blockName, String stateText) {
      String plainName = blockName.contains("[") ? blockName.substring(0, blockName.indexOf(91)) : blockName;
      Identifier identifier = Identifier.tryParse(plainName);
      if (identifier == null) {
         return null;
      }

      Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(identifier);
      return block.isEmpty() ? null : UnparseableSuchUtils.getPropertyUnparseable(block.get(), stateText, (prop, blk, reason, val) -> {});
   }

   private static String castStateText(String blockName, Object rawProperties) {
      if (!(rawProperties instanceof Map<?, ?> properties) || properties.isEmpty()) {
         return blockName;
      }

      StringBuilder builder = new StringBuilder(blockName).append('[');
      boolean first = true;
      for (Map.Entry<?, ?> entry : properties.entrySet()) {
         if (!first) {
            builder.append(',');
         }

         first = false;
         builder.append(entry.getKey()).append('=').append(String.valueOf(entry.getValue()));
      }

      return builder.append(']').toString();
   }

   private static void stripCoordinates(CompoundTag blockEntity) {
      blockEntity.remove("x");
      blockEntity.remove("y");
      blockEntity.remove("z");
      blockEntity.remove("id");
      blockEntity.remove("Id");
   }

   /** Container NBT usually stores items without Slot: the list index is the slot. */
   protected static void addItemSlots(CompoundTag blockEntityData) {
      if (!blockEntityData.contains("Items")) {
         return;
      }

      ListTag items = blockEntityData.getListOrEmpty("Items");
      for (int slot = 0; slot < items.size(); slot++) {
         CompoundTag item = items.getCompound(slot).orElse(null);
         if (item != null && !item.contains("Slot")) {
            item.putByte("Slot", (byte)slot);
         }
      }
   }

   protected static byte[] readAllDecompressed(Path path) throws IOException {
      byte[] bytes = Files.readAllBytes(path);
      boolean gzipped = bytes.length >= 2 && (bytes[0] & 255) == 0x1F && (bytes[1] & 255) == 0x8B;
      if (!gzipped) {
         return bytes;
      }

      try (GZIPInputStream gzip = new GZIPInputStream(new ByteArrayInputStream(bytes), 65536)) {
         return gzip.readAllBytes();
      }
   }

   /** Converts a parsed compound subtree into a real NbtCompound through a big endian NBT round trip. */
   protected static CompoundTag toCompound(Object rawCompound) throws IOException {
      if (!(rawCompound instanceof Map)) {
         return null;
      }

      ByteArrayOutputStream bytes = new ByteArrayOutputStream();
      DataOutputStream out = new DataOutputStream(bytes);
      out.writeByte(10);
      out.writeUTF("");
      writePayload(out, rawCompound, 1);
      out.flush();
      Object root = NbtIo.readAnyTag(new DataInputStream(new ByteArrayInputStream(bytes.toByteArray())), NbtAccounter.unlimitedHeap());
      return root instanceof CompoundTag compound ? compound : null;
   }

   // ---------------------------------------------------------------------
   // Minimal NBT tree: Byte/Short/Integer/Long/Float/Double, String, byte[],
   // int[], long[], List<Object>, LinkedHashMap<String, Object>.
   // ---------------------------------------------------------------------

   public static Object readNbt(byte[] bytes, boolean littleEndian) throws IOException {
      try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(bytes))) {
         int type = in.readUnsignedByte();
         if (type == 0) {
            return new LinkedHashMap<String, Object>();
         }

         readModifiedUtf(in, littleEndian);
         return readPayload(in, type, littleEndian, 0);
      } catch (EOFException e) {
         throw new IOException("truncated NBT (the file is cut short or is not an NBT structure)");
      }
   }

   private static Object readPayload(DataInputStream in, int type, boolean littleEndian, int depth) throws IOException {
      if (depth > MAX_DEPTH) {
         throw new IOException("NBT nested too deeply");
      }

      switch (type) {
         case 1:
            return (byte)in.readUnsignedByte();
         case 2:
            return (short)readUnsignedShort(in, littleEndian);
         case 3:
            return readInt(in, littleEndian);
         case 4:
            return readLong(in, littleEndian);
         case 5:
            return Float.intBitsToFloat(readInt(in, littleEndian));
         case 6:
            return Double.longBitsToDouble(readLong(in, littleEndian));
         case 7: {
            int length = readLength(in, littleEndian, "byte array");
            byte[] values = new byte[length];
            in.readFully(values);
            return values;
         }
         case 8:
            return readModifiedUtf(in, littleEndian);
         case 9: {
            int elementType = in.readUnsignedByte();
            int length = readLength(in, littleEndian, "list");
            List<Object> values = new ArrayList<>(length);
            for (int index = 0; index < length; index++) {
               values.add(readPayload(in, elementType, littleEndian, depth + 1));
            }

            return values;
         }
         case 10: {
            LinkedHashMap<String, Object> values = new LinkedHashMap<>();
            while (true) {
               int childType = in.readUnsignedByte();
               if (childType == 0) {
                  return values;
               }

               String name = readModifiedUtf(in, littleEndian);
               values.put(name, readPayload(in, childType, littleEndian, depth + 1));
            }
         }
         case 11: {
            int length = readLength(in, littleEndian, "int array");
            int[] values = new int[length];
            for (int index = 0; index < length; index++) {
               values[index] = readInt(in, littleEndian);
            }

            return values;
         }
         case 12: {
            int length = readLength(in, littleEndian, "long array");
            long[] values = new long[length];
            for (int index = 0; index < length; index++) {
               values[index] = readLong(in, littleEndian);
            }

            return values;
         }
         default:
            throw new IOException("unknown NBT tag type " + type);
      }
   }

   private static int readLength(DataInputStream in, boolean littleEndian, String what) throws IOException {
      int length = readInt(in, littleEndian);
      if (length < 0) {
         throw new IOException("negative " + what + " length in NBT");
      }

      if (length > 33_554_432) {
         throw new IOException(what + " length " + length + " is too large for a schematic");
      }

      return length;
   }

   private static int readUnsignedShort(DataInputStream in, boolean littleEndian) throws IOException {
      int first = in.readUnsignedByte();
      int second = in.readUnsignedByte();
      return littleEndian ? first | second << 8 : first << 8 | second;
   }

   private static int readInt(DataInputStream in, boolean littleEndian) throws IOException {
      int first = readUnsignedShort(in, littleEndian);
      int second = readUnsignedShort(in, littleEndian);
      return littleEndian ? first | second << 16 : first << 16 | second;
   }

   private static long readLong(DataInputStream in, boolean littleEndian) throws IOException {
      long first = readInt(in, littleEndian) & 0xFFFFFFFFL;
      long second = readInt(in, littleEndian) & 0xFFFFFFFFL;
      return littleEndian ? first | second << 32 : first << 32 | second;
   }

   /** NBT strings are modified UTF-8 with an unsigned short length, little endian on Bedrock. */
   private static String readModifiedUtf(DataInputStream in, boolean littleEndian) throws IOException {
      int length = readUnsignedShort(in, littleEndian);
      byte[] raw = new byte[length];
      in.readFully(raw);
      byte[] framed = new byte[length + 2];
      framed[0] = (byte)(length >>> 8);
      framed[1] = (byte)length;
      System.arraycopy(raw, 0, framed, 2, length);
      return new DataInputStream(new ByteArrayInputStream(framed)).readUTF();
   }

   private static void writePayload(DataOutputStream out, Object value, int depth) throws IOException {
      if (depth > MAX_DEPTH) {
         throw new IOException("NBT nested too deeply");
      }

      if (value instanceof Byte) {
         out.writeByte((Byte)value);
      } else if (value instanceof Short) {
         out.writeShort((Short)value);
      } else if (value instanceof Integer) {
         out.writeInt((Integer)value);
      } else if (value instanceof Long) {
         out.writeLong((Long)value);
      } else if (value instanceof Float) {
         out.writeFloat((Float)value);
      } else if (value instanceof Double) {
         out.writeDouble((Double)value);
      } else if (value instanceof String) {
         out.writeUTF((String)value);
      } else if (value instanceof byte[] array) {
         out.writeInt(array.length);
         out.write(array);
      } else if (value instanceof int[] array) {
         out.writeInt(array.length);
         for (int element : array) {
            out.writeInt(element);
         }
      } else if (value instanceof long[] array) {
         out.writeInt(array.length);
         for (long element : array) {
            out.writeLong(element);
         }
      } else if (value instanceof List<?> list) {
         int elementType = list.isEmpty() ? 0 : typeOf(list.get(0));
         out.writeByte(elementType);
         out.writeInt(list.size());
         for (Object element : list) {
            writePayload(out, element, depth + 1);
         }
      } else if (value instanceof Map) {
         @SuppressWarnings("unchecked")
         Map<String, Object> compound = (Map<String, Object>)value;
         for (Map.Entry<String, Object> entry : compound.entrySet()) {
            out.writeByte(typeOf(entry.getValue()));
            out.writeUTF(entry.getKey());
            writePayload(out, entry.getValue(), depth + 1);
         }

         out.writeByte(0);
      } else {
         throw new IOException("unsupported NBT value " + (value == null ? "null" : value.getClass().getName()));
      }
   }

   private static int typeOf(Object value) throws IOException {
      if (value instanceof Byte) {
         return 1;
      } else if (value instanceof Short) {
         return 2;
      } else if (value instanceof Integer) {
         return 3;
      } else if (value instanceof Long) {
         return 4;
      } else if (value instanceof Float) {
         return 5;
      } else if (value instanceof Double) {
         return 6;
      } else if (value instanceof byte[]) {
         return 7;
      } else if (value instanceof String) {
         return 8;
      } else if (value instanceof List) {
         return 9;
      } else if (value instanceof Map) {
         return 10;
      } else if (value instanceof int[]) {
         return 11;
      } else if (value instanceof long[]) {
         return 12;
      } else {
         throw new IOException("unsupported NBT value " + (value == null ? "null" : value.getClass().getName()));
      }
   }

   // ---------------------------------------------------------------------
   // Typed accessors with readable failures.
   // ---------------------------------------------------------------------

   @SuppressWarnings("unchecked")
   protected static Map<String, Object> asCompound(Object raw, String what) throws IOException {
      if (!(raw instanceof Map)) {
         throw new IOException("missing compound '" + what + "' (not a structure file?)");
      }

      return (Map<String, Object>)raw;
   }

   @SuppressWarnings("unchecked")
   protected static List<Object> asList(Object raw, String what) throws IOException {
      if (!(raw instanceof List)) {
         throw new IOException("missing list '" + what + "'");
      }

      return (List<Object>)raw;
   }

   protected static List<Object> optionalList(Object raw) {
      return raw instanceof List<?> list ? (List<Object>)list : List.of();
   }

   protected static int asInt(Object raw, String what) throws IOException {
      if (raw instanceof Number number) {
         return number.intValue();
      }

      throw new IOException("missing integer '" + what + "'");
   }

   protected static String asString(Object raw, String what) throws IOException {
      if (raw instanceof String text) {
         return text;
      }

      throw new IOException("missing string '" + what + "'");
   }

   protected static int[] asVector(Object raw, String what, String owner) throws IOException {
      if (raw instanceof int[] array && array.length >= 3) {
         return new int[]{array[0], array[1], array[2]};
      }

      if (raw instanceof List<?> list && list.size() >= 3) {
         int[] values = new int[3];
         for (int index = 0; index < 3; index++) {
            values[index] = asInt(list.get(index), owner + "." + what + "[" + index + "]");
         }

         return values;
      }

      throw new IOException("missing " + owner + "." + what + " (three integers)");
   }
}

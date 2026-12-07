package com.matrix.client.world;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.zip.InflaterInputStream;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Reader for the Bedrock structure format (.mcstructure). The file is NBT in
 * LITTLE endian (the same grammar as .nbt, opposite byte order), usually
 * uncompressed; format version 2 may zlib the whole "structure" compound
 * (root compression = 1).
 *
 * Cells are read from structure.block_indices[0] in the documented order:
 * index = (x * sizeY + y) * sizeZ + z, x major and z fastest. -1 is the
 * structure void ("leave what is already there") and is kept as an empty cell.
 *
 * Bedrock block ids and state values differ from Java (minecraft:wooden_stairs,
 * open_bit = 1...), so anything the Java registry cannot resolve is reported
 * through ElseBuilder.builderAutoItems instead of failing the whole file.
 */
public final class BedrockStructureUtils {
   private static final long MAX_CELLS = 16_777_216L;

   private BedrockStructureUtils() {
   }

   public static ElseBuilder getStructure(Path path) throws IOException {
      byte[] bytes = StructureNbtUtils.readAllDecompressed(path);
      Map<String, Object> root = StructureNbtUtils.asCompound(StructureNbtUtils.readNbt(bytes, true), "root");
      int[] size = StructureNbtUtils.asVector(root.get("size"), "size", "structure");
      int sizeX = size[0];
      int sizeY = size[1];
      int sizeZ = size[2];
      if (sizeX <= 0 || sizeY <= 0 || sizeZ <= 0) {
         throw new IOException("invalid mcstructure size " + sizeX + "x" + sizeY + "x" + sizeZ);
      }

      long cellCount = (long)sizeX * sizeY * sizeZ;
      if (cellCount > MAX_CELLS) {
         throw new IOException(cellCount + " cells is over the " + MAX_CELLS + " cell limit");
      }

      Map<String, Object> structure = readStructure(root);
      List<Object> layers = StructureNbtUtils.asList(structure.get("block_indices"), "structure.block_indices");
      if (layers.isEmpty()) {
         throw new IOException("mcstructure has no block layer");
      }

      List<Object> primary = asIndexList(layers.get(0), "structure.block_indices[0]");
      Map<String, Object> palette = StructureNbtUtils.asCompound(structure.get("palette"), "structure.palette");
      Map<String, Object> defaultPalette = StructureNbtUtils.asCompound(palette.get("default"), "structure.palette.default");
      List<Object> blockPalette = StructureNbtUtils.asList(defaultPalette.get("block_palette"), "structure.palette.default.block_palette");

      BlockState[] blockStates = new BlockState[blockPalette.size()];
      List<String> unsupported = new ArrayList<>();
      for (int index = 0; index < blockPalette.size(); index++) {
         Map<String, Object> entry = StructureNbtUtils.asCompound(blockPalette.get(index), "block_palette[" + index + "]");
         if (!(entry.get("name") instanceof String name)) {
            // Bedrock writes its air entry as an empty compound.
            blockStates[index] = null;
            continue;
         }
         String stateText = castStateText(name, entry.get("states"));
         BlockState state = parseState(name, stateText);
         blockStates[index] = state;
         if (state == null && !isAirName(name) && !unsupported.contains(name)) {
            unsupported.add(name);
         }
      }

      int[] table = new int[(int)cellCount];
      Arrays.fill(table, -1);
      int limit = Math.min(primary.size(), (int)cellCount);
      for (int index = 0; index < limit; index++) {
         int paletteIndex = StructureNbtUtils.asInt(primary.get(index), "block_indices[0][" + index + "]");
         if (paletteIndex >= 0 && paletteIndex < blockStates.length) {
            table[toRegionIndex(index, sizeX, sizeY, sizeZ)] = paletteIndex;
         }
      }

      HashMap<Integer, CompoundTag> blockEntities = new HashMap<>();
      Object rawPositionData = defaultPalette.get("block_position_data");
      if (rawPositionData instanceof Map<?, ?>) {
         Map<String, Object> positionData = StructureNbtUtils.asCompound(rawPositionData, "block_position_data");
         for (Map.Entry<String, Object> entry : positionData.entrySet()) {
            int cell;
            try {
               cell = Integer.parseInt(entry.getKey().trim());
            } catch (NumberFormatException e) {
               continue;
            }

            if (cell < 0 || cell >= cellCount || !(entry.getValue() instanceof Map)) {
               continue;
            }

            Map<String, Object> data = StructureNbtUtils.asCompound(entry.getValue(), "block_position_data[" + entry.getKey() + "]");
            Object rawBlockEntity = data.get("block_entity_data");
            if (!(rawBlockEntity instanceof Map)) {
               continue;
            }

            CompoundTag blockEntity;
            try {
               blockEntity = StructureNbtUtils.toCompound(rawBlockEntity);
            } catch (IOException e) {
               // A container we can't rebuild must not sink the whole schematic.
               blockEntity = null;
            }
            if (blockEntity != null) {
               blockEntity.remove("x");
               blockEntity.remove("y");
               blockEntity.remove("z");
               blockEntity.remove("id");
               blockEntity.remove("Id");
               StructureNbtUtils.addItemSlots(blockEntity);
               if (!blockEntity.keySet().isEmpty()) {
                  blockEntities.put(toRegionIndex(cell, sizeX, sizeY, sizeZ), blockEntity);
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

      String name = path.getFileName().toString().replaceFirst("\\.mcstructure$", "");
      return new ElseBuilder(name, sizeX, sizeY, sizeZ, regions, materials, placed, unsupported);
   }

   /**
    * Bedrock walks its cells x-major: index = (x * sizeY + y) * sizeZ + z. The
    * Region tables are built y-major, exactly like the getElse(x, y, z) lookup:
    * (y * sizeZ + z) * sizeX + x. Without this the whole build comes out
    * transposed.
    */
   private static int toRegionIndex(int bedrockIndex, int sizeX, int sizeY, int sizeZ) {
      int layer = sizeY * sizeZ;
      int x = bedrockIndex / layer;
      int rest = bedrockIndex % layer;
      int y = rest / sizeZ;
      int z = rest % sizeZ;
      return (y * sizeZ + z) * sizeX + x;
   }

   /** block_indices layers are lists of ints, but int arrays are accepted too. */
   private static List<Object> asIndexList(Object raw, String what) throws IOException {
      if (raw instanceof int[] values) {
         List<Object> list = new ArrayList<>(values.length);
         for (int value : values) {
            list.add(value);
         }

         return list;
      }

      return StructureNbtUtils.asList(raw, what);
   }

   /** format_version 2 may store the structure compound zlib-compressed (root compression = 1). */
   private static Map<String, Object> readStructure(Map<String, Object> root) throws IOException {
      Object rawStructure = root.get("structure");
      if (rawStructure instanceof Map) {
         return StructureNbtUtils.asCompound(rawStructure, "structure");
      }

      int compression = root.get("compression") instanceof Number number ? number.intValue() : 0;
      if (rawStructure instanceof byte[] compressed && compression == 1) {
         byte[] inflated;
         try (InflaterInputStream inflater = new InflaterInputStream(new ByteArrayInputStream(compressed))) {
            inflated = inflater.readAllBytes();
         }

         Object tag = StructureNbtUtils.readNbt(inflated, true);
         if (tag instanceof Map) {
            return StructureNbtUtils.asCompound(tag, "structure");
         }
      }

      throw new IOException("missing compound 'structure' (not an mcstructure file?)");
   }

   private static BlockState parseState(String name, String stateText) {
      String plainName = name.contains("[") ? name.substring(0, name.indexOf(91)) : name;
      Identifier identifier = Identifier.tryParse(plainName);
      if (identifier == null) {
         return null;
      }

      Optional<Block> block = BuiltInRegistries.BLOCK.getOptional(identifier);
      return block.isEmpty() ? null : UnparseableSuchUtils.getPropertyUnparseable(block.get(), stateText, (prop, blk, reason, val) -> {});
   }

   /**
    * Bedrock keeps every state as a numeric tag. 0/1 is written as false/true so
    * Java boolean properties parse; anything else stays numeric for int enums,
    * and values Java cannot parse fall back to the property default.
    */
   private static String castStateText(String name, Object rawStates) {
      if (!(rawStates instanceof Map<?, ?> states) || states.isEmpty()) {
         return name;
      }

      StringBuilder builder = new StringBuilder(name).append('[');
      boolean first = true;
      for (Map.Entry<?, ?> entry : states.entrySet()) {
         Object value = entry.getValue();
         String text;
         if (value instanceof Byte || value instanceof Short || value instanceof Integer) {
            int number = ((Number)value).intValue();
            text = number == 0 ? "false" : number == 1 ? "true" : Integer.toString(number);
         } else {
            text = String.valueOf(value);
         }

         if (!first) {
            builder.append(',');
         }

         first = false;
         builder.append(entry.getKey()).append('=').append(text);
      }

      return builder.append(']').toString();
   }

   private static boolean isAirName(String name) {
      return "minecraft:air".equals(name) || "minecraft:structure_void".equals(name);
   }
}

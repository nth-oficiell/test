package com.matrix.client.world;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Optional;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import com.matrix.client.utils.DisabledMaskData;

public final class CompoundNbtUtilsOptional {
   private CompoundNbtUtilsOptional() {
   }

   /** Reads a gzipped .schem, or a plain (uncompressed) NBT file when it is not gzipped. */
   private static CompoundTag readSchematicNbt(Path path)  throws java.io.IOException {
      byte[] bytes = java.nio.file.Files.readAllBytes(path);
      boolean gzipped = bytes.length >= 2 && (bytes[0] & 255) == 0x1F && (bytes[1] & 255) == 0x8B;
      try {
         net.minecraft.nbt.Tag root = gzipped
            ? NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap())
            : NbtIo.readAnyTag(new java.io.DataInputStream(new java.io.ByteArrayInputStream(bytes)), NbtAccounter.unlimitedHeap());
         if (!(root instanceof CompoundTag compound)) {
            throw new java.io.IOException("racine NBT inattendue (ce n'est pas un schema)");
         }
         return compound;
      } catch (java.io.IOException failure) {
         throw new java.io.IOException("NBT illisible (fichier corrompu ou pas un schema): " + failure.getMessage(), failure);
      }
   }

   public static ElseBuilder getPaletteCompound(Path path)  throws java.io.IOException {
      CompoundTag compressed = readSchematicNbt(path);
      CompoundTag nbtCompound = compressed.contains("Schematic") ? compressed.getCompoundOrEmpty("Schematic") : compressed;
      int short2 = getShort(nbtCompound, "Width");
      int short3 = getShort(nbtCompound, "Height");
      int short4 = getShort(nbtCompound, "Length");
      if (short2 > 0 && short3 > 0 && short4 > 0) {
         CompoundTag compoundOrEmpty = nbtCompound.getCompoundOrEmpty("Blocks");
         CompoundTag nbtCompound2 = compoundOrEmpty.contains("Palette") ? compoundOrEmpty.getCompoundOrEmpty("Palette") : nbtCompound.getCompoundOrEmpty("Palette");
         byte[] paletteCompoundBytes = compoundOrEmpty.contains("Data") ? compoundOrEmpty.getByteArray("Data").orElse(new byte[0]) : nbtCompound.getByteArray("BlockData").orElse(new byte[0]);
         if (paletteCompoundBytes.length == 0) {
            boolean legacyMcedit = compressed.getByteArray("Blocks").isPresent()
               || nbtCompound.getByteArray("Blocks").isPresent()
               || compoundOrEmpty.getByteArray("Blocks").isPresent();
            throw new java.io.IOException(
               legacyMcedit
                  ? "format MCEdit .schematic (ids numeriques) non supporte - re-enregistre en .schem (WorldEdit 7) ou .litematic"
                  : "aucune donnee de blocs (Data) - fichier vide ou corrompu"
            );
         }
         ArrayList arrayList = new ArrayList();
         int paletteCompoundBound = -1;

         for (String paletteCompoundText : nbtCompound2.keySet()) {
            paletteCompoundBound = Math.max(paletteCompoundBound, nbtCompound2.getInt(paletteCompoundText).orElse(0));
         }

         BlockState[] blockStates = new BlockState[paletteCompoundBound + 1];

         for (String getKeysItem : nbtCompound2.keySet()) {
            int orElse = nbtCompound2.getInt(getKeysItem).orElse(0);
            if (orElse >= 0 && orElse < blockStates.length) {
               String moneyEnoughText = getKeysItem.contains("[") ? getKeysItem.substring(0, getKeysItem.indexOf(91)) : getKeysItem;
               Identifier tryParse = Identifier.tryParse(moneyEnoughText);
               Optional optional = tryParse == null ? Optional.empty() : BuiltInRegistries.BLOCK.getOptional(tryParse);
               if (optional.isPresent()) {
                  blockStates[orElse] = UnparseableSuchUtils.getPropertyUnparseable((Block)optional.get(), getKeysItem, (prop, blk, reason, val) -> {});
               } else {
                  blockStates[orElse] = null;
                  if (!"minecraft:air".equals(moneyEnoughText) && !arrayList.contains(moneyEnoughText)) {
                     arrayList.add(moneyEnoughText);
                  }
               }
            }
         }

         int paletteCompoundSize = short2 * short3 * short4;
         int[] ints = new int[paletteCompoundSize];
         int paletteCompoundCounter = 0;
         int paletteCompoundCounter2 = 0;

         while (paletteCompoundCounter2 < paletteCompoundSize && paletteCompoundCounter < paletteCompoundBytes.length) {
            int paletteCompoundValue = 0;
            int paletteCompoundTotal = 0;

            while (true) {
               if (paletteCompoundCounter < paletteCompoundBytes.length) {
                  int paletteCompoundValue2 = paletteCompoundBytes[paletteCompoundCounter++];
                  paletteCompoundValue |= (paletteCompoundValue2 & 127) << paletteCompoundTotal;
                  if ((paletteCompoundValue2 & 128) != 0) {
                     paletteCompoundTotal += 7;
                     if (paletteCompoundTotal <= 35) {
                        continue;
                     }
                  }
               }

               ints[paletteCompoundCounter2++] = paletteCompoundValue;
               break;
            }
         }

         LinkedHashMap linkedHashMap = new LinkedHashMap();
         int paletteCompoundCounter3 = 0;

         for (int i = 0; i < paletteCompoundSize; i++) {
            int index = ints[i];
            BlockState blockState = index >= 0 && index < blockStates.length ? blockStates[index] : null;
            if (blockState != null && !blockState.isAir()) {
               linkedHashMap.merge(blockState.getBlock(), 1, (obj, obj2) -> Integer.sum((Integer) obj, (Integer) obj2));
               paletteCompoundCounter3++;
            }
         }

         HashMap hashMap = new HashMap();
         HashMap hashMap2 = new HashMap();
         ListTag nbtList = compoundOrEmpty.contains("BlockEntities")
            ? compoundOrEmpty.getListOrEmpty("BlockEntities")
            : nbtCompound.contains("BlockEntities")
               ? nbtCompound.getListOrEmpty("BlockEntities")
               : nbtCompound.contains("TileEntities")
                  ? nbtCompound.getListOrEmpty("TileEntities")
                  : compoundOrEmpty.getListOrEmpty("TileEntities");

         for (int j = 0; j < nbtList.size(); j++) {
            CompoundTag orElse2 = nbtList.getCompound(j).orElse(null);
            if (orElse2 != null) {
               int[] orElse3 = orElse2.getIntArray("Pos").orElse(null);
               if (orElse3 != null && orElse3.length >= 3) {
                  CompoundTag nbtCompound3 = orElse2.contains("Data") ? orElse2.getCompoundOrEmpty("Data") : orElse2;
                  int paletteCompoundLimit = orElse3[0];
                  int paletteCompoundLimit2 = orElse3[1];
                  int paletteCompoundLimit3 = orElse3[2];
                  if (paletteCompoundLimit >= 0 && paletteCompoundLimit2 >= 0 && paletteCompoundLimit3 >= 0 && paletteCompoundLimit < short2 && paletteCompoundLimit2 < short3 && paletteCompoundLimit3 < short4) {
                     int cellIndex = (paletteCompoundLimit2 * short4 + paletteCompoundLimit3) * short2 + paletteCompoundLimit;
                     int[] disabledSlots = nbtCompound3.getIntArray("disabled_slots").orElse(null);
                     if (disabledSlots != null) {
                        hashMap.put(cellIndex, DisabledMaskData.getValue(disabledSlots));
                     }

                     CompoundTag blockEntityData = nbtCompound3.copy();
                     blockEntityData.remove("x");
                     blockEntityData.remove("y");
                     blockEntityData.remove("z");
                     blockEntityData.remove("id");
                                           blockEntityData.remove("Id");
                      addItemSlots(blockEntityData);
                      if (!blockEntityData.keySet().isEmpty()) {
                        hashMap2.put(cellIndex, blockEntityData);
                     }
                  }
               }
            }
         }

         ArrayList arrayList2 = new ArrayList();
         arrayList2.add(new ElseBuilder.Region(0, 0, 0, short2, short3, short4, blockStates, ints, hashMap, hashMap2));
         String replaceFirst = path.getFileName().toString().replaceFirst("\\.(schem|schematic)$", "");
         return new ElseBuilder(replaceFirst, short2, short3, short4, arrayList2, linkedHashMap, paletteCompoundCounter3, arrayList);
      } else {
         throw new IllegalStateException("Invalid schem dimensions");
      }
   }

   /** Container NBT usually stores items without Slot: the list index is the slot. */
   private static void addItemSlots(CompoundTag blockEntityData) {
      if (!blockEntityData.contains("Items")) {
         return;
      }
      ListTag items = blockEntityData.getListOrEmpty("Items");
      for (int slot = 0; slot < items.size(); slot++) {
         CompoundTag item = items.getCompound(slot).orElse(null);
         if (item != null && !item.contains("Slot")) {
            item.putByte("Slot", (byte) slot);
         }
      }
   }

   private static int getShort(CompoundTag nbtCompound, String shortText) {
      return nbtCompound.getShort(shortText).map(Short::intValue).or(() -> nbtCompound.getInt(shortText)).orElse(0);
   }
}

package com.matrix.client.utils;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.Holder;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.Biomes;

public final class BiomeCategoryMapper {
   private final Map<ResourceKey<Biome>, Integer> categoryCache = new HashMap<>();

   public int getBiomeCategory(Holder<Biome> registryEntry, int forestDarkValue) {
      if (registryEntry == null) {
         return getFallbackCategory(forestDarkValue);
      } else {
         Optional optional = registryEntry.unwrapKey();
         if (optional.isEmpty()) {
            return getFallbackCategory(forestDarkValue);
         } else {
            ResourceKey registryKey = (ResourceKey)optional.get();
            Integer integer = this.categoryCache.get(registryKey);
            if (integer == null) {
               integer = computeBiomeCategory(registryKey, forestDarkValue);
               this.categoryCache.put(registryKey, integer);
            }

            return integer;
         }
      }
   }

   private static boolean isSameBiome(ResourceKey<Biome> registryKey, ResourceKey<Biome> registryKey2) {
      return registryKey == registryKey2 || registryKey.equals(registryKey2);
   }

   private static int getFallbackCategory(int forestDarkValue) {
      if (forestDarkValue == 1) {
         return 21;
      } else {
         return forestDarkValue == 2 ? 26 : 1;
      }
   }

   private static int computeBiomeCategory(ResourceKey<Biome> registryKey, int forestOceanValue) {
      if (isSameBiome(registryKey, Biomes.DEEP_DARK)) {
         return 2;
      } else if (isSameBiome(registryKey, Biomes.LUSH_CAVES)) {
         return 3;
      } else if (isSameBiome(registryKey, Biomes.DRIPSTONE_CAVES)) {
         return 4;
      } else if (isSameBiome(registryKey, Biomes.OCEAN)
         || isSameBiome(registryKey, Biomes.DEEP_OCEAN)
         || isSameBiome(registryKey, Biomes.COLD_OCEAN)
         || isSameBiome(registryKey, Biomes.DEEP_COLD_OCEAN)
         || isSameBiome(registryKey, Biomes.LUKEWARM_OCEAN)
         || isSameBiome(registryKey, Biomes.DEEP_LUKEWARM_OCEAN)
         || isSameBiome(registryKey, Biomes.WARM_OCEAN)
         || isSameBiome(registryKey, Biomes.FROZEN_OCEAN)
         || isSameBiome(registryKey, Biomes.DEEP_FROZEN_OCEAN)) {
         return 5;
      } else if (isSameBiome(registryKey, Biomes.RIVER) || isSameBiome(registryKey, Biomes.FROZEN_RIVER)) {
         return 6;
      } else if (isSameBiome(registryKey, Biomes.BEACH) || isSameBiome(registryKey, Biomes.SNOWY_BEACH) || isSameBiome(registryKey, Biomes.STONY_SHORE)) {
         return 7;
      } else if (isSameBiome(registryKey, Biomes.DESERT)) {
         return 8;
      } else if (isSameBiome(registryKey, Biomes.BADLANDS) || isSameBiome(registryKey, Biomes.ERODED_BADLANDS) || isSameBiome(registryKey, Biomes.WOODED_BADLANDS)) {
         return 9;
      } else if (isSameBiome(registryKey, Biomes.JUNGLE) || isSameBiome(registryKey, Biomes.SPARSE_JUNGLE) || isSameBiome(registryKey, Biomes.BAMBOO_JUNGLE)) {
         return 10;
      } else if (isSameBiome(registryKey, Biomes.TAIGA)
         || isSameBiome(registryKey, Biomes.SNOWY_TAIGA)
         || isSameBiome(registryKey, Biomes.OLD_GROWTH_PINE_TAIGA)
         || isSameBiome(registryKey, Biomes.OLD_GROWTH_SPRUCE_TAIGA)) {
         return 11;
      } else if (isSameBiome(registryKey, Biomes.SNOWY_PLAINS)
         || isSameBiome(registryKey, Biomes.ICE_SPIKES)
         || isSameBiome(registryKey, Biomes.SNOWY_SLOPES)
         || isSameBiome(registryKey, Biomes.FROZEN_PEAKS)
         || isSameBiome(registryKey, Biomes.JAGGED_PEAKS)
         || isSameBiome(registryKey, Biomes.GROVE)) {
         return 12;
      } else if (isSameBiome(registryKey, Biomes.SWAMP) || isSameBiome(registryKey, Biomes.MANGROVE_SWAMP)) {
         return 13;
      } else if (isSameBiome(registryKey, Biomes.DARK_FOREST)) {
         return 14;
      } else if (isSameBiome(registryKey, Biomes.PALE_GARDEN)) {
         return 15;
      } else if (isSameBiome(registryKey, Biomes.PLAINS) || isSameBiome(registryKey, Biomes.SUNFLOWER_PLAINS) || isSameBiome(registryKey, Biomes.MEADOW)) {
         return 16;
      } else if (isSameBiome(registryKey, Biomes.SAVANNA) || isSameBiome(registryKey, Biomes.SAVANNA_PLATEAU) || isSameBiome(registryKey, Biomes.WINDSWEPT_SAVANNA)) {
         return 17;
      } else if (isSameBiome(registryKey, Biomes.MUSHROOM_FIELDS)) {
         return 18;
      } else if (isSameBiome(registryKey, Biomes.FOREST)
         || isSameBiome(registryKey, Biomes.FLOWER_FOREST)
         || isSameBiome(registryKey, Biomes.BIRCH_FOREST)
         || isSameBiome(registryKey, Biomes.OLD_GROWTH_BIRCH_FOREST)
         || isSameBiome(registryKey, Biomes.CHERRY_GROVE)
         || isSameBiome(registryKey, Biomes.WINDSWEPT_FOREST)) {
         return 20;
      } else if (isSameBiome(registryKey, Biomes.WINDSWEPT_HILLS) || isSameBiome(registryKey, Biomes.WINDSWEPT_GRAVELLY_HILLS) || isSameBiome(registryKey, Biomes.STONY_PEAKS)) {
         return 19;
      } else if (isSameBiome(registryKey, Biomes.NETHER_WASTES)) {
         return 21;
      } else if (isSameBiome(registryKey, Biomes.CRIMSON_FOREST)) {
         return 22;
      } else if (isSameBiome(registryKey, Biomes.WARPED_FOREST)) {
         return 23;
      } else if (isSameBiome(registryKey, Biomes.SOUL_SAND_VALLEY)) {
         return 24;
      } else if (isSameBiome(registryKey, Biomes.BASALT_DELTAS)) {
         return 25;
      } else if (!isSameBiome(registryKey, Biomes.THE_END)
         && !isSameBiome(registryKey, Biomes.END_HIGHLANDS)
         && !isSameBiome(registryKey, Biomes.END_MIDLANDS)
         && !isSameBiome(registryKey, Biomes.SMALL_END_ISLANDS)
         && !isSameBiome(registryKey, Biomes.END_BARRENS)) {
         String path = registryKey.identifier().getPath();
         if (path.contains("deep_dark")) {
            return 2;
         } else if (path.contains("lush")) {
            return 3;
         } else if (path.contains("dripstone")) {
            return 4;
         } else if (path.contains("ocean")) {
            return 5;
         } else if (path.contains("river")) {
            return 6;
         } else if (path.contains("beach") || path.contains("shore")) {
            return 7;
         } else if (path.contains("desert")) {
            return 8;
         } else if (path.contains("badlands") || path.contains("mesa")) {
            return 9;
         } else if (path.contains("jungle")) {
            return 10;
         } else if (path.contains("taiga")) {
            return 11;
         } else if (path.contains("snow") || path.contains("frozen") || path.contains("ice")) {
            return 12;
         } else if (path.contains("swamp") || path.contains("mangrove")) {
            return 13;
         } else if (path.contains("dark_forest")) {
            return 14;
         } else if (path.contains("pale")) {
            return 15;
         } else if (path.contains("plains") || path.contains("meadow")) {
            return 16;
         } else if (path.contains("savanna")) {
            return 17;
         } else if (path.contains("mushroom")) {
            return 18;
         } else if (path.contains("crimson")) {
            return 22;
         } else if (path.contains("warped")) {
            return 23;
         } else if (path.contains("soul")) {
            return 24;
         } else if (path.contains("basalt")) {
            return 25;
         } else if (path.contains("nether")) {
            return 21;
         } else if (path.contains("end")) {
            return 26;
         } else {
            return path.contains("forest") ? 20 : getFallbackCategory(forestOceanValue);
         }
      } else {
         return 26;
      }
   }
}

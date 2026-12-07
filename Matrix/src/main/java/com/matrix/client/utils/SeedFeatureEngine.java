package com.matrix.client.utils;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.IntProvider;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap.Types;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.WorldgenRandom;
import net.minecraft.world.level.levelgen.placement.HeightRangePlacement;
import net.minecraft.world.level.levelgen.placement.HeightmapPlacement;
import net.minecraft.world.level.levelgen.placement.InSquarePlacement;
import net.minecraft.world.level.levelgen.placement.PlacedFeature;
import net.minecraft.world.level.levelgen.placement.PlacementModifier;
import net.minecraft.world.level.levelgen.placement.RarityFilter;
import net.minecraft.world.level.levelgen.placement.RepeatingPlacement;

public final class SeedFeatureEngine {
   private Registry<PlacedFeature> placedFeatureRegistry;
   private Map<ResourceKey<PlacedFeature>, int[]> featureIndexMap;
   private RegistryAccess dynamicRegistryManager;

   private boolean containsFeature(List<Holder<PlacedFeature>> list2, Holder<PlacedFeature> registryEntry) {
      Optional optional = registryEntry.unwrapKey();
      if (optional.isEmpty()) {
         return list2.contains(registryEntry);
      } else {
         for (Holder registryEntry2 : list2) {
            if (((boolean) (Boolean) (registryEntry2.unwrapKey().map(key -> key == optional.get()).orElse(false)))) {
               return true;
            }
         }

         return false;
      }
   }

   private Types normalizeHeightmapType(Types worldSurface) {
      if (worldSurface == null) {
         return Types.WORLD_SURFACE;
      } else {
         switch (worldSurface) {
            case WORLD_SURFACE_WG:
               return Types.WORLD_SURFACE;
            case OCEAN_FLOOR_WG:
               return Types.OCEAN_FLOOR;
            default:
               return worldSurface;
         }
      }
   }

   private List<PlacementModifier> getPlacementModifiers(PlacedFeature placedFeature) {
      try {
         for (Field field : placedFeature.getClass().getDeclaredFields()) {
            if (List.class.isAssignableFrom(field.getType())) {
               field.setAccessible(true);
               Object obj = field.get(placedFeature);
               if (obj instanceof List list && (list.isEmpty() || list.get(0) instanceof PlacementModifier)) {
                  return (List<PlacementModifier>)obj;
               }
            }
         }
      } catch (Throwable e) {
      }

      return null;
   }

   private void buildFeatureIndex(RegistryAccess dynamicRegistryManager) {
      if (dynamicRegistryManager != this.dynamicRegistryManager || this.featureIndexMap == null) {
         this.dynamicRegistryManager = dynamicRegistryManager;
         this.featureIndexMap = new HashMap<>();

         try {
            this.placedFeatureRegistry = dynamicRegistryManager.lookupOrThrow(Registries.PLACED_FEATURE);
            Registry orThrow = dynamicRegistryManager.lookupOrThrow(Registries.BIOME);
            ArrayList arrayList = new ArrayList();

            for (Biome biome : (Iterable<net.minecraft.world.level.biome.Biome>) (orThrow)) {
               List features = biome.getGenerationSettings().features();

               for (int i = 0; i < features.size(); i++) {
                  while (arrayList.size() <= i) {
                     arrayList.add(new ArrayList());
                  }

                  List list = (List)arrayList.get(i);
                  Object obj = features.get(i);

                  for (Holder registryEntry : this.toEntryList(obj)) {
                     if (!this.containsFeature(list, registryEntry)) {
                        list.add(registryEntry);
                     }
                  }
               }
            }

            for (int j = 0; j < arrayList.size(); j++) {
               List list2 = (List)arrayList.get(j);

               for (int m = 0; m < list2.size(); m++) {
                  int throwDynamicValue = j;
                  int throwDynamicValue2 = m;
                  ((Holder)list2.get(m)).unwrapKey().ifPresent(obj2 -> this.featureIndexMap.putIfAbsent((ResourceKey<PlacedFeature>)obj2, new int[]{throwDynamicValue, throwDynamicValue2}));
               }
            }
         } catch (Throwable e) {
         }
      }
   }

   public static Long parseSeed(String hashCodeText) {
      if (hashCodeText == null) {
         return null;
      } else {
         String trim = hashCodeText.trim();
         if (trim.isEmpty()) {
            return null;
         } else {
            try {
               return Long.parseLong(trim);
            } catch (NumberFormatException e) {
               return (long)trim.hashCode();
            }
         }
      }
   }

   private Iterable<Holder<PlacedFeature>> toEntryList(Object obj) {
      if (obj instanceof Iterable iterable) {
         ArrayList arrayList = new ArrayList();

         for (Object iterableItem : iterable) {
            if (iterableItem instanceof Holder registryEntry) {
               arrayList.add(registryEntry);
            }
         }

         return arrayList;
      } else {
         return List.of();
      }
   }

   private int getCountFromModifier(PlacementModifier placementModifier, RandomSource random) {
      try {
         for (Field field : placementModifier.getClass().getDeclaredFields()) {
            if (IntProvider.class.isAssignableFrom(field.getType())) {
               field.setAccessible(true);
               if (field.get(placementModifier) instanceof IntProvider intProvider) {
                  return Math.max(0, intProvider.sample(random));
               }
            }
         }

         int int2 = this.getFirstIntField(placementModifier);
         if (int2 > 0) {
            return int2;
         }
      } catch (Throwable e) {
      }

      return 1;
   }

   private void applyPlacementModifier(PlacementModifier placementModifier, RandomSource random, BlockPos pos2, LevelReader worldView, List<BlockPos> list) {
      if (!(placementModifier instanceof RepeatingPlacement)) {
         if (placementModifier instanceof RarityFilter) {
            int int2 = this.getFirstIntField(placementModifier);
            if (int2 > 0 && random.nextFloat() < 1.0F / int2) {
               list.add(pos2);
            }
         } else if (placementModifier instanceof InSquarePlacement) {
            int x = pos2.getX() + random.nextInt(16);
            int z = pos2.getZ() + random.nextInt(16);
            list.add(new BlockPos(x, pos2.getY(), z));
         } else if (placementModifier instanceof HeightmapPlacement) {
            Types worldSurface = this.normalizeHeightmapType(this.getHeightmapType(placementModifier));
            ChunkAccess chunk = worldView.getChunk(pos2.getX() >> 4, pos2.getZ() >> 4);
            int sampleHeightmap = chunk.getHeight(worldSurface, pos2.getX(), pos2.getZ());
            list.add(new BlockPos(pos2.getX(), sampleHeightmap, pos2.getZ()));
         } else if (placementModifier instanceof HeightRangePlacement) {
            int bottomY = worldView.getMinY();
            int maxHeight = Math.max(1, worldView.getHeight());
            list.add(new BlockPos(pos2.getX(), bottomY + random.nextInt(maxHeight), pos2.getZ()));
         } else {
            list.add(pos2);
         }
      } else {
         int heightmapSampleLimit = this.getCountFromModifier(placementModifier, random);

         for (int i = 0; i < heightmapSampleLimit; i++) {
            list.add(pos2);
         }
      }
   }

   private int getFirstIntField(PlacementModifier placementModifier) {
      try {
         for (Field field : placementModifier.getClass().getDeclaredFields()) {
            if (field.getType() == int.class) {
               field.setAccessible(true);
               return field.getInt(placementModifier);
            }
         }
      } catch (Throwable e) {
      }

      return 0;
   }

   public List<BlockPos> computeFeaturePositions(
      LevelReader worldView, RegistryAccess dynamicRegistryManager, long seedDecoratorValue, int seedDecoratorValue2, int seedDecoratorValue3, ResourceKey<PlacedFeature> registryKey
   ) {
      ArrayList arrayList = new ArrayList();

      try {
         this.buildFeatureIndex(dynamicRegistryManager);
         if (this.placedFeatureRegistry == null) {
            return arrayList;
         }

         int[] seedDecoratorValues = this.featureIndexMap.get(registryKey);
         if (seedDecoratorValues == null) {
            return arrayList;
         }

         PlacedFeature orthrow = this.placedFeatureRegistry.getValue(registryKey);
         if (orthrow == null) {
            return arrayList;
         }

         List list = this.getPlacementModifiers(orthrow);
         if (list == null) {
            return arrayList;
         }

         int x = seedDecoratorValue2 << 4;
         int z = seedDecoratorValue3 << 4;
         WorldgenRandom chunkRandom = new WorldgenRandom(new LegacyRandomSource(0L));
         long setPopulationSeed = chunkRandom.setDecorationSeed(seedDecoratorValue, x, z);
         chunkRandom.setFeatureSeed(setPopulationSeed, seedDecoratorValues[1], seedDecoratorValues[0]);
         ArrayList supplier = new ArrayList();
         supplier.add(new BlockPos(x, 0, z));

         for (PlacementModifier placementModifier : (Iterable<net.minecraft.world.level.levelgen.placement.PlacementModifier>) (list)) {
            ArrayList arrayList3 = new ArrayList();

            for (BlockPos blockPos : (Iterable<net.minecraft.core.BlockPos>) (supplier)) {
               this.applyPlacementModifier(placementModifier, chunkRandom, blockPos, worldView, arrayList3);
            }

            supplier = arrayList3;
            if (arrayList3.isEmpty()) {
               break;
            }
         }

         arrayList.addAll(supplier);
      } catch (Throwable e) {
      }

      return arrayList;
   }

   private Types getHeightmapType(PlacementModifier placementModifier) {
      try {
         for (Field field : placementModifier.getClass().getDeclaredFields()) {
            if (field.getType() == Types.class) {
               field.setAccessible(true);
               return (Types)field.get(placementModifier);
            }
         }
      } catch (Throwable e) {
      }

      return Types.WORLD_SURFACE;
   }
}

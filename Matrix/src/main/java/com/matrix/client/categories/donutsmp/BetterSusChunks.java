package com.matrix.client.categories.donutsmp;

import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ColorSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.block.CropBlock;
import net.minecraft.block.FluidBlock;
import net.minecraft.block.LeavesBlock;
import net.minecraft.block.PropaguleBlock;
import net.minecraft.block.SnowBlock;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.fluid.FluidState;
import net.minecraft.fluid.Fluids;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.ChunkPos;
import net.minecraft.util.math.Direction;
import net.minecraft.world.Heightmap;
import net.minecraft.world.LightType;
import net.minecraft.world.World;
import net.minecraft.world.biome.Biome;
import net.minecraft.world.chunk.ChunkSection;
import net.minecraft.world.chunk.light.ChunkLightingView;
import net.minecraft.world.chunk.WorldChunk;
import org.joml.Matrix4f;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;

public class BetterSusChunks extends Module {
   private static final int KELP = 0;
   private static final int CAVE_VINES = 1;
   private static final int WEEPING_VINES = 2;
   private static final int BAMBOO = 3;
   private static final int SUGAR_CANE = 4;
   private static final int CACTUS = 5;
   private static final int COCOA = 6;
   private static final int BERRY = 7;
   private static final int NETHER_WART = 8;
   private static final int CROP = 9;
   private static final int STEM = 10;
   private static final int AMETHYST = 11;
   private static final int VINE = 12;
   private static final int LEAVES = 13;
   private static final int SOIL = 14;
   private static final int PROPAGULE = 15;
   private static final int EYEBLOSSOM = 16;
   private static final int SNOW = 17;
   private static final int ICE = 18;
   private static final int EVIDENCE_KINDS = 19;
   private static final int GROWTH_LIGHT = 9;
   private static final int BAMBOO_LIMIT = 16;
   private static final int SHORT_COLUMN = 3;
   private static final int KELP_MAX_AGE = 25;
   private static final int DAY_TICKS = 24000;
   private static final int EYEBLOSSOM_OPENS = 12600;
   private static final int EYEBLOSSOM_CLOSES = 23401;
   private static final int EYEBLOSSOM_SETTLE = 4000;
   private static final int EYEBLOSSOM_MIN = 3;
   private static final int HOLE_DEPTH = 2;
   private static final int ENCLOSED_SIDES = 3;
   private static final int REFRESH_TICKS = 20;
   private static final int LOADED_MARGIN = 3;
   private static final double MARKER_Y = 63.0;
   private static final int FILL_ALPHA = 100;
   private static final Direction[] DIRECTIONS = Direction.values();
   private static final int[][] SIDES = new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
   private final IntegerSetting simDistance = new IntegerSetting("Sim Distance", "Simulation distance of the server. Chunks closer than this to a player get simulated and give no proof.", 4, 2, 16);
   private final ColorSetting chunkColor = new ColorSetting("Chunk Color", "Color of the flagged chunks.", -65536);
   private final IntegerSetting sensitivity = new IntegerSetting("Sensitivity", "Minimum proof score needed to flag a chunk. Lower = more chunks flagged.", 40, 1, 500);
   private final BooleanSetting holeFilter = new BooleanSetting("Hole Filter", "Do not flag chunks that contain an artificial hole.", false);
   private final IntegerSetting holeDistance = new IntegerSetting("Hole Distance", "How far (chunks) a hole may be to rule a chunk out.", 2, 0, 8);
   private final BooleanSetting customEvidence = new BooleanSetting("Custom Flags", "Choose which proof kinds are counted.", false);
   private final BooleanSetting[] evidence = new BooleanSetting[]{
      this.evidence("Kelp"),
      this.evidence("Cave Vines"),
      this.evidence("Weeping Vines"),
      this.evidence("Bamboo"),
      this.evidence("Sugar Cane"),
      this.evidence("Cactus"),
      this.evidence("Cocoa"),
      this.evidence("Sweet Berries"),
      this.evidence("Nether Wart"),
      this.evidence("Crops"),
      this.evidence("Stems"),
      this.evidence("Amethyst"),
      this.evidence("Vines"),
      this.evidence("Leaves"),
      this.evidence("Grass & Dirt"),
      this.evidence("Mangrove Propagules"),
      this.evidence("Eyeblossoms"),
      this.evidence("Snow"),
      this.evidence("Ice")
   };
   private final Object lock = new Object();
   private final HashMap<Long, ChunkRecord> records = new HashMap<>();
   private final HashMap<Long, Integer> clearCoverage = new HashMap<>();
   private final HashMap<Long, Integer> support = new HashMap<>();
   private final HashSet<Long> scanned = new HashSet<>();
   private final List<Long> distant = new ArrayList<>();
   private final Set<Long> pending = ConcurrentHashMap.newKeySet();
   private volatile Set<Long> primary = Set.of();
   private volatile int generation;
   private volatile boolean dirty;
   private volatile boolean[] counted = new boolean[EVIDENCE_KINDS];
   private ExecutorService executor;
   private RegistryKey<World> worldKey;
   private int tickCounter;
   private int lastSimDistance = -1;
   private boolean lastHoleFilter;
   private boolean lastCustomEvidence = true;
   private final boolean[] lastEvidence = new boolean[EVIDENCE_KINDS];

   public BetterSusChunks() {
      super("Better Sus Chunks", IconsPngType.DONUTSMP);
      List<ConfigSetting> settings = new ArrayList<>();
      settings.add(this.simDistance);
      settings.add(this.chunkColor);
      settings.add(this.sensitivity);
      settings.add(this.holeFilter);
      settings.add(this.holeDistance);
      settings.add(this.customEvidence);
      for (BooleanSetting kind : this.evidence) {
         settings.add(kind);
      }
      this.addSettings(settings.toArray(new ConfigSetting[0]));
      this.refreshEvidence();
      ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
         if (this.isEnabled()) {
            this.scheduleScan(chunk.getPos().toLong());
         }
      });
   }

   private BooleanSetting evidence(String name) {
      return new BooleanSetting(name, "Count this proof kind.", true);
   }

   private void refreshEvidence() {
      boolean custom = this.customEvidence.isEnabled();
      boolean[] next = new boolean[EVIDENCE_KINDS];
      for (int i = 0; i < next.length; i++) {
         next[i] = !custom || this.evidence[i].isEnabled();
      }
      this.counted = next;
      this.dirty = true;
   }

   @Override
   protected void onEnable() {
      this.resetState();
      this.executor = Executors.newSingleThreadExecutor(task -> {
         Thread thread = new Thread(task, "Matrix Better Sus Chunk");
         thread.setDaemon(true);
         return thread;
      });
      ClientWorld level = mc.world;
      this.worldKey = level == null ? null : level.getRegistryKey();
      this.lastSimDistance = -1;
      this.dirty = false;
      this.rescanLoadedChunks();
   }

   @Override
   protected void onDisable() {
      if (this.executor != null) {
         this.executor.shutdownNow();
         this.executor = null;
      }
      this.resetState();
      this.worldKey = null;
   }

   private void resetState() {
      synchronized (this.lock) {
         this.generation++;
         this.clearCoverage.clear();
         this.support.clear();
         this.records.clear();
         this.scanned.clear();
         this.pending.clear();
      }
      this.primary = Set.of();
      this.tickCounter = 0;
   }

   private void rescanLoadedChunks() {
      ClientWorld level = mc.world;
      if (this.isEnabled() && mc.player != null && level != null) {
         this.resetState();
         int radius = mc.options.getViewDistance().getValue() + LOADED_MARGIN;
         int px = mc.player.getBlockX() >> 4;
         int pz = mc.player.getBlockZ() >> 4;
         for (int x = px - radius; x <= px + radius; x++) {
            for (int z = pz - radius; z <= pz + radius; z++) {
               if (level.isChunkLoaded(x, z)) {
                  this.scheduleScan(ChunkPos.toLong(x, z));
               }
            }
         }
      }
   }

   private void scheduleScan(long key) {
      ExecutorService worker = this.executor;
      if (worker != null && !worker.isShutdown()) {
         if (this.pending.add(key)) {
            int expected = this.generation;
            worker.submit(() -> this.runScan(key, expected));
         }
      }
   }

   private void runScan(long key, int expected) {
      this.pending.remove(key);
      if (expected == this.generation && this.isEnabled()) {
         ClientWorld level = mc.world;
         if (level != null) {
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            if (level.isChunkLoaded(cx, cz)) {
               WorldChunk chunk = level.getChunk(cx, cz);
               if (chunk != null) {
                  this.rescan(level, key, chunk, expected);
               }
            }
         }
      }
   }

   private void rescan(ClientWorld level, long key, WorldChunk chunk, int expected) {
      ChunkRecord old = this.removeRecord(key);
      ScanResult fresh = this.scanChunk(level, key, chunk);
      synchronized (this.lock) {
         if (expected == this.generation) {
            int radius = this.simDistance.getValue();
            ChunkRecord merged = new ChunkRecord(
               fresh.clears() || old != null && old.clears(),
               radius,
               fresh.hole() || old != null && old.hole(),
               Math.max(fresh.weight(), old == null ? 0 : old.weight())
            );
            this.scanned.add(key);
            this.records.put(key, merged);
            if (merged.clears()) {
               int cx = ChunkPos.getPackedX(key);
               int cz = ChunkPos.getPackedZ(key);
               int reach = 2 * merged.radius() + 2;
               for (int dx = -merged.radius(); dx <= merged.radius(); dx++) {
                  for (int dz = -merged.radius(); dz <= merged.radius(); dz++) {
                     this.clearCoverage.merge(ChunkPos.toLong(cx + dx, cz + dz), 1, Integer::sum);
                  }
               }
               for (int dx = -reach; dx <= reach; dx++) {
                  for (int dz = -reach; dz <= reach; dz++) {
                     this.support.merge(ChunkPos.toLong(cx + dx, cz + dz), merged.weight(), Integer::sum);
                  }
               }
            }
         }
      }
   }

   private ChunkRecord removeRecord(long key) {
      synchronized (this.lock) {
         ChunkRecord old = this.records.remove(key);
         this.scanned.remove(key);
         if (old != null && old.clears()) {
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            int reach = 2 * old.radius() + 2;
            for (int dx = -old.radius(); dx <= old.radius(); dx++) {
               for (int dz = -old.radius(); dz <= old.radius(); dz++) {
                  this.subtract(this.clearCoverage, ChunkPos.toLong(cx + dx, cz + dz), 1);
               }
            }
            for (int dx = -reach; dx <= reach; dx++) {
               for (int dz = -reach; dz <= reach; dz++) {
                  this.subtract(this.support, ChunkPos.toLong(cx + dx, cz + dz), old.weight());
               }
            }
         }
         return old;
      }
   }

   private static void subtract(HashMap<Long, Integer> map, long key, int amount) {
      Integer value = map.get(key);
      if (value != null) {
         if (value <= amount) {
            map.remove(key);
         } else {
            map.put(key, value - amount);
         }
      }
   }

   private ScanResult scanChunk(ClientWorld level, long key, WorldChunk chunk) {
      boolean donut = donutServer();
      boolean[] counts = this.counted;
      int count = 0;
      BlockReader blocks = new BlockReader(level);
      ChunkPos pos = chunk.getPos();
      int minX = pos.getStartX();
      int minZ = pos.getStartZ();
      Boolean bloomsOpen = eyeblossomsOpen(level);
      int lateBlooms = 0;
      int settledBlooms = 0;
      ChunkSection[] sections = chunk.getSectionArray();

      for (int i = 0; i < sections.length; i++) {
         ChunkSection section = sections[i];
         if (section != null && !section.isEmpty()) {
            int baseY = chunk.getBottomY() + (i << 4);
            for (int y = 0; y < 16; y++) {
               for (int z = 0; z < 16; z++) {
                  for (int x = 0; x < 16; x++) {
                     BlockState state = section.getBlockState(x, y, z);
                     int kind = kindOf(state, counts);
                     if (kind >= 0) {
                        if (kind == PROPAGULE) {
                           if (state.get(PropaguleBlock.AGE) < 4) {
                              count++;
                           }
                        } else if (kind == EYEBLOSSOM) {
                           if (bloomsOpen != null) {
                              if (state.isOf(Blocks.OPEN_EYEBLOSSOM) == bloomsOpen) {
                                 settledBlooms++;
                              } else {
                                 lateBlooms++;
                              }
                           }
                        } else if (owed(blocks, minX + x, baseY + y, minZ + z, state, kind, donut)) {
                           count++;
                        }
                     }
                  }
               }
            }
         }
      }

      if (settledBlooms == 0 && lateBlooms >= EYEBLOSSOM_MIN) {
         count += lateBlooms;
      }

      if ((counts[SNOW] || counts[ICE]) && chunk.hasHeightmap(Heightmap.Type.WORLD_SURFACE)) {
         Heightmap heightmap = chunk.getHeightmap(Heightmap.Type.WORLD_SURFACE);
         int seaLevel = level.getSeaLevel();
         for (int z = 0; z < 16; z++) {
            for (int xx = 0; xx < 16; xx++) {
               int y = heightmap.get(xx, z);
               if (surfaceOwed(level, blocks, minX + xx, y, minZ + z, seaLevel, donut, counts)) {
                  count++;
               }
            }
         }
      }

      boolean hole = this.holeFilter.isEnabled() && hasHole(level, pos);
      return new ScanResult(count > 0, hole, count);
   }

   private static int kindOf(BlockState state, boolean[] counts) {
      int kind = classify(state);
      return kind >= 0 && counts[kind] ? kind : -1;
   }

   private static int classify(BlockState state) {
      Block block = state.getBlock();
      if (block == Blocks.KELP) {
         return KELP;
      } else if (block == Blocks.CAVE_VINES) {
         return CAVE_VINES;
      } else if (block == Blocks.WEEPING_VINES) {
         return WEEPING_VINES;
      } else if (block == Blocks.BAMBOO) {
         return BAMBOO;
      } else if (block == Blocks.SUGAR_CANE) {
         return SUGAR_CANE;
      } else if (block == Blocks.CACTUS) {
         return CACTUS;
      } else if (block == Blocks.COCOA) {
         return COCOA;
      } else if (block == Blocks.SWEET_BERRY_BUSH) {
         return BERRY;
      } else if (block == Blocks.NETHER_WART) {
         return NETHER_WART;
      } else if (block == Blocks.PUMPKIN_STEM || block == Blocks.MELON_STEM) {
         return STEM;
      } else if (block == Blocks.VINE) {
         return VINE;
      } else if (block == Blocks.BUDDING_AMETHYST || block == Blocks.AMETHYST_CLUSTER || isBud(state)) {
         return AMETHYST;
      } else if (block == Blocks.MANGROVE_PROPAGULE) {
         return state.contains(PropaguleBlock.HANGING) && state.get(PropaguleBlock.HANGING) ? PROPAGULE : -1;
      } else if (block == Blocks.OPEN_EYEBLOSSOM || block == Blocks.CLOSED_EYEBLOSSOM) {
         return EYEBLOSSOM;
      } else if (block instanceof CropBlock) {
         return CROP;
      } else if (block instanceof LeavesBlock) {
         return LEAVES;
      } else {
         return !isGrass(state) && !state.isOf(Blocks.DIRT) ? -1 : SOIL;
      }
   }

   private static Boolean eyeblossomsOpen(ClientWorld level) {
      if (level.getRegistryKey() == World.OVERWORLD && !level.isRaining()) {
         int time = Math.floorMod((int)(level.getTimeOfDay() % DAY_TICKS), DAY_TICKS);
         boolean open = time >= EYEBLOSSOM_OPENS && time < EYEBLOSSOM_CLOSES;
         int since = open ? time - EYEBLOSSOM_OPENS : Math.floorMod(time - EYEBLOSSOM_CLOSES, DAY_TICKS);
         return since >= EYEBLOSSOM_SETTLE ? open : null;
      } else {
         return null;
      }
   }

   private static boolean owed(BlockReader blocks, int x, int y, int z, BlockState state, int kind, boolean donut) {
      if (kind == SOIL) {
         return soilOwed(blocks, x, y, z, state);
      } else {
         if (donut) {
            if (kind == KELP) {
               return blocks.state(x, y + 1, z).isOf(Blocks.WATER) && column(blocks, x, y, z, Blocks.KELP_PLANT, SHORT_COLUMN) < SHORT_COLUMN;
            }
            if (kind == AMETHYST) {
               return isBud(state);
            }
            if (kind == CAVE_VINES) {
               return false;
            }
         }
         return growthOwed(blocks, x, y, z, state);
      }
   }

   private static boolean growthOwed(BlockReader blocks, int x, int y, int z, BlockState state) {
      Block block = state.getBlock();
      if (block == Blocks.KELP) {
         return state.contains(Properties.AGE_25) && state.get(Properties.AGE_25) < KELP_MAX_AGE && blocks.state(x, y + 1, z).isAir();
      } else if (block == Blocks.CAVE_VINES || block == Blocks.WEEPING_VINES) {
         return state.contains(Properties.AGE_25) && state.get(Properties.AGE_25) < KELP_MAX_AGE && blocks.state(x, y - 1, z).isAir();
      } else if (block == Blocks.BAMBOO) {
         return state.contains(Properties.STAGE) && state.get(Properties.STAGE) == 0
            && blocks.state(x, y + 1, z).isAir()
            && bambooBelow(blocks, x, y, z) + 1 < BAMBOO_LIMIT
            && blocks.light(x, y + 1, z) >= GROWTH_LIGHT;
      } else if (block == Blocks.SUGAR_CANE) {
         return blocks.state(x, y + 1, z).isAir() && column(blocks, x, y, z, Blocks.SUGAR_CANE, SHORT_COLUMN) < SHORT_COLUMN;
      } else if (block == Blocks.CACTUS) {
         return blocks.state(x, y + 1, z).isAir()
            && (state.contains(Properties.AGE_15) && state.get(Properties.AGE_15) < 15 || column(blocks, x, y, z, Blocks.CACTUS, SHORT_COLUMN) < SHORT_COLUMN);
      } else if (block == Blocks.COCOA) {
         return state.contains(Properties.AGE_2) && state.get(Properties.AGE_2) < 2;
      } else if (block == Blocks.NETHER_WART) {
         return state.contains(Properties.AGE_3) && state.get(Properties.AGE_3) < 3;
      } else if (block == Blocks.SWEET_BERRY_BUSH) {
         return state.contains(Properties.AGE_3) && state.get(Properties.AGE_3) < 3 && blocks.light(x, y + 1, z) >= GROWTH_LIGHT;
      } else if (block == Blocks.PUMPKIN_STEM || block == Blocks.MELON_STEM) {
         return state.contains(Properties.AGE_7) && state.get(Properties.AGE_7) < 7 && blocks.light(x, y, z) >= GROWTH_LIGHT;
      } else if (block instanceof CropBlock crop) {
         return !crop.isMature(state) && blocks.light(x, y, z) >= GROWTH_LIGHT;
      } else if (block == Blocks.VINE) {
         return blocks.state(x, y - 1, z).isAir()
            && (state.get(Properties.NORTH)
               || state.get(Properties.EAST)
               || state.get(Properties.SOUTH)
               || state.get(Properties.WEST));
      } else if (block instanceof LeavesBlock) {
         return state.contains(Properties.DISTANCE_1_7)
            && state.contains(Properties.PERSISTENT)
            && state.get(Properties.DISTANCE_1_7) == 7
            && !state.get(Properties.PERSISTENT);
      } else {
         return amethystOwed(blocks, x, y, z, state);
      }
   }

   private static boolean amethystOwed(BlockReader blocks, int x, int y, int z, BlockState state) {
      if (state.isOf(Blocks.BUDDING_AMETHYST)) {
         for (Direction direction : DIRECTIONS) {
            BlockState near = blocks.state(x + direction.getOffsetX(), y + direction.getOffsetY(), z + direction.getOffsetZ());
            if (near.isAir()) {
               return true;
            }
            if (near.isOf(Blocks.WATER) && near.getFluidState().getLevel() == 8) {
               return true;
            }
         }
         return false;
      } else if (isBud(state) && state.contains(Properties.FACING)) {
         Direction facing = state.get(Properties.FACING);
         return blocks.state(x - facing.getOffsetX(), y - facing.getOffsetY(), z - facing.getOffsetZ()).isOf(Blocks.BUDDING_AMETHYST);
      } else {
         return false;
      }
   }

   private static int column(BlockReader blocks, int x, int y, int z, Block target, int limit) {
      int length = 1;
      while (length < limit && blocks.state(x, y - length, z).isOf(target)) {
         length++;
      }
      return length;
   }

   private static int bambooBelow(BlockReader blocks, int x, int y, int z) {
      int below = 0;
      while (below < BAMBOO_LIMIT && blocks.state(x, y - below - 1, z).isOf(Blocks.BAMBOO)) {
         below++;
      }
      return below;
   }

   private static boolean soilOwed(BlockReader blocks, int x, int y, int z, BlockState state) {
      BlockState upper = blocks.state(x, y + 1, z);
      if (isGrass(state)) {
         return smothers(upper);
      } else if (state.isOf(Blocks.DIRT) && !smothers(upper) && !upper.getFluidState().isIn(FluidTags.WATER)) {
         for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
               for (int ny = y - 1; ny <= y + 3; ny++) {
                  if ((dx != 0 || dz != 0 || ny != y)
                     && isGrass(blocks.state(x + dx, ny, z + dz))
                     && !smothers(blocks.state(x + dx, ny + 1, z + dz))
                     && blocks.light(x + dx, ny + 1, z + dz) >= GROWTH_LIGHT) {
                     return true;
                  }
               }
            }
         }
         return false;
      } else {
         return false;
      }
   }

   private static boolean smothers(BlockState upper) {
      if (upper.isOf(Blocks.SNOW) && upper.contains(SnowBlock.LAYERS) && upper.get(SnowBlock.LAYERS) == 1) {
         return false;
      } else {
         return upper.getFluidState().getLevel() == 8
            ? true
            : net.minecraft.world.chunk.light.ChunkLightProvider.getRealisticOpacity(Blocks.GRASS_BLOCK.getDefaultState(), upper, Direction.UP, upper.getOpacity()) >= 15;
      }
   }

   private static boolean surfaceOwed(ClientWorld level, BlockReader blocks, int x, int y, int z, int seaLevel, boolean donut, boolean[] counts) {
      boolean snow = counts[SNOW] && (!donut || !blocks.state(x, y - 1, z).isOf(Blocks.DEEPSLATE));
      return snow && snowOwed(level, blocks, x, y, z, seaLevel) || counts[ICE] && iceOwed(level, blocks, x, y, z, seaLevel);
   }

   private static boolean snowOwed(ClientWorld level, BlockReader blocks, int x, int y, int z, int seaLevel) {
      if (!level.isOutOfHeightLimit(y) && blocks.state(x, y, z).isAir()) {
         if (!holdsSnow(level, blocks.state(x, y - 1, z), new BlockPos(x, y - 1, z))) {
            return false;
         } else {
            BlockPos pos = new BlockPos(x, y, z);
            return level.getBiome(pos).value().getPrecipitation(pos, seaLevel) != Biome.Precipitation.NONE
               ? false
               : calmLight(level, blocks, x, y, z);
         }
      } else {
         return false;
      }
   }

   private static boolean holdsSnow(ClientWorld level, BlockState below, BlockPos pos) {
      if (below.isIn(BlockTags.SNOW_LAYER_CANNOT_SURVIVE_ON)) {
         return false;
      } else if (below.isIn(BlockTags.SNOW_LAYER_CAN_SURVIVE_ON)) {
         return true;
      } else {
         return below.isOf(Blocks.SNOW) && below.contains(SnowBlock.LAYERS) && below.get(SnowBlock.LAYERS) == 8
            ? true
            : Block.isFaceFullSquare(below.getCollisionShape(level, pos), Direction.UP);
      }
   }

   private static boolean iceOwed(ClientWorld level, BlockReader blocks, int x, int y, int z, int seaLevel) {
      int water = y - 1;
      if (level.isOutOfHeightLimit(water)) {
         return false;
      } else {
         BlockState state = blocks.state(x, water, z);
         if (state.getBlock() instanceof FluidBlock && state.getFluidState().getFluid() == Fluids.WATER) {
            if (!level.isChunkLoaded(x - 1 >> 4, z >> 4)
               || !level.isChunkLoaded(x + 1 >> 4, z >> 4)
               || !level.isChunkLoaded(x >> 4, z - 1 >> 4)
               || !level.isChunkLoaded(x >> 4, z + 1 >> 4)) {
               return false;
            } else if (isWater(blocks, x - 1, water, z)
               && isWater(blocks, x + 1, water, z)
               && isWater(blocks, x, water, z - 1)
               && isWater(blocks, x, water, z + 1)) {
               return false;
            } else {
               return level.getBiome(new BlockPos(x, y, z)).value().doesNotSnow(new BlockPos(x, water, z), seaLevel)
                  ? false
                  : calmLight(level, blocks, x, water, z);
            }
         } else {
            return false;
         }
      }
   }

   private static boolean isWater(BlockReader blocks, int x, int y, int z) {
      return blocks.state(x, y, z).getFluidState().isIn(FluidTags.WATER);
   }

   private static boolean calmLight(ClientWorld level, BlockReader blocks, int x, int y, int z) {
      int radius = 5;
      for (int cx = x - radius >> 4; cx <= x + radius >> 4; cx++) {
         for (int cz = z - radius >> 4; cz <= z + radius >> 4; cz++) {
            if (!level.isChunkLoaded(cx, cz)) {
               return false;
            }
         }
      }
      for (int dx = -radius; dx <= radius; dx++) {
         int restY = radius - Math.abs(dx);
         for (int dy = -restY; dy <= restY; dy++) {
            int restZ = restY - Math.abs(dy);
            for (int dz = -restZ; dz <= restZ; dz++) {
               int emission = blocks.state(x + dx, y + dy, z + dz).getLuminance();
               if (emission != 0 && emission - Math.abs(dx) - Math.abs(dy) - Math.abs(dz) >= 10) {
                  return false;
               }
            }
         }
      }
      return true;
   }

   private static boolean hasHole(ClientWorld level, ChunkPos pos) {
      BlockReader blocks = new BlockReader(level);
      int bottom = level.getBottomY();
      int top = bottom + level.getHeight();
      int minX = pos.getStartX();
      int minZ = pos.getStartZ();
      for (int x = minX; x < minX + 16; x++) {
         for (int z = minZ; z < minZ + 16; z++) {
            int single = 0;
            int alongX = 0;
            int alongZ = 0;
            for (int y = bottom; y < top; y++) {
               if (singleShaft(level, blocks, x, y, z)) {
                  single++;
               } else {
                  if (shaftEnds(level, blocks, x, y, z, single)) {
                     return true;
                  }
                  single = 0;
               }
               if (wideShaft(level, blocks, x, y, z, 1, 0)) {
                  alongX++;
               } else {
                  if (shaftEnds(level, blocks, x, y, z, alongX)) {
                     return true;
                  }
                  alongX = 0;
               }
               if (wideShaft(level, blocks, x, y, z, 0, 1)) {
                  alongZ++;
               } else {
                  if (shaftEnds(level, blocks, x, y, z, alongZ)) {
                     return true;
                  }
                  alongZ = 0;
               }
            }
         }
      }
      return false;
   }

   private static boolean singleShaft(ClientWorld level, BlockReader blocks, int x, int y, int z) {
      return open(level, blocks, x, y, z)
         && !open(level, blocks, x - 1, y, z)
         && !open(level, blocks, x + 1, y, z)
         && !open(level, blocks, x, y, z - 1)
         && !open(level, blocks, x, y, z + 1);
   }

   private static boolean wideShaft(ClientWorld level, BlockReader blocks, int x, int y, int z, int stepX, int stepZ) {
      for (int i = 0; i < 3; i++) {
         if (!open(level, blocks, x + stepX * i, y, z + stepZ * i)) {
            return false;
         }
      }
      if (!open(level, blocks, x - stepX, y, z - stepZ) && !open(level, blocks, x + stepX * 3, y, z + stepZ * 3)) {
         for (int ix = 0; ix < 3; ix++) {
            int wx = x + stepX * ix;
            int wz = z + stepZ * ix;
            if (open(level, blocks, wx - stepZ, y, wz - stepX) || open(level, blocks, wx + stepZ, y, wz + stepX)) {
               return false;
            }
         }
         return true;
      } else {
         return false;
      }
   }

   private static boolean shaftEnds(ClientWorld level, BlockReader blocks, int x, int y, int z, int run) {
      return run >= HOLE_DEPTH && open(level, blocks, x, y, z) && !open(level, blocks, x, y - run - 1, z);
   }

   private static boolean open(ClientWorld level, BlockReader blocks, int x, int y, int z) {
      return blocks.state(x, y, z).getCollisionShape(level, BlockPos.ORIGIN).isEmpty();
   }

   private static boolean isBud(BlockState state) {
      Block block = state.getBlock();
      return block == Blocks.SMALL_AMETHYST_BUD || block == Blocks.MEDIUM_AMETHYST_BUD || block == Blocks.LARGE_AMETHYST_BUD;
   }

   private static boolean isGrass(BlockState state) {
      return state.isOf(Blocks.GRASS_BLOCK) || state.isOf(Blocks.MYCELIUM);
   }

   private static boolean donutServer() {
      ClientPlayNetworkHandler connection = mc.getNetworkHandler();
      if (connection == null) {
         return false;
      } else {
         String brand = connection.getBrand();
         return brand != null && brand.contains("DonutFolia");
      }
   }

   @Override
   protected void onReset() {
      ClientWorld level = mc.world;
      if (level == null || mc.player == null) {
         return;
      }
      RegistryKey<World> dimension = level.getRegistryKey();
      if (dimension != this.worldKey) {
         this.resetState();
         this.worldKey = dimension;
      }
      this.checkSettingsChanged();
      if (this.dirty) {
         this.dirty = false;
         this.rescanLoadedChunks();
      }
      this.pruneDistant();
      if (++this.tickCounter >= REFRESH_TICKS) {
         this.tickCounter = 0;
         this.rebuildDisplaySets(level);
      }
   }

   private void checkSettingsChanged() {
      boolean dirtyNow = false;
      int sim = this.simDistance.getValue();
      if (sim != this.lastSimDistance) {
         this.lastSimDistance = sim;
         dirtyNow = true;
      }
      boolean holes = this.holeFilter.isEnabled();
      if (holes && !this.lastHoleFilter) {
         dirtyNow = true;
      }
      this.lastHoleFilter = holes;
      boolean custom = this.customEvidence.isEnabled();
      if (custom != this.lastCustomEvidence) {
         this.lastCustomEvidence = custom;
         this.refreshEvidence();
      } else {
         for (int i = 0; i < EVIDENCE_KINDS; i++) {
            boolean enabled = this.evidence[i].isEnabled();
            if (enabled != this.lastEvidence[i]) {
               this.lastEvidence[i] = enabled;
               dirtyNow = true;
            }
         }
      }
      if (dirtyNow) {
         this.dirty = true;
      }
   }

   private void pruneDistant() {
      int reach = mc.options.getViewDistance().getValue() + 2 * this.simDistance.getValue() + 2;
      int px = mc.player.getBlockX() >> 4;
      int pz = mc.player.getBlockZ() >> 4;
      synchronized (this.lock) {
         this.distant.clear();
         for (Long key : this.records.keySet()) {
            if (Math.abs(ChunkPos.getPackedX(key) - px) > reach || Math.abs(ChunkPos.getPackedZ(key) - pz) > reach) {
               this.distant.add(key);
            }
         }
         for (int i = 0; i < this.distant.size(); i++) {
            this.removeRecord(this.distant.get(i));
         }
      }
   }

   private void rebuildDisplaySets(ClientWorld level) {
      boolean holes = this.holeFilter.isEnabled();
      int threshold = this.sensitivity.getValue();
      int holeReach = this.holeDistance.getValue();
      int reach = 2 * this.simDistance.getValue() + 2;
      Set<Long> nextPrimary = new HashSet<>();
      synchronized (this.lock) {
         for (Long key : this.scanned) {
            int cx = ChunkPos.getPackedX(key);
            int cz = ChunkPos.getPackedZ(key);
            if (level.isChunkLoaded(cx, cz)
               && !this.clearCoverage.containsKey(key)
               && (!holes || !this.holeNearby(cx, cz, holeReach))
               && this.support.getOrDefault(key, 0) >= threshold
               && this.coveredSides(cx, cz, reach) >= ENCLOSED_SIDES) {
               nextPrimary.add(key);
            }
         }
      }
      this.primary = nextPrimary;
   }

   private boolean holeNearby(int cx, int cz, int distance) {
      for (int dx = -distance; dx <= distance; dx++) {
         for (int dz = -distance; dz <= distance; dz++) {
            ChunkRecord record = this.records.get(ChunkPos.toLong(cx + dx, cz + dz));
            if (record != null && record.hole()) {
               return true;
            }
         }
      }
      return false;
   }

   private int coveredSides(int cx, int cz, int reach) {
      int sides = 0;
      for (int[] side : SIDES) {
         if (this.stripCleared(cx, cz, side[0], side[1], reach)) {
            sides++;
         }
      }
      return sides;
   }

   private boolean stripCleared(int cx, int cz, int dx, int dz, int reach) {
      for (int depth = 1; depth <= reach; depth++) {
         for (int lateral = -reach; lateral <= reach; lateral++) {
            long key = ChunkPos.toLong(cx + dx * depth + dz * lateral, cz + dz * depth + dx * lateral);
            if (this.clearCoverage.containsKey(key)) {
               return true;
            }
         }
      }
      return false;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.world == null || mc.player == null) {
         return;
      }
      Set<Long> chunks = this.primary;
      if (chunks.isEmpty()) {
         return;
      }
      int color = this.chunkColor.getColor() & 0xFFFFFF;
      int fillColor = FILL_ALPHA << 24 | color;
      int edgeColor = 255 << 24 | color;
      float sr = (fillColor >> 16 & 0xFF) / 255.0F;
      float sg = (fillColor >> 8 & 0xFF) / 255.0F;
      float sb = (fillColor & 0xFF) / 255.0F;
      float sa = (fillColor >>> 24 & 0xFF) / 255.0F;
      float y1 = VertexBuilderUtils.getAmount(MARKER_Y);
      float y2 = VertexBuilderUtils.getAmount(MARKER_Y + 0.05);
      Matrix4f matrix = VertexBuilderUtils.getMatrix();
      for (long key : chunks) {
         int cx = ChunkPos.getPackedX(key);
         int cz = ChunkPos.getPackedZ(key);
         double x1 = (double)(cx << 4);
         double z1 = (double)(cz << 4);
         double x2 = x1 + 16.0;
         double z2 = z1 + 16.0;
         if (VertexBuilderUtils.canVector(x1 + 8.0, MARKER_Y, z1 + 8.0, 96.0F)) {
            continue;
         }
         float ax1 = VertexBuilderUtils.getAmountX(x1);
         float ax2 = VertexBuilderUtils.getAmountX(x2);
         float az1 = VertexBuilderUtils.getAmountForDouble(z1);
         float az2 = VertexBuilderUtils.getAmountForDouble(z2);
         VertexBuilderUtils.handle(matrix, ax1, y1, az1, ax2, y2, az2, sr, sg, sb, sa);
         VertexBuilderUtils.handle(matrix, ax1, y1, az1, ax2, y2, az2, edgeColor, 2.0F);
      }
      VertexBuilderUtils.updateDrawImmediate();
   }

   private record ChunkRecord(boolean clears, int radius, boolean hole, int weight) {
   }

   private record ScanResult(boolean clears, boolean hole, int weight) {
   }

   private static final class BlockReader {
      private final ClientWorld level;
      private final ChunkLightingView blockLight;
      private final ChunkLightingView skyLight;
      private WorldChunk chunk;

      private BlockReader(ClientWorld level) {
         this.level = level;
         this.blockLight = level.getLightingProvider().get(LightType.BLOCK);
         this.skyLight = level.getLightingProvider().get(LightType.SKY);
      }

      private BlockState state(int x, int y, int z) {
         if (this.level.isOutOfHeightLimit(y)) {
            return Blocks.VOID_AIR.getDefaultState();
         } else {
            WorldChunk at = this.chunkAt(x >> 4, z >> 4);
            if (at == null) {
               return Blocks.VOID_AIR.getDefaultState();
            } else {
               ChunkSection section = at.getSectionArray()[at.getSectionIndex(y)];
               return section == null ? Blocks.VOID_AIR.getDefaultState() : section.getBlockState(x & 15, y & 15, z & 15);
            }
         }
      }

      private boolean emptySection(int x, int y, int z) {
         WorldChunk at = this.chunkAt(x >> 4, z >> 4);
         if (at == null) {
            return true;
         } else {
            ChunkSection section = at.getSectionArray()[at.getSectionIndex(y)];
            return section == null || section.isEmpty();
         }
      }

      private WorldChunk chunkAt(int cx, int cz) {
         if (this.chunk != null && this.chunk.getPos().x == cx && this.chunk.getPos().z == cz) {
            return this.chunk;
         } else {
            WorldChunk loaded = this.level.isChunkLoaded(cx, cz) ? this.level.getChunk(cx, cz) : null;
            if (loaded != null) {
               this.chunk = loaded;
            }
            return loaded;
         }
      }

      private int light(int x, int y, int z) {
         int value = Math.max(this.rawLight(this.blockLight, x, y, z), this.rawLight(this.skyLight, x, y, z));
         if (value < 15 && this.level.isThundering()) {
            return this.openSky(x, y, z) ? 15 : value;
         } else {
            return value;
         }
      }

      private int rawLight(ChunkLightingView view, int x, int y, int z) {
         return view.getLightLevel(new BlockPos(x, y, z));
      }

      private boolean openSky(int x, int y, int z) {
         int top = this.level.getBottomY() + this.level.getHeight();
         for (int ny = y + 1; ny <= top; ny++) {
            if (this.emptySection(x, ny, z)) {
               ny |= 15;
            } else if (this.state(x, ny, z).getOpacity() > 0) {
               return false;
            }
         }
         return true;
      }
   }
}

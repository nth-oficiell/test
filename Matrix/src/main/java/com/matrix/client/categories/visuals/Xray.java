package com.matrix.client.categories.visuals;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.utils.IconsPngType;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

public class Xray extends Module {
   private static final int LOADED_MARGIN = 3;
   private static final int MAX_PER_CHUNK = 512;
   private static final int DISPLAY_REFRESH_TICKS = 20;
   private static final int DISPLAY_CAP = 1600;

   private final IntegerSetting radius;
   private final BooleanSetting diamond;
   private final BooleanSetting debris;
   private final BooleanSetting emerald;
   private final BooleanSetting gold;
   private final BooleanSetting iron;
   private final BooleanSetting redstone;
   private final BooleanSetting lapis;
   private final BooleanSetting copper;
   private final BooleanSetting quartz;
   private final BooleanSetting coal;
   private final Object lock = new Object();
   private final HashMap<Long, List<BlockSpot>> found = new HashMap<>();
   private final Set<Long> pending = ConcurrentHashMap.newKeySet();
   private volatile Set<Block> whitelist = Set.of();
   private volatile List<BlockSpot> display = List.of();
   private ExecutorService executor;
   private ResourceKey<Level> worldKey;
   private int tickCounter;
   private int lastRadius = -1;

   public Xray() {
      super("Xray", IconsPngType.VISUAL);
      this.radius = new IntegerSetting("Radius", "Chunks around you to scan for ores.", 4, 2, 8, 1);
      this.diamond = new BooleanSetting("Diamond", "Highlight diamond ore.", true);
      this.debris = new BooleanSetting("Ancient Debris", "Highlight ancient debris.", true);
      this.emerald = new BooleanSetting("Emerald", "Highlight emerald ore.", true);
      this.gold = new BooleanSetting("Gold", "Highlight gold ore.", true);
      this.iron = new BooleanSetting("Iron", "Highlight iron ore.", true);
      this.redstone = new BooleanSetting("Redstone", "Highlight redstone ore.", false);
      this.lapis = new BooleanSetting("Lapis", "Highlight lapis ore.", false);
      this.copper = new BooleanSetting("Copper", "Highlight copper ore.", false);
      this.quartz = new BooleanSetting("Quartz", "Highlight nether quartz ore.", false);
      this.coal = new BooleanSetting("Coal", "Highlight coal ore.", false);
      this.addSettings(
         new ConfigSetting[]{
            this.radius, this.diamond, this.debris, this.emerald, this.gold, this.iron, this.redstone, this.lapis, this.copper, this.quartz, this.coal
         }
      );
      ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
         if (this.isEnabled()) {
            this.scheduleScan(chunk.getPos().toLong());
         }
      });
   }

   @Override
   protected void onEnable() {
      this.resetState();
      this.executor = Executors.newSingleThreadExecutor(task -> {
         Thread thread = new Thread(task, "Matrix Xray Scanner");
         thread.setDaemon(true);
         return thread;
      });
      ClientLevel level = mc.level;
      this.worldKey = level == null ? null : level.dimension();
      this.lastRadius = -1;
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
         this.found.clear();
      }

      this.pending.clear();
      this.display = List.of();
      this.tickCounter = 0;
   }

   @Override
   protected void onReset() {
      ClientLevel level = mc.level;
      if (level == null || mc.player == null) {
         return;
      }

      if (level.dimension() != this.worldKey) {
         this.resetState();
         this.worldKey = level.dimension();
         this.rescanLoadedChunks();
         return;
      }

      if (this.radius.getValue() != this.lastRadius) {
         this.lastRadius = this.radius.getValue();
         this.rescanLoadedChunks();
      }

      this.pruneDistant(level);
      if (++this.tickCounter >= DISPLAY_REFRESH_TICKS) {
         this.tickCounter = 0;
         this.rebuildDisplay(level);
      }
   }

   private void rescanLoadedChunks() {
      ClientLevel level = mc.level;
      if (this.isEnabled() && mc.player != null && level != null) {
         synchronized (this.lock) {
            this.found.clear();
         }

         this.pending.clear();
         int range = this.radius.getValue();
         int px = mc.player.getBlockX() >> 4;
         int pz = mc.player.getBlockZ() >> 4;

         for (int x = px - range; x <= px + range; x++) {
            for (int z = pz - range; z <= pz + range; z++) {
               if (level.hasChunk(x, z)) {
                  this.scheduleScan(ChunkPos.asLong(x, z));
               }
            }
         }
      }
   }

   private void scheduleScan(long key) {
      ExecutorService worker = this.executor;
      if (worker != null && !worker.isShutdown() && this.pending.add(key)) {
         worker.submit(() -> this.runScan(key));
      }
   }

   private void runScan(long key) {
      try {
         ClientLevel level = mc.level;
         if (level == null || !this.isEnabled() || !level.hasChunk(ChunkPos.getX(key), ChunkPos.getZ(key))) {
            return;
         }

         LevelChunk chunk = level.getChunk(ChunkPos.getX(key), ChunkPos.getZ(key));
         Set<Block> allowed = this.whitelist;
         List<BlockSpot> spots = new ArrayList<>();
         int bottom = level.getMinY();
         LevelChunkSection[] sections = chunk.getSections();

         for (int sy = 0; sy < sections.length; sy++) {
            LevelChunkSection section = sections[sy];
            if (section != null && !section.hasOnlyAir()) {
               int baseY = bottom + (sy << 4);

               for (int y = 0; y < 16; y++) {
                  for (int z = 0; z < 16; z++) {
                     for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (allowed.contains(state.getBlock())) {
                           spots.add(new BlockSpot(new BlockPos((ChunkPos.getX(key) << 4) + x, baseY + y, (ChunkPos.getZ(key) << 4) + z), state.getBlock()));
                           if (spots.size() >= MAX_PER_CHUNK) {
                              this.commit(key, spots);
                              return;
                           }
                        }
                     }
                  }
               }
            }
         }

         this.commit(key, spots);
      } finally {
         this.pending.remove(key);
      }
   }

   private void commit(long key, List<BlockSpot> spots) {
      synchronized (this.lock) {
         if (spots.isEmpty()) {
            this.found.remove(key);
         } else {
            this.found.put(key, spots);
         }
      }
   }

   private void pruneDistant(ClientLevel level) {
      int px = mc.player.getBlockX() >> 4;
      int pz = mc.player.getBlockZ() >> 4;
      int range = this.radius.getValue() + 1;
      synchronized (this.lock) {
         this.found.keySet().removeIf(key -> {
            int dx = ChunkPos.getX(key) - px;
            int dz = ChunkPos.getZ(key) - pz;
            return Math.abs(dx) > range || Math.abs(dz) > range;
         });
      }
   }

   private void rebuildDisplay(ClientLevel level) {
      Set<Block> allowed = this.buildWhitelist();
      this.whitelist = allowed;
      List<BlockSpot> next = new ArrayList<>();
      Vec3 eye = mc.player.getEyePosition();
      double limit = (this.radius.getValue() << 4) + 24.0D;
      double limitSq = limit * limit;
      synchronized (this.lock) {
         for (List<BlockSpot> spots : this.found.values()) {
            for (BlockSpot spot : spots) {
               if (next.size() >= DISPLAY_CAP) {
                  break;
               }

               if (spot.pos().distToCenterSqr(eye) <= limitSq && allowed.contains(spot.block())) {
                  next.add(spot);
               }
            }
         }
      }

      this.display = next;
   }

   private Set<Block> buildWhitelist() {
      Set<Block> blocks = new HashSet<>();
      if (this.diamond.isEnabled()) {
         blocks.add(Blocks.DIAMOND_ORE);
         blocks.add(Blocks.DEEPSLATE_DIAMOND_ORE);
      }

      if (this.debris.isEnabled()) {
         blocks.add(Blocks.ANCIENT_DEBRIS);
      }

      if (this.emerald.isEnabled()) {
         blocks.add(Blocks.EMERALD_ORE);
         blocks.add(Blocks.DEEPSLATE_EMERALD_ORE);
      }

      if (this.gold.isEnabled()) {
         blocks.add(Blocks.GOLD_ORE);
         blocks.add(Blocks.DEEPSLATE_GOLD_ORE);
         blocks.add(Blocks.NETHER_GOLD_ORE);
      }

      if (this.iron.isEnabled()) {
         blocks.add(Blocks.IRON_ORE);
         blocks.add(Blocks.DEEPSLATE_IRON_ORE);
      }

      if (this.redstone.isEnabled()) {
         blocks.add(Blocks.REDSTONE_ORE);
         blocks.add(Blocks.DEEPSLATE_REDSTONE_ORE);
      }

      if (this.lapis.isEnabled()) {
         blocks.add(Blocks.LAPIS_ORE);
         blocks.add(Blocks.DEEPSLATE_LAPIS_ORE);
      }

      if (this.copper.isEnabled()) {
         blocks.add(Blocks.COPPER_ORE);
         blocks.add(Blocks.DEEPSLATE_COPPER_ORE);
      }

      if (this.quartz.isEnabled()) {
         blocks.add(Blocks.NETHER_QUARTZ_ORE);
      }

      if (this.coal.isEnabled()) {
         blocks.add(Blocks.COAL_ORE);
         blocks.add(Blocks.DEEPSLATE_COAL_ORE);
      }

      return blocks;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.level == null || mc.player == null) {
         return;
      }

      List<BlockSpot> spots = this.display;
      if (spots.isEmpty()) {
         return;
      }

      Matrix4f matrix = VertexBuilderUtils.getMatrix();

      for (BlockSpot spot : spots) {
         int color = oreColor(spot.block());
         int fill = 70 << 24 | color;
         int edge = 255 << 24 | color;
         float sr = (fill >> 16 & 0xFF) / 255.0F;
         float sg = (fill >> 8 & 0xFF) / 255.0F;
         float sb = (fill & 0xFF) / 255.0F;
         float sa = (fill >>> 24 & 0xFF) / 255.0F;
         double x1 = spot.pos().getX();
         double y1 = spot.pos().getY();
         double z1 = spot.pos().getZ();
         double x2 = x1 + 1.0D;
         double y2 = y1 + 1.0D;
         double z2 = z1 + 1.0D;
         if (VertexBuilderUtils.canVector(x1 + 0.5D, y1 + 0.5D, z1 + 0.5D, 96.0F)) {
            continue;
         }

         float ax1 = VertexBuilderUtils.getAmountX(x1);
         float ax2 = VertexBuilderUtils.getAmountX(x2);
         float ay1 = VertexBuilderUtils.getAmount(y1);
         float ay2 = VertexBuilderUtils.getAmount(y2);
         float az1 = VertexBuilderUtils.getAmountForDouble(z1);
         float az2 = VertexBuilderUtils.getAmountForDouble(z2);
         VertexBuilderUtils.handle(matrix, ax1, ay1, az1, ax2, ay2, az2, sr, sg, sb, sa);
         VertexBuilderUtils.handle(matrix, ax1, ay1, az1, ax2, ay2, az2, edge, 2.0F);
      }

      VertexBuilderUtils.updateDrawImmediate();
   }

   private static int oreColor(Block block) {
      if (block == Blocks.DIAMOND_ORE || block == Blocks.DEEPSLATE_DIAMOND_ORE) {
         return 4877273;
      } else if (block == Blocks.ANCIENT_DEBRIS) {
         return 8061408;
      } else if (block == Blocks.EMERALD_ORE || block == Blocks.DEEPSLATE_EMERALD_ORE) {
         return 1567440;
      } else if (block == Blocks.GOLD_ORE || block == Blocks.DEEPSLATE_GOLD_ORE || block == Blocks.NETHER_GOLD_ORE) {
         return 15773675;
      } else if (block == Blocks.IRON_ORE || block == Blocks.DEEPSLATE_IRON_ORE) {
         return 13295020;
      } else if (block == Blocks.REDSTONE_ORE || block == Blocks.DEEPSLATE_REDSTONE_ORE) {
         return 15858173;
      } else if (block == Blocks.LAPIS_ORE || block == Blocks.DEEPSLATE_LAPIS_ORE) {
         return 2178685;
      } else if (block == Blocks.COPPER_ORE || block == Blocks.DEEPSLATE_COPPER_ORE) {
         return 12610212;
      } else if (block == Blocks.NETHER_QUARTZ_ORE) {
         return 15526417;
      } else if (block == Blocks.COAL_ORE || block == Blocks.DEEPSLATE_COAL_ORE) {
         return 1118481;
      } else {
         return 16777215;
      }
   }

   private record BlockSpot(BlockPos pos, Block block) {
   }
}

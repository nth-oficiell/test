package com.matrix.client.categories.donutsmp;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ColorSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.utils.IconsPngType;
import it.unimi.dsi.fastutil.longs.Long2BooleanOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2FloatMap;
import it.unimi.dsi.fastutil.longs.Long2FloatOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2IntMap;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayFIFOQueue;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.objects.ObjectIterator;
import java.util.Iterator;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import org.joml.Matrix4f;

public class SusChunkESP extends Module {
   private static final long SCAN_BUDGET_NANOS = 2000000L;
   private static final int MIN_SCANNED_NEIGHBOURS = 3;
   private static final int FULL_RESCAN_TICKS = 1200;
   private static final int PRUNE_TICKS = 200;
   private static final int VISIBLE_MIN_TICKS = 5;
   private static final int PACKET_MIN_Y = -16;
   private static final int PACKET_MAX_Y = 30;
   private static final int AMETHYST = 0;
   private static final int KELP = 1;
   private static final int CAVE_VINES = 2;
   private static final int VINES = 3;
   private static final int BAMBOO = 4;
   private static final int COCOA = 5;
   private static final int BEE_NEST = 6;
   private static final int GROWTH_KINDS = 7;
   private static final int GROWN = 1;
   private static final int UNGROWN = -1;
   private static final int NO_SIGN = 0;
   private static final double MARKER_Y = 63.0D;
   private static final float EDGE_SHADE = 0.77F;
   private static final float LINE_WIDTH = 1.5F;
   private static final float GROW_SECONDS = 0.3F;
   private static final float SHRINK_SECONDS = 0.25F;

   private final IntegerSetting simDistance;
   private final IntegerSetting sensitivity;
   private final BooleanSetting kelp;
   private final BooleanSetting caveVines;
   private final BooleanSetting vines;
   private final BooleanSetting bamboo;
   private final BooleanSetting cocoa;
   private final BooleanSetting beeNests;
   private final ColorSetting chunkColor;
   private final BooleanSetting tracers;
   private final BooleanSetting[] growthSigns;
   private final Long2IntOpenHashMap[] heat = perKind();
   private final Long2IntOpenHashMap[] vetoes = perKind();
   private final Long2ObjectOpenHashMap<int[]> chunkGrown = new Long2ObjectOpenHashMap<>();
   private final Long2IntOpenHashMap chunkUngrown = new Long2IntOpenHashMap();
   private final Long2BooleanOpenHashMap chunkHasPacket = new Long2BooleanOpenHashMap();
   private final LongOpenHashSet scannedChunks = new LongOpenHashSet();
   private final LongArrayFIFOQueue queue = new LongArrayFIFOQueue();
   private final LongOpenHashSet queued = new LongOpenHashSet();
   private final Long2FloatOpenHashMap shown = new Long2FloatOpenHashMap();
   private Long2IntOpenHashMap visible = new Long2IntOpenHashMap();
   private boolean visibleDirty = true;
   private int visibleAge;
   private ClientLevel lastLevel;
   private int appliedRadius;
   private long lastNanos;
   private int ticks;

   public SusChunkESP() {
      super("Sus Chunk ESP", IconsPngType.DONUTSMP);
      this.simDistance = new IntegerSetting("Simulation Distance", "How many chunks in each direction the heat spreads over.", 5, 2, 16, 1);
      this.sensitivity = new IntegerSetting("Sensitivity", "Heat score a chunk needs before it gets a square.", 6, 1, 20, 1);
      this.kelp = this.growthSign("Kelp");
      this.caveVines = this.growthSign("Cave Vines");
      this.vines = this.growthSign("Vines");
      this.bamboo = this.growthSign("Bamboo");
      this.cocoa = this.growthSign("Cocoa");
      this.beeNests = this.growthSign("Bee Nests");
      this.growthSigns = new BooleanSetting[]{null, this.kelp, this.caveVines, this.vines, this.bamboo, this.cocoa, this.beeNests};
      this.chunkColor = new ColorSetting("Chunk Color", "Color of the chunk squares.", 1627325444);
      this.tracers = new BooleanSetting("Tracers", "Draw a line from you to every flagged area.", true);
      this.addSettings(
         new ConfigSetting[]{
            this.simDistance, this.sensitivity, this.kelp, this.caveVines, this.vines, this.bamboo, this.cocoa, this.beeNests, this.chunkColor, this.tracers
         }
      );
      ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> {
         if (this.isEnabled()) {
            this.enqueue(chunk.getPos().pack());
         }
      });
   }

   private BooleanSetting growthSign(String name) {
      return new BooleanSetting(name, "Count grown " + name.toLowerCase() + " as a sign of player activity.", true);
   }

   private static Long2IntOpenHashMap[] perKind() {
      Long2IntOpenHashMap[] maps = new Long2IntOpenHashMap[GROWTH_KINDS];

      for (int kind = 0; kind < GROWTH_KINDS; kind++) {
         maps[kind] = new Long2IntOpenHashMap();
      }

      return maps;
   }

   @Override
   protected void onEnable() {
      this.clearAll();
      this.lastLevel = mc.level;
      this.queueLoadedChunks();
   }

   @Override
   protected void onDisable() {
      this.clearAll();
      this.lastLevel = null;
   }

   private void clearAll() {
      for (int kind = 0; kind < GROWTH_KINDS; kind++) {
         this.heat[kind].clear();
         this.vetoes[kind].clear();
      }

      this.chunkGrown.clear();
      this.chunkUngrown.clear();
      this.chunkHasPacket.clear();
      this.scannedChunks.clear();
      this.queue.clear();
      this.queued.clear();
      this.shown.clear();
      this.visible = new Long2IntOpenHashMap();
      this.visibleDirty = true;
      this.appliedRadius = this.simDistance.getValue();
   }

   private void queueLoadedChunks() {
      if (mc.level != null && mc.player != null) {
         int radius = Minecraft.getInstance().options.renderDistance().get() + 1;
         ChunkPos center = mc.player.chunkPosition();

         for (int x = center.x() - radius; x <= center.x() + radius; x++) {
            for (int z = center.z() - radius; z <= center.z() + radius; z++) {
               if (isLoaded(mc.level, x, z)) {
                  this.enqueue(ChunkPos.pack(x, z));
               }
            }
         }
      }
   }

   private void enqueue(long key) {
      if (this.queued.add(key)) {
         this.queue.enqueue(key);
      }
   }

   @Override
   protected void onReset() {
      ClientLevel level = mc.level;
      if (level != this.lastLevel) {
         this.clearAll();
         this.lastLevel = level;
         this.queueLoadedChunks();
      }

      if (level != null) {
         this.ticks++;
         if (this.simDistance.getValue() != this.appliedRadius) {
            this.clearAll();
            this.queueLoadedChunks();
         }

         if (this.ticks % FULL_RESCAN_TICKS == 0) {
            this.queueLoadedChunks();
         }

         long started = System.nanoTime();
         long deadline = started + SCAN_BUDGET_NANOS;

         while (!this.queue.isEmpty() && System.nanoTime() < deadline) {
            long key = this.queue.dequeueLong();
            this.queued.remove(key);
            int cx = ChunkPos.getX(key);
            int cz = ChunkPos.getZ(key);
            if (!isLoaded(level, cx, cz)) {
               this.queued.remove(key);
            } else {
               this.updateChunk(key, level.getChunk(cx, cz));
               this.scannedChunks.add(key);
               this.visibleDirty = true;
            }
         }

         this.visibleAge++;
         if (this.visibleDirty && this.visibleAge >= VISIBLE_MIN_TICKS || this.visibleAge >= 20) {
            this.visible = this.computeVisible(level);
            this.visibleDirty = false;
            this.visibleAge = 0;
         }

         if (this.ticks % PRUNE_TICKS == 0) {
            this.pruneFar();
         }
      }
   }

   private void pruneFar() {
      if (mc.player != null) {
         int reach = Minecraft.getInstance().options.renderDistance().get() + 2 * this.simDistance.getValue() + 4;
         int px = mc.player.chunkPosition().x();
         int pz = mc.player.chunkPosition().z();
         LongOpenHashSet far = new LongOpenHashSet();
         it.unimi.dsi.fastutil.longs.LongIterator i = this.scannedChunks.iterator();

         while (i.hasNext()) {
            long key = i.nextLong();
            if (Math.max(Math.abs(ChunkPos.getX(key) - px), Math.abs(ChunkPos.getZ(key) - pz)) > reach) {
               far.add(key);
            }
         }

         if (!far.isEmpty()) {
            it.unimi.dsi.fastutil.longs.LongIterator iterator = far.iterator();

            while (iterator.hasNext()) {
               this.forget(iterator.nextLong());
            }

            this.visibleDirty = true;
         }
      }
   }

   private void forget(long key) {
      int r = this.simDistance.getValue();
      int cx = ChunkPos.getX(key);
      int cz = ChunkPos.getZ(key);
      int[] grown = this.chunkGrown.remove(key);
      this.withdraw(cx, cz, r, grown, this.chunkUngrown.remove(key));
      this.chunkHasPacket.remove(key);
      this.scannedChunks.remove(key);
      this.shown.remove(key);
   }

   private void updateChunk(long key, LevelChunk chunk) {
      int r = this.simDistance.getValue();
      int cx = ChunkPos.getX(key);
      int cz = ChunkPos.getZ(key);
      int[] previous = this.chunkGrown.remove(key);
      this.withdraw(cx, cz, r, previous, this.chunkUngrown.remove(key));
      this.chunkHasPacket.put(key, hasBlocksInRange(chunk, PACKET_MIN_Y, PACKET_MAX_Y));
      int[] grown = new int[GROWTH_KINDS];
      int ungrown = this.scoreChunk(chunk, grown);
      this.chunkGrown.put(key, grown);
      this.chunkUngrown.put(key, ungrown);
      this.spread(cx, cz, r, grown, ungrown);
   }

   private void spread(int cx, int cz, int r, int[] grown, int ungrown) {
      for (int kind = 0; kind < GROWTH_KINDS; kind++) {
         Long2IntOpenHashMap kindHeat = this.heat[kind];
         Long2IntOpenHashMap kindVetoes = this.vetoes[kind];
         int amount = grown[kind];
         if (amount > 0) {
            forArea(cx, cz, r, area -> kindHeat.addTo(area, amount));
         }

         if ((ungrown & 1 << kind) != 0) {
            forArea(cx, cz, r, area -> kindVetoes.addTo(area, 1));
         }
      }
   }

   private void withdraw(int cx, int cz, int r, int[] grown, int ungrown) {
      for (int kind = 0; kind < GROWTH_KINDS; kind++) {
         Long2IntOpenHashMap kindHeat = this.heat[kind];
         Long2IntOpenHashMap kindVetoes = this.vetoes[kind];
         int amount = grown == null ? 0 : grown[kind];
         if (amount > 0) {
            forArea(cx, cz, r, area -> subtract(kindHeat, area, amount));
         }

         if ((ungrown & 1 << kind) != 0) {
            forArea(cx, cz, r, area -> subtract(kindVetoes, area, 1));
         }
      }
   }

   private static void forArea(int cx, int cz, int r, java.util.function.LongConsumer action) {
      for (int dx = -r; dx <= r; dx++) {
         for (int dz = -r; dz <= r; dz++) {
            action.accept(ChunkPos.pack(cx + dx, cz + dz));
         }
      }
   }

   private static void subtract(Long2IntOpenHashMap map, long key, int amount) {
      int left = map.get(key) - amount;
      if (left > 0) {
         map.put(key, left);
      } else {
         map.remove(key);
      }
   }

   private int scoreChunk(LevelChunk chunk, int[] grown) {
      LevelChunkSection[] sections = chunk.getSections();
      int minSectionY = chunk.getMinSectionY();
      ChunkPos pos = chunk.getPos();
      int counted = this.countedKinds();
      int ungrown = 0;
      BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

      for (int i = 0; i < sections.length; i++) {
         LevelChunkSection section = sections[i];
         if (section != null && !section.hasOnlyAir() && section.maybeHas(state -> isCounted(state, counted))) {
            int baseY = minSectionY + i << 4;

            for (int x = 0; x < 16; x++) {
               for (int y = 0; y < 16; y++) {
                  for (int z = 0; z < 16; z++) {
                     BlockState state = section.getBlockState(x, y, z);
                     int kind = growthKind(state);
                     if (kind >= 0 && (counted & 1 << kind) != 0) {
                        cursor.set(pos.getMinBlockX() + x, baseY + y, pos.getMinBlockZ() + z);
                        int sign = readSign(mc.level, cursor.immutable(), state, kind);
                        if (sign == GROWN) {
                           grown[kind]++;
                        } else if (sign == UNGROWN) {
                           ungrown |= 1 << kind;
                        }
                     }
                  }
               }
            }
         }
      }

      return ungrown;
   }

   private int countedKinds() {
      int kinds = 1;

      for (int kind = 0; kind < GROWTH_KINDS; kind++) {
         if (this.growthSigns[kind] != null && this.growthSigns[kind].isEnabled()) {
            kinds |= 1 << kind;
         }
      }

      return kinds;
   }

   private static boolean isBud(BlockState state) {
      Block block = state.getBlock();
      return block == Blocks.SMALL_AMETHYST_BUD || block == Blocks.MEDIUM_AMETHYST_BUD || block == Blocks.LARGE_AMETHYST_BUD;
   }

   private static boolean isCounted(BlockState state, int counted) {
      int kind = growthKind(state);
      return kind >= 0 && (counted & 1 << kind) != 0;
   }

   private static int growthKind(BlockState state) {
      Block block = state.getBlock();
      if (block == Blocks.AMETHYST_CLUSTER || isBud(state)) {
         return AMETHYST;
      } else if (block == Blocks.KELP) {
         return KELP;
      } else if (block == Blocks.CAVE_VINES) {
         return CAVE_VINES;
      } else if (block == Blocks.VINE) {
         return VINES;
      } else if (block == Blocks.BAMBOO) {
         return BAMBOO;
      } else if (block == Blocks.COCOA) {
         return COCOA;
      } else {
         return block == Blocks.BEE_NEST ? BEE_NEST : -1;
      }
   }

   private static int readSign(ClientLevel level, BlockPos at, BlockState state, int kind) {
      return switch (kind) {
         case AMETHYST -> {
            if (state.is(Blocks.AMETHYST_CLUSTER)) {
               yield GROWN;
            } else if (!state.hasProperty(BlockStateProperties.FACING)) {
               yield NO_SIGN;
            } else {
               Direction facing = state.getValue(BlockStateProperties.FACING);
               yield level.getBlockState(at.relative(facing.getOpposite())).is(Blocks.BUDDING_AMETHYST) ? UNGROWN : GROWN;
            }
         }
         case KELP -> state.getValue(BlockStateProperties.AGE_25) != 25 && level.getBlockState(at.above()).is(Blocks.KELP_PLANT) ? UNGROWN : GROWN;
         case CAVE_VINES -> state.getValue(BlockStateProperties.AGE_25) != 25 && level.getBlockState(at.below()).isAir() ? UNGROWN : GROWN;
         case VINES -> {
            BlockState below = level.getBlockState(at.below());
            yield below.is(Blocks.VINE) ? NO_SIGN : (!below.isAir() ? GROWN : (hangsFromSide(state) ? UNGROWN : GROWN));
         }
         case BAMBOO -> bambooSign(level, at, state);
         case COCOA -> state.getValue(BlockStateProperties.AGE_2) == 2 ? GROWN : UNGROWN;
         case BEE_NEST -> state.getValue(BeehiveBlock.HONEY_LEVEL) == 5 ? GROWN : UNGROWN;
         default -> NO_SIGN;
      };
   }

   private static boolean hangsFromSide(BlockState vine) {
      return vine.getValue(BlockStateProperties.EAST)
         || vine.getValue(BlockStateProperties.WEST)
         || vine.getValue(BlockStateProperties.NORTH)
         || vine.getValue(BlockStateProperties.SOUTH);
   }

   private static int bambooSign(ClientLevel level, BlockPos at, BlockState state) {
      BlockState above = level.getBlockState(at.above());
      if (above.is(Blocks.BAMBOO)) {
         return NO_SIGN;
      } else if (state.getValue(BlockStateProperties.AGE_1) == 1) {
         return GROWN;
      } else if (above.isAir() && level.getRawBrightness(at, 0) >= 9) {
         int height = 1;

         while (height < 16 && level.getBlockState(at.below(height)).is(Blocks.BAMBOO)) {
            height++;
         }

         return height < 16 ? UNGROWN : NO_SIGN;
      } else {
         return NO_SIGN;
      }
   }

   private static boolean hasBlocksInRange(LevelChunk chunk, int minY, int maxY) {
      LevelChunkSection[] sections = chunk.getSections();
      int minSectionY = chunk.getMinSectionY();

      for (int i = 0; i < sections.length; i++) {
         LevelChunkSection section = sections[i];
         if (section != null && !section.hasOnlyAir()) {
            int baseY = minSectionY + i << 4;
            if (baseY + 15 >= minY && baseY <= maxY) {
               for (int y = 0; y < 16; y++) {
                  int worldY = baseY + y;
                  if (worldY >= minY && worldY <= maxY) {
                     for (int x = 0; x < 16; x++) {
                        for (int z = 0; z < 16; z++) {
                           if (!section.getBlockState(x, y, z).isAir()) {
                              return true;
                           }
                        }
                     }
                  }
               }
            }
         }
      }

      return false;
   }

   private Long2IntOpenHashMap computeVisible(ClientLevel level) {
      Long2IntOpenHashMap total = new Long2IntOpenHashMap();

      for (int kind = 0; kind < GROWTH_KINDS; kind++) {
         Long2IntOpenHashMap kindVetoes = this.vetoes[kind];
         ObjectIterator<Long2IntMap.Entry> reach = this.heat[kind].long2IntEntrySet().iterator();

         while (reach.hasNext()) {
            Long2IntMap.Entry entry = reach.next();
            if (!kindVetoes.containsKey(entry.getLongKey())) {
               total.addTo(entry.getLongKey(), entry.getIntValue());
            }
         }
      }

      Long2IntOpenHashMap eligible = new Long2IntOpenHashMap();
      ObjectIterator<Long2IntMap.Entry> entries = total.long2IntEntrySet().iterator();

      while (entries.hasNext()) {
         Long2IntMap.Entry entry = entries.next();
         long key = entry.getLongKey();
         int cx = ChunkPos.getX(key);
         int cz = ChunkPos.getZ(key);
         if (isLoaded(level, cx, cz) && this.scannedNeighbours(cx, cz) >= MIN_SCANNED_NEIGHBOURS) {
            eligible.put(key, entry.getIntValue());
         }
      }

      int withPacket = this.sensitivity.getValue();
      int reach = this.appliedRadius;
      Long2IntOpenHashMap kept = new Long2IntOpenHashMap();
      ObjectIterator<Long2IntMap.Entry> eligibleEntries = eligible.long2IntEntrySet().iterator();

      while (eligibleEntries.hasNext()) {
         Long2IntMap.Entry entry = eligibleEntries.next();
         long key = entry.getLongKey();
         int value = entry.getIntValue();
         boolean reached = value >= withPacket || !this.chunkHasPacket.getOrDefault(key, true) && this.amethystHeat(key) >= 1;
         if (reached && isPeak(eligible, key, value, reach)) {
            kept.put(key, value);
         }
      }

      return kept;
   }

   private int amethystHeat(long key) {
      return this.vetoes[AMETHYST].containsKey(key) ? 0 : this.heat[AMETHYST].get(key);
   }

   private static boolean isPeak(Long2IntOpenHashMap field, long key, int value, int reach) {
      int cx = ChunkPos.getX(key);
      int cz = ChunkPos.getZ(key);

      for (int dx = -reach; dx <= reach; dx++) {
         for (int dz = -reach; dz <= reach; dz++) {
            if ((dx != 0 || dz != 0) && field.get(ChunkPos.pack(cx + dx, cz + dz)) > value) {
               return false;
            }
         }
      }

      return true;
   }

   private int scannedNeighbours(int cx, int cz) {
      int count = 0;

      for (int dx = -1; dx <= 1; dx++) {
         for (int dz = -1; dz <= 1; dz++) {
            if ((dx != 0 || dz != 0) && this.scannedChunks.contains(ChunkPos.pack(cx + dx, cz + dz))) {
               count++;
            }
         }
      }

      return count;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.level == null || this.visible.isEmpty() && this.shown.isEmpty()) {
         return;
      }

      long now = System.nanoTime();
      float dt = this.lastNanos == 0L ? 0.0F : (float)(now - this.lastNanos) / 1.0E9F;
      this.lastNanos = now;
      if (dt > 0.5F) {
         this.shown.clear();
      }

      it.unimi.dsi.fastutil.longs.LongIterator keys = this.visible.keySet().iterator();

      while (keys.hasNext()) {
         this.shown.putIfAbsent(keys.nextLong(), 0.0F);
      }

      ObjectIterator<Long2FloatMap.Entry> shownEntries = this.shown.long2FloatEntrySet().iterator();

      while (shownEntries.hasNext()) {
         Long2FloatMap.Entry entry = shownEntries.next();
         if (this.visible.containsKey(entry.getLongKey())) {
            entry.setValue(Math.min(1.0F, entry.getFloatValue() + dt / GROW_SECONDS));
         } else {
            float left = entry.getFloatValue() - dt / SHRINK_SECONDS;
            if (left <= 0.0F) {
               shownEntries.remove();
            } else {
               entry.setValue(left);
            }
         }
      }

      if (this.shown.isEmpty()) {
         return;
      }

      int argb = this.chunkColor.getColor();
      int r = argb >> 16 & 0xFF;
      int g = argb >> 8 & 0xFF;
      int b = argb & 0xFF;
      int a = argb >>> 24 & 0xFF;
      int edgeAlpha = Math.min(255, a * 3 / 2);
      int edge = edgeAlpha << 24 | (int)(r * EDGE_SHADE) << 16 | (int)(g * EDGE_SHADE) << 8 | (int)(b * EDGE_SHADE);
      float fr = (argb >> 16 & 0xFF) / 255.0F;
      float fg = (argb >> 8 & 0xFF) / 255.0F;
      float fb = (argb & 0xFF) / 255.0F;
      float fa = a / 255.0F;
      Matrix4f matrix = VertexBuilderUtils.getMatrix();
      ObjectIterator<Long2FloatMap.Entry> drawEntries = this.shown.long2FloatEntrySet().iterator();

      while (drawEntries.hasNext()) {
         Long2FloatMap.Entry entry = drawEntries.next();
         float progress = entry.getFloatValue();
         if (!(progress <= 0.001F)) {
            float size = easeOut(progress);
            long key = entry.getLongKey();
            int cx = ChunkPos.getX(key);
            int cz = ChunkPos.getZ(key);
            double mx = (cx << 4) + 8.0D;
            double mz = (cz << 4) + 8.0D;
            double half = 8.0D * size;
            double x0 = mx - half;
            double z0 = mz - half;
            double x1 = mx + half;
            double z1 = mz + half;
            if (!VertexBuilderUtils.canVector(mx, MARKER_Y, mz, 128.0F)) {
               float ffr = fr * size;
               float ffg = fg * size;
               float ffb = fb * size;
               float ffa = fa * size;
               float ax0 = VertexBuilderUtils.getAmountX(x0);
               float ax1 = VertexBuilderUtils.getAmountX(x1);
               float ay = VertexBuilderUtils.getAmount(MARKER_Y);
               float ay2 = VertexBuilderUtils.getAmount(MARKER_Y + 0.05D);
               float az0 = VertexBuilderUtils.getAmountForDouble(z0);
               float az1 = VertexBuilderUtils.getAmountForDouble(z1);
               VertexBuilderUtils.handle(matrix, ax0, ay, az0, ax1, ay2, az1, ffr, ffg, ffb, ffa);
               float er = (edge >> 16 & 0xFF) / 255.0F * size;
               float eg = (edge >> 8 & 0xFF) / 255.0F * size;
               float eb = (edge & 0xFF) / 255.0F * size;
               int edgeArgb = (int)((edge >>> 24 & 0xFF) * size) << 24 | (int)(er * 255.0F) << 16 | (int)(eg * 255.0F) << 8 | (int)(eb * 255.0F);
               VertexBuilderUtils.handle(matrix, ax0, ay, az0, ax1, ay, az0, edgeArgb, edgeArgb, LINE_WIDTH);
               VertexBuilderUtils.handle(matrix, ax0, ay, az0, ax0, ay, az1, edgeArgb, edgeArgb, LINE_WIDTH);
               VertexBuilderUtils.handle(matrix, ax1, ay, az0, ax1, ay, az1, edgeArgb, edgeArgb, LINE_WIDTH);
               VertexBuilderUtils.handle(matrix, ax0, ay, az1, ax1, ay, az1, edgeArgb, edgeArgb, LINE_WIDTH);
            }
         }
      }

      if (this.tracers.isEnabled()) {
         net.minecraft.world.phys.Vec3 camPos = mc.gameRenderer.getMainCamera().position();
         int tracerColor = 0xFF000000 | r << 16 | g << 8 | b;
         ObjectIterator<Long2FloatMap.Entry> tracerEntries = this.shown.long2FloatEntrySet().iterator();

         while (tracerEntries.hasNext()) {
            Long2FloatMap.Entry entry = tracerEntries.next();
            if (!(entry.getFloatValue() <= 0.001F)) {
               long key = entry.getLongKey();
               double tx = (ChunkPos.getX(key) << 4) + 8.0D;
               double tz = (ChunkPos.getZ(key) << 4) + 8.0D;
               if (!VertexBuilderUtils.canVector(tx, MARKER_Y, tz, 128.0F)) {
                  VertexBuilderUtils.handle(
                     matrix,
                     0.0F,
                     0.0F,
                     0.0F,
                     VertexBuilderUtils.getAmountX(tx),
                     VertexBuilderUtils.getAmount(MARKER_Y),
                     VertexBuilderUtils.getAmountForDouble(tz),
                     tracerColor,
                     tracerColor,
                     LINE_WIDTH
                  );
               }
            }
         }
      }

      VertexBuilderUtils.updateDrawImmediate();
   }

   private static float easeOut(float t) {
      float inv = 1.0F - t;
      return 1.0F - inv * inv * inv;
   }

   private static boolean isLoaded(ClientLevel level, int chunkX, int chunkZ) {
      return level.getChunkSource().hasChunk(chunkX, chunkZ);
   }
}

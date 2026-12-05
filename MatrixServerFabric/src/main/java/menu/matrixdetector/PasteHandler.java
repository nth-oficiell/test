package menu.matrixdetector;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.zip.GZIPInputStream;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.command.CommandRegistryAccess;
import net.minecraft.command.argument.BlockArgumentParser;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.math.BlockPos;

/**
 * matrixclient:paste - the Matrix client's Auto Builder "Paste Schematic" button, applied
 * server-side, ported from the MatrixDetector Bukkit plugin.
 *
 * <p>The client gzips the selected schematic (a palette of block state strings plus absolute
 * positions, origin and dimension included), splits it into chunks of at most 30 000 bytes and
 * sends every chunk on matrixclient:paste. This handler reassembles the chunks, checks the hard
 * caps, then writes the blocks in batches of 4096 per tick so a big paste never freezes the
 * server, and restores chest/crafter contents with data merge block as the player.
 *
 * <p>Only operators (or the exempt owner) may paste, and only on a server that runs this mod:
 * a plain vanilla server has no way of writing a client schematic into its world. Every cap is in
 * the code, there is no config file.
 */
final class PasteHandler {
   private static final int MAX_CHUNKS = 32768;
   private static final int MAX_CHUNK_BYTES = 32700;
   private static final int MAX_PALETTE = 8192;
   private static final long MAX_RAW_BYTES = 192L * 1024L * 1024L;
   private static final long MAX_COMPRESSED_BYTES = 128L * 1024L * 1024L;
   private static final int MAX_BLOCKS = 1_000_000;
   private static final int BLOCKS_PER_TICK = 4096;
   private static final int MAX_DISTANCE = 96;

   private static final Map<UUID, Buffer> BUFFERS = new ConcurrentHashMap<>();
   private static final Map<UUID, Job> JOBS = new ConcurrentHashMap<>();
   private static final java.util.concurrent.ExecutorService DECODER = java.util.concurrent.Executors.newSingleThreadExecutor(runnable -> {
      Thread thread = new Thread(runnable, "Matrix-PasteDecoder");
      thread.setDaemon(true);
      return thread;
   });
   private static volatile CommandRegistryAccess registryAccess;

   private PasteHandler() {
   }

   static void setRegistryAccess(CommandRegistryAccess access) {
      registryAccess = access;
   }

   static void register() {
      ServerTickEvents.END_SERVER_TICK.register(PasteHandler::tick);
   }

   /** Runs on the server thread for every message of the paste channel. */
   static void receive(ServerPlayerEntity player, byte[] message) {
      if (player == null || message == null || message.length == 0) {
         return;
      }

      try {
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(message));
         int kind = in.readUnsignedByte();
         if (kind == 0) {
            replyStatus(player);
            return;
         }

         if (kind != 1) {
            notify(player, "\u00a7cPayload de paste invalide.");
            return;
         }

         // Same as the plugin: every chunk is checked, not just the status request, so a
         // client that skips the status cannot paste and cannot make the server allocate.
         if (!canPaste(player)) {
            BUFFERS.remove(player.getUuid());
            notify(player, "\u00a7cLe paste serveur est reserve aux operateurs (op) du serveur.");
            return;
         }

         int chunks = readVarInt(in);
         int index = readVarInt(in);
         int length = readVarInt(in);
         if (chunks <= 0 || chunks > MAX_CHUNKS || index < 0 || index >= chunks || length <= 0 || length > MAX_CHUNK_BYTES) {
            notify(player, "\u00a7cPayload de paste invalide.");
            return;
         }

         byte[] data = new byte[length];
         in.readFully(data);

         UUID uuid = player.getUuid();
         Buffer buffer = BUFFERS.computeIfAbsent(uuid, key -> new Buffer());
         if (!buffer.add(chunks, index, data)) {
            return;
         }

         if (buffer.bytes() > MAX_COMPRESSED_BYTES) {
            BUFFERS.remove(uuid);
            notify(player, "\u00a7cSchematic trop lourde pour le serveur (max " + MAX_COMPRESSED_BYTES / 1024L / 1024L + " Mo compresses).");
            return;
         }

         if (!buffer.complete()) {
            return;
         }

         BUFFERS.remove(uuid);
         byte[] compressed = buffer.join();
         if (compressed == null) {
            notify(player, "\u00a7cPayload de paste incomplet.");
            return;
         }

         CommandRegistryAccess access = registryAccess;
         if (access == null) {
            notify(player, "\u00a7cLe serveur n'est pas encore pret, relance le paste dans un instant.");
            return;
         }

         // A 1 000 000-block paste (gzip + every cell) must not be decoded inside the
         // network call: that would freeze the server before the first block is written.
         final net.minecraft.registry.RegistryKey<net.minecraft.world.World> worldKey = ((ServerWorld)player.getEntityWorld())
            .getRegistryKey();
         final double playerX = player.getX();
         final double playerY = player.getY();
         final double playerZ = player.getZ();
         final String playerName = player.getName().getString();
         final UUID playerId = player.getUuid();
         DECODER.execute(() -> decodeAndStart(playerId, playerName, worldKey, playerX, playerY, playerZ, access, compressed));
      } catch (EOFException e) {
         notify(player, "\u00a7cPayload de paste tronque.");
      } catch (IOException | RuntimeException e) {
         MatrixDetectorFabric.LOGGER.warn("Paste payload from {} refused: {}", player.getName().getString(), e.toString());
         notify(player, "\u00a7cPayload de paste invalide.");
      }
   }

   /** Drops everything a leaving player had in flight, so nothing pastes after a relog. */
   static void onDisconnect(UUID uuid) {
      BUFFERS.remove(uuid);
      Job job = JOBS.remove(uuid);
      if (job != null) {
         job.cancelled = true;
         MatrixDetectorFabric.LOGGER.info("Paste cancelled for {} (disconnect)", uuid);
      }
   }

   private static void replyStatus(ServerPlayerEntity player) {
      String reason = "";
      boolean allowed = true;
      if (registryAccess == null) {
         allowed = false;
         reason = "Serveur pas encore pret (redemarre)";
      } else if (!canPaste(player)) {
         allowed = false;
         reason = "Reserve aux operateurs (op) du serveur";
      }

      try {
         ServerPlayNetworking.send(player, new MatrixDetectorFabric.PasteStatus(allowed, reason));
      } catch (Throwable e) {
         MatrixDetectorFabric.LOGGER.warn("Paste status to {} failed: {}", player.getName().getString(), e.toString());
      }
   }

   private static boolean canPaste(ServerPlayerEntity player) {
      net.minecraft.server.MinecraftServer running = MatrixDetectorFabric.server();
      if (player == null || running == null) {
         return false;
      }

      if (MatrixDetectorFabric.isExempt(player.getName().getString())) {
         return true;
      }

      // Same rule as the plugin: paste.require-op, and the exempt owner is always allowed.
      return running.getPlayerManager().isOperator(new net.minecraft.server.PlayerConfigEntry(player.getGameProfile()));
   }

   /** Posts a message to the player on the server thread (the decoder thread calls this). */
   private static void notify(UUID uuid, String text) {
      MinecraftServer running = MatrixDetectorFabric.server();
      if (running != null) {
         running.execute(() -> notify(running.getPlayerManager().getPlayer(uuid), text));
      }
   }

   private static void notify(ServerPlayerEntity player, String text) {
      if (player != null && player.isAlive()) {
         player.sendMessage(Text.literal("\u00a78[\u00a7dMatrix\u00a78] " + text), false);
      }
   }

   /** Runs on the decoder thread; everything it tells the player is posted to the server. */
   private static void decodeAndStart(
      UUID playerId,
      String playerName,
      net.minecraft.registry.RegistryKey<net.minecraft.world.World> worldKey,
      double playerX,
      double playerY,
      double playerZ,
      CommandRegistryAccess access,
      byte[] compressed
   ) {
      try {
         byte[] raw = gunzip(compressed);
         DataInputStream in = new DataInputStream(new ByteArrayInputStream(raw));
         int originX = in.readInt();
         int originY = in.readInt();
         int originZ = in.readInt();
         int dimensionLength = readVarInt(in);
         if (dimensionLength < 0 || dimensionLength > 256) {
            throw new IOException("bad dimension length");
         }

         byte[] dimensionBytes = new byte[dimensionLength];
         in.readFully(dimensionBytes);
         String dimension = new String(dimensionBytes, StandardCharsets.UTF_8);

         if (!worldKey.getValue().toString().equals(dimension)) {
            notify(playerId, "\u00a7cChange de dimension d'abord: le schema a ete prepare dans \u00a7f" + dimension + "\u00a77.");
            return;
         }

         double dx = originX + 0.5D - playerX;
         double dy = originY + 0.5D - playerY;
         double dz = originZ + 0.5D - playerZ;
         if (dx * dx + dy * dy + dz * dz > (double)MAX_DISTANCE * MAX_DISTANCE) {
            notify(playerId, "\u00a7cTrop loin: colle a moins de " + MAX_DISTANCE + " blocs de ta position.");
            return;
         }

         int paletteSize = readVarInt(in);
         if (paletteSize <= 0 || paletteSize > MAX_PALETTE) {
            throw new IOException("bad palette size " + paletteSize);
         }

         String[] names = new String[paletteSize];
         for (int i = 0; i < paletteSize; i++) {
            int length = readVarInt(in);
            if (length < 0 || length > 1024) {
               throw new IOException("bad palette entry");
            }

            byte[] bytes = new byte[length];
            in.readFully(bytes);
            names[i] = new String(bytes, StandardCharsets.UTF_8);
         }

         int count = readVarInt(in);
         if (count <= 0 || count > MAX_BLOCKS) {
            notify(playerId, "\u00a7cSchematic trop grosse: \u00a7f" + count + " \u00a7cblocs (max \u00a7f" + MAX_BLOCKS + "\u00a7c).");
            return;
         }

         BlockState[] states = new BlockState[paletteSize];
         for (int i = 0; i < paletteSize; i++) {
            states[i] = parseState(access, names[i]);
         }

         int[] xs = new int[count];
         int[] ys = new int[count];
         int[] zs = new int[count];
         int[] paletteIndex = new int[count];
         for (int i = 0; i < count; i++) {
            xs[i] = in.readInt();
            ys[i] = in.readInt();
            zs[i] = in.readInt();
            paletteIndex[i] = readVarInt(in);
            if (paletteIndex[i] < 0 || paletteIndex[i] >= paletteSize) {
               throw new IOException("bad palette index");
            }
         }

         int entityCount = readVarInt(in);
         if (entityCount < 0 || entityCount > count) {
            throw new IOException("bad block entity count " + entityCount);
         }

         int[] entityX = new int[entityCount];
         int[] entityY = new int[entityCount];
         int[] entityZ = new int[entityCount];
         String[] entitySnbt = new String[entityCount];
         for (int i = 0; i < entityCount; i++) {
            entityX[i] = in.readInt();
            entityY[i] = in.readInt();
            entityZ[i] = in.readInt();
            int length = readVarInt(in);
            if (length < 0 || length > 32767) {
               throw new IOException("bad block entity data");
            }

            byte[] bytes = new byte[length];
            in.readFully(bytes);
            entitySnbt[i] = new String(bytes, StandardCharsets.UTF_8);
         }

         Job job = new Job(playerId, worldKey, xs, ys, zs, paletteIndex, states, count, entityX, entityY, entityZ, entitySnbt, entityCount);
         MinecraftServer running = MatrixDetectorFabric.server();
         if (running == null) {
            return;
         }

         running.execute(() -> {
            Job previous = JOBS.put(playerId, job);
            if (previous != null) {
               previous.cancelled = true;
               finish(previous, running.getPlayerManager().getPlayer(playerId));
            }

            notify(playerId, "\u00a77Paste de \u00a7f" + count + " \u00a77bloc(s) en cours...");
         });
      } catch (Throwable e) {
         MatrixDetectorFabric.LOGGER.warn("Paste decode failed for {}: {}", playerName, e.toString());
         notify(playerId, "\u00a7cSchematic illisible.");
      }
   }

   private static BlockState parseState(CommandRegistryAccess access, String name) {
      try {
         return BlockArgumentParser.block(access.getOrThrow(RegistryKeys.BLOCK), name, true).blockState();
      } catch (Throwable e) {
         return null;
      }
   }

   /** Writes 4096 blocks per tick, then restores the block entities and finishes. */
   private static void tick(net.minecraft.server.MinecraftServer server) {
      if (JOBS.isEmpty()) {
         return;
      }

      // finish() removes from JOBS: iterate a snapshot so the loop cannot skip or throw.
      for (Job job : JOBS.values().toArray(new Job[0])) {
         ServerPlayerEntity player = server.getPlayerManager().getPlayer(job.playerId);
         if (job.cancelled || player == null || !player.isAlive()) {
            finish(job, player);
            continue;
         }

         ServerWorld world = (ServerWorld)player.getEntityWorld();
         if (!job.worldKey.equals(world.getRegistryKey())) {
            notify(player, "\u00a7cChange de dimension pendant le paste, paste annule.");
            finish(job, player);
            continue;
         }

         if (job.position < job.count) {
            int end = Math.min(job.count, job.position + BLOCKS_PER_TICK);
            for (; job.position < end; job.position++) {
               int index = job.paletteIndex[job.position];
               BlockState state = index < 0 || index >= job.states.length ? null : job.states[index];
               int y = job.ys[job.position];
               if (state == null || world.isOutOfHeightLimit(y)) {
                  job.skipped++;
                  continue;
               }

               try {
                  job.mutable.set(job.xs[job.position], y, job.zs[job.position]);
                  world.setBlockState(job.mutable, state, Block.NOTIFY_LISTENERS);
                  job.placed++;
               } catch (Throwable e) {
                  job.skipped++;
               }
            }

            continue;
         }

         applyBlockEntities(job, player, server);
         if (job.entityPosition >= job.entityCount) {
            finish(job, player);
         }
      }
   }

   /**
    * Restores chest/crafter contents with data merge block, batched per tick and as the
    * player, exactly like the plugin: /data needs op level 2, so the blocks paste for the
    * owner but the containers only for an op (never a server-level write on a name's behalf).
    */
   private static void applyBlockEntities(Job job, ServerPlayerEntity player, net.minecraft.server.MinecraftServer server) {
      if (job.entityCount == 0) {
         return;
      }

      net.minecraft.server.command.ServerCommandSource source = player.getCommandSource().withSilent();
      int end = Math.min(job.entityCount, job.entityPosition + BLOCKS_PER_TICK);
      for (; job.entityPosition < end; job.entityPosition++) {
         int i = job.entityPosition;
         String snbt = job.entitySnbt[i];
         if (snbt == null || snbt.isEmpty()) {
            continue;
         }

         String command = "data merge block " + job.entityX[i] + " " + job.entityY[i] + " " + job.entityZ[i] + " " + snbt;
         if (command.length() > 30000) {
            job.skippedEntities++;
            continue;
         }

         try {
            server.getCommandManager().getDispatcher().execute(command, source);
            job.appliedEntities++;
         } catch (Throwable e) {
            job.skippedEntities++;
         }
      }
   }

   private static void finish(Job job, ServerPlayerEntity player) {
      synchronized (job) {
         if (job.finished) {
            return;
         }

         job.finished = true;
      }

      JOBS.remove(job.playerId, job);
      double seconds = (System.currentTimeMillis() - job.started) / 1000.0D;
      if (player != null && player.isAlive() && job.cancelled) {
         notify(player, "\u00a7cPaste annule\u00a77: \u00a7f" + job.placed + " \u00a77bloc(s) ecrits");
      } else if (player != null && player.isAlive()) {
         String text = "\u00a7aPaste termine\u00a77: \u00a7f"
            + job.placed
            + " \u00a77bloc(s)"
            + (job.appliedEntities > 0 ? "\u00a77, \u00a7f" + job.appliedEntities + " \u00a77conteneur(s)" : "")
            + (job.skipped + job.skippedEntities > 0 ? " \u00a78(\u00a7e" + (job.skipped + job.skippedEntities) + " ignore(s)\u00a78)" : "")
            + String.format(java.util.Locale.ROOT, " \u00a78(\u00a77%.1fs\u00a78)", seconds);
         notify(player, text);
      }

      MatrixDetectorFabric.LOGGER.info(
         "Paste {}: {} placed, {} skipped, {} container(s) applied, {} container(s) skipped{}",
         player == null ? "?" : player.getName().getString(),
         job.placed,
         job.skipped,
         job.appliedEntities,
         job.skippedEntities,
         job.cancelled ? " (cancelled)" : ""
      );
   }

   private static byte[] gunzip(byte[] compressed) throws IOException {
      try (GZIPInputStream in = new GZIPInputStream(new ByteArrayInputStream(compressed))) {
         ByteArrayOutputStream out = new ByteArrayOutputStream(Math.max(1024, compressed.length * 2));
         byte[] buffer = new byte[8192];
         int read;
         while ((read = in.read(buffer)) > 0) {
            out.write(buffer, 0, read);
            if (out.size() > MAX_RAW_BYTES) {
               throw new IOException("schematic too large to decode");
            }
         }

         return out.toByteArray();
      }
   }

   private static int readVarInt(DataInputStream in) throws IOException {
      int value = 0;
      int position = 0;
      while (position < 32) {
         int current = in.readByte();
         value |= (current & 0x7F) << position;
         if ((current & 0x80) == 0) {
            return value;
         }

         position += 7;
      }

      throw new IOException("varint too big");
   }

   /** Chunks received for one player; all access is synchronized on the buffer. */
   private static final class Buffer {
      private int chunks;
      private byte[][] parts = new byte[0][];
      private int received;
      private long bytes;

      synchronized boolean add(int chunks, int index, byte[] data) {
         // A new paste starts at index 0: without the reset an aborted paste leaves parts
         // behind and the next one is silently mixed with it or rejected with no message.
         if (this.chunks != chunks || this.parts.length != chunks || index == 0 && this.parts[0] != null) {
            this.chunks = chunks;
            this.parts = new byte[chunks][];
            this.received = 0;
            this.bytes = 0L;
         }

         if (this.parts[index] != null) {
            return false;
         }

         this.parts[index] = data;
         this.received++;
         this.bytes += data.length;
         return true;
      }

      synchronized long bytes() {
         return this.bytes;
      }

      synchronized boolean complete() {
         return this.received == this.chunks;
      }

      synchronized byte[] join() {
         if (this.received != this.chunks) {
            return null;
         }

         ByteArrayOutputStream out = new ByteArrayOutputStream((int)Math.min(Integer.MAX_VALUE, Math.max(1024L, this.bytes)));
         for (byte[] part : this.parts) {
            if (part == null) {
               return null;
            }

            out.write(part, 0, part.length);
         }

         return out.toByteArray();
      }
   }

   private static final class Job {
      final UUID playerId;
      final net.minecraft.registry.RegistryKey<net.minecraft.world.World> worldKey;
      final BlockPos.Mutable mutable = new BlockPos.Mutable();
      final int[] xs;
      final int[] ys;
      final int[] zs;
      final int[] paletteIndex;
      final BlockState[] states;
      final int count;
      final int[] entityX;
      final int[] entityY;
      final int[] entityZ;
      final String[] entitySnbt;
      final int entityCount;
      final long started = System.currentTimeMillis();
      int position;
      int placed;
      int skipped;
      int entityPosition;
      int appliedEntities;
      int skippedEntities;
      volatile boolean cancelled;
      boolean finished;

      Job(
         UUID playerId,
         net.minecraft.registry.RegistryKey<net.minecraft.world.World> worldKey,
         int[] xs,
         int[] ys,
         int[] zs,
         int[] paletteIndex,
         BlockState[] states,
         int count,
         int[] entityX,
         int[] entityY,
         int[] entityZ,
         String[] entitySnbt,
         int entityCount
      ) {
         this.playerId = playerId;
         this.worldKey = worldKey;
         this.xs = xs;
         this.ys = ys;
         this.zs = zs;
         this.paletteIndex = paletteIndex;
         this.states = states;
         this.count = count;
         this.entityX = entityX;
         this.entityY = entityY;
         this.entityZ = entityZ;
         this.entitySnbt = entitySnbt;
         this.entityCount = entityCount;
      }
   }
}

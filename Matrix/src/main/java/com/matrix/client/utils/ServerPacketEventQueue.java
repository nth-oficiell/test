package com.matrix.client.utils;

import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.protocol.BundlePacket;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundAnimatePacket;
import net.minecraft.network.protocol.game.ClientboundBlockDestructionPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetTimePacket;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.ConnectionTimeUtils;

public final class ServerPacketEventQueue {
   private static final byte TOTEM_STATUS_BYTE = 35;
   public static final String UNKNOWN_DAMAGE_TYPE = "?";
   private final AtomicInteger queuedEventCount;
   private final ConcurrentLinkedQueue<Object> pendingEvents = new ConcurrentLinkedQueue<>();

   private void enqueueEvent(Object obj) {
      if (this.queuedEventCount.incrementAndGet() > 2048) {
         this.queuedEventCount.decrementAndGet();
      } else {
         this.pendingEvents.add(obj);
      }
   }

   public void clearPendingEvents() {
      while (this.pendingEvents.poll() != null) {
         this.queuedEventCount.decrementAndGet();
      }
   }

   static boolean isRelevantBlockState(BlockState blockState) {
      return blockState == null
         ? false
         : blockState.isAir()
            || blockState.is(Blocks.RESPAWN_ANCHOR)
            || blockState.is(Blocks.GLOWSTONE)
            || blockState.is(Blocks.OBSIDIAN)
            || blockState.is(Blocks.CRYING_OBSIDIAN);
   }

   public ServerPacketEventQueue() {
      this.queuedEventCount = new AtomicInteger();
   }

   private void queueEventFromPacket(Packet<?> packet) {
      if (packet != null) {
         if (packet instanceof ClientboundEntityEventPacket entityStatusS2CPacket) {
            if (entityStatusS2CPacket.getEventId() == 35) {
               this.enqueueEvent(entityStatusS2CPacket);
            }
         } else if (packet instanceof ClientboundDamageEventPacket entityDamageS2CPacket) {
            this.enqueueEvent(
               new ServerPacketEventQueue.EntityDamage(
                  entityDamageS2CPacket.entityId(), entityDamageS2CPacket.sourceCauseId(), entityDamageS2CPacket.sourceDirectId(), entityDamageS2CPacket.sourcePosition().orElse(null), getDamageTypeName(entityDamageS2CPacket.sourceType())
               )
            );
         } else if (packet instanceof ClientboundAddEntityPacket entitySpawnS2CPacket) {
            EntityType entityType = entitySpawnS2CPacket.getType();
            if (entityType == EntityType.END_CRYSTAL || entityType == EntityType.ENDER_PEARL) {
               this.enqueueEvent(new ServerPacketEventQueue.Spawn(entitySpawnS2CPacket.getId(), entityType, entitySpawnS2CPacket.getX(), entitySpawnS2CPacket.getY(), entitySpawnS2CPacket.getZ(), entitySpawnS2CPacket.getData()));
            }
         } else if (packet instanceof ClientboundRemoveEntitiesPacket entitiesDestroyS2CPacket) {
            this.enqueueEvent(new ServerPacketEventQueue.Destroy(entitiesDestroyS2CPacket.getEntityIds().toIntArray()));
         } else if (packet instanceof ClientboundExplodePacket explosionS2CPacket) {
            this.enqueueEvent(new ServerPacketEventQueue.Boom(explosionS2CPacket.center(), explosionS2CPacket.radius()));
         } else if (packet instanceof ClientboundAnimatePacket entityAnimationS2CPacket) {
            if (entityAnimationS2CPacket.getAction() == 0) {
               this.enqueueEvent(new ServerPacketEventQueue.Swing(entityAnimationS2CPacket.getId()));
            }
         } else if (packet instanceof ClientboundSetTimePacket) {
            this.enqueueEvent(new ServerPacketEventQueue.TimeUpdate(ConnectionTimeUtils.getTimeTimeMillis()));
         } else if (packet instanceof ClientboundBlockUpdatePacket blockUpdateS2CPacket) {
            this.queueBlockChange(blockUpdateS2CPacket.getPos(), blockUpdateS2CPacket.getBlockState());
         } else if (packet instanceof ClientboundSectionBlocksUpdatePacket chunkDeltaUpdateS2CPacket) {
            chunkDeltaUpdateS2CPacket.runUpdates(this::queueBlockChange);
         } else if (packet instanceof ClientboundBlockDestructionPacket blockBreakingProgressS2CPack && blockBreakingProgressS2CPack.getPos() != null) {
            this.enqueueEvent(new ServerPacketEventQueue.Dig(blockBreakingProgressS2CPack.getId(), blockBreakingProgressS2CPack.getPos().immutable(), blockBreakingProgressS2CPack.getProgress()));
         }
      }
   }

   public int drainEvents(Level world, Consumer<ServerPacketEventQueue.Event> consumer, int atomicConcurrentLimit) {
      if (consumer == null) {
         return 0;
      } else {
         int atomicConcurrent = 0;

         while (atomicConcurrent < atomicConcurrentLimit) {
            Object concurrentlinkedqueue = this.pendingEvents.poll();
            if (concurrentlinkedqueue == null) {
               break;
            }

            this.queuedEventCount.decrementAndGet();
            ServerPacketEventQueue.Event entity = toEvent(world, concurrentlinkedqueue);
            if (entity != null) {
               consumer.accept(entity);
               atomicConcurrent++;
            }
         }

         return atomicConcurrent;
      }
   }

   static String getDamageTypeName(Holder<DamageType> registryEntry) {
      return registryEntry == null ? "?" : registryEntry.unwrapKey().map(registryKey -> registryKey.identifier().getPath()).orElse("?");
   }

   public static boolean isOutsideZeroToNine(int cpacketEntityLimit) {
      return cpacketEntityLimit < 0 || cpacketEntityLimit > 9;
   }

   public void onPacketReceived(Packet<?> packet) {
      if (!(packet instanceof BundlePacket bundlePacket)) {
         this.queueEventFromPacket(packet);
      } else {
         for (Packet packet3 : (Iterable<net.minecraft.network.protocol.Packet>) (bundlePacket.subPackets())) {
            this.queueEventFromPacket(packet3);
         }
      }
   }

   private void queueBlockChange(BlockPos pos2, BlockState blockState) {
      if (pos2 != null && isRelevantBlockState(blockState)) {
         this.enqueueEvent(new ServerPacketEventQueue.BlockChange(pos2.immutable(), blockState));
      }
   }

   private static ServerPacketEventQueue.Event toEvent(Level world, Object obj) {
      if (obj instanceof ServerPacketEventQueue.Event entity) {
         return entity;
      } else if (obj instanceof ClientboundEntityEventPacket entityStatusS2CPacket) {
         if (world == null) {
            return null;
         } else {
            Entity entity2 = entityStatusS2CPacket.getEntity(world);
            return entity2 == null ? null : new ServerPacketEventQueue.Pop(entity2.getId());
         }
      } else {
         return null;
      }
   }

   public record BlockChange(BlockPos pos, BlockState state) implements ServerPacketEventQueue.Event {
   }

   public record Boom(Vec3 center, float radius) implements ServerPacketEventQueue.Event {
   }

   public record Destroy(int[] ids) implements ServerPacketEventQueue.Event {
   }

   public record Dig(int breakerId, BlockPos pos, int stage) implements ServerPacketEventQueue.Event {
   }

   public sealed interface Event
      permits ServerPacketEventQueue.Pop,
      ServerPacketEventQueue.EntityDamage,
      ServerPacketEventQueue.Spawn,
      ServerPacketEventQueue.Destroy,
      ServerPacketEventQueue.Boom,
      ServerPacketEventQueue.Swing,
      ServerPacketEventQueue.TimeUpdate,
      ServerPacketEventQueue.BlockChange,
      ServerPacketEventQueue.Dig {
   }

   public record EntityDamage(int entityId, int causeId, int directId, Vec3 source, String type) implements ServerPacketEventQueue.Event {
      public EntityDamage(int causeId, int entityId, int directId, Vec3 source) {
         this(causeId, entityId, directId, source, "?");
      }
   }

   public record Pop(int entityId) implements ServerPacketEventQueue.Event {
   }

   public record Spawn(int entityId, EntityType<?> type, double x, double y, double z, int data) implements ServerPacketEventQueue.Event {
   }

   public record Swing(int entityId) implements ServerPacketEventQueue.Event {
   }

   public record TimeUpdate(long atMs) implements ServerPacketEventQueue.Event {
   }
}

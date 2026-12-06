package com.matrix.client.utils;

import java.util.List;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.entity.Entity;

/**
 * One world and player snapshot per client tick and per render frame.
 *
 * <p>26 modules used to call {@code FrameSnapshot.entities()} and 25 {@code FrameSnapshot.players()},
 * half of them every frame (ESP, NPC trackers, AutoTrap, AutoCart...), and every call walked and
 * copied the whole entity list. Nothing in that list can change between two ticks - network packets
 * are applied on the client thread before the tick - so a single snapshot per tick/frame is exactly
 * the list every caller used to compute, and frame-only callers stop paying for it per frame.
 *
 * <p>MatrixClient calls {@link #invalidate()} on START_CLIENT_TICK and on
 * WorldRenderEvents.START_MAIN, so a read after a packet was applied never sees the old list, and a
 * snapshot is dropped when the world changes.
 */
public final class FrameSnapshot {
   private static long generation;
   private static ClientWorld world;
   private static Iterable<Entity> entities;
   private static long entitiesGeneration = -1L;
   private static List<AbstractClientPlayerEntity> players;
   private static long playersGeneration = -1L;

   private FrameSnapshot() {
   }

   /** Bumps the generation: called once per client tick and once per render frame. */
   public static void invalidate() {
      generation++;
   }

   /** The current tick/frame generation, for callers that cache per frame. */
   public static long generation() {
      return generation;
   }

   /** The world's entities for this tick/frame, or an empty list outside a world. */
   public static Iterable<Entity> entities() {
      ClientWorld current = MinecraftClient.getInstance().world;
      if (current == null) {
         entities = null;
         entitiesGeneration = -1L;
         return List.of();
      }

      resetIfWorldChanged(current);
      if (entities == null || entitiesGeneration != generation) {
         entities = current.getEntities();
         entitiesGeneration = generation;
      }

      return entities;
   }

   /** The world's players for this tick/frame, or an empty list outside a world. */
   public static List<AbstractClientPlayerEntity> players() {
      ClientWorld current = MinecraftClient.getInstance().world;
      if (current == null) {
         players = null;
         playersGeneration = -1L;
         return List.of();
      }

      resetIfWorldChanged(current);
      if (players == null || playersGeneration != generation) {
         players = current.getPlayers();
         playersGeneration = generation;
      }

      return players;
   }

   private static void resetIfWorldChanged(ClientWorld current) {
      if (current != world) {
         world = current;
         entities = null;
         players = null;
         entitiesGeneration = -1L;
         playersGeneration = -1L;
      }
   }
}

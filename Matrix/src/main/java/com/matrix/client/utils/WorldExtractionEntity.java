package com.matrix.client.utils;

import com.mojang.authlib.GameProfile;
import java.util.concurrent.ThreadLocalRandom;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldExtractionContext;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.world.phys.Vec3;

public final class WorldExtractionEntity extends RemotePlayer {
   private static volatile WorldExtractionEntity instance2Inventory;
   private static boolean extractionActive;
   private final ClientLevel world;

   public static void updateInstance() {
      instance2Inventory = null;
   }

   public static boolean canInstanceWorld(ClientLevel clientWorld) {
      WorldExtractionEntity instance2Inventory2 = instance2Inventory;
      return instance2Inventory2 != null && clientWorld != null && instance2Inventory2.world == clientWorld;
   }

   private WorldExtractionEntity(ClientLevel world2, GameProfile gameProfile) {
      super(world2, gameProfile);
      this.world = world2;
   }

   private static void handleRenderCamera(WorldExtractionContext worldExtractionContext) {
      WorldExtractionEntity instance2Inventory2 = instance2Inventory;
      if (instance2Inventory2 != null && !DirExtractionUtils.isFlag() && worldExtractionContext.world() == instance2Inventory2.world) {
         EntityRenderDispatcher entityRenderDispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
         Vec3 cameraPos = worldExtractionContext.camera().position();
         if (entityRenderDispatcher.shouldRender(instance2Inventory2, worldExtractionContext.frustum(), cameraPos.x, cameraPos.y, cameraPos.z)) {
            worldExtractionContext.worldState().entityRenderStates.add(entityRenderDispatcher.extractEntity(instance2Inventory2, worldExtractionContext.tickCounter().getGameTimeDeltaPartialTick(true)));
         }
      }
   }

   private void handleYawRender(Vec3 vec, float inventoryValue, float pitch2, float lastHeadYaw, float lastBodyYaw) {
      this.snapTo(vec.x, vec.y, vec.z, inventoryValue, pitch2);
      this.xOld = vec.x;
      this.yOld = vec.y;
      this.zOld = vec.z;
      this.setYHeadRot(lastHeadYaw);
      this.yHeadRotO = lastHeadYaw;
      this.setYBodyRot(lastBodyYaw);
      this.yBodyRotO = lastBodyYaw;
      this.setDeltaMovement(Vec3.ZERO);
   }

   private static int getEntity(ClientLevel clientWorld) {
      ThreadLocalRandom current = ThreadLocalRandom.current();

      for (int i = 0; i < 32; i++) {
         int entity = -(1 + current.nextInt(99999));
         if (clientWorld.getEntity(entity) == null) {
            return entity;
         }
      }

      return 0;
   }

   private static void updateRegisterExtraction() {
      if (!extractionActive) {
         extractionActive = true;
         WorldRenderEvents.END_EXTRACTION.register(WorldExtractionEntity::handleRenderCamera);
         ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> {
            WorldExtractionEntity instance2Inventory2 = instance2Inventory;
            if (instance2Inventory2 != null) {
               client.execute(() -> {
                  if (instance2Inventory == instance2Inventory2) {
                     instance2Inventory = null;
                  }
               });
            }
         });
      }
   }

   public static void handleInventoryInstance(ClientLevel clientWorld, LocalPlayer clientPlayerEntity, Vec3 vec, float inventoryValue, float inventoryValue2, float lastHeadYaw, float lastBodyYaw) {
      if (clientWorld != null && clientPlayerEntity != null && vec != null) {
         updateRegisterExtraction();
         WorldExtractionEntity instance2Inventory2 = instance2Inventory;
         if (instance2Inventory2 == null || instance2Inventory2.world != clientWorld) {
            int entity = getEntity(clientWorld);
            if (entity == 0) {
               instance2Inventory = null;
               return;
            }

            instance2Inventory2 = new WorldExtractionEntity(clientWorld, clientPlayerEntity.getGameProfile());
            instance2Inventory2.setId(entity);
         }

         instance2Inventory2.getInventory().replaceWith(clientPlayerEntity.getInventory());
         instance2Inventory2.handleYawRender(vec, inventoryValue, inventoryValue2, lastHeadYaw, lastBodyYaw);
         instance2Inventory = instance2Inventory2;
      }
   }
}

package com.matrix.client.utils;

import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;

public class InventoryPlayer {
   public final Packet<?> packet;
   private final Connection clientConnection;
   private boolean inventoryPlayerActive;
   private boolean openedByClient;

   public Connection getClientConnection() {
      return this.clientConnection;
   }

   public InventoryPlayer(Packet<?> packet2, Connection clientConnection) {
      this.packet = packet2;
      this.clientConnection = clientConnection;
      this.openedByClient = false;
   }

   public void updateFlag() {
      this.openedByClient = true;
   }

   public boolean isFlag() {
      return this.openedByClient || this.inventoryPlayerActive;
   }

   public boolean isInventoryPlayerActive() {
      return this.inventoryPlayerActive;
   }

   public InventoryPlayer(Packet<?> packet2) {
      this(packet2, null);
   }

   public boolean isOpenedByClient() {
      return this.openedByClient;
   }

   public void updateFlagInventoryPlayerActive() {
      this.inventoryPlayerActive = true;
   }
}

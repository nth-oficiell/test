package com.matrix.client.world;

import com.matrix.client.utils.HandleTime;
import net.minecraft.world.phys.Vec3;

public interface ChargeAmountApi {
   default boolean canSelectedInventory(int selectedInventoryValue) {
      return this.canSelectedInventoryForInt(selectedInventoryValue);
   }

   float getAmount();

   default void update() {
   }

   default float[] getEyeAction(Vec3 vec) {
      return null;
   }

   boolean isLedgerHandswap();

   boolean isFlag();

   boolean canAmountAbsorption(float absorptionValue, float detonateUnsafeValue, boolean absorptionFlag);

   HandleTime getSupplier();

   double getAmountDouble();

   default boolean isFlag2() {
      return false;
   }

   float getAmountFloat();

   void handleBlock(float blockValue, float amountFloat);

   long getTime();

   boolean canSelectedInventoryForInt(int selectedInventoryValue);

   boolean isSprintSneak();

   void handleEyeAction(Vec3 vec, boolean eyeActionFlag);

   long getTimeLong();

   double getAmount4();
}

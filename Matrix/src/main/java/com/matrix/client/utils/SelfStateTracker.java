package com.matrix.client.utils;

import com.matrix.client.inventory.BlockEntityUtils;
import com.matrix.client.inventory.StackEnchantmentsUtils;
import com.matrix.client.world.AbsorptionPosData;
import com.matrix.client.world.BlockStateUtilsDirections;
import com.matrix.client.world.PosBlockUtilsBonus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.ServerPacketEventQueue;
import com.matrix.client.categories.combat.AutoInventoryTotem;
import com.matrix.client.utils.EntityDamageUtils;

public final class SelfStateTracker {
   private int recentPopCount;
   private long lastPopTick = Long.MIN_VALUE;
   private float explosionRadius;
   private Vec3 lastExplosionCenter;
   private long lastFreshTick = Long.MIN_VALUE;
   public static final int UNIT_COUNT = 1;
   private long lastBoomTick = Long.MIN_VALUE;
   private float lastExplosionDamage;
   private AbsorptionPosData lastSnapshot;
   private static final EquipmentSlot[] ARMOR_SLOTS = new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET};

   public void onPacketEvent(ServerPacketEventQueue.Event event, long time, int centerValue) {
      if (event instanceof ServerPacketEventQueue.Pop pop) {
         if (pop.entityId() != centerValue) {
            return;
         }

         this.recentPopCount++;
         this.lastPopTick = time;
      } else if (event instanceof ServerPacketEventQueue.EntityDamage fresh) {
         if (fresh.entityId() != centerValue) {
            return;
         }

         this.lastFreshTick = time;
         this.lastExplosionDamage = 0.0F;
      } else if (event instanceof ServerPacketEventQueue.Boom boom) {
         if (boom.center() == null) {
            return;
         }

         this.lastBoomTick = time;
         this.lastExplosionCenter = boom.center();
         this.explosionRadius = boom.radius();
      }
   }

   public void reset() {
      this.recentPopCount = 0;
      this.lastPopTick = Long.MIN_VALUE;
      this.lastExplosionDamage = 0.0F;
      this.lastFreshTick = Long.MIN_VALUE;
      this.lastBoomTick = Long.MIN_VALUE;
      this.lastExplosionCenter = null;
      this.explosionRadius = 0.0F;
      this.lastSnapshot = null;
   }

   public AbsorptionPosData buildSnapshot(long absorptionEmptyValue) {
      Minecraft instance = Minecraft.getInstance();
      LocalPlayer player = instance.player;
      ClientLevel world = instance.level;
      if (player != null && world != null) {
         Vec3 entityPos = player.position();
         AABB boundingBox = player.getBoundingBox();
         this.updateExplosionDamage(absorptionEmptyValue, player, entityPos, boundingBox);
         float absorptionEmptyBound = 1.0F;

         for (EquipmentSlot equipmentSlot : ARMOR_SLOTS) {
            ItemStack equippedStack = player.getItemBySlot(equipmentSlot);
            float absorptionEmptyBound2 = equippedStack.isEmpty() ? 0.0F : (float)StackEnchantmentsUtils.getDamageDamageable(equippedStack);
            absorptionEmptyBound = Math.min(absorptionEmptyBound, absorptionEmptyBound2);
         }

         Inventory inventory = player.getInventory();
         int absorptionEmptyTotal = 0;
         int absorptionEmptyTotal2 = 0;
         int absorptionEmptyTotal3 = 0;
         int absorptionEmptyTotal4 = 0;
         int absorptionEmptyTotal5 = 0;
         int absorptionEmptyTotal6 = 0;
         int absorptionEmptyTotal7 = 0;
         int absorptionEmptyTotal8 = 0;
         int absorptionEmptyTotal9 = 0;
         ItemStack itemStack = ItemStack.EMPTY;

         for (int i = 0; i <= 40; i++) {
            if (i < 36 || i >= 40) {
               ItemStack stack = inventory.getItem(i);
               if (!stack.isEmpty()) {
                  int absorptionEmptyValue2 = stack.getCount();
                  if (stack.is(Items.TOTEM_OF_UNDYING)) {
                     absorptionEmptyTotal += absorptionEmptyValue2;
                  } else if (stack.is(Items.END_CRYSTAL)) {
                     absorptionEmptyTotal2 += absorptionEmptyValue2;
                  } else if (stack.is(Items.OBSIDIAN)) {
                     absorptionEmptyTotal3 += absorptionEmptyValue2;
                  } else if (stack.is(Items.RESPAWN_ANCHOR)) {
                     absorptionEmptyTotal4 += absorptionEmptyValue2;
                  } else if (stack.is(Items.GLOWSTONE)) {
                     absorptionEmptyTotal5 += absorptionEmptyValue2;
                  } else if (stack.is(Items.GOLDEN_APPLE) || stack.is(Items.ENCHANTED_GOLDEN_APPLE)) {
                     absorptionEmptyTotal6 += absorptionEmptyValue2;
                  } else if (stack.is(Items.ENDER_PEARL)) {
                     absorptionEmptyTotal8 += absorptionEmptyValue2;
                     if (itemStack.isEmpty()) {
                        itemStack = stack;
                     }
                  } else if (stack.is(Items.EXPERIENCE_BOTTLE)) {
                     absorptionEmptyTotal9 += absorptionEmptyValue2;
                  } else if (stack.has(DataComponents.FOOD)) {
                     absorptionEmptyTotal7 += absorptionEmptyValue2;
                  }
               }
            }
         }

         ItemStack offHandStack = player.getOffhandItem();
         boolean of = offHandStack.is(Items.TOTEM_OF_UNDYING);
         boolean absorptionEmptyFlag = of && !AutoInventoryTotem.isSlotInPendingSwap(40);
         boolean absorptionEmptyFlag2 = !itemStack.isEmpty() && !player.getCooldowns().isOnCooldown(itemStack);
         PosBlockUtilsBonus.Armor attributeArmor = BlockEntityUtils.getAttributeArmor(player);
         BlockStateUtilsDirections.Hole bedrockState = BlockStateUtilsDirections.getBedrockState(world, BlockPos.containing(entityPos));
         this.lastSnapshot = new AbsorptionPosData(
            entityPos,
            player.getEyePosition(),
            boundingBox,
            player.getDeltaMovement(),
            player.onGround(),
            player.getHealth(),
            player.getAbsorptionAmount(),
            attributeArmor,
            absorptionEmptyBound,
            of,
            absorptionEmptyFlag,
            absorptionEmptyTotal,
            absorptionEmptyTotal2,
            absorptionEmptyTotal3,
            absorptionEmptyTotal4,
            absorptionEmptyTotal5,
            absorptionEmptyTotal6,
            absorptionEmptyTotal7,
            absorptionEmptyTotal8,
            absorptionEmptyTotal9,
            absorptionEmptyFlag2,
            player.getAttackStrengthScale(0.5F),
            player.getFoodData().getFoodLevel(),
            EntityDamageUtils.getMin(player.getId()),
            this.lastExplosionDamage,
            this.recentPopCount,
            this.lastPopTick,
            player.isUsingItem(),
            AutoInventoryTotem.isHandSwapSlotActive(),
            ExtUtils.isActionFlag2(),
            bedrockState,
            EntityDamageUtils.getCachedHurtTimeLimit(),
            EntityDamageUtils.getTime()
         );
         return this.lastSnapshot;
      } else {
         return this.lastSnapshot;
      }
   }

   public AbsorptionPosData getLastSnapshot() {
      return this.lastSnapshot;
   }

   private void updateExplosionDamage(long vecValue, LocalPlayer player, Vec3 vec, AABB box) {
      if (this.lastFreshTick != Long.MIN_VALUE) {
         boolean vecFlag = this.lastExplosionCenter != null && this.lastBoomTick != Long.MIN_VALUE && Math.abs(this.lastBoomTick - this.lastFreshTick) <= 1L && this.lastExplosionCenter.distanceTo(vec) <= 12.0;
         if (vecFlag) {
            float creativeSpectatorValue = this.explosionRadius > 0.0F ? this.explosionRadius : 6.0F;
            this.lastExplosionDamage = BlockEntityUtils.getCreativeSpectator(player, this.lastExplosionCenter, vec, box, null, null, creativeSpectatorValue);
            this.lastFreshTick = Long.MIN_VALUE;
         } else if (vecValue - this.lastFreshTick >= 1L) {
            this.lastExplosionDamage = 0.0F;
            this.lastFreshTick = Long.MIN_VALUE;
         }
      }
   }

   public void resetPopCount() {
      this.recentPopCount = 0;
   }
}

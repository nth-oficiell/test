package com.matrix.client.utils;

import com.matrix.client.entity.DeflectZone;
import com.matrix.client.entity.FloorMathUtilsDirection;
import com.matrix.client.inventory.CooldownEscape;
import com.matrix.client.inventory.InventoryStackUtilsHandle;
import com.matrix.client.world.CenterVecData;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import com.matrix.client.utils.HotbarSlotUtils;
import com.matrix.client.utils.McCells;
import com.matrix.client.utils.HunterBody;
import com.matrix.client.utils.AnchorBreaker;
import com.matrix.client.utils.McViews;
import com.matrix.client.utils.Cells;
import com.matrix.client.utils.StandFinder;

public final class PearlHop {
   private PearlHop.Shot currentShot;
   private long cooldownUntilTick;
   private final McCells mcCells;
   private String aiming;
   private final HunterBody hunterBody;
   private long lastNoShotTick;
   private long pearlThrownTick;
   private Vec3 throwPos;
   private Vec3 failedAimPos;
   public static final String ANCHOR_HUNTER = "anchor-hunter";
   private boolean swapPending;
   private int throwCount;
   private long aimStartTick;
   private final Minecraft client = Minecraft.getInstance();
   private PearlHop.State hopState = PearlHop.State.IDLE;
   private final Object inventoryContext;

   public PearlHop.State getState() {
      return this.hopState;
   }

   static int findNonPickaxeHotbarSlot(Inventory playerInventory) {
      for (int i = 8; i >= 0; i--) {
         if (!AnchorBreaker.isUsableMiningPickaxe(playerInventory.getItem(i)) && i != playerInventory.getSelectedSlot()) {
            return i;
         }
      }

      return -1;
   }

   public void onPearlThrown(long flyingTime) {
      LocalPlayer player = this.client.player;
      this.hopState = PearlHop.State.FLYING;
      this.pearlThrownTick = flyingTime;
      this.throwPos = player == null ? Vec3.ZERO : player.position();
      this.throwCount++;
      this.aiming = "flying";
   }

   public PearlHop(HunterBody hunterBody, McCells mcCells, Object object) {
      this.aiming = "";
      this.hunterBody = hunterBody;
      this.mcCells = mcCells;
      this.inventoryContext = object;
   }

   public boolean canThrowPearl(LocalPlayer player) {
      if (player == null || !hasEnoughArmor(player) || !hasEnoughHealth(player)) {
         return false;
      } else if (player.onGround() && !player.isInWater() && !player.isUsingItem() && !player.isShiftKeyDown()) {
         return player.getCooldowns().isOnCooldown(new ItemStack(Items.ENDER_PEARL)) ? false : findInventoryPearlSlot(player.getInventory()) >= 0;
      } else {
         return false;
      }
   }

   private PearlHop.Act tickAiming(long pearlReachTime, LocalPlayer player) {
      if (pearlReachTime - this.aimStartTick > 40L) {
         this.abortAiming(pearlReachTime, "aim timeout");
         return PearlHop.Act.IDLE;
      } else if (!this.canThrowPearl(player)) {
         this.abortAiming(pearlReachTime, "not ready");
         return PearlHop.Act.IDLE;
      } else {
         this.hunterBody.rotateTowardYaw(this.currentShot.yaw(), this.currentShot.pitch(), 2);
         Inventory inventory = player.getInventory();
         int enderStack = findHotbarPearlSlot(inventory);
         if (enderStack < 0) {
            if (!this.tryMovePearlToHotbar(player, inventory)) {
               this.failedAimPos = player.position();
               this.lastNoShotTick = pearlReachTime;
               this.abortAiming(pearlReachTime, "no pearl in reach");
            }

            return PearlHop.Act.BUSY;
         } else {
            this.hunterBody.selectHotbarSlot(enderStack);
            if (!this.hunterBody.isSlotSelectedAndSettled(enderStack)) {
               return PearlHop.Act.BUSY;
            } else if (Math.abs(player.getX() - player.xo) > 0.003 || Math.abs(player.getZ() - player.zo) > 0.003) {
               return PearlHop.Act.BUSY;
            } else if (!(Math.abs(Mth.wrapDegrees(this.currentShot.yaw() - player.getYRot())) > 0.75F) && !(Math.abs(this.currentShot.pitch() - player.getXRot()) > 0.75F)) {
               FloorMathUtilsDirection.Result ground = this.simulateThrow(player, player.getYRot(), player.getXRot(), true);
               if (ground != null
                  && ground.entityValue < 0
                  && ground.movedFlag
                  && ground.vec3d3VecMoved != null
                  && CooldownEscape.canDistance(ground.vec3d3VecMoved, this.currentShot.landing(), 2.0)
                  && this.findStandPosNear(ground.vec3d3VecMoved) != null) {
                  return PearlHop.Act.THROW;
               } else {
                  this.abortAiming(pearlReachTime, "landing moved");
                  return PearlHop.Act.IDLE;
               }
            } else {
               return PearlHop.Act.BUSY;
            }
         }
      }
   }

   public int getThrowCount() {
      return this.throwCount;
   }

   public PearlHop.Shot getShot() {
      return this.currentShot;
   }

   private List<BlockPos> findFallbackLandingSpots(Vec3 vec, BlockPos pos, double floorFactor) {
      ArrayList arrayList = new ArrayList();
      if (!(floorFactor < 10.0) && this.client.level != null) {
         double floorValue = pos.getX() + 0.5 - vec.x;
         double deltaZ = pos.getZ() + 0.5 - vec.z;
         double hypot = Math.hypot(floorValue, deltaZ);
         if (hypot < 0.001) {
            return arrayList;
         } else {
            int floor = Mth.floor(vec.x + floorValue / hypot * floorFactor);
            int floor4 = Mth.floor(vec.z + deltaZ / hypot * floorFactor);
            ArrayList arrayList2 = new ArrayList();

            for (int i = -3; i <= 3; i++) {
               for (int j = -3; j <= 3; j++) {
                  if (i * i + j * j <= 9) {
                     arrayList2.add(new int[]{i, j});
                  }
               }
            }

            arrayList2.sort((obj, obj2) -> Integer.compare(((int[]) obj)[0] * ((int[]) obj)[0] + ((int[]) obj)[1] * ((int[]) obj)[1], ((int[]) obj2)[0] * ((int[]) obj2)[0] + ((int[]) obj2)[1] * ((int[]) obj2)[1]));

            for (int[] floorValues : (Iterable<int[]>) (arrayList2)) {
               if (arrayList.size() >= 3) {
                  break;
               }

               BlockPos chunkTop = McViews.getSurfaceStandPos(this.mcCells, this.client.level, floor + floorValues[0], floor4 + floorValues[1]);
               if (chunkTop != null) {
                  arrayList.add(chunkTop);
               }
            }

            return arrayList;
         }
      } else {
         return arrayList;
      }
   }

   private PearlHop.Shot planShot(long hunterLandingValue, LocalPlayer player, BlockPos pos, List<BlockPos> list) {
      Vec3 entityPos = player.position();
      double horizontalDistanceTo2 = horizontalDistanceTo(entityPos, pos);
      if (horizontalDistanceTo2 < 18.0) {
         return null;
      } else {
         ArrayList arrayList = new ArrayList();
         if (horizontalDistanceTo2 <= 42.0) {
            for (BlockPos blockPos : list) {
               if (arrayList.size() >= 3) {
                  break;
               }

               if (blockPos != null && horizontalDistanceTo(entityPos, blockPos) <= 42.0) {
                  arrayList.add(blockPos);
               }
            }
         }

         if (arrayList.isEmpty()) {
            arrayList.addAll(this.findFallbackLandingSpots(entityPos, pos, Math.min(34.0, horizontalDistanceTo2 - 10.0)));
         }

         if (arrayList.isEmpty()) {
            return null;
         } else {
            Vec3 eye = FloorMathUtilsDirection.getEye(player);
            double[] doubles = new double[]{0.0, 0.0, 0.0};
            PearlHop.Shot hunterLanding = null;
            double negativeInfinity = Double.NEGATIVE_INFINITY;

            for (BlockPos blockPos2 : (Iterable<net.minecraft.core.BlockPos>) (arrayList)) {
               Vec3 bottomCenter = Vec3.atBottomCenterOf(blockPos2);
               float long2floatopenhashmap = FloorMathUtilsDirection.getAmount(eye, bottomCenter, 1.5, 0.03);
               CenterVecData.PearlShot vecDistance = DeflectZone.getVecDistance(eye, doubles, bottomCenter, 90, 2.0, hunterLandingValue, "anchor-hunter", -55.0, 45.0, long2floatopenhashmap);
               if (vecDistance != null && vecDistance.landing() != null) {
                  BlockPos cellsFloored = this.findStandPosNear(vecDistance.landing());
                  if (cellsFloored != null) {
                     double hunterLandingValue5 = horizontalDistanceTo2 - horizontalDistanceTo(Vec3.atBottomCenterOf(cellsFloored), pos);
                     if (!(hunterLandingValue5 < 10.0)) {
                        FloorMathUtilsDirection.Result ground = this.simulateThrow(player, vecDistance.yaw(), vecDistance.pitch(), true);
                        if (ground != null && ground.entityValue < 0 && ground.vec3d3VecMoved != null && CooldownEscape.canDistance(ground.vec3d3VecMoved, vecDistance.landing(), 2.0)) {
                           double hunterLandingLimit = hunterLandingValue5 - 0.05 * vecDistance.flightTicks();
                           if (hunterLandingLimit > negativeInfinity) {
                              negativeInfinity = hunterLandingLimit;
                              hunterLanding = new PearlHop.Shot(vecDistance.yaw(), vecDistance.pitch(), vecDistance.landing(), cellsFloored, vecDistance.flightTicks(), List.copyOf(ground.vecVec3dList));
                           }
                        }
                     }
                  }
               }
            }

            return hunterLanding;
         }
      }
   }

   private FloorMathUtilsDirection.Result simulateThrow(LocalPlayer player, float groundValue, float groundValue2, boolean groundFlag) {
      double deflectValue = player.getX() - player.xo;
      double groundValue4 = player.getZ() - player.zo;
      double groundValue5 = player.onGround() ? 0.0 : player.getY() - player.yo;
      double[] groundValues = DeflectAmountsUtils.getAmounts(groundValue, groundValue2, deflectValue, groundValue5, groundValue4);
      return FloorMathUtilsDirection.getBoundingBox(
         FloorMathUtilsDirection.getEye(player), new Vec3(groundValues[0], groundValues[1], groundValues[2]), false, 0, null, player, groundFlag, 200
      );
   }

   BlockPos findStandPosNear(Vec3 vec) {
      BlockPos floored = BlockPos.containing(vec.x, vec.y + 0.01, vec.z);
      if (Cells.hasAnyFlag(this.mcCells.getCellFlags(floored.getX(), floored.getY(), floored.getZ()), 1)) {
         floored = floored.above();
      }

      int cellsFlooredLimit = StandFinder.measureFallDepth(this.mcCells, floored.getX(), floored.getY(), floored.getZ(), 4);
      if (cellsFlooredLimit > 3) {
         return null;
      } else {
         BlockPos down = floored.below(cellsFlooredLimit);
         return McViews.isSafeStandSpot(this.mcCells, down.getX(), down.getY(), down.getZ()) ? down : null;
      }
   }

   static int findHotbarPearlSlot(Inventory playerInventory) {
      for (int i = 0; i <= 8; i++) {
         if (playerInventory.getItem(i).is(Items.ENDER_PEARL)) {
            return i;
         }
      }

      return -1;
   }

   private boolean tryMovePearlToHotbar(LocalPlayer player, Inventory playerInventory) {
      if (!this.swapPending && !ExtUtils.isAction()) {
         if (player.containerMenu != player.inventoryMenu) {
            return false;
         } else {
            for (int i = 9; i <= 35; i++) {
               if (playerInventory.getItem(i).is(Items.ENDER_PEARL)) {
                  int stackPickaxes = AnchorBreaker.findFreeHotbarSlot(playerInventory);
                  if (AnchorBreaker.isUsableMiningPickaxe(playerInventory.getItem(stackPickaxes))) {
                     stackPickaxes = findNonPickaxeHotbarSlot(playerInventory);
                  }

                  if (stackPickaxes < 0) {
                     return false;
                  }

                  if (!InventoryStackUtilsHandle.canFlagForObject(this.inventoryContext)) {
                     return true;
                  }

                  int stackValue = i;
                  int elytraAnchorValue = stackPickaxes;
                  ExtUtils.handleExt(
                     () -> {
                        LocalPlayer var3x = this.client.player;
                        if (var3x != null && this.client.gameMode != null && var3x.containerMenu == var3x.inventoryMenu) {
                           if (var3x.getInventory().getItem(stackValue).is(Items.ENDER_PEARL)) {
                              if (!AnchorBreaker.isUsableMiningPickaxe(var3x.getInventory().getItem(elytraAnchorValue))) {
                                 this.client
                                    .gameMode
                                    .handleContainerInput(
                                       var3x.inventoryMenu.containerId,
                                       HotbarSlotUtils.toScreenSlot(stackValue),
                                       HotbarSlotUtils.requireHotbarSlot(elytraAnchorValue),
                                       ContainerInput.SWAP,
                                       var3x
                                    );
                              }
                           }
                        }
                     },
                     true
                  );
                  this.swapPending = true;
                  return true;
               }
            }

            return false;
         }
      } else {
         return true;
      }
   }

   static int findInventoryPearlSlot(Inventory playerInventory) {
      for (int i = 0; i <= 35; i++) {
         if (playerInventory.getItem(i).is(Items.ENDER_PEARL)) {
            return i;
         }
      }

      return -1;
   }

   public static boolean hasEnoughHealth(LocalPlayer player) {
      return player != null && player.getHealth() + player.getAbsorptionAmount() >= 12.0F;
   }

   private static double horizontalDistanceTo(Vec3 vec, BlockPos pos) {
      return Math.hypot(pos.getX() + 0.5 - vec.x, pos.getZ() + 0.5 - vec.z);
   }

   public static boolean hasEnoughArmor(LocalPlayer player) {
      return player != null && player.getArmorValue() >= 12;
   }

   public String getAimStatus() {
      return this.aiming;
   }

   public void reset() {
      this.hopState = PearlHop.State.IDLE;
      this.currentShot = null;
      this.throwCount = 0;
      this.cooldownUntilTick = -2305843009213693952L;
      this.failedAimPos = null;
      this.swapPending = false;
      this.aiming = "";
   }

   public void abortAiming(long aimingValue, String aiming) {
      if (this.hopState != PearlHop.State.FLYING) {
         this.hopState = PearlHop.State.IDLE;
         this.cooldownUntilTick = aimingValue + 60L;
         this.aiming = aiming;
      }
   }

   public boolean isBusy() {
      return this.hopState != PearlHop.State.IDLE;
   }

   public PearlHop.Act updateAndGetAct(long pearlReachTime, BlockPos pos, Supplier<List<BlockPos>> supplier) {
      LocalPlayer player = this.client.player;
      if (player != null && this.client.level != null) {
         if (this.swapPending && !ExtUtils.isAction()) {
            this.swapPending = false;
         }

         if (pos == null && this.hopState != PearlHop.State.FLYING) {
            if (this.hopState == PearlHop.State.AIM) {
               this.abortAiming(pearlReachTime, "no target");
            }

            return PearlHop.Act.IDLE;
         } else {
            switch (this.hopState) {
               case AIM:
                  return this.tickAiming(pearlReachTime, player);
               case FLYING:
                  if (!(player.position().distanceTo(this.throwPos) > 3.0) && pearlReachTime - this.pearlThrownTick <= this.currentShot.flight() + 30) {
                     return PearlHop.Act.BUSY;
                  }

                  this.hopState = PearlHop.State.IDLE;
                  this.cooldownUntilTick = pearlReachTime + 20L;
                  return PearlHop.Act.IDLE;
               default:
                  if (pearlReachTime >= this.cooldownUntilTick && this.throwCount < 6 && this.canThrowPearl(player)) {
                     if (this.failedAimPos != null && player.position().distanceTo(this.failedAimPos) < 6.0 && pearlReachTime - this.lastNoShotTick < 100L) {
                        return PearlHop.Act.IDLE;
                     } else {
                        this.cooldownUntilTick = pearlReachTime + 20L;
                        PearlHop.Shot shot = this.planShot(pearlReachTime, player, pos, supplier == null ? List.of() : (List)supplier.get());
                        if (shot == null) {
                           this.failedAimPos = player.position();
                           this.lastNoShotTick = pearlReachTime;
                           return PearlHop.Act.IDLE;
                        } else {
                           this.failedAimPos = null;
                           this.currentShot = shot;
                           this.hopState = PearlHop.State.AIM;
                           this.aimStartTick = pearlReachTime;
                           this.aiming = "aiming";
                           return this.tickAiming(pearlReachTime, player);
                        }
                     }
                  } else {
                     return PearlHop.Act.IDLE;
                  }
            }
         }
      } else {
         return PearlHop.Act.IDLE;
      }
   }

   public static enum Act {
      IDLE,
      BUSY,
      THROW;
   }

   public record Shot(float yaw, float pitch, Vec3 landing, BlockPos stand, int flight, List<Vec3> arc) {
   }

   public static enum State {
      IDLE,
      AIM,
      FLYING;
   }
}

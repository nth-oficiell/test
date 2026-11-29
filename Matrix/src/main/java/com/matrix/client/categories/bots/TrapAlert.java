package com.matrix.client.categories.bots;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.registry.tag.FluidTags;
import net.minecraft.sound.SoundEvents;
import net.minecraft.state.property.Properties;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Direction;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public class TrapAlert extends Module {
   private static final int COOLDOWN_TICKS = 100;
   private static final int SCAN_INTERVAL = 5;
   private static final int HEIGHT_ABOVE = 10;
   private static final int LAVA = 0;
   private static final int TNT = 1;
   private static final int PISTON = 2;
   private static final int FALLING = 3;

   private final BooleanSetting lavaAbove;
   private final BooleanSetting tnt;
   private final BooleanSetting pistons;
   private final BooleanSetting falling;
   private final IntegerSetting range;
   private final BooleanSetting soundSetting;
   private final long[] cooldowns = new long[4];

   public TrapAlert() {
      super("Trap Alert", IconsPngType.BOTS);
      this.lavaAbove = new BooleanSetting("Lava Above", "Warns when lava hangs over the ground ahead of you (lavacast).", true);
      this.tnt = new BooleanSetting("TNT", "Warns when TNT is planted in your path.", true);
      this.pistons = new BooleanSetting("Pistons", "Warns when a piston is aimed at you.", true);
      this.falling = new BooleanSetting("Falling Blocks", "Warns when sand, gravel or an anvil hangs above your path.", true);
      this.range = new IntegerSetting("Range", "How far ahead to scan, in blocks.", 5, 3, 8, 1);
      this.soundSetting = new BooleanSetting("Ping", "Play a sound with every alert.", true);
      this.addSettings(new ConfigSetting[]{this.lavaAbove, this.tnt, this.pistons, this.falling, this.range, this.soundSetting});
   }

   @Override
   protected void onReset() {
      if (mc.player == null || mc.world == null) {
         return;
      }

      long ticks = mc.world.getTime();
      if (ticks % SCAN_INTERVAL != 0L) {
         return;
      }

      Vec3d pos = mc.player.getEntityPos();
      Vec3d look = Vec3d.fromPolar(0.0F, mc.player.getYaw()).normalize();
      Vec3d side = new Vec3d(-look.z, 0.0D, look.x);
      int range = this.range.getValue();
      int headY = MathHelper.floor(pos.y) + 2;
      BlockPos.Mutable cursor = new BlockPos.Mutable();

      for (int step = 1; step <= range; step++) {
         for (int lane = -1; lane <= 1; lane++) {
            double px = pos.x + look.x * (double)step + side.x * (double)lane;
            double pz = pos.z + look.z * (double)step + side.z * (double)lane;
            int x = MathHelper.floor(px);
            int z = MathHelper.floor(pz);

            for (int dy = -1; dy <= 2; dy++) {
               int y = MathHelper.floor(pos.y) + dy;
               BlockState state = mc.world.getBlockState(cursor.set(x, y, z));
               if (this.tnt.isEnabled() && state.isOf(Blocks.TNT) && this.ready(TNT, ticks)) {
                  this.warn(TNT, ticks, "TNT planted in your path");
               }

               if (this.pistons.isEnabled()
                  && (state.isOf(Blocks.PISTON) || state.isOf(Blocks.STICKY_PISTON))
                  && this.aimsAtPlayer(state, x, y, z, pos)
                  && this.ready(PISTON, ticks)) {
                  this.warn(PISTON, ticks, "Piston aimed at you");
               }
            }

            for (int y = headY; y <= headY + HEIGHT_ABOVE; y++) {
               BlockState state = mc.world.getBlockState(cursor.set(x, y, z));
               if (this.lavaAbove.isEnabled() && state.getFluidState().isIn(FluidTags.LAVA) && this.ready(LAVA, ticks)) {
                  this.warn(LAVA, ticks, "Lava hanging above your path");
               }

               if (this.falling.isEnabled()
                  && this.isFallingBlock(state)
                  && mc.world.getBlockState(cursor.set(x, y - 1, z)).isAir()
                  && this.ready(FALLING, ticks)) {
                  this.warn(FALLING, ticks, "Falling blocks above your path");
               }
            }
         }
      }
   }

   private boolean aimsAtPlayer(BlockState state, int x, int y, int z, Vec3d playerPos) {
      Direction facing = state.get(Properties.FACING);
      double dx = playerPos.x - ((double)x + 0.5D);
      double dy = playerPos.y - ((double)y + 0.5D);
      double dz = playerPos.z - ((double)z + 0.5D);
      double ox = facing.getOffsetX();
      double oy = facing.getOffsetY();
      double oz = facing.getOffsetZ();
      return ox * dx + oy * dy + oz * dz > 0.0D;
   }

   private boolean isFallingBlock(BlockState state) {
      return state.isOf(Blocks.SAND)
         || state.isOf(Blocks.RED_SAND)
         || state.isOf(Blocks.GRAVEL)
         || state.isOf(Blocks.ANVIL);
   }

   private boolean ready(int index, long ticks) {
      return ticks - this.cooldowns[index] >= (long)COOLDOWN_TICKS;
   }

   private void warn(int index, long ticks, String message) {
      this.cooldowns[index] = ticks;
      DisabledEnabled.getInstance().handleDisabledEnabled("Trap Alert", message, false);
      if (this.soundSetting.isEnabled()) {
         mc.getSoundManager().play(PositionedSoundInstance.ui(SoundEvents.UI_BUTTON_CLICK.value(), 1.0F, 0.8F));
      }
   }
}

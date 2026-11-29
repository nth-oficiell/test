package com.matrix.client.categories.visuals;

import ai.auth.Module;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ColorSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.item.ItemStack;
import net.minecraft.item.MaceItem;
import net.minecraft.item.TridentItem;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public class SlashTrail extends Module {
   private static final int CAPACITY = 96;

   private final BooleanSetting onlyWeapons;
   private final DoubleSetting lifetime;
   private final ColorSetting trailColor;
   private final float[] points = new float[CAPACITY * 3];
   private final long[] times = new long[CAPACITY];
   private int newest = -1;
   private int size;

   public SlashTrail() {
      super("Slash Trail", IconsPngType.VISUAL);
      this.onlyWeapons = new BooleanSetting("Only Weapons", "Only draws the trail when swinging a sword, mace, trident or knife.", true);
      this.lifetime = new DoubleSetting("Lifetime", "How long each trail segment stays visible, in seconds.", 0.4, 0.1, 1.0, 0.05);
      this.trailColor = new ColorSetting("Trail Color", "Color of the swing trail.", -65536);
      this.addSettings(new ConfigSetting[]{this.onlyWeapons, this.lifetime, this.trailColor});
   }

   @Override
   protected void onDisable() {
      this.size = 0;
      this.newest = -1;
   }

   @Override
   protected void onRender3D(QueueCommand queueCommand) {
      if (mc.world == null || mc.player == null) {
         return;
      }

      long now = System.currentTimeMillis();
      long life = (long)(this.lifetime.getValue() * 1000.0D);
      float swing = mc.player.handSwingProgress;

      if (mc.player.handSwinging && swing > 0.0F && swing < 1.0F) {
         ItemStack mainHand = mc.player.getMainHandStack();
         if (!this.onlyWeapons.isEnabled() || this.isWeapon(mainHand)) {
            Vec3d tip = this.tipPosition(swing);
            this.push(now, (float)tip.x, (float)tip.y, (float)tip.z);
         }
      }

      this.pruneExpired(now, life);
      this.draw(now, life);
   }

   private boolean isWeapon(ItemStack stack) {
      if (stack == null || stack.isEmpty()) {
         return false;
      } else {
         return stack.isIn(ItemTags.SWORDS)
            || stack.getItem() instanceof MaceItem
            || stack.getItem() instanceof TridentItem
            || stack.getItem().toString().toLowerCase().contains("knife");
      }
   }

   private Vec3d tipPosition(float swing) {
      Vec3d look = mc.player.getRotationVec(1.0F).normalize();
      Vec3d side = new Vec3d(-look.z, 0.0D, look.x);
      if (side.lengthSquared() > 1.0E-6D) {
         side = side.normalize();
      }

      double sweep = 0.8D + 0.5D * Math.sin((double)swing * Math.PI);
      double lateral = 0.45D - 0.9D * (double)swing;
      Vec3d eye = mc.player.getEyePos();
      return new Vec3d(
         eye.x + look.x * sweep + side.x * lateral,
         eye.y + look.y * sweep + (-0.25D + 0.5D * Math.sin((double)swing * Math.PI)),
         eye.z + look.z * sweep + side.z * lateral
      );
   }

   private void push(long now, float x, float y, float z) {
      this.newest = (this.newest + 1) % CAPACITY;
      int index = this.newest * 3;
      this.points[index] = x;
      this.points[index + 1] = y;
      this.points[index + 2] = z;
      this.times[this.newest] = now;
      this.size = Math.min(this.size + 1, CAPACITY);
   }

   private void pruneExpired(long now, long life) {
      while (this.size > 0) {
         int oldest = Math.floorMod(this.newest - this.size + 1, CAPACITY);
         if (now - this.times[oldest] <= life) {
            break;
         }

         this.size--;
      }

      if (this.size == 0) {
         this.newest = -1;
      }
   }

   private void draw(long now, long life) {
      if (this.size > 1) {
         Matrix4f matrix = VertexBuilderUtils.getMatrix();
         int rgb = this.trailColor.getColor() & 0xFFFFFF;
         boolean drew = false;

         for (int k = 0; k + 1 < this.size; k++) {
            int newer = Math.floorMod(this.newest - k, CAPACITY);
            int older = Math.floorMod(this.newest - k - 1, CAPACITY);
            float ageNewer = (float)(now - this.times[newer]);
            float ageOlder = (float)(now - this.times[older]);
            if (ageOlder > (float)life) {
               break;
            }

            int n = newer * 3;
            int o = older * 3;
            float fade = MathHelper.clamp(1.0F - ageNewer / (float)life, 0.0F, 1.0F);
            float alpha = fade * fade * 0.85F;
            int argb = (int)(alpha * 255.0F) << 24 | rgb;
            float ax1 = VertexBuilderUtils.getAmountX((double)this.points[n]);
            float ay1 = VertexBuilderUtils.getAmount((double)this.points[n + 1]);
            float az1 = VertexBuilderUtils.getAmountForDouble((double)this.points[n + 2]);
            float ax2 = VertexBuilderUtils.getAmountX((double)this.points[o]);
            float ay2 = VertexBuilderUtils.getAmount((double)this.points[o + 1]);
            float az2 = VertexBuilderUtils.getAmountForDouble((double)this.points[o + 2]);
            if (VertexBuilderUtils.canVector((double)this.points[n], (double)this.points[n + 1], (double)this.points[n + 2], 64.0F)) {
               continue;
            }

            VertexBuilderUtils.handle(matrix, ax1, ay1, az1, ax2, ay2, az2, argb, argb, 2.0F);
            drew = true;
         }

         if (drew) {
            VertexBuilderUtils.updateDrawImmediate();
         }
      }
   }
}

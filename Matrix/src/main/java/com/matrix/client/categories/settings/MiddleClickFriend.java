package com.matrix.client.categories.settings;

import com.matrix.client.config.FriendNameStore;
import com.matrix.client.gui.Button;
import com.matrix.client.gui.DisabledEnabled;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.EntityHitResult;

public class MiddleClickFriend extends Module {
   @Override
   protected void onButtonClick(Button button) {
      if (button.getValue() == 1) {
         if (button.getButton() == 2) {
            if (mc.screen == null && mc.player != null) {
               if (mc.hitResult instanceof EntityHitResult entityHitResult) {
                  Entity entity = entityHitResult.getEntity();
                  if (entity instanceof Player && entity != mc.player) {
                     String middleClickText = entity.getName().getString();
                     boolean rootLinked = FriendNameStore.containsFriendIgnoreCase(middleClickText);
                     FriendNameStore.toggleFriend(middleClickText);
                     DisabledEnabled.getInstance().handleDisabledEnabled(rootLinked ? "Friend Removed" : "Friend Added", middleClickText, !rootLinked);
                  }
               }
            }
         }
      }
   }

   public MiddleClickFriend() {
      super("Quick Friend", IconsPngType.SETTING);
   }
}

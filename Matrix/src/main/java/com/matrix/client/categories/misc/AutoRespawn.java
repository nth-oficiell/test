package com.matrix.client.categories.misc;

import ai.auth.Module;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.DeathScreen;

/**
 * Respawns as soon as the death screen is usable: a death mid-fight or mid-farm
 * no longer leaves the client idle while the server keeps ticking.
 *
 * <p>The delay is capped by the setting; the module does nothing outside the
 * death screen and never respawns while a different screen is open, so a pause
 * menu or a configuration screen is left alone.
 */
public class AutoRespawn extends Module {
   private final IntegerSetting delay = new IntegerSetting(
      "Delay", "Ticks to wait on the death screen before respawning", 10, 0, 100
   );
   private long respawnAt;

   public AutoRespawn() {
      super("Auto Respawn", IconsPngType.MISC);
      this.addSettings(new ConfigSetting[]{this.delay});
   }

   @Override
   protected void onEnable() {
      this.respawnAt = 0L;
   }

   @Override
   protected void onDisable() {
      this.respawnAt = 0L;
   }

   @Override
   protected void onReset() {
      MinecraftClient client = MinecraftClient.getInstance();
      if (client.player == null || !(client.currentScreen instanceof DeathScreen)) {
         this.respawnAt = 0L;
         return;
      }

      long now = System.currentTimeMillis();
      if (this.respawnAt == 0L) {
         this.respawnAt = now + Math.max(0, this.delay.getValue()) * 50L;
         return;
      }

      if (now >= this.respawnAt) {
         this.respawnAt = 0L;
         client.player.requestRespawn();
      }
   }
}

package com.matrix.client.categories.misc;

import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.utils.IconsPngType;

public class OpSec extends Module {
   private final BooleanSetting vanillaBrand;
   private final BooleanSetting hideDetectChannel;

   public OpSec() {
      super("OpSec", IconsPngType.MISC);
      this.vanillaBrand = new BooleanSetting("Vanilla Brand", "Tells the server your client is vanilla.", true);
      this.hideDetectChannel = new BooleanSetting("Hide Detect Channel", "Never registers or sends the Matrix detection channel, so servers cannot see the client.", true);
      this.addSettings(new ConfigSetting[]{this.vanillaBrand, this.hideDetectChannel});
   }

   public boolean isVanillaBrand() {
      return this.vanillaBrand.isEnabled();
   }

   public boolean hidesDetectChannel() {
      return this.hideDetectChannel.isEnabled();
   }

   public static OpSec getInstance() {
      Module module = ModuleRegistry.getModule(OpSec.class);
      return module instanceof OpSec opSec ? opSec : null;
   }
}

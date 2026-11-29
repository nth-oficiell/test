package com.matrix.client.categories.misc;

import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.utils.IconsPngType;

public class OpSec extends Module {
   private final BooleanSetting vanillaBrand;

   public OpSec() {
      super("OpSec", IconsPngType.MISC);
      this.vanillaBrand = new BooleanSetting("Vanilla Brand", "Tells the server your client is vanilla.", true);
      this.addSettings(new ConfigSetting[]{this.vanillaBrand});
   }

   public boolean isVanillaBrand() {
      return this.vanillaBrand.isEnabled();
   }

   public static OpSec getInstance() {
      Module module = ModuleRegistry.getModule(OpSec.class);
      return module instanceof OpSec opSec ? opSec : null;
   }
}

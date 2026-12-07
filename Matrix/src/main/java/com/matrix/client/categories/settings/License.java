package com.matrix.client.categories.settings;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.gui.ButtonBase;
import com.matrix.client.gui.MatrixLicense;
import ai.auth.LicenseRuntime;
import ai.auth.Module;
import com.matrix.client.utils.IconsPngType;
import net.minecraft.client.Minecraft;

public class License extends Module {

   public License() {
      super("License", IconsPngType.SETTING);
      this.addSettings(new ConfigSetting[]{new ButtonBase("License status", "Open the license panel", "View License", () -> {
         Minecraft instance = Minecraft.getInstance();
         instance.setScreen(new MatrixLicense(instance.screen));
      }).getSupplier(LicenseRuntime::getLicenseOwnerLabel).getSupplierForSupplier(() -> -12922502)});
   }

   @Override
   public boolean isHiddenModule() {
      return true;
   }
}

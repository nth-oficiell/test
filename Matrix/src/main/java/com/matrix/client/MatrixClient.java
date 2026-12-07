package com.matrix.client;

import com.matrix.client.categories.misc.UpdateChecker;
import com.matrix.client.categories.settings.PinLock;
import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.DetectorPayloads;
import com.matrix.client.config.DiscordRichPresence;
import com.matrix.client.config.LegacyConfigMigration;
import com.matrix.client.config.ModuleConfigAutosave;
import com.matrix.client.config.StartupGuard;
import com.matrix.client.config.ClientFonts;
import com.matrix.client.config.KeybindSetting;
import com.matrix.client.entity.ClientThreadUtils;
import com.matrix.client.gui.AcBanner;
import com.matrix.client.gui.DisabledEnabled;
import com.matrix.client.gui.MatrixMatricesScreen;
import com.matrix.client.gui.PinLockScreen;
import com.matrix.client.render.BlockStateHelper;
import com.matrix.client.render.MatrixRoundedUtils;
import com.matrix.client.render.FillDraw;
import com.matrix.client.render.FrustumUtils;
import com.matrix.client.render.GhostBuilderUtils;
import com.matrix.client.render.MatrixEspUtils;
import com.matrix.client.render.QueueCommand;
import com.matrix.client.render.VertexBuilderUtils;
import com.matrix.client.render.VertexTextureFont;
import ai.auth.Module.BindMode;
import java.util.HashMap;
import java.util.Map;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents.ClientStopping;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.EndTick;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents.StartTick;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents.Disconnect;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.AfterEntities;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.EndExtraction;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents.StartMain;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterInit;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents.AfterRender;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents;
import net.fabricmc.fabric.api.client.screen.v1.ScreenMouseEvents.AllowMouseClick;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.screen.ingame.Generic3x3ContainerScreen;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.util.Window;
import org.joml.Matrix4f;
import org.lwjgl.glfw.GLFW;
import com.matrix.client.categories.bots.AutoBuilder;
import com.matrix.client.categories.donutsmp.DonutPayloads;
import com.matrix.client.categories.donutsmp.GamblingRigger;
import com.matrix.client.utils.ConnectionTimeUtils;
import com.matrix.client.utils.DonutActivityStore;
import com.matrix.client.utils.DonutBaseStore;
import com.matrix.client.utils.EntityDamageUtils;
import com.matrix.client.utils.FrameSnapshot;
import com.matrix.client.utils.InventoryPlayerUtils;
import com.matrix.client.categories.settings.GUISettings;
import com.matrix.client.categories.visuals.ShowHUD;
import ai.auth.LicenseRuntime;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.utils.AutoYourUtils;
import com.matrix.client.utils.DirExtractionUtils;
import com.matrix.client.utils.PageRaltUtils;
import com.matrix.client.utils.PngIcons;
import com.matrix.client.utils.ToggleSanitizedUtils;
import com.matrix.client.utils.Utils170;

public class MatrixClient implements ClientModInitializer {
   public static ClientFonts fontManager;
   private static final Map<Module, Boolean> keyDown = new HashMap<>();
   private static boolean guiKeyWasPressed = false;

   private static boolean ownsKeyAsSetting(Module Module, int ownsAsValue) {
      for (ConfigSetting autoEspBase : Module.getSettings()) {
         if (autoEspBase instanceof KeybindSetting keybindBase && keybindBase.isGlobalHotkey() && ToggleSanitizedUtils.canFlag(ownsAsValue, keybindBase.getKeyCode())) {
            return true;
         }
      }

      return false;
   }

   private static boolean isBindPressed(Window window, int bindDownValue) {
      if (bindDownValue < 0) {
         return false;
      } else {
         return PageRaltUtils.canFlag(bindDownValue)
            ? GLFW.glfwGetMouseButton(window.getHandle(), PageRaltUtils.getValue(bindDownValue)) == 1
            : InputUtil.isKeyPressed(window, bindDownValue);
      }
   }

   public static VertexTextureFont fontRenderer() {
      return fontManager.getLargeFont();
   }

   private static void pollContainerBind(Window window, Module Module) {
      int pollContainerLimit = Module.getBindKey();
      if (pollContainerLimit >= 0 && !ownsKeyAsSetting(Module, pollContainerLimit)) {
         boolean bindPressed = isBindPressed(window, pollContainerLimit);
         boolean orDefault = keyDown.getOrDefault(Module, false);
         keyDown.put(Module, bindPressed);
         if (Module.isEnabled() || !AutoYourUtils.isContains(Module) || AutoYourUtils.isContainsPVP_CRYSTAL_SET(Module)) {
            if (Module.getBindMode() == BindMode.HOLD) {
               if (bindPressed && !orDefault) {
                  Module.setEnabled(true);
               } else if (!bindPressed && orDefault) {
                  Module.setEnabled(false);
               }
            } else if (bindPressed && !orDefault) {
               Module.toggle();
            }
         }
      } else {
         keyDown.put(Module, false);
      }
   }

   public void onInitializeClient() {
      LegacyConfigMigration.run();
      // Before anything can crash: claim this start, so the next launch knows whether it finished.
      StartupGuard.recordStart(UpdateChecker.getCurrentVersion());
      LicenseRuntime.initialize();
      DonutPayloads.register();
      DetectorPayloads.initialize();
      com.matrix.client.utils.C2PackAudio.updateAsyncRun();
      ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> DetectorPayloads.resetHello());
      ClientTickEvents.START_CLIENT_TICK.register((StartTick)client -> FrameSnapshot.invalidate());
      WorldRenderEvents.START_MAIN.register((StartMain)context -> FrameSnapshot.invalidate());
      fontManager = new ClientFonts();
      ModuleRegistry.registerAllModules();
      ModuleConfigAutosave.loadModuleConfig();
      DiscordRichPresence.startPresenceUpdates();
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> ModuleConfigAutosave.saveNow());
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> DiscordRichPresence.shutdownPresence());
      // A clean stop proves the jar works, even when the session was shorter than the tick guard.
      ClientLifecycleEvents.CLIENT_STOPPING.register((ClientStopping)client -> StartupGuard.markHealthy());
      ClientTickEvents.END_CLIENT_TICK.register((EndTick)client -> {
         if (StartupGuard.tick()) {
            UpdateChecker startedChecker = (UpdateChecker)ModuleRegistry.getModule(UpdateChecker.class);
            if (startedChecker != null) {
               startedChecker.recoverFromFailedStart();
            }
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(client, handler) -> BlockStateHelper.updateHashOpen());
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> {
         if (ModuleRegistry.getModule(AutoBuilder.class) instanceof AutoBuilder autoBuilder) {
            autoBuilder.leaveMultiplayerSession();
         }
      });
      ClientPlayConnectionEvents.DISCONNECT.register((Disconnect)(handler, client) -> {
         DonutBaseStore.clear();
         DonutActivityStore.clear();
         ConnectionTimeUtils.update2();
         EntityDamageUtils.updateTime();
         ClientThreadUtils.updateDequeFlag();
         InventoryPlayerUtils.updateTimeSelected();
      });
      GhostBuilderUtils.update();
      WorldRenderEvents.END_EXTRACTION.register((EndExtraction)context -> FrustumUtils.handleFrustum(context.frustum()));
      WorldRenderEvents.AFTER_ENTITIES.register((AfterEntities)context -> {
         if (!DirExtractionUtils.isFlag()) {
            MinecraftClient instance = MinecraftClient.getInstance();
            if (instance.world != null && instance.player != null) {
               float tickProgress = instance.getRenderTickCounter().getTickProgress(false);
               QueueCommand queueCommand = new QueueCommand(context.matrices(), new Matrix4f(), tickProgress);
               queueCommand.commandQueue = context.commandQueue();
               ModuleRegistry.dispatchRender3D(queueCommand);
            }
         }
      });
      ScreenEvents.AFTER_INIT.register((AfterInit)(screen, client, scaledWidth, scaledHeight) -> {
         if (client instanceof Generic3x3ContainerScreen generic3x3ContainerScreen) {
            GamblingRigger gamblingRigger = (GamblingRigger)ModuleRegistry.getModule(GamblingRigger.class);
            if (gamblingRigger != null) {
               FillDraw fillDraw = new FillDraw(generic3x3ContainerScreen, gamblingRigger);
               ScreenEvents.afterRender(client).register((AfterRender)(screen2, context2, ctx, initializeClientValue, panel) -> fillDraw.renderGamblingRigger(context2, ctx, initializeClientValue));
               ScreenMouseEvents.allowMouseClick(client).register((AllowMouseClick)(screen3, panel) -> !fillDraw.canGamblingRigger(panel.x(), panel.y(), panel.button()));
            }
         }
      });
      ClientTickEvents.END_CLIENT_TICK
         .register(
            (EndTick)client -> {
               if (!DirExtractionUtils.isFlag()) {
                  ModuleConfigAutosave.saveIfPendingAndDue();
                  UpdateChecker updateChecker = (UpdateChecker)ModuleRegistry.getModule(UpdateChecker.class);
                  if (updateChecker != null) {
                     updateChecker.notifyIfUpdateAvailable();
                  }
                  GUISettings guiSettings = (GUISettings)ModuleRegistry.getModule(GUISettings.class);
                  if (guiSettings != null && client.currentScreen == null && client.player != null) {
                     int initializeClientLimit = guiSettings.getBindKey();
                     if (initializeClientLimit >= 0) {
                        Window window = client.getWindow();
                        boolean bindPressed = isBindPressed(window, initializeClientLimit);
                        if (bindPressed && !guiKeyWasPressed) {
                           if (!InputUtil.isKeyPressed(window, 341) && !InputUtil.isKeyPressed(window, 345)) {
                              boolean initializeClientFlag = false;
                           } else {
                              boolean initializeClientFlag2 = true;
                           }

                           PinLock pinLock = (PinLock)ModuleRegistry.getModule(PinLock.class);
                           if (pinLock != null && pinLock.isEnabled()) {
                              client.setScreen(new PinLockScreen());
                           } else {
                              client.setScreen(new MatrixMatricesScreen());
                           }
                        }

                        guiKeyWasPressed = bindPressed;
                     }
                  }

                  if (client.currentScreen == null) {
                     Window window2 = client.getWindow();

                     for (Module getItem : PngIcons.getInstance().getItems()) {
                        if (!(getItem instanceof GUISettings)) {
                           int iIIilIIiiIIi = getItem.getBindKey();
                           if ((iIIilIIiiIIi < 0 || !ownsKeyAsSetting(getItem, iIIilIIiiIIi)) && iIIilIIiiIIi >= 0) {
                              boolean botCrystalValue = isBindPressed(window2, iIIilIIiiIIi);
                              boolean orDefault = keyDown.getOrDefault(getItem, false);
                              keyDown.put(getItem, botCrystalValue);
                              if (getItem.getBindMode() == BindMode.HOLD) {
                                 if (botCrystalValue && !orDefault) {
                                    getItem.setEnabled(true);
                                 } else if (!botCrystalValue && orDefault) {
                                    getItem.setEnabled(false);
                                 }
                              } else if (botCrystalValue && !orDefault) {
                                 getItem.toggle();
                              }
                           }
                        }
                     }
                  } else {
                     boolean isGenericContainerScreen = client.currentScreen instanceof GenericContainerScreen;

                     for (Module Module : PngIcons.getInstance().getItems()) {
                        if (isGenericContainerScreen && Module.requiresContainerBindPolling()) {
                           pollContainerBind(client.getWindow(), Module);
                        } else {
                           if (Module.getBindMode() == BindMode.HOLD && Module.isEnabled()) {
                              Module.setEnabled(false);
                           }

                           keyDown.put(Module, false);
                        }
                     }

                     guiKeyWasPressed = false;
                  }
               }
            }
         );
      HudRenderCallback.EVENT.register((HudRenderCallback)(tick, ctx) -> {
         if (!DirExtractionUtils.isFlag()) {
            Utils170.update();
            if (MatrixEspUtils.isFlag()) {
               MatrixEspUtils.updateFlagTime();
            }

            MinecraftClient instance2 = MinecraftClient.getInstance();
            fontManager.setMatrixStack(null);
            MatrixRoundedUtils.update();

            try {
               boolean initializeClientFlag3 = ShowHUD.isFlag();
               if (!initializeClientFlag3) {
                  DisabledEnabled.getInstance().renderScaledWindow(tick);
               }

               if (ModuleRegistry.getModule(ShowHUD.class) instanceof ShowHUD showHUD) {
                  showHUD.renderScaledMatrices(tick);
               }

               if (initializeClientFlag3) {
                  DisabledEnabled.getInstance().renderScaledWindow(tick);
               }

               AcBanner.renderScaledWindow(tick);
            } finally {
               MatrixRoundedUtils.updateBufferCloseCount();
            }
         }
      });
   }
}

package com.matrix.client.categories.movement;

import com.matrix.client.config.ConfigSetting;
import com.matrix.client.config.BooleanSetting;
import com.matrix.client.config.DoubleSetting;
import com.matrix.client.config.IntegerSetting;
import com.matrix.client.mixins.AccessorClientPlayNetworkHandler;
import com.matrix.client.mixins.AccessorInput;
import com.matrix.client.mixins.AccessorKeyBinding;
import org.lwjgl.glfw.GLFW;
import com.matrix.client.categories.bots.AutoAreaMiner;
import com.matrix.client.categories.bots.AutoBuilder;
import ai.auth.Module;
import ai.auth.ModuleRegistry;
import com.matrix.client.categories.movement.AutoWalk;
import com.matrix.client.utils.ElytraAutoUtils;
import com.matrix.client.utils.IconsPngType;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.platform.InputConstants.Key;
import com.mojang.blaze3d.platform.InputConstants.Type;
import net.minecraft.client.CameraType;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Options;
import net.minecraft.client.multiplayer.ClientChunkCache;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Abilities;
import net.minecraft.world.entity.player.Input;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;

public class Freecam extends Module {
   private final BooleanSetting booleanBase;
   private final DoubleSetting doubleHelper = new DoubleSetting("Speed", "Camera fly speed", 1.0, 0.1, 50.0, 0.1);
   private final BooleanSetting smoothing;
   private float lastCameraPitch;
   private boolean forwardActive;
   private boolean perspectiveRawActive;
   private final BooleanSetting showOwnBody;
   private double startIIi;
   private boolean inputActive;
   private double endIIi;
   private boolean iIiActive;
   private final BooleanSetting bodyUsesMovementKeys;
   private boolean freecamActive;
   private boolean perspectiveSwitched;
   private boolean leftPressed;
   private double startPerspectiveRaw;
   private boolean sneakPressed;
   private CameraType perspective;
   private float clamp;
   private double startLerp;
   private float iIiAmount;
   private final IntegerSetting integerHelper;
   private boolean cullingEnabled;
   private double endPerspectiveRaw;
   private static Freecam singleton;
   private int perspectiveRestoreTicks;
   private boolean rightPressed;
   private boolean pressedRaw;
   private boolean pressedRawPerspectiveRaw;
   private boolean backPressed;
   private ClientLevel world;
   private boolean flying;
   private boolean jumpPressed;
   private double endLerp;
   private final DoubleSetting lookSensitivity;
   private final DoubleSetting verticalSpeed = new DoubleSetting("Vertical Speed", "Up/down speed multiplier", 1.0, 0.2, 5.0, 0.05);
   private float degrees;

   public static boolean isBaseInstance() {
      return isInstanceFlag() && singleton.showOwnBody.isEnabled();
   }

   private void handleFlagVelocity(LocalPlayer clientPlayerEntity, double velocityLimit, boolean velocityFlag) {
      Vec3 velocity = clientPlayerEntity.getDeltaMovement();
      double x = velocity.x;
      double z = velocity.z;
      if (!(x * x + z * z < velocityLimit)) {
         double angle = Math.toRadians(clientPlayerEntity.getYRot());
         double sin = -Math.sin(angle);
         double cos = Math.cos(angle);
         double velocityLimit2 = x * sin + z * cos;
         double spotValue = x * -cos + z * sin;
         boolean velocityFlag2 = velocityFlag ? Math.abs(velocityLimit2) > Math.abs(spotValue) : Math.abs(velocityLimit2) >= Math.abs(spotValue);
         if (velocityFlag2) {
            if (velocityLimit2 > 0.008) {
               this.inputActive = true;
            } else if (velocityLimit2 < -0.008) {
               this.backPressed = true;
            }
         } else if (spotValue > 0.008) {
            this.leftPressed = true;
         } else if (spotValue < -0.008) {
            this.rightPressed = true;
         }
      }
   }

   private static boolean canCodeCategory(KeyMapping keyBinding) {
      if (mc.screen == null && mc.isWindowActive()) {
         Key boundKey = ((AccessorKeyBinding)keyBinding).getBoundKey();
         long handle = mc.getWindow().handle();
         if (boundKey.getType() != Type.KEYSYM) {
            return boundKey.getType() == Type.MOUSE ? GLFW.glfwGetMouseButton(handle, boundKey.getValue()) == 1 : false;
         } else {
            return boundKey.getValue() != InputConstants.UNKNOWN.getValue() && GLFW.glfwGetKey(handle, boundKey.getValue()) == 1;
         }
      } else {
         return false;
      }
   }

   @Override
   protected void onEnable() {
      if (mc.player == null) {
         this.toggle();
      } else {
         this.perspectiveSwitched = true;
         this.freecamActive = false;
      }
   }

   public static boolean isBaseInstanceBooleanBase() {
      return isInstanceFlag() && singleton.booleanBase.isEnabled();
   }

   public float getLerp(float delta) {
      return Mth.lerp(delta, this.lastCameraPitch, this.clamp);
   }

   private void updateFlag() {
      Module iliIiiliiiii = ModuleRegistry.getModule(AutoWalk.class);
      if (iliIiiliiiii != null && iliIiiliiiii.isEnabled()) {
         this.inputActive = true;
      }
   }

   public void handleClampAmount(double clampFactor, double clampFactor2) {
      double clampFactor3 = this.lookSensitivity.getValue();
      this.degrees += (float)(clampFactor * clampFactor3) * 0.15F;
      this.clamp = Mth.clamp(this.clamp + (float)(clampFactor2 * clampFactor3) * 0.15F, -90.0F, 90.0F);
   }

   @Override
   protected void onReset() {
      if (mc.player != null && mc.level != null) {
         if (this.perspectiveSwitched) {
            this.updatePerspectiveRaw();
         }

         if (this.freecamActive) {
            if (mc.level != this.world) {
               this.setEnabled(false);
            } else {
               boolean iIiFlag = isFlag();
               if (iIiFlag) {
                  this.updateFlagInputActive();
                  this.updatePressedForward();
               } else if (this.perspectiveRestoreTicks > 0) {
                  this.perspectiveRestoreTicks--;
                  this.updateFlagForwardBodyUsesMovementKeys();
               }

               this.startIIi = this.endLerp;
               this.startLerp = this.endIIi;
               this.startPerspectiveRaw = this.endPerspectiveRaw;
               this.iIiAmount = this.degrees;
               this.lastCameraPitch = this.clamp;
               Abilities abilities = mc.player.getAbilities();
               if (!iIiFlag && abilities.instabuild) {
                  abilities.flying = false;
                  this.iIiActive = true;
               }

               Options options = mc.options;
               double iIiFactor = getAmount(options.keyUp, options.keyDown);
               double iIiFactor2 = getAmount(options.keyLeft, options.keyRight);
               double iIiFactor3 = getAmount(options.keyJump, options.keyShift);
               double iIiFactor4 = this.doubleHelper.getValue();
               double iIiFactor5 = this.smoothing.isEnabled() ? 0.5 : 1.0;
               double angle = Math.toRadians(this.degrees);
               double iIiFactor6 = -Math.sin(angle) * iIiFactor * iIiFactor4 + Math.cos(angle) * iIiFactor2 * iIiFactor4;
               double iIiFactor7 = Math.cos(angle) * iIiFactor * iIiFactor4 + Math.sin(angle) * iIiFactor2 * iIiFactor4;
               double iIiFactor8 = iIiFactor3 * iIiFactor4 * this.verticalSpeed.getValue();
               this.endLerp += iIiFactor6 * iIiFactor5;
               this.endIIi += iIiFactor8 * iIiFactor5;
               this.endPerspectiveRaw += iIiFactor7 * iIiFactor5;
               this.updateLoadChunk();
            }
         }
      }
   }

   private void updateFlagForward() {
      LocalPlayer player = mc.player;
      Options options = mc.options;
      Input playerInput = player.input.keyPresses;
      this.inputActive = canCodeCategory(options.keyUp) || playerInput.forward();
      this.backPressed = canCodeCategory(options.keyDown) || playerInput.backward();
      this.leftPressed = canCodeCategory(options.keyLeft) || playerInput.left();
      this.rightPressed = canCodeCategory(options.keyRight) || playerInput.right();
      this.jumpPressed = canCodeCategory(options.keyJump) || playerInput.jump();
      this.sneakPressed = canCodeCategory(options.keyShift) || playerInput.shift() || player.isShiftKeyDown();
      this.forwardActive = canCodeCategory(options.keySprint) || playerInput.sprint();
      this.updateFlag();
      this.handleSpeedSideways(player);
   }

   private void updateWorldSchedule() {
      if (mc.level != null) {
         mc.level.getChunkSource().updateViewRadius(getViewDistance());
         if (mc.levelRenderer != null) {
            mc.levelRenderer.needsUpdate();
         }
      }
   }

   private void updatePressedForward() {
      Options options = mc.options;
      options.keyUp.setDown(false);
      options.keyDown.setDown(false);
      options.keyLeft.setDown(false);
      options.keyRight.setDown(false);
      options.keyJump.setDown(false);
      ElytraAutoUtils.handleRawPressed(options.keyShift, false);
      ElytraAutoUtils.handleRawPressed(options.keySprint, false);
   }

   private void updatePerspectiveRaw() {
      LocalPlayer player = mc.player;
      this.endLerp = this.startIIi = player.getX();
      this.endIIi = this.startLerp = player.getY() + player.getEyeHeight();
      this.endPerspectiveRaw = this.startPerspectiveRaw = player.getZ();
      this.degrees = this.iIiAmount = player.getYRot();
      this.clamp = this.lastCameraPitch = player.getXRot();
      this.flying = player.getAbilities().flying;
      this.iIiActive = false;
      this.perspectiveRawActive = false;
      if (this.showOwnBody.isEnabled()) {
         this.perspective = mc.options.getCameraType();
         if (this.perspective.isFirstPerson()) {
            mc.options.setCameraType(CameraType.THIRD_PERSON_BACK);
            this.perspectiveRawActive = true;
         }
      }

      this.perspectiveSwitched = false;
      this.freecamActive = true;
      this.world = mc.level;
      this.pressedRaw = ((AccessorKeyBinding)mc.options.keyShift).getPressedRaw();
      this.pressedRawPerspectiveRaw = ((AccessorKeyBinding)mc.options.keySprint).getPressedRaw();
      this.updateFlagForward();
      this.updateFlagPlayer();
      this.perspectiveRestoreTicks = 40;
      this.cullingEnabled = mc.smartCull;
      mc.smartCull = false;
      this.updateLoadChunk();
      if (mc.levelRenderer != null) {
         mc.levelRenderer.needsUpdate();
      }

      updateFlagInput();
   }

   public Vec3 getLerpAmount(float lerpValue) {
      return new Vec3(
         Mth.lerp((double)lerpValue, this.startIIi, this.endLerp),
         Mth.lerp((double)lerpValue, this.startLerp, this.endIIi),
         Mth.lerp((double)lerpValue, this.startPerspectiveRaw, this.endPerspectiveRaw)
      );
   }

   private void updateFlagForwardBodyUsesMovementKeys() {
      LocalPlayer player = mc.player;
      this.updateFlag();
      if (this.bodyUsesMovementKeys.isEnabled()) {
         Options options = mc.options;
         Input playerInput = player.input.keyPresses;
         this.inputActive = this.inputActive | (canCodeCategory(options.keyUp) || playerInput.forward());
         this.backPressed = this.backPressed | (canCodeCategory(options.keyDown) || playerInput.backward());
         this.leftPressed = this.leftPressed | (canCodeCategory(options.keyLeft) || playerInput.left());
         this.rightPressed = this.rightPressed | (canCodeCategory(options.keyRight) || playerInput.right());
         this.jumpPressed = this.jumpPressed | (canCodeCategory(options.keyJump) || playerInput.jump());
         this.sneakPressed = this.sneakPressed | (canCodeCategory(options.keyShift) || playerInput.shift());
         this.forwardActive = this.forwardActive | (canCodeCategory(options.keySprint) || playerInput.sprint());
      } else {
         this.sneakPressed = this.sneakPressed | player.isShiftKeyDown();
      }

      this.handleSpeedSideways(player);
      this.handleFlagVelocity(player, 1.0E-10, false);
   }

   public Freecam() {
      super("Freecam", IconsPngType.MOVEMENT);
      this.smoothing = new BooleanSetting("Smoothing", "Ease camera movement", true);
      this.showOwnBody = new BooleanSetting("Show Own Body", "Render your body while detached", true);
      this.booleanBase = new BooleanSetting("Show Hands", "Keep first-person hands visible", true);
      this.bodyUsesMovementKeys = new BooleanSetting("Body Uses Movement Keys", "Physical WASD also move the body", false);
      this.lookSensitivity = new DoubleSetting("Look Sensitivity", "Camera look sensitivity", 0.5, 0.1, 2.0, 0.05);
      this.integerHelper = new IntegerSetting("Chunk Distance", "Chunks kept loaded while detached", 12, 2, 32);
      this.addSettings(
         new ConfigSetting[]{
            this.doubleHelper,
            this.verticalSpeed,
            this.smoothing,
            this.showOwnBody,
            this.booleanBase,
            this.bodyUsesMovementKeys,
            this.lookSensitivity,
            this.integerHelper
         }
      );
      singleton = this;
   }

   private static int getViewDistance() {
      ClientPacketListener networkHandler = mc.getConnection();
      int viewDistanceLimit = networkHandler != null ? ((AccessorClientPlayNetworkHandler)networkHandler).getChunkLoadDistance() : 0;
      return viewDistanceLimit > 0 ? viewDistanceLimit : mc.options.getEffectiveRenderDistance();
   }

   private void handleSpeedSideways(LocalPlayer clientPlayerEntity) {
      if (clientPlayerEntity.zza > 0.015F) {
         this.inputActive = true;
      }

      if (clientPlayerEntity.zza < -0.015F) {
         this.backPressed = true;
      }

      if (clientPlayerEntity.xxa > 0.015F) {
         this.leftPressed = true;
      }

      if (clientPlayerEntity.xxa < -0.015F) {
         this.rightPressed = true;
      }
   }

   public static void updateFlagInput() {
      Freecam singleton2 = singleton;
      if (singleton2 != null && isInstanceFlag() && mc.player != null && !isFlag()) {
         LocalPlayer player = mc.player;
         Options options = mc.options;
         boolean booleanValue = singleton2.bodyUsesMovementKeys.isEnabled();
         boolean inputFlag = booleanValue && canCodeCategory(options.keyUp);
         boolean inputFlag2 = booleanValue && canCodeCategory(options.keyDown);
         boolean inputFlag3 = booleanValue && canCodeCategory(options.keyLeft);
         boolean inputFlag4 = booleanValue && canCodeCategory(options.keyRight);
         boolean inputFlag5 = singleton2.inputActive || inputFlag;
         boolean inputFlag6 = singleton2.backPressed || inputFlag2;
         boolean inputFlag7 = singleton2.leftPressed || inputFlag3;
         boolean inputFlag8 = singleton2.rightPressed || inputFlag4;
         boolean jumpPressed11 = singleton2.jumpPressed;
         boolean sneaking = singleton2.sneakPressed || booleanValue && canCodeCategory(options.keyShift);
         boolean inputFlag9 = singleton2.forwardActive || booleanValue && canCodeCategory(options.keySprint);
         if (booleanValue) {
            if (inputFlag2) {
               singleton2.inputActive = false;
            }

            if (inputFlag) {
               singleton2.backPressed = false;
            }

            if (inputFlag4) {
               singleton2.leftPressed = false;
            }

            if (inputFlag3) {
               singleton2.rightPressed = false;
            }
         }

         AccessorInput input = (AccessorInput)player.input;
         input.setPlayerInput(new Input(inputFlag5, inputFlag6, inputFlag7, inputFlag8, jumpPressed11, sneaking, inputFlag9));
         float inputValue = (inputFlag7 ? 1.0F : 0.0F) - (inputFlag8 ? 1.0F : 0.0F);
         float inputValue2 = (inputFlag5 ? 1.0F : 0.0F) - (inputFlag6 ? 1.0F : 0.0F);
         input.setMovementVector(new Vec2(inputValue, inputValue2).normalized());
         player.setShiftKeyDown(sneaking);
      }
   }

   private void updateLoadChunk() {
      if (this.freecamActive && mc.level != null) {
         ClientChunkCache chunkManager = mc.level.getChunkSource();
         chunkManager.updateViewRadius(Math.max(getViewDistance(), this.integerHelper.getValue()));
      }
   }

   public static boolean isInstanceFlag() {
      return singleton != null && singleton.isEnabled() && singleton.freecamActive;
   }

   public float getLerpForFloat(float delta) {
      return Mth.lerp(delta, this.iIiAmount, this.degrees);
   }

   private static double getAmount(KeyMapping keyBinding, KeyMapping keyBinding2) {
      return (canCodeCategory(keyBinding) ? 1.0 : 0.0) - (canCodeCategory(keyBinding2) ? 1.0 : 0.0);
   }

   @Override
   protected void onDisable() {
      boolean freecamActive5 = this.freecamActive;
      this.updateFlagInputActive();
      this.perspectiveSwitched = false;
      this.freecamActive = false;
      if (this.perspectiveRawActive) {
         mc.options.setCameraType(this.perspective);
         this.perspectiveRawActive = false;
      }

      if (freecamActive5) {
         boolean freecamFlag = mc.level != null && mc.level == this.world;
         boolean freecamFlag2 = isFlag();
         mc.smartCull = this.cullingEnabled;
         if (mc.gameMode != null && !freecamFlag2) {
            mc.gameMode.stopDestroyBlock();
         }

         if (!freecamFlag2) {
            if (mc.options.toggleCrouch().get()) {
               ElytraAutoUtils.handleRawPressed(mc.options.keyShift, this.pressedRaw);
            }

            if (mc.options.toggleSprint().get()) {
               ElytraAutoUtils.handleRawPressed(mc.options.keySprint, this.pressedRawPerspectiveRaw);
            }
         }

         if (freecamFlag) {
            this.updateWorldSchedule();
         }

         if (freecamFlag && mc.player != null && this.iIiActive) {
            Abilities abilities = mc.player.getAbilities();
            if (abilities.mayfly) {
               abilities.flying = this.flying;
            }
         }

         this.iIiActive = false;
         this.world = null;
      }
   }

   public static Freecam getInstance() {
      return singleton;
   }

   private void updateFlagPlayer() {
      if (!this.inputActive && !this.backPressed && !this.leftPressed && !this.rightPressed) {
         this.handleFlagVelocity(mc.player, 1.0E-8, true);
      }
   }

   public static boolean isFlag() {
      Module iliIiiliiiii = ModuleRegistry.getModule(AutoAreaMiner.class);
      if (iliIiiliiiii != null && iliIiiliiiii.isEnabled()) {
         return true;
      } else {
         Module module3 = ModuleRegistry.getModule(AutoBuilder.class);
         return module3 != null && module3.isEnabled();
      }
   }

   private void updateFlagInputActive() {
      this.inputActive = false;
      this.backPressed = false;
      this.leftPressed = false;
      this.rightPressed = false;
      this.jumpPressed = false;
      this.sneakPressed = false;
      this.forwardActive = false;
      this.perspectiveRestoreTicks = 0;
   }
}

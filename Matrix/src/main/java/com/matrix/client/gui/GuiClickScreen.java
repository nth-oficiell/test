package com.matrix.client.gui;

import com.matrix.client.MatrixClient;
import com.matrix.client.render.MatrixRoundedUtils;
import com.mojang.blaze3d.platform.Window;
import com.mojang.blaze3d.vertex.PoseStack;
import com.matrix.client.render.MatrixEspUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.CharacterEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import com.matrix.client.categories.settings.ClientSounds;

public abstract class GuiClickScreen extends Screen implements ScreenGuiApi, GuiClickApi, ButtonInspectsApi {
   private boolean guiClickActive;
   private boolean guiActive;
   private boolean screenClientActive;
   private GuiGraphicsExtractor drawContext;
   private boolean hasInitialized;
   protected final PreviewRail previewRail;
   private final GuiRenderState guiRenderState;
   private final String guiClickText;
   private static boolean contextDrawActive;
   protected final Screen currentScreen;
   private final PoseStack matrixStack = new PoseStack();

   protected Screen getJoinFlag() {
      return this.currentScreen;
   }

   @Override
   public void render(GuiGraphicsExtractor context, int guiClickValue, int guiClickValue2, float guiValue) {
      if (!this.screenClientActive && !this.guiActive) {
         this.handleRenderGui(guiValue);
         MatrixClient.fontManager.setMatrixStack(this.matrixStack);
         MatrixPeekUtilsRender.handleMatrixStack(this.matrixStack);
         MatrixRoundedUtils.panelOverlayAmount = 1.0F;
         MatrixEspUtils.updateFlagTime();

         label43: {
            try {
               this.previewRail.renderAmountNon(context, this.width, this.height, guiClickValue, guiClickValue2);
               break label43;
            } catch (Throwable e) {
               this.updateScreenClient();
            } finally {
               MatrixRoundedUtils.panelOverlayAmount = 1.0F;
            }

            return;
         }

         if (this.previewRail.isButtonActive()) {
            this.updateScreenClient();
         }
      }
   }

   @Override
   public boolean keyPressed(KeyEvent keyInput) {
      return this.previewRail.canNonFlag(keyInput.key(), keyInput.modifiers()) ? true : super.keyPressed(keyInput);
   }

   protected final void updateRailPreview() {
      this.previewRail.updateFlagAmount();
   }

   @Override
   public boolean mouseClicked(MouseButtonEvent click, boolean mouseClickedFlag) {
      this.previewRail.canButtonMin(click.x(), click.y(), click.button());
      return true;
   }

   @Override
   public void onClose() {
      this.previewRail.updateFlagAmount();
   }

   @Override
   public boolean charTyped(CharacterEvent charInput) {
      return this.previewRail.isFlag() && this.canMatrixStack(charInput.codepoint(), charInput.modifiers()) ? true : super.charTyped(charInput);
   }

   @Override
   public String formatText() {
      return this.guiClickText;
   }

   public Screen getCurrentScreen() {
      return this.currentScreen;
   }

   protected void updateTimeMax() {
   }

   private int getScaleFactor() {
      Window window = this.minecraft.getWindow();
      return window.calculateScale(this.minecraft.options.guiScale().get(), this.minecraft.isEnforceUnicode());
   }

   private void handleRenderGui(float guiValue) {
      if (this.isScreenFlag()) {
         this.guiActive = true;

         try {
            if (this.drawContext == null) {
               this.drawContext = new GuiGraphicsExtractor(this.minecraft, this.guiRenderState, -10000, -10000);
            }

            this.guiRenderState.reset();
            this.currentScreen.render(this.drawContext, -10000, -10000, guiValue);
         } catch (Throwable e) {
            this.handleContextDraw(e);
         } finally {
            this.guiActive = false;
            this.guiRenderState.reset();
            MatrixRoundedUtils.panelOverlayAmount = 1.0F;
         }
      }
   }

   @Override
   public void renderBackground(GuiGraphicsExtractor context, int backgroundValue, int backgroundValue2, float backgroundValue3) {
   }

   private void updateScreenClient() {
      if (!this.screenClientActive) {
         this.screenClientActive = true;

         try {
            this.updateMatrixStack3();
         } finally {
            Screen joinFlag = this.getJoinFlag();
            if (joinFlag == this.currentScreen && this.currentScreen instanceof MatrixMatricesScreen matrixMatricesScreen) {
               matrixMatricesScreen.updateFlag();
            }

            this.minecraft.setScreen(joinFlag);
            handleScaleFactor(this.minecraft);
         }
      }
   }

   @Override
   public boolean mouseDragged(MouseButtonEvent click, double mouseDraggedValue, double mouseDraggedValue2) {
      return this.previewRail.canCloseFlag(click.x(), click.y(), click.button(), mouseDraggedValue, mouseDraggedValue2);
   }

   @Override
   public void removed() {
      super.removed();
      if (!this.screenClientActive) {
         Minecraft client = this.minecraft;
         client.schedule(() -> handleScaleFactor(client));
      }
   }

   private boolean isScreenFlag() {
      return !contextDrawActive && this.currentScreen instanceof GuiClickApi && this.currentScreen != this;
   }

   @Override
   public boolean mouseReleased(MouseButtonEvent click) {
      this.previewRail.canPreviewClose(click.x(), click.y(), click.button());
      return true;
   }

   protected GuiClickScreen(Screen currentScreen, String guiClickText) {
      super(Component.literal(guiClickText == null ? "" : guiClickText));
      this.guiRenderState = new GuiRenderState();
      this.currentScreen = currentScreen;
      this.guiClickText = guiClickText == null ? "" : guiClickText;
      this.previewRail = new PreviewRail(this);
   }

   @Override
   public boolean mouseScrolled(double mouseScrolledValue, double amountMaxForDouble, double mouseScrolledValue3, double consumerLimit) {
      return this.previewRail.canMaxAmount(mouseScrolledValue, amountMaxForDouble, consumerLimit);
   }

   private static void handleScaleFactor(Minecraft client) {
      if (!(client.screen instanceof ScreenGuiApi)) {
         Window window = client.getWindow();
         int calculateScaleFactor = window.calculateScale(client.options.guiScale().get(), client.isEnforceUnicode());
         if (calculateScaleFactor != window.getGuiScale()) {
            client.resizeDisplay();
         }
      }
   }

   @Override
   public boolean isPauseScreen() {
      return false;
   }

   protected void updateMatrixStack3() {
   }

   @Override
   protected void init() {
      if (!this.hasInitialized) {
         this.hasInitialized = true;
         if (this.getScaleFactor() != this.minecraft.getWindow().getGuiScale()) {
            this.minecraft.resizeDisplay();
            return;
         }
      }

      this.previewRail.updateMax();
      if (this.isScreenFlag() && (this.currentScreen.width != this.width || this.currentScreen.height != this.height)) {
         try {
            this.currentScreen.resize(this.width, this.height);
         } catch (Throwable e) {
            this.handleContextDraw(e);
         }
      }

      if (!this.guiClickActive) {
         this.guiClickActive = true;
         this.previewRail.handleFlagTime(this.isScreenFlag());
         ClientSounds.updateCardOpen();
         this.updateTimeMax();
      }
   }

   private void handleContextDraw(Throwable throwable) {
      contextDrawActive = true;
      this.drawContext = null;
   }
}

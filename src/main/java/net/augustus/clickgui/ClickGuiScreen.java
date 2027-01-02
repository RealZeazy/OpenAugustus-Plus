package net.augustus.clickgui;

import net.augustus.ClientManagers;
import net.augustus.clickgui.components.TextFieldComponent;
import net.augustus.events.listeners.GuiScaleListener;
import net.augustus.events.listeners.RenderGuiBackgroundListener;
import net.augustus.modules.Module;
import net.augustus.modules.render.ClickGui;
import net.augustus.render.RenderUtil;
import net.augustus.render.WindowFadeRenderer;
import net.augustus.settings.BlurShadowSettings;
import net.augustus.ui.UiIconResources;
import net.augustus.ui.config.ConfigSystemPanel;
import net.augustus.ui.irc.IrcChatPanel;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.render.BlurShadowManager;
import net.augustus.utils.render.ColorUtil;
import net.augustus.utils.render.GlStateSaver;
import net.augustus.utils.render.ShaderRenderPass;
import net.augustus.utils.shader.RoundRectShader;
import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiButton;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public class ClickGuiScreen extends GuiScreen {
   private static final int DOCK_SLOT_WIDTH = 44;
   private static final int DOCK_HEIGHT = 37;
   private static final int DOCK_PADDING = 6;
   private static final int DOCK_ICON_SIZE = 36;
   private static final int NEW_DOCK_SLOT = 38;
   private static final int NEW_DOCK_PADDING = 5;
   private static final int NEW_DOCK_GAP = 2;
   private static final int NEW_DOCK_TOP = 8;
   private static final int NEW_DOCK_RADIUS = 15;
   private static final int NEW_DOCK_BG = 0xFF232222;
   private static final int NEW_DOCK_ACTIVE_BG = 0xFF1F3544;
   private static final int NEW_DOCK_ACCENT = 0xFF52AEEB;
   private static final int NEW_DOCK_TEXT = 0xFFC2C4C6;
   private static final Map<Integer, Float> NEW_DOCK_HOVER = new HashMap<>();
   private static final Map<Integer, Float> NEW_DOCK_OPEN = new HashMap<>();
   private static final Map<Integer, Float> NEW_DOCK_SELECTED = new HashMap<>();
   private static long newDockLastFrameNanos;
   private int centerX;
   private final GlStateSaver glStateSaver2;
   private final MainClickGuiWindow mainWindow;
   private int centerY;
   private int framebufferHeight;
   private ClickGuiWindow activeWindow;
   private int framebufferWidth;
   public static boolean configEditable = true;
   private final ConfigSystemPanel configPanel;
   private final IrcChatPanel ircPanel;
   public static boolean protectedConfigCreator = false;
   private final ClickGuiWindow[] dockWindows;
   private final String[] dockTitles;
   private final ResourceLocation[] dockIcons;
   private final List<ClickGuiWindow> windowOrder;
   private boolean closingScreen;
   private float screenProgress;
   private long lastScreenAnimationTime = System.currentTimeMillis();

   private boolean isMouseOver(int n, int n2, int n3, int n4, int n5, int n6) {
      return n5 >= n && n6 >= n2 && n5 < n + n3 && n6 < n2 + n4;
   }

   private boolean isOverWindow(ClickGuiWindow window, int mouseX, int mouseY) {
      return window.isVisible() && this.isMouseOver(window.getX(), window.getY(), window.getWidth(), window.getHeight(), mouseX, mouseY);
   }

   private boolean isOverOpenWindow(int mouseX, int mouseY) {
      for (ClickGuiWindow window : this.dockWindows) {
         if (this.isOverWindow(window, mouseX, mouseY)) {
            return true;
         }
      }

      return false;
   }

   private ClickGuiWindow getTopWindowAt(int mouseX, int mouseY) {
      for (int i = this.windowOrder.size() - 1; i >= 0; i--) {
         ClickGuiWindow window = this.windowOrder.get(i);
         if (this.isOverWindow(window, mouseX, mouseY)) {
            return window;
         }
      }

      return null;
   }

   private void setActiveWindow(ClickGuiWindow window) {
      this.activeWindow = window;
      if (window != null) {
         this.windowOrder.remove(window);
         this.windowOrder.add(window);
      }
   }

   private boolean isAnyVisibleWindowFullScreen() {
      for (ClickGuiWindow window : this.dockWindows) {
         if (window.isFullScreen() && window.isVisible()) {
            return true;
         }
      }

      return false;
   }

   private int getDockContentWidth() {
      return DOCK_SLOT_WIDTH * this.dockWindows.length;
   }

   private int getDockLeft() {
      return this.centerX - this.getDockContentWidth() / 2 - DOCK_PADDING;
   }

   private int getDockRight() {
      return this.centerX + this.getDockContentWidth() / 2 + DOCK_PADDING;
   }

   private int getSlotLeft(int index) {
      return index == 0 ? this.getDockLeft() : this.centerX - this.getDockContentWidth() / 2 + index * DOCK_SLOT_WIDTH;
   }

   private int getSlotRight(int index) {
      return index == this.dockWindows.length - 1 ? this.getDockRight() : this.centerX - this.getDockContentWidth() / 2 + (index + 1) * DOCK_SLOT_WIDTH;
   }

   private int getDockButtonAt(int mouseX, int mouseY) {
      for (int i = 0; i < this.dockWindows.length; i++) {
         int left = this.getSlotLeft(i);
         if (this.isMouseOver(left, 0, this.getSlotRight(i) - left, DOCK_HEIGHT + DOCK_PADDING, mouseX, mouseY)) {
            return i;
         }
      }

      return -1;
   }

   private int getNewDockWidth() {
      int count = this.dockWindows.length;
      return count * NEW_DOCK_SLOT + Math.max(0, count - 1) * NEW_DOCK_GAP + NEW_DOCK_PADDING * 2;
   }

   private int getNewDockHeight() {
      return NEW_DOCK_SLOT + NEW_DOCK_PADDING * 2;
   }

   private int getNewDockLeft() {
      return this.centerX - this.getNewDockWidth() / 2;
   }

   private int getNewDockTop() {
      return NEW_DOCK_TOP;
   }

   private int getNewDockSlotLeft(int index) {
      return this.getNewDockLeft() + NEW_DOCK_PADDING + index * (NEW_DOCK_SLOT + NEW_DOCK_GAP);
   }

   private int getNewDockSlotTop() {
      return this.getNewDockTop() + NEW_DOCK_PADDING;
   }

   private int getNewDockButtonAt(int mouseX, int mouseY) {
      int top = this.getNewDockSlotTop();
      for (int i = 0; i < this.dockWindows.length; i++) {
         int left = this.getNewDockSlotLeft(i);
         if (this.isMouseOver(left, top, NEW_DOCK_SLOT, NEW_DOCK_SLOT, mouseX, mouseY)) {
            return i;
         }
      }

      return -1;
   }

   private int getNewDockSelectedIndex() {
      if (this.activeWindow != null && this.activeWindow.isVisible()) {
         for (int i = 0; i < this.dockWindows.length; i++) {
            if (this.dockWindows[i] == this.activeWindow) {
               return i;
            }
         }
      }

      if (this.mainWindow.isVisible()) {
         return 0;
      }

      for (int i = 0; i < this.dockWindows.length; i++) {
         if (this.dockWindows[i].isVisible()) {
            return i;
         }
      }

      return -1;
   }

   private static float approachDockValue(float current, float target, float factor) {
      float next = current + (target - current) * factor;
      return Math.abs(target - next) < 0.002F ? target : next;
   }

   private static int withDockAlpha(int color, float alpha) {
      int a = (int)((float)(color >> 24 & 255) * Math.max(0.0F, Math.min(1.0F, alpha)));
      if (a <= 0) {
         return 0;
      }

      return a << 24 | color & 16777215;
   }

   private static int mixDockColor(int from, int to, float t) {
      t = Math.max(0.0F, Math.min(1.0F, t));
      int a = (int)((float)(from >> 24 & 255) + (float)((to >> 24 & 255) - (from >> 24 & 255)) * t);
      int r = (int)((float)(from >> 16 & 255) + (float)((to >> 16 & 255) - (from >> 16 & 255)) * t);
      int g = (int)((float)(from >> 8 & 255) + (float)((to >> 8 & 255) - (from >> 8 & 255)) * t);
      int b = (int)((float)(from & 255) + (float)((to & 255) - (from & 255)) * t);
      return a << 24 | r << 16 | g << 8 | b;
   }

   @Override
   public void handleKeyboardInput() throws IOException {
      this.mainWindow.handleKeyboardInput();
      this.configPanel.handleKeyboardInput();
      this.ircPanel.handleKeyboardInput();
      super.handleKeyboardInput();
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (this.closingScreen) {
         if (keyCode == 1) {
            this.finishClose();
         }

         return;
      }

      if (this.ircPanel.isInputFocused()) {
         this.ircPanel.keyTyped(typedChar, keyCode);
         return;
      }

      if (this.mainWindow.isNewValueEditing()) {
         this.mainWindow.editingKeyTyped(typedChar, keyCode);
         return;
      }

      if (this.mainWindow.isSearchFocused()) {
         // The search field owns the keyboard while it is focused, so typing never closes the GUI
         // or leaks into the setting fields. Escape clears the query first, then leaves the field.
         this.mainWindow.searchKeyTyped(typedChar, keyCode);
         return;
      }

      if ((!this.mainWindow.isAnyModuleBindingKey() || keyCode != 1) && (keyCode != 28 && keyCode != 156 && keyCode != 1 || !this.mainWindow.isAnySettingFocused())) {
         if (keyCode == 1 && ClientManagers.moduleManager.clickGui.animation.getValue()) {
            this.closingScreen = true;
         } else {
            super.keyTyped(typedChar, keyCode);
         }
      }

      this.mainWindow.keyTyped(typedChar, keyCode);
      this.configPanel.keyTyped(typedChar, keyCode);
   }

   public void openMainWindowWithConfigPreview(Module module, String configName, String subDirectory) {
      boolean wasVisible = this.mainWindow.isVisible();
      this.mainWindow.openConfigPreview(module, configName, subDirectory);
      this.mainWindow.openWindow();
      this.mainWindow.closed = false;
      if (!wasVisible) {
         this.mainWindow.restartOpenAnimation();
      }
      this.setActiveWindow(this.mainWindow);
   }

   public ConfigSystemPanel getConfigPanel() {
      return this.configPanel;
   }

   public MainClickGuiWindow getMainWindow() {
      return this.mainWindow;
   }

   public IrcChatPanel getIrcPanel() {
      return this.ircPanel;
   }

   @Override
   public void initGui() {
      super.initGui();
      this.allowUserInput = true;
      // Only pull windows back that actually ended up outside the reachable area. Resetting every
      // window (and closing the Configs/IRC panels) as soon as one coordinate was negative threw
      // away the layout the user arranged every time the GUI was re-opened.
      int framebufferWidth = Math.max(1, this.mc.getFramebuffer().framebufferWidth);
      int framebufferHeight = Math.max(1, this.mc.getFramebuffer().framebufferHeight);
      for (ClickGuiWindow window : this.dockWindows) {
         window.clampToScreen(framebufferWidth, framebufferHeight);
      }

      for (ClickGuiWindow window : this.dockWindows) {
         window.restartOpenAnimation();
      }

      this.closingScreen = false;
      this.screenProgress = 0.0F;
      this.lastScreenAnimationTime = System.currentTimeMillis();
      this.activeWindow = null;
      WindowFadeRenderer.clearAllSnapshots();
      GuiScreen.NO_TOGGLE_SCREENS.add(Minecraft.getMinecraft().currentScreen);
   }

   private void captureClosingSnapshots(int mouseX, int mouseY, float partialTicks) {
      if (!WindowFadeRenderer.canUseSnapshots()) {
         return;
      }

      for (ClickGuiWindow window : this.dockWindows) {
         if (!(window instanceof MainClickGuiWindow)) {
            continue;
         }

         boolean closing = this.closingScreen || !window.isVisible();
         if (!closing) {
            WindowFadeRenderer.clearSnapshot(window);
         } else if (window.isRendered() && !WindowFadeRenderer.hasSnapshot(window)) {
            int captureX = window.getX();
            int captureY = window.getY();
            WindowFadeRenderer.captureSnapshot(window, 1.0F, captureX, captureY, () -> window.drawWindow(mouseX, mouseY, partialTicks));
         }
      }
   }

   @Override
   public void drawScreen(int mouseX, int mouseY, float partialTicks) {
      this.updateScreenAnimation();
      if (this.closingScreen && this.screenProgress <= 0.0F) {
         this.finishClose();
         return;
      }

      this.glStateSaver2.setAlpha(false);
      TextFieldComponent.anyFieldFocused = false;
      BlurShadowManager.disableGuiLayer();
      ScaledResolution sr = new ScaledResolution(this.mc);
      boolean anyVisible = false;
      for (ClickGuiWindow window : this.dockWindows) {
         window.updateOpenAnimation(this.closingScreen);
         anyVisible |= window.isRendered();
         if (!window.isRendered()) {
            WindowFadeRenderer.clearSnapshot(window);
         }
      }

      this.captureClosingSnapshots(mouseX, mouseY, partialTicks);
      if (anyVisible) {
         RenderGuiBackgroundListener.onRenderGuiBackground2(this);
      }

      int n = mouseX;
      int n2 = mouseY;
      int scaledMouseX = mouseX * sr.getScaleFactor();
      int scaledMouseY = mouseY * sr.getScaleFactor();
      this.framebufferWidth = this.mc.getFramebuffer().framebufferWidth;
      this.framebufferHeight = this.mc.getFramebuffer().framebufferHeight;
      this.centerX = (int)((float)this.framebufferWidth / 2.0F);
      this.centerY = (int)((float)this.framebufferHeight / 2.0F);
      boolean newGuiMode = ClientManagers.moduleManager.clickGui.isNewGuiMode();
      if (!this.isAnyVisibleWindowFullScreen()) {
         float dockAlpha = ClientManagers.moduleManager.clickGui.animationFade.getValue()
            ? ClickGuiWindow.easeFade(this.screenProgress, !this.closingScreen)
            : 1.0F;
         if (newGuiMode) {
            WindowFadeRenderer.render(
               dockAlpha,
               this.getNewDockLeft(),
               Math.max(0, this.getNewDockTop() - 4),
               this.getNewDockWidth(),
               this.getNewDockHeight() + 8,
               () -> this.drawNewDock(sr, scaledMouseX, scaledMouseY)
            );
         } else {
            WindowFadeRenderer.render(
               dockAlpha,
               this.getDockLeft(),
               0,
               this.getDockRight() - this.getDockLeft(),
               DOCK_HEIGHT + DOCK_PADDING + 2,
               () -> this.drawDock(sr, scaledMouseX, scaledMouseY)
            );
         }
      }

      if (this.activeWindow != null && this.activeWindow.isFullScreen() && this.activeWindow.isVisible()) {
         this.drawAnimatedWindow(this.activeWindow, n, n2, partialTicks);
      } else {
         for (ClickGuiWindow window : new ArrayList<>(this.windowOrder)) {
            this.drawAnimatedWindow(window, n, n2, partialTicks);
         }
      }

      BlurShadowManager.enableGuiLayer();
      this.glStateSaver2.restoreAlpha();
      super.drawScreen(n, n2, partialTicks);
   }

   private void drawDock(ScaledResolution sr, int mouseX, int mouseY) {
      GlStateManager.pushMatrix();
      GlStateManager.scale(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
      int hovered = this.closingScreen || this.isOverOpenWindow(mouseX, mouseY) ? -1 : this.getDockButtonAt(mouseX, mouseY);
      if (ClientManagers.moduleManager.clickGui.isClassicStyle()) {
         this.drawClassicDock(DOCK_PADDING, hovered);
      } else {
         this.drawModernDock(hovered);
      }

      for (int i = 0; i < this.dockWindows.length; i++) {
         int iconX = (this.getSlotLeft(i) + this.getSlotRight(i) - DOCK_ICON_SIZE) / 2;
         UiIconResources.drawIcon(this.dockIcons[i], iconX, (DOCK_HEIGHT + DOCK_PADDING - DOCK_ICON_SIZE) / 2, DOCK_ICON_SIZE, DOCK_ICON_SIZE, 1.0);
      }

      GlStateManager.popMatrix();
   }

   private void drawNewDock(ScaledResolution sr, int mouseX, int mouseY) {
      long now = System.nanoTime();
      float dt;
      if (newDockLastFrameNanos == 0L) {
         dt = 0.016F;
      } else {
         dt = Math.max(0.004F, Math.min(0.05F, (float)(now - newDockLastFrameNanos) / 1.0E9F));
      }

      newDockLastFrameNanos = now;
      GlStateManager.pushMatrix();
      GlStateManager.scale(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
      int left = this.getNewDockLeft();
      int top = this.getNewDockTop();
      int width = this.getNewDockWidth();
      int height = this.getNewDockHeight();
      int hovered = this.closingScreen || this.isOverOpenWindow(mouseX, mouseY) ? -1 : this.getNewDockButtonAt(mouseX, mouseY);
      int selectedIndex = this.getNewDockSelectedIndex();
      float factor = (float)(1.0 - Math.exp(-17.0 * (double)dt));
      RoundRectShader shader = RoundRectShader.getInstance();
      ClickGui clickGui = ClientManagers.moduleManager.clickGui;
      float dockFadeAlpha = !clickGui.animationFade.getValue() || this.screenProgress >= 1.0F
         ? 1.0F
         : ClickGuiWindow.easeFade(this.screenProgress, !this.closingScreen);
      boolean dockFadeVisible = dockFadeAlpha > 0.0F;
      BlurShadowManager.enableOneShotPass(dockFadeVisible && clickGui.clickGui.isBlurActive(), dockFadeVisible && clickGui.clickGui.isShadowActive());
      BlurShadowManager.submitRenderTask(false, pass -> this.renderNewDockBackgroundPass(left, top, width, height, pass, dockFadeAlpha));

      for (int i = 0; i < this.dockWindows.length; i++) {
         float hoverTarget = i == hovered ? 1.0F : 0.0F;
         float openTarget = this.dockWindows[i].isVisible() ? 1.0F : 0.0F;
         float selectedTarget = i == selectedIndex ? 1.0F : 0.0F;
         NEW_DOCK_HOVER.put(i, approachDockValue(NEW_DOCK_HOVER.getOrDefault(i, 0.0F), hoverTarget, factor));
         NEW_DOCK_OPEN.put(i, approachDockValue(NEW_DOCK_OPEN.getOrDefault(i, 0.0F), openTarget, factor));
         NEW_DOCK_SELECTED.put(i, approachDockValue(NEW_DOCK_SELECTED.getOrDefault(i, 0.0F), selectedTarget, factor));
      }

      shader.drawRoundedOutline2(
         (float)left + 0.5F, (float)top + 0.5F, (float)width - 1.0F, (float)height - 1.0F, (float)NEW_DOCK_RADIUS - 0.5F, 1.0F, 0x26FFFFFF
      );
      shader.drawRoundedRect2(
         (float)(left + NEW_DOCK_RADIUS), (float)top + 1.0F, (float)(width - NEW_DOCK_RADIUS * 2), 1.2F, 0.6F, 0x0FFFFFFF
      );
      int slotTop = this.getNewDockSlotTop();

      for (int i = 0; i < this.dockWindows.length; i++) {
         int slotLeft = this.getNewDockSlotLeft(i);
         float hover = NEW_DOCK_HOVER.getOrDefault(i, 0.0F);
         float open = NEW_DOCK_OPEN.getOrDefault(i, 0.0F);
         float selected = NEW_DOCK_SELECTED.getOrDefault(i, 0.0F);
         if (hover > 0.01F) {
            float hoverAlpha = hover * (1.0F - 0.75F * selected);
            if (hoverAlpha > 0.01F) {
               shader.drawRoundedRect2((float)slotLeft, (float)slotTop, (float)NEW_DOCK_SLOT, (float)NEW_DOCK_SLOT, 10.0F, withDockAlpha(0x14FFFFFF, hoverAlpha));
            }
         }

         if (selected > 0.01F) {
            shader.drawRoundedRect2(
               (float)(slotLeft - 1), (float)(slotTop - 1), (float)(NEW_DOCK_SLOT + 2), (float)(NEW_DOCK_SLOT + 2), 11.0F, withDockAlpha(0xFF2F90D5, selected * 0.14F)
            );
            shader.drawRoundedRect2((float)slotLeft, (float)slotTop, (float)NEW_DOCK_SLOT, (float)NEW_DOCK_SLOT, 10.0F, withDockAlpha(NEW_DOCK_ACTIVE_BG, selected));
            shader.drawRoundedOutline2(
               (float)slotLeft + 0.5F, (float)slotTop + 0.5F, (float)NEW_DOCK_SLOT - 1.0F, (float)NEW_DOCK_SLOT - 1.0F, 9.5F, 1.3F, withDockAlpha(0xFF3F9AD4, selected * 0.95F)
            );
         }

         if (open > 0.01F) {
            float lineWidth = 6.0F + 9.0F * open;
            float lineX = (float)slotLeft + ((float)NEW_DOCK_SLOT - lineWidth) / 2.0F;
            shader.drawRoundedRect2(lineX, (float)slotTop + 4.5F, lineWidth, 2.4F, 1.2F, withDockAlpha(NEW_DOCK_ACCENT, open));
         }

         int openColor = mixDockColor(NEW_DOCK_TEXT, 0xFFEBEBEB, open);
         int hoverColor = mixDockColor(openColor, 0xFFFFFFFF, hover * 0.8F);
         int iconColor = mixDockColor(hoverColor, NEW_DOCK_ACCENT, selected);
         float iconScale = 1.0F + 0.07F * hover + 0.045F * selected;
         float iconCenterX = (float)slotLeft + (float)NEW_DOCK_SLOT / 2.0F;
         float iconCenterY = (float)slotTop + (float)NEW_DOCK_SLOT / 2.0F;
         this.drawNewDockIcon(i, iconCenterX, iconCenterY, iconColor, iconScale);
      }

      GlStateManager.popMatrix();
   }

   private void renderNewDockBackgroundPass(int left, int top, int width, int height, ShaderRenderPass pass, float alphaScale) {
      if (pass == ShaderRenderPass.SHADOW) {
         int shadowColor = ColorUtil.scaleAlpha(ClientManagers.moduleManager.clickGui.clickGui.resolveShadowColor(Color.black.getRGB()), alphaScale);
         RenderUtil.drawRoundedRect((float)left, (float)top, (float)(left + width), (float)(top + height), (float)NEW_DOCK_RADIUS, (byte)1, shadowColor);
      } else {
         RenderUtil.drawRoundedRect2(
            (float)left, (float)top, (float)(left + width), (float)(top + height), (float)NEW_DOCK_RADIUS, (byte)1, new Color(NEW_DOCK_BG)
         );
      }
   }

   private void drawNewDockIcon(int index, float centerX, float centerY, int color, float scale) {
      RoundRectShader shader = RoundRectShader.getInstance();
      if (index == 0) {
         float size = 8.0F * scale;
         float gap = 3.0F * scale;
         float total = size * 2.0F + gap;
         float startX = centerX - total / 2.0F;
         float startY = centerY - total / 2.0F;
         float radius = 2.4F * scale;
         float stroke = 1.55F * scale;
         shader.drawRoundedOutline2(startX, startY, size, size, radius, stroke, color);
         shader.drawRoundedOutline2(startX + size + gap, startY, size, size, radius, stroke, color);
         shader.drawRoundedOutline2(startX, startY + size + gap, size, size, radius, stroke, color);
         shader.drawRoundedOutline2(startX + size + gap, startY + size + gap, size, size, radius, stroke, color);
      } else if (index == 1) {
         float ringRadius = 7.0F * scale;
         shader.drawRoundedOutline2(centerX - ringRadius, centerY - ringRadius, ringRadius * 2.0F, ringRadius * 2.0F, ringRadius, 1.6F * scale, color);
         float innerRadius = 2.6F * scale;
         shader.drawRoundedOutline2(centerX - innerRadius, centerY - innerRadius, innerRadius * 2.0F, innerRadius * 2.0F, innerRadius, 1.5F * scale, color);

         for (int tooth = 0; tooth < 8; tooth++) {
            double angle = Math.PI / 4.0 * (double)tooth + Math.PI / 8.0;
            float cos = (float)Math.cos(angle);
            float sin = (float)Math.sin(angle);
            RenderUtil.drawLine2(
               (int)(centerX + cos * ringRadius * 0.96F),
               (int)(centerY + sin * ringRadius * 0.96F),
               (int)(centerX + cos * (ringRadius + 3.1F * scale)),
               (int)(centerY + sin * (ringRadius + 3.1F * scale)),
               2.1F * scale,
               color
            );
         }
      } else {
         float bubbleWidth = 17.0F * scale;
         float bubbleHeight = 13.0F * scale;
         float bubbleX = centerX - bubbleWidth / 2.0F;
         float bubbleY = centerY - bubbleHeight / 2.0F - 1.5F * scale;
         shader.drawRoundedOutline2(bubbleX, bubbleY, bubbleWidth, bubbleHeight, 4.0F * scale, 1.6F * scale, color);
         RenderUtil.drawLine2((int)(bubbleX + 4.8F * scale), (int)(bubbleY + bubbleHeight - 0.3F), (int)(bubbleX + 3.1F * scale), (int)(bubbleY + bubbleHeight + 4.1F * scale), 1.6F * scale, color);
         RenderUtil.drawLine2((int)(bubbleX + 3.1F * scale), (int)(bubbleY + bubbleHeight + 4.1F * scale), (int)(bubbleX + 8.5F * scale), (int)(bubbleY + bubbleHeight - 0.3F), 1.6F * scale, color);
         RenderUtil.drawLine2((int)(bubbleX + 5.0F * scale), (int)(bubbleY + 4.4F * scale), (int)(bubbleX + bubbleWidth - 5.0F * scale), (int)(bubbleY + 4.4F * scale), 1.45F * scale, color);
         RenderUtil.drawLine2((int)(bubbleX + 5.0F * scale), (int)(bubbleY + 8.0F * scale), (int)(bubbleX + bubbleWidth - 8.0F * scale), (int)(bubbleY + 8.0F * scale), 1.45F * scale, color);
      }
   }

   private void updateScreenAnimation() {
      long now = System.currentTimeMillis();
      float elapsed = (float)Math.min(50L, now - this.lastScreenAnimationTime);
      this.lastScreenAnimationTime = now;
      ClickGui clickGui = ClientManagers.moduleManager.clickGui;
      if (!clickGui.animation.getValue()) {
         this.screenProgress = this.closingScreen ? 0.0F : 1.0F;
      } else if (this.closingScreen) {
         this.screenProgress = Math.max(0.0F, this.screenProgress - elapsed / (float)Math.max(1.0, clickGui.animationCloseDuration.getValue()));
      } else {
         this.screenProgress = Math.min(1.0F, this.screenProgress + elapsed / (float)Math.max(1.0, clickGui.animationOpenDuration.getValue()));
      }
   }

   private void finishClose() {
      this.closingScreen = false;
      WindowFadeRenderer.clearAllSnapshots();
      this.mc.displayGuiScreen(this.parentScreen);
      if (this.mc.currentScreen == null) {
         this.mc.setIngameFocus();
      }
   }

   private void drawAnimatedWindow(ClickGuiWindow window, int mouseX, int mouseY, float partialTicks) {
      if (!window.isRendered() || this.closingScreen && window.getOpenProgress() <= 0.0F) {
         return;
      }

      if (window instanceof MainClickGuiWindow && WindowFadeRenderer.hasSnapshot(window)) {
         float fadeAlpha = window.getFadeAlpha();
         if (fadeAlpha <= 0.001F) {
            return;
         }

         window.queueBackgroundEffects(fadeAlpha);
         WindowFadeRenderer.renderSnapshot(window, fadeAlpha, window.getX(), window.getY(), window.getWidth(), window.getHeight());
         return;
      }

      if (!window.isAnimating()) {
         window.drawWindow(mouseX, mouseY, partialTicks);
         return;
      }

      WindowFadeRenderer.render(
         window.getFadeAlpha(), window.getX(), window.getY(), window.getWidth(), window.getHeight(), () -> window.drawWindow(mouseX, mouseY, partialTicks)
      );
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      this.mainWindow.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      this.configPanel.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      this.ircPanel.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
   }

   private void drawModernDock(int hovered) {
      int face = 0xFF000000 | ClientManagers.moduleManager.clickGui.headerColor.getColorInt((byte)0);
      int hover = new Color(237, 66, 69).getRGB();
      float left = (float)this.getDockLeft();
      float width = (float)(this.getDockRight() - this.getDockLeft());
      float height = (float)(DOCK_HEIGHT + DOCK_PADDING * 2);
      float radius = this.mainWindow.frameRadius();
      RoundRectShader.getInstance().drawButtonSurface(left, (float)(-DOCK_PADDING), width, height, 0.0F, radius, 1.0F, true, face, face);
      if (hovered >= 0) {
         GL11.glEnable(GL11.GL_SCISSOR_TEST);
         RenderUtil.scissorRectScaled((float)this.getSlotLeft(hovered), 0.0F, (float)this.getSlotRight(hovered), height, 1.0);
         RoundRectShader.getInstance().drawButtonSurface(left, (float)(-DOCK_PADDING), width, height, 0.0F, radius, 1.0F, false, hover, hover);
         GL11.glDisable(GL11.GL_SCISSOR_TEST);
      }
   }

   private void drawClassicDock(int n, int hovered) {
      ClickGui clickGui = ClientManagers.moduleManager.clickGui;
      int alpha = MathHelper.clamp_int((int)clickGui.alpha.getValue(), 0, 255);
      // Keep the dock's blur/shadow alive while the open/close animation is running instead of
      // only showing it once the screen has fully settled. Skip the first frame where the dock
      // itself is still fully transparent so no floating shadow appears. The shadow mask alpha
      // follows the dock fade so the shadow disappears together with the closing animation.
      float fadeAlpha = !clickGui.animationFade.getValue() || this.screenProgress >= 1.0F ? 1.0F : ClickGuiWindow.easeFade(this.screenProgress, !this.closingScreen);
      boolean fadeVisible = fadeAlpha > 0.0F;
      BlurShadowManager.enableOneShotPass(fadeVisible && clickGui.clickGui.isBlurActive(), fadeVisible && clickGui.clickGui.isShadowActive());
      BlurShadowManager.submitRenderTask(false, shaderRenderPass -> this.renderDockBackgroundPass(n, shaderRenderPass, fadeAlpha));
      if (hovered >= 0) {
         boolean first = hovered == 0;
         boolean last = hovered == this.dockWindows.length - 1;
         RenderUtil.drawRoundedRect2(
            (float)this.getSlotLeft(hovered), 0.0F, (float)this.getSlotRight(hovered), (float)(DOCK_HEIGHT + n), (float)n, 1, false, false, first, last, new Color(237, 66, 69, alpha)
         );
      }

      if (clickGui.outline.getValue()) {
         RenderUtil.drawRoundedRectOutline2(
            (float)this.getDockLeft(), (float)(-n), (float)this.getDockRight(), (float)(DOCK_HEIGHT + n), (float)n, 1, 1, new Color(40, 39, 39, alpha)
         );
      }
   }

   private void renderDockBackgroundPass(int n, ShaderRenderPass shaderRenderPass, float alphaScale) {
      if (shaderRenderPass == ShaderRenderPass.SHADOW) {
         int shadowColor = ColorUtil.scaleAlpha(ClientManagers.moduleManager.clickGui.clickGui.resolveShadowColor(Color.black.getRGB()), alphaScale);
         RenderUtil.drawRoundedRect((float)this.getDockLeft(), (float)(-n), (float)this.getDockRight(), (float)(DOCK_HEIGHT + n), (float)n, 1, shadowColor);
      } else {
         RenderUtil.drawRoundedRect2(
            (float)this.getDockLeft(), (float)(-n), (float)this.getDockRight(), (float)(DOCK_HEIGHT + n), (float)n, 1, new Color(40, 39, 39)
         );
      }
   }

   @Override
   public void actionPerformed(GuiButton button) throws IOException {
      super.actionPerformed(button);
      if (button.id == 1) {
         GuiScaleListener.onGuiScale2();
      }
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.closingScreen) {
         return;
      }

      super.mouseClicked(mouseX, mouseY, mouseButton);
      int n = mouseX;
      int n2 = mouseY;
      ScaledResolution sr = new ScaledResolution(this.mc);
      mouseX *= sr.getScaleFactor();
      mouseY *= sr.getScaleFactor();
      boolean newGuiMode = ClientManagers.moduleManager.clickGui.isNewGuiMode();
      ClickGuiWindow hoveredWindow = this.getTopWindowAt(mouseX, mouseY);
      if (hoveredWindow != null && hoveredWindow != this.mainWindow) {
         this.mainWindow.unfocusSearch();
      }

      if (hoveredWindow != null) {
         if (hoveredWindow != this.mainWindow) {
            this.mainWindow.finishNewValueEditing();
         }

         this.setActiveWindow(hoveredWindow);
      }

      if (this.activeWindow == null || !this.activeWindow.isVisible()) {
         List<ClickGuiWindow> visible = new ArrayList<>();
         for (ClickGuiWindow window : this.windowOrder) {
            if (window.isVisible()) {
               visible.add(window);
            }
         }

         if (visible.size() == 1 || this.activeWindow != null && !visible.isEmpty()) {
            this.setActiveWindow(visible.get(visible.size() - 1));
         }
      }

      if (this.activeWindow != this.ircPanel) {
         this.ircPanel.unfocusInput();
      }

      if (this.activeWindow != null) {
         this.activeWindow.mouseClicked(n, n2, mouseButton);
      }

      if (mouseButton == 0 && !this.isAnyVisibleWindowFullScreen()) {
         int index = newGuiMode ? this.getNewDockButtonAt(mouseX, mouseY) : this.getDockButtonAt(mouseX, mouseY);
         if (index >= 0 && !this.isOverOpenWindow(mouseX, mouseY)) {
            ClickGuiWindow window = this.dockWindows[index];
            if (window != this.mainWindow) {
               this.mainWindow.finishNewValueEditing();
            }

            window.toggleWindow(this.dockTitles[index]);
            this.setActiveWindow(window.isVisible() ? window : this.mainWindow);
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         }
      }
   }

   @Override
   public void updateScreen() {
      super.updateScreen();
      this.mainWindow.updatePanel();
   }

   public ClickGuiScreen() {
       super();
      this.mainWindow = new MainClickGuiWindow("ClickGui", -1, -1, 1154, 680);
      this.configPanel = (new ConfigSystemPanel("Configs", -1, -1, 872, 380)).initPanel();
      this.ircPanel = new IrcChatPanel("IRC Chat", -1, -1, 760, 460);
      this.dockWindows = new ClickGuiWindow[]{this.mainWindow, this.configPanel, this.ircPanel};
      this.dockTitles = new String[]{"ClickGui", "Configs", "IRC Chat"};
      this.dockIcons = new ResourceLocation[]{UiIconResources.AUGUSTUS_TEXTURE3, UiIconResources.AUGUSTUS_TEXTURE4, UiIconResources.IRC_CHAT_TEXTURE};
      this.windowOrder = new ArrayList<>();
      this.windowOrder.add(this.ircPanel);
      this.windowOrder.add(this.configPanel);
      this.windowOrder.add(this.mainWindow);
      this.glStateSaver2 = GlStateSaver.create();
      this.activeWindow = null;
      this.framebufferWidth = 0;
      this.framebufferHeight = 0;
      this.centerX = 0;
      this.centerY = 0;
   }

   public void setMc(Minecraft mc2) {
      this.mc = mc2;
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      this.mainWindow.mouseReleased(mouseX, mouseY, state);
      this.configPanel.mouseReleased(mouseX, mouseY, state);
      this.ircPanel.mouseReleased(mouseX, mouseY, state);
      super.mouseReleased(mouseX, mouseY, state);
   }

   @Override
   public void onGuiClosed() {
      this.mainWindow.onClose();
      this.configPanel.onClose();
      this.ircPanel.unfocusInput();
      // The window layout used to be written only on a clean client shutdown, so a crash or a
      // force close made the windows come back at the last saved (sometimes default) position.
      ClickGuiWindow.saveLayout(true);
      super.onGuiClosed();
   }

}

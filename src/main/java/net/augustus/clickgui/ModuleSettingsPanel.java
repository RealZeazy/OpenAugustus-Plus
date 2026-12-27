package net.augustus.clickgui;

import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.clickgui.components.TextFieldComponent;
import net.augustus.config.ClipboardConfigCodec;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.settings.DynamicSettingList;
import net.augustus.settings.Setting;
import net.augustus.ui.widgets.SmoothScrollBar;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.input.KeyboardInputUtil;
import java.io.IOException;
import java.util.List;
import net.augustus.modules.FeatureBase;
import net.augustus.modules.Module;
import net.augustus.modules.render.ClickGui;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.SettingNameManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

public class ModuleSettingsPanel {
   public interface ProfileClickHandler {
      void onProfileClick(Module module, int profileIndex, int mouseX, int mouseY);
   }

   private ProfileClickHandler profileClickHandler;
   private String headerActionLabel;
   private Runnable headerAction;
   private boolean profileButtonsEnabled = true;
   private int panelHeight;
   private int cornerRadius;
   public boolean horizontalScrollVisible = false;
   private boolean anySettingFocused;
   private int screenX;
   private int panelWidth;
   private Module currentModule;
   private CustomFontUtil settingFont;
   public boolean verticalScrollVisible = false;
   private final SmoothScrollBar horizontalScrollBar;
   private int screenY;
   private CustomFontUtil headerFont;
   private final SmoothScrollBar verticalScrollBar;
   private long panelAnimationStartMs;
   private long panelFrameTimeMs;
   private double panelFrameProgress;
   private boolean panelFrameAnimating;
   private static int activePanelScreenX;
   private static int activePanelScreenY;
   private static int activePanelContentTop;
   private static int activePanelWidth;
   private static int activePanelHeight;

   public static int getActivePanelScreenX() {
      return activePanelScreenX;
   }

   public static int getActivePanelScreenY() {
      return activePanelScreenY;
   }

   public static int getActivePanelContentTop() {
      return activePanelContentTop;
   }

   public static int getActivePanelWidth() {
      return activePanelWidth;
   }

   public static int getActivePanelHeight() {
      return activePanelHeight;
   }

   public void resetAnimation() {
      this.panelAnimationStartMs = System.currentTimeMillis();
      this.panelFrameTimeMs = 0L;
      this.panelFrameProgress = 0.0;
      this.panelFrameAnimating = false;
      if (this.currentModule != null) {
         for (Setting setting : (Iterable<Setting>)(this.currentModule.getSettings())) {
            if (setting instanceof SettingGroup) {
               ((SettingGroup)setting).restartOpenAnimation();
            }
         }
      }
   }

   public void beforeDraw(Module module) {
      if (module != null && module != this.currentModule) {
         this.currentModule = module;
         this.resetAnimation();
      } else if (module != null) {
         this.currentModule = module;
      }

      if (this.panelAnimationStartMs == 0L) {
         this.panelAnimationStartMs = System.currentTimeMillis();
      }

      long now = System.currentTimeMillis();
      ClickGui gui = GuiAnimations.clickGui();
      boolean enabled = gui != null && gui.anim(gui.settingsAnimations);
      double duration = (gui == null ? 240.0 : gui.settingsDuration.getValue()) / (gui == null ? 1.0 : gui.animSpeed(null));
      this.panelFrameProgress = enabled ? GuiAnimations.progress(this.panelAnimationStartMs, duration, now) : 1.0;
      this.panelFrameAnimating = enabled && this.panelFrameProgress < 1.0;
      this.panelFrameTimeMs = now;
   }

   public boolean isAnimating() {
      ClickGui gui = GuiAnimations.clickGui();
      return this.panelFrameAnimating && gui != null && gui.anim(gui.settingsAnimations);
   }

   private void applyPanelAnimation(String mode, double progress, double eased, double remaining, int width, int height) {
      if (mode.equals("Scale")) {
         float scale = 0.86F + 0.14F * (float)eased;
         GL11.glTranslatef((float)width / 2.0F, (float)height / 2.0F, 0.0F);
         GL11.glScalef(scale, scale, 1.0F);
         GL11.glTranslatef(-(float)width / 2.0F, -(float)height / 2.0F, 0.0F);
         return;
      }

      if (mode.equals("Pop")) {
         float scale = 0.72F + 0.28F * (float)GuiAnimations.easeOutBack(progress);
         GL11.glTranslatef((float)width / 2.0F, (float)height / 2.0F, 0.0F);
         GL11.glScalef(scale, scale, 1.0F);
         GL11.glTranslatef(-(float)width / 2.0F, -(float)height / 2.0F, 0.0F);
         return;
      }

      if (mode.equals("Rotate")) {
         float scale = 0.94F + 0.06F * (float)eased;
         GL11.glTranslatef((float)width / 2.0F, (float)height / 2.0F, 0.0F);
         GL11.glRotatef(-12.0F * (float)remaining, 0.0F, 0.0F, 1.0F);
         GL11.glScalef(scale, scale, 1.0F);
         GL11.glTranslatef(-(float)width / 2.0F, -(float)height / 2.0F, 0.0F);
         return;
      }

      Minecraft minecraft = Minecraft.getMinecraft();
      double offsetX = 0.0;
      double offsetY = 0.0;
      if (mode.equals("Left")) {
         offsetX = (-(double)this.screenX - width - 16.0) * remaining;
      } else if (mode.equals("Right")) {
         offsetX = (minecraft.displayWidth - this.screenX + 16.0) * remaining;
      } else if (mode.equals("Down")) {
         offsetY = (minecraft.displayHeight - this.screenY + 16.0) * remaining;
      } else {
         offsetY = (-(double)this.screenY - height - 16.0) * remaining;
      }

      GL11.glTranslatef((float)Math.round(offsetX), (float)Math.round(offsetY), 0.0F);
   }

   public void setProfileClickHandler(ProfileClickHandler handler) {
      this.profileClickHandler = handler;
   }

   public void setProfileButtonsEnabled(boolean flag) {
      this.profileButtonsEnabled = flag;
   }

   public void setHeaderAction(String label, Runnable action) {
      this.headerActionLabel = label;
      this.headerAction = action;
   }

   private String getHeaderActionLabel() {
      return this.headerActionLabel != null ? this.headerActionLabel : SettingNameManager.translate("Reset");
   }

   private int getHeaderActionLabelWidth() {
      return (int)Math.ceil((double)this.settingFont.getStringWidth(this.getHeaderActionLabel()));
   }

   private int getHeaderActionX() {
      return this.panelWidth - 8 - this.getHeaderActionLabelWidth();
   }

   private boolean isHeaderActionHovered(int mouseX, int mouseY) {
      int labelWidth = this.getHeaderActionLabelWidth();
      return RenderUtil.isHovered((float)(this.getHeaderActionX() - 4), 4.0F, (float)(labelWidth + 8), 17.0F, mouseX, mouseY);
   }

   public ModuleSettingsPanel() {
      this.currentModule = Augustus.getInstance().getModuleManager().velocity;
      this.anySettingFocused = false;
      this.settingFont = FontManager.consolas30;
      this.headerFont = FontManager.esp32;
      this.verticalScrollBar = new SmoothScrollBar();
      this.horizontalScrollBar = new SmoothScrollBar();
   }

   public void handleScrollBarClick(int n, int n2, int n3) throws IOException {
      this.verticalScrollBar.mouseClicked(n, n2, n3);
      this.horizontalScrollBar.mouseClicked(n, n2, n3);
   }

   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.handleProfileButtonClick(this.currentModule, mouseX, mouseY, mouseButton)) {
         return;
      }
      if (this.isHeaderActionHovered(mouseX, mouseY)) {
         if (this.headerAction != null) {
            this.headerAction.run();
         } else {
            for (Setting setting : (Iterable<Setting>)(Augustus.getInstance().getSettingManager().getSettings())) {
               if (setting.getParentModule() == this.currentModule) {
                  setting.resetToDefault();
               }
            }
         }
      } else {
         this.currentModule.handleSettingsMouseClick(mouseX, mouseY, mouseButton);
         int n = this.getSettingsContentTop();

         for (Setting setting2 : (Iterable<Setting>)(this.currentModule.getSettings())) {
            setting2.setCachedVisible(setting2.isVisible());
            if (setting2.isVisible() && setting2.isCachedVisible()) {
               if (!setting2.isVisualOnly() && this.currentModule.isLoadFromConfig() && !Augustus.getInstance().isConfigEditingEnabled()) {
                  Augustus.getInstance().getClass();
               } else {
                  int n2 = n + this.currentModule.getScrollOffsetY();
                  if (n2 + setting2.getHeight() > -20 && n2 < this.panelHeight + 20) {
                     if (setting2.mouseClicked(mouseX, mouseY, mouseButton)) {
                        break;
                     }
                  }

                  n += setting2.getHeight();
               }
            }
         }
      }
   }

   private int getSettingsContentTop() {
      return (int)(this.headerFont.getFontHeight() + 7.0F + this.settingFont.getFontHeight() + 9.0F);
   }

   public void drawPanel(int n, int n2, int n3, int n4, int n5, int n6, int n7, Module module, boolean flag) {
      if (module != null && module != this.currentModule) {
         this.currentModule = module;
         this.resetAnimation();
      } else if (module != null) {
         this.currentModule = module;
      }

      if (this.panelAnimationStartMs == 0L) {
         this.panelAnimationStartMs = System.currentTimeMillis();
      }

      if (this.panelFrameTimeMs == 0L) {
         this.beforeDraw(module);
      }

      this.screenX = n5;
      this.screenY = n6;
      this.panelWidth = n3;
      this.panelHeight = n4;
      this.cornerRadius = n7;
      ClickGui gui = GuiAnimations.clickGui();
      boolean settingsAnim = gui != null && gui.anim(gui.settingsAnimations);
      double panelProgress = settingsAnim ? this.panelFrameProgress : 1.0;
      boolean panelAnimating = settingsAnim && this.panelFrameAnimating;
      String animationMode = gui == null || gui.settingsAnimation.getSelectedValue() == null ? "Up" : gui.settingsAnimation.getSelectedValue();
      double panelEased = GuiAnimations.easeOutCubic(panelProgress);
      double panelRemaining = 1.0 - panelEased;
      GL11.glPushMatrix();
      if (panelAnimating) {
         this.applyPanelAnimation(animationMode, panelProgress, panelEased, panelRemaining, n3, n4);
      }

      String str = module.getName2() + ":";
      int colorInt = ClientManagers.moduleManager.clickGui.hoverTextColor.getColorInt((byte)0);
      this.headerFont.drawString(str, 0.0, 6.0, colorInt);
      this.drawProfileButtons(module, n, n2, n3);
      String headerActionLabel = this.getHeaderActionLabel();
      int headerActionLabelWidth = this.getHeaderActionLabelWidth();
      int headerActionX = this.getHeaderActionX();
      int hoveredColor = RenderUtil.getHoveredColor(ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0), 0.2, n, n2, headerActionX - 4, 4, headerActionLabelWidth + 8, 17);
      this.settingFont.drawString(headerActionLabel, (double)headerActionX, 4.0, hoveredColor);
      int n10 = module.renderSettingsHeader((byte)0, (int)(this.headerFont.getFontHeight() + 10.0F), n, n2, this.settingFont, flag);
      int n11 = this.getSettingsContentTop();
      activePanelScreenX = this.screenX;
      activePanelScreenY = this.screenY;
      activePanelContentTop = n11;
      activePanelWidth = n3;
      activePanelHeight = n4;
      RenderUtil.scissorRectScaled(
         (float)(this.screenX - 3), (float)(this.screenY + n11 - 5), (float)(this.screenX + n3), (float)(this.screenY + this.panelHeight), 1.0
      );
      int n12 = n11;
      long animationNow = this.panelFrameTimeMs != 0L ? this.panelFrameTimeMs : System.currentTimeMillis();
      double settingDelay = gui == null ? 15.0 : Math.max(0.0, gui.settingsDelay.getValue());
      double settingSpeed = gui == null ? 1.0 : gui.animSpeed(null);
      int settingIndex = 0;

      for (Setting setting : (Iterable<Setting>)(module.getSettings())) {
         setting.setCachedVisible(setting.isVisible());
         if (setting.isVisible() && setting.isCachedVisible() && (setting.isVisualOnly() || !module.isLoadFromConfig() || Augustus.getInstance().isConfigEditingEnabled())) {
            int settingOffsetX = 0;
            int settingOffsetY = 0;
            if (settingsAnim) {
               double elapsed = (double)(animationNow - this.panelAnimationStartMs) - (double)settingIndex * settingDelay;
               double duration = Math.max(1.0, 170.0 * (gui == null ? 240.0 : gui.settingsDuration.getValue()) / 240.0) / settingSpeed;
               double remaining = 1.0 - GuiAnimations.easeOutCubic(elapsed / duration);
               if (animationMode.equals("Left")) {
                  settingOffsetX = -(int)Math.round(12.0 * remaining);
               } else if (animationMode.equals("Right")) {
                  settingOffsetX = (int)Math.round(12.0 * remaining);
               } else if (animationMode.equals("Down")) {
                  settingOffsetY = (int)Math.round(9.0 * remaining);
               } else if (animationMode.equals("Up")) {
                  settingOffsetY = -(int)Math.round(9.0 * remaining);
               } else {
                  settingOffsetY = (int)Math.round(5.0 * remaining);
               }
            }

            int n13 = n12 + module.getScrollOffsetY();
            boolean flag2 = n13 + setting.getHeight() > -20 && n13 < n4 + 20;
            setting.render(n, n2, module.getScrollOffsetX() + settingOffsetX, n13 + settingOffsetY, n3, n4, this.settingFont, flag2);
            n12 += setting.getHeight();
            settingIndex++;
            int stableContentWidth = setting.getContentWidth() - settingOffsetX;
            if (n10 < stableContentWidth) {
               n10 = stableContentWidth;
            }
         }
      }

      for (Setting setting2 : (Iterable<Setting>)(module.getSettings())) {
         if (setting2.isVisible() && setting2.isCachedVisible() && (setting2.isVisualOnly() || !module.isLoadFromConfig() || Augustus.getInstance().isConfigEditingEnabled())) {
            setting2.renderTooltip();
         }
      }

      this.anySettingFocused = false;
      this.checkFocusedSettings(module.getSettings());
      // Scrollbars stay fixed in the panel instead of moving with the panel/settings animation.
      GL11.glPopMatrix();
      RenderUtil.scissorRectScaled((float)this.screenX, (float)(this.screenY + n11 - 5), (float)(this.screenX + n3), (float)(this.screenY + this.panelHeight), 1.0);
      int colorInt2 = ClientManagers.moduleManager.clickGui.headerColor.getColorInt((byte)0);
      this.verticalScrollVisible = this.verticalScrollBar.drawVerticalBar(n3 - 10, n11, n3, n4, n11 - module.getScrollOffsetY(), n12, colorInt2);
      int n20 = n4 - 10;
      int n21 = -module.getScrollOffsetX();
      this.horizontalScrollVisible = this.horizontalScrollBar.drawHorizontalBar((byte)0, n20, n3, n4, n21, n10, colorInt2);
      n21 = module.getScrollOffsetY();
      module.setScrollOffsetY(
         this.verticalScrollBar.updateScrollOffset(n12, n11, n4, n21, (byte)0, (byte)0, n3, this.horizontalScrollVisible ? n4 - 50 : n4, n, n2)
      );
      n21 = module.getScrollOffsetX();
      module.setScrollOffsetX(
         this.horizontalScrollBar.updateScrollOffset(n10, (byte)0, n3, n21, (byte)0, this.verticalScrollVisible ? n4 - 50 : (byte)0, n3, n4, n, n2)
      );
   }

   public boolean isAnySettingFocused() {
      return this.anySettingFocused;
   }

   private void drawProfileButtons(Module module, int mouseX, int mouseY, int panelWidth) {
      if (!this.profileButtonsEnabled || module == null || module.getProfileCount() <= 1) {
         return;
      }
      int px = (int)this.headerFont.getStringWidth(module.getName2() + ":") + 10;
      int maxRight = panelWidth - this.getHeaderActionLabelWidth() - 22;
      int py = 4;
      int active = module.getActiveProfile();
      int activeColor = ClientManagers.moduleManager.clickGui.hoverTextColor.getColorInt((byte)0);
      int baseColor = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
      for (int i = 0; i < module.getProfileCount(); i++) {
         String label = Module.getProfileName(i);
         int width = (int)Math.ceil((double)this.settingFont.getStringWidth(label)) + 4;
         if (px + width > maxRight) {
            break;
         }
         int color = i == active ? activeColor : baseColor;
         if (RenderUtil.isHovered((float)(px - 2), (float)(py - 2), (float)(width + 4), 18.0F, mouseX, mouseY)) {
            color = RenderUtil.adjustColorBrightness(color, 0.2);
         }
         this.settingFont.drawString(label, (double)px, (double)py, color);
         if (i == active) {
            RenderUtil.drawLine2(px, py + (int)this.settingFont.getFontHeight(), px + width - 4, py + (int)this.settingFont.getFontHeight(), 1.5F, color);
         }
         px += width + 6;
      }
   }

   private boolean handleProfileButtonClick(Module module, int mouseX, int mouseY, int mouseButton) {
      if (!this.profileButtonsEnabled || module == null || module.getProfileCount() <= 1) {
         return false;
      }
      int px = (int)this.headerFont.getStringWidth(module.getName2() + ":") + 10;
      int maxRight = this.panelWidth - this.getHeaderActionLabelWidth() - 22;
      int py = 4;
      for (int i = 0; i < module.getProfileCount(); i++) {
         String label = Module.getProfileName(i);
         int width = (int)Math.ceil((double)this.settingFont.getStringWidth(label)) + 4;
         if (px + width > maxRight) {
            break;
         }
         if (mouseX >= px - 2 && mouseX < px + width + 2 && mouseY >= py - 2 && mouseY < py + 18) {
            if (mouseButton == 0 && i != module.getActiveProfile()) {
               module.switchProfile(i);
               this.resetAnimation();
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
            } else if (mouseButton == 1 && this.profileClickHandler != null) {
               this.profileClickHandler.onProfileClick(module, i, mouseX, mouseY);
            }
            return true;
         }
         px += width + 6;
      }
      return false;
   }

   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      for (Setting setting : (Iterable<Setting>)(this.currentModule.getSettings())) {
         if (setting.isVisible() && setting.isCachedVisible()) {
            setting.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
         }
      }
   }

   public void keyTyped(char typedChar, int keyCode) throws IOException {
      this.currentModule.handleSettingsKeyTyped(typedChar, keyCode);
      if (this.currentModule != null && KeyboardInputUtil.isCtrlKeyCombo(keyCode) && Display.isActive()) {
         if (!Augustus.getInstance().isConfigEditingEnabled()) {
            Augustus.getInstance().getClass();
         } else if (!TextFieldComponent.anyFieldFocused) {
            switch (keyCode) {
               case 45:
               case 46:
                  if (!ClipboardConfigCodec.exportModule(this.currentModule)) {
                     ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                     ChatUtil.sendChat3("Failed to export " + ((FeatureBase)this.currentModule).getName() + " to clipboard");
                  }
                  break;
               case 47:
                  if (!ClipboardConfigCodec.importModule(this.currentModule)) {
                     ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                     ChatUtil.sendChat3("Failed to import " + ((FeatureBase)this.currentModule).getName() + " to clipboard");
                  }
            }
         }
      }

      for (Setting setting : (Iterable<Setting>)(this.currentModule.getSettings())) {
         setting.keyTyped(typedChar, keyCode);
      }
   }

   public void mouseReleased(int mouseX, int mouseY, int state) {
      this.verticalScrollBar.mouseReleased(mouseX, mouseY, state);
      this.horizontalScrollBar.mouseReleased(mouseX, mouseY, state);

      for (Setting setting : (Iterable<Setting>)(this.currentModule.getSettings())) {
         if (setting.isVisible() && setting.isCachedVisible()) {
            setting.mouseReleased(mouseX, mouseY, state);
         }
      }
   }

   public void onClose() {
      this.panelAnimationStartMs = 0L;
      this.panelFrameTimeMs = 0L;
      this.panelFrameProgress = 0.0;
      this.panelFrameAnimating = false;

      for (Setting setting : (Iterable<Setting>)(this.currentModule.getSettings())) {
         if (setting.isVisible() && setting.isCachedVisible()) {
            setting.onGuiClosed();
         }
      }
   }

   private void checkFocusedSettings(List list) {
      for (Setting setting : (Iterable<Setting>)(list)) {
         if (this.anySettingFocused) {
            return;
         }

         if (setting.isVisible()) {
            if (setting.isFocused()) {
               this.anySettingFocused = true;
               return;
            }

            if (setting instanceof SettingGroup) {
               this.checkFocusedSettings(((SettingGroup)setting).getChildren());
            } else if (setting instanceof DynamicSettingList) {
               this.checkFocusedSettings(((DynamicSettingList)setting).getEntries());
            }
         }
      }
   }
}

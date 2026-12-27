package net.augustus.clickgui;

import net.augustus.Augustus;
import net.augustus.ClientManagers;
import com.google.gson.JsonObject;
import net.augustus.config.ClipboardConfigCodec;
import net.augustus.config.ConfigPreviewHelper;
import net.augustus.events.listeners.ClickGuiListener;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.render.RenderUtil;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingChangeListener;
import net.augustus.settings.SettingVisibilityRegistry;
import net.augustus.settings.property.IntegerProperty;
import net.augustus.settings.property.StringProperty;
import net.augustus.ui.config.ConfigSystemPanel;
import net.augustus.ui.notifications.NotificationLevel;
import net.augustus.ui.widgets.SmoothScrollBar;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.utils.render.ColorUtil;
import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.ModuleManager;
import net.augustus.modules.misc.ClientAntiCheat;
import net.augustus.modules.render.ClickGui;
import net.augustus.modules.RotationModule;
import net.augustus.modules.EntityRotationModule;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.SettingNameManager;
import net.augustus.utils.TimeHelper;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.MathHelper;
import org.lwjgl.opengl.GL11;

public class MainClickGuiWindow extends ClickGuiWindow {
   public int tooltipX;
   public int tooltipY;
   private CategoryTabButton contextMenuCategory;
   private boolean hoveringModuleContextMenu;
   private final StringProperty selectedModule2;
   private boolean hoveringCategoryContextMenu;
   private CategoryTabButton selectedCategory2;
   private final TimeHelper timeHelper;
   private CustomFontUtil moduleFont;
   public SettingGroup contextMenuSetting;
   private ModuleSettingsPanel settingsPanel;
   private Module hoveredModule;
   private int moduleScrollOffset;
   private Module contextMenuModule;
   private int contextMenuProfile = -1;
   public Module selectedModule;
   private final ArrayList categoryTabs;
   public int contextMenuY;
   public int contextMenuX;
   private static final Queue PENDING_SETTING_LISTENERS = new ConcurrentLinkedQueue();
   private static final int SEARCH_WIDTH = 212;
   private static final int SEARCH_HEIGHT = 22;
   private static final int SEARCH_TOGGLE_WIDTH = 96;
   private static final int SEARCH_GAP = 6;
   /** Scope of the search: every category (global) or only the selected tab. Kept for the session. */
   public static boolean globalSearch = true;
   private final SearchField searchField;
   private String lastSearchText;
   private int categoryScrollOffset;
   private SmoothScrollBar categoryScrollBar;
   private final StringProperty selectedCategory;
   private SmoothScrollBar moduleScrollBar;
   private long moduleListAnimationStartMs;
   private String lastModuleListKey;
   private float underlineX = Float.NaN;
   private float underlineWidth = Float.NaN;
   private long lastUnderlineTimeMs;
   private final IntegerProperty splitPaneWidth;
   private boolean draggingSplitVertical;
   private Module secondaryModule;
   private ModuleSettingsPanel secondarySettingsPanel;
   private boolean secondaryConfigPreview;
   private String secondaryConfigPreviewName;
   private String secondaryConfigPreviewSubDirectory;
   private JsonObject secondaryConfigPreviewBackup;
   private ModuleSettingsPanel activeSettingsPanel;
   private int settingsInteractionOffsetX = 210;
   private int settingsInteractionOffsetY = 95;
   private static final int MIN_SETTINGS_PANE_WIDTH = 80;
   private static final int SETTINGS_X = 210;
   private static final int SETTINGS_Y = 95;
   private static final int SPLIT_GAP = 12;
   private static final String SPLIT_CLOSE_LABEL = "Close";

   @Override
   public void restartOpenAnimation() {
      super.restartOpenAnimation();
      this.moduleListAnimationStartMs = System.currentTimeMillis();
      this.underlineX = Float.NaN;
      this.underlineWidth = Float.NaN;
      if (this.settingsPanel != null) {
         this.settingsPanel.resetAnimation();
      }
      if (this.secondarySettingsPanel != null) {
         this.secondarySettingsPanel.resetAnimation();
      }
   }

   private boolean isSettingsSplit() {
      return this.secondaryModule != null;
   }

   private int getSettingsAvailableWidth() {
      return this.getWidth() - SETTINGS_X - this.cornerRadius;
   }

   private int getSettingsPaneWidth() {
      int available = this.getSettingsAvailableWidth();
      if (!this.isSettingsSplit()) {
         return available;
      }
      int min = Math.min(MIN_SETTINGS_PANE_WIDTH, Math.max(1, available - SPLIT_GAP));
      int maxLeft = Math.max(min, available - SPLIT_GAP - min);
      int left = (Integer)this.splitPaneWidth.getValue();
      return MathHelper.clamp_int(left <= 0 ? (available - SPLIT_GAP) / 2 : left, min, maxLeft);
   }

   private int getSecondarySettingsPaneWidth() {
      int available = this.getSettingsAvailableWidth();
      int min = Math.min(MIN_SETTINGS_PANE_WIDTH, Math.max(1, available - SPLIT_GAP));
      return Math.max(min, available - SPLIT_GAP - this.getSettingsPaneWidth());
   }

   private int getSecondarySettingsX() {
      return SETTINGS_X + this.getSettingsPaneWidth() + SPLIT_GAP;
   }

   private int getSplitDividerX() {
      return SETTINGS_X + this.getSettingsPaneWidth() + SPLIT_GAP / 2;
   }

   private int getSplitCloseX(int paneWidth) {
      return paneWidth - (int)Math.ceil((double)FontManager.consolas30.getStringWidth(SPLIT_CLOSE_LABEL)) - 8;
   }

   private int getSplitCloseY(ModuleSettingsPanel panel, int panelHeight) {
      return panelHeight - (int)FontManager.consolas30.getFontHeight() - (panel != null && panel.horizontalScrollVisible ? 14 : 5);
   }

   private boolean isOverSplitClose(int localX, int localY, ModuleSettingsPanel panel, int paneWidth, int panelHeight) {
      int closeX = this.getSplitCloseX(paneWidth);
      int closeY = this.getSplitCloseY(panel, panelHeight);
      return localX >= closeX - 2 && localX < paneWidth - 6 && localY >= closeY - 2 && localY < panelHeight - 2;
   }

   private void drawSplitClose(ModuleSettingsPanel panel, int paneWidth, int panelHeight, int color) {
      FontManager.consolas30.drawString(
         SPLIT_CLOSE_LABEL,
         (double)this.getSplitCloseX(paneWidth),
         (double)this.getSplitCloseY(panel, panelHeight),
         color
      );
   }

   private void closeSplitPane() {
      this.restoreSecondaryConfigPreviewBackup();
      this.secondaryModule = null;
      this.activeSettingsPanel = this.settingsPanel;
      this.draggingSplitVertical = false;
   }

   private void restoreSecondaryConfigPreviewBackup() {
      if (!this.secondaryConfigPreview) {
         return;
      }
      if (this.secondaryConfigPreviewBackup != null && this.secondaryModule != null) {
         ConfigPreviewHelper.deserializePreviewModule(this.secondaryConfigPreviewBackup, this.secondaryModule);
      }
      this.secondaryConfigPreviewBackup = null;
      this.secondaryConfigPreview = false;
      this.secondaryConfigPreviewName = null;
      this.secondaryConfigPreviewSubDirectory = null;
      this.secondarySettingsPanel.setProfileButtonsEnabled(true);
      this.secondarySettingsPanel.setHeaderAction(null, null);
   }

   private Module findFallbackPrimaryModule(Module excluded) {
      if (this.selectedCategory2 != null) {
         for (Object obj : this.selectedCategory2.getModules()) {
            if (obj instanceof Module) {
               Module module = (Module)obj;
               if (module != excluded && !module.isHiddenInGui()) {
                  return module;
               }
            }
         }
      }
      for (Categorys category : Categorys.values()) {
         if (category.hidden) {
            continue;
         }
         for (Object obj : category.getModules()) {
            if (obj instanceof Module) {
               Module module = (Module)obj;
               if (module != excluded && !module.isHiddenInGui()) {
                  return module;
               }
            }
         }
      }
      return null;
   }

   public void openConfigPreview(Module module, String configName, String subDirectory) {
      if (module == null || configName == null || subDirectory == null) {
         return;
      }
      this.restoreSecondaryConfigPreviewBackup();
      Module preview = ConfigPreviewHelper.createPreviewModule(module);
      if (preview != null) {
         if (!ConfigPreviewHelper.loadModuleFromConfig(preview, configName, subDirectory)) {
            ChatUtil.sendChat3("Failed to preview " + module.getName() + " from config: " + configName);
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
            return;
         }
         this.secondaryConfigPreviewBackup = null;
         this.secondaryConfigPreview = true;
         this.secondaryConfigPreviewName = configName;
         this.secondaryConfigPreviewSubDirectory = subDirectory;
         this.secondaryModule = preview;
         preview.setScrollOffsetY(0);
         preview.setScrollOffsetX(0);
         this.secondarySettingsPanel.setProfileButtonsEnabled(false);
         this.secondarySettingsPanel.setHeaderAction("SaveToConfig", this::saveConfigPreview);
         this.secondarySettingsPanel.beforeDraw(preview);
         this.secondarySettingsPanel.resetAnimation();
         this.activeSettingsPanel = this.secondarySettingsPanel;
         this.contextMenuModule = null;
         this.contextMenuCategory = null;
         this.contextMenuSetting = null;
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         return;
      }
      if (module == this.selectedModule) {
         Module fallback = this.findFallbackPrimaryModule(module);
         if (fallback != null) {
            this.selectedModule = fallback;
         }
      }
      JsonObject backup = ConfigPreviewHelper.serializePreviewModule(module);
      if (backup == null || !ConfigPreviewHelper.loadModuleFromConfig(module, configName, subDirectory)) {
         ChatUtil.sendChat3("Failed to preview " + module.getName() + " from config: " + configName);
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
         return;
      }
      this.secondaryConfigPreviewBackup = backup;
      this.secondaryConfigPreview = true;
      this.secondaryConfigPreviewName = configName;
      this.secondaryConfigPreviewSubDirectory = subDirectory;
      this.secondaryModule = module;
      module.setScrollOffsetY(0);
      module.setScrollOffsetX(0);
      this.secondarySettingsPanel.setProfileButtonsEnabled(false);
      this.secondarySettingsPanel.setHeaderAction("SaveToConfig", this::saveConfigPreview);
      this.secondarySettingsPanel.beforeDraw(module);
      this.secondarySettingsPanel.resetAnimation();
      this.activeSettingsPanel = this.secondarySettingsPanel;
      this.contextMenuModule = null;
      this.contextMenuCategory = null;
      this.contextMenuSetting = null;
      ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
   }

   private void saveConfigPreview() {
      if (!this.secondaryConfigPreview || this.secondaryModule == null) {
         return;
      }
      if (ConfigPreviewHelper.saveModuleToConfig(this.secondaryModule, this.secondaryConfigPreviewName, this.secondaryConfigPreviewSubDirectory)) {
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
         ConfigSystemPanel.notifyConfigStatus(
            "Saved §c" + this.secondaryModule.getName() + " §7to config §c" + this.secondaryConfigPreviewName, NotificationLevel.INFO
         );
         ConfigSystemPanel panel = Augustus.getInstance().getClickGui().getConfigPanel();
         if (panel != null) {
            panel.refreshLocalConfigs();
         }
      } else {
         ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
         ChatUtil.sendChat3("Failed to save " + this.secondaryModule.getName() + " to config: " + this.secondaryConfigPreviewName);
      }
   }

   public int getSettingsInteractionOffsetX() {
      return this.settingsInteractionOffsetX;
   }

   public int getSettingsInteractionOffsetY() {
      return this.settingsInteractionOffsetY;
   }

   public boolean isAnyModuleBindingKey() {
      return this.selectedModule != null && this.selectedModule.isBindingKey()
         || this.secondaryModule != null && this.secondaryModule.isBindingKey();
   }

   public boolean isAnySettingFocused() {
      return this.settingsPanel != null && this.settingsPanel.isAnySettingFocused()
         || this.isSettingsSplit() && this.secondarySettingsPanel != null && this.secondarySettingsPanel.isAnySettingFocused();
   }

   private void toggleSplitModule(Module module) {
      if (module == null || this.secondaryModule == module) {
         this.closeSplitPane();
      } else if (module != this.selectedModule) {
         this.restoreSecondaryConfigPreviewBackup();
         this.secondaryModule = module;
      }
      this.contextMenuModule = null;
      this.contextMenuProfile = -1;
      this.contextMenuCategory = null;
      this.activeSettingsPanel = this.settingsPanel;
   }

   private void openProfileContextMenu(Module module, int profileIndex, int mouseX, int mouseY) {
      this.contextMenuX = MathHelper.clamp_int(this.settingsInteractionOffsetX + mouseX - 2, 0, Math.max(0, this.getWidth() - 130));
      this.contextMenuY = MathHelper.clamp_int(this.settingsInteractionOffsetY + 24, 0, Math.max(0, this.getHeight() - this.getModuleContextMenuHeight()));
      this.contextMenuModule = module;
      this.contextMenuProfile = profileIndex;
      this.contextMenuCategory = null;
      this.contextMenuSetting = null;
   }

   private void handleCategoryContextMenuClick(int n, int n2) {
      if (this.contextMenuCategory != null) {
         if (Augustus.getInstance().isConfigEditingEnabled()) {
            if (RenderUtil.isHovered((float)this.contextMenuX, (float)this.contextMenuY, 130.0F, 19.0F, n, n2)) {
               Categorys categorys = this.contextMenuCategory.getCategorys();
               if (!ClipboardConfigCodec.importCategory(categorys)) {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                  ChatUtil.sendChat3("Failed to import " + categorys.name() + " to clipboard");
               }
            } else if (RenderUtil.isHovered((float)this.contextMenuX, (float)(this.contextMenuY + 21), 130.0F, 19.0F, n, n2)) {
               if (!ClipboardConfigCodec.exportCategory(this.contextMenuCategory.getCategorys())) {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                  ChatUtil.sendChat3("Failed to export " + this.contextMenuCategory.getCategorys().name() + " to clipboard");
               }
            } else if (RenderUtil.isHovered((float)this.contextMenuX, (float)(this.contextMenuY + 40), 130.0F, 19.0F, n, n2) && this.selectedCategory2 != null) {
               int n3 = 0;
               List modulesByCategory = ClientManagers.moduleManager.getModulesByCategory(this.selectedCategory2.getCategorys());

               for (Module module : (Iterable<Module>)(modulesByCategory)) {
                  n3 += module.isLoadFromConfig() ? 1 : 0;
               }

               boolean flag3 = (double)n3 / (double)modulesByCategory.size() < 0.5;

               for (Module module2 : (Iterable<Module>)(modulesByCategory)) {
                  module2.setLoadFromConfig(flag3);
               }
            } else if (RenderUtil.isHovered((float)this.contextMenuX, (float)(this.contextMenuY + 59), 130.0F, 19.0F, n, n2) && this.selectedCategory2 != null) {
               int n4 = 0;
               List modulesByCategory2 = ClientManagers.moduleManager.getModulesByCategory(this.selectedCategory2.getCategorys());

               for (Module module3 : (Iterable<Module>)(modulesByCategory2)) {
                  n4 += module3.isShownInArrayList() ? 1 : 0;
               }

               boolean flag4 = (double)n4 / (double)modulesByCategory2.size() < 0.5;

               for (Module module4 : (Iterable<Module>)(modulesByCategory2)) {
                  module4.setShowInArrayList(flag4);
               }
            }

            return;
         }

         Augustus.getInstance().getClass();
      }
   }

   public static void enqueueSettingChangeListener(SettingChangeListener listener) {
      PENDING_SETTING_LISTENERS.add(listener);
   }

   @Override
   public void drawWindow(int n, int n2, float f) {
      if (this.isRendered()) {
         SettingVisibilityRegistry.registerAll();
         ClickGuiListener.onClickGui4();

         for (Module module : (Iterable<Module>)(ClientManagers.moduleManager.getModules())) {
            if (module instanceof RotationModule) {
               ((RotationModule)module).initVisibilityConditions();
            } else if (module instanceof EntityRotationModule) {
               ((EntityRotationModule)module).initVisibilityConditions();
            }
         }

         super.drawWindow(n, n2, f);
         ScaledResolution sr = new ScaledResolution(mc);
         GL11.glPushMatrix();
         GL11.glScaled(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
         n *= sr.getScaleFactor();
         n2 *= sr.getScaleFactor();
         GL11.glPushMatrix();
         n -= this.getX();
         n2 -= this.getY();
         GL11.glTranslatef((float)this.getX(), (float)this.getY(), 0.0F);
         GL11.glEnable(3089);
         RenderUtil.scissorRectScaled(
            (float)this.getX(),
            (float)this.getY(),
            (float)(this.getX() + this.getWidth() - 150),
            (float)(this.getY() + this.getHeight()),
            1.0
         );
         if (!ClickGuiScreen.configEditable || ClickGuiScreen.protectedConfigCreator) {
            this.moduleFont.drawString(SettingNameManager.translate("config protected but feel free to edit :)"), 120.0, 6.0, Color.GREEN.getRGB());
         }

         int colorInt = ClientManagers.moduleManager.clickGui.headerColor.getColorInt((byte)0);
         int colorInt2 = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
         GL11.glDisable(3089);
         RenderUtil.drawLine2(200, 90, this.getWidth(), 90, 3.0F, colorInt);
         RenderUtil.drawLine2(200, 30, 200, this.getHeight(), 3.0F, colorInt);
         this.drawClassicOutline();
         GL11.glEnable(3089);
         RenderUtil.scissorRectScaled(
            (float)this.getX(),
            (float)this.getY(),
            (float)(this.getX() + this.getWidth()),
            (float)(this.getY() + this.getHeight()),
            1.0
         );
         RenderUtil.scissorRectScaled(
            (float)(this.getX() + 210),
            (float)(this.getY() + 30),
            (float)(this.getX() + this.getWidth() - this.cornerRadius),
            (float)(this.getY() + 90),
            1.0
         );
         int n3 = 0;
         this.hoveringModuleContextMenu = this.contextMenuModule != null && RenderUtil.isHovered((float)this.contextMenuX, (float)this.contextMenuY, 130.0F, (float)this.getModuleContextMenuHeight(), n, n2);
         this.hoveringCategoryContextMenu = this.contextMenuCategory != null && RenderUtil.isHovered((float)this.contextMenuX, (float)this.contextMenuY, 130.0F, 78.0F, n, n2);

         for (CategoryTabButton categoryTabButton : (Iterable<CategoryTabButton>)(this.categoryTabs)) {
            categoryTabButton.drawTab(n, n2, 220 + n3 + this.categoryScrollOffset, (byte)50, this.hoveringModuleContextMenu);
            n3 += categoryTabButton.getTextWidth() + 30;
         }

         int underlineTargetX = this.selectedCategory2.getX();
         int underlineTargetRight = this.selectedCategory2.right - this.selectedCategory2.getPaddingX();
         int underlineTargetWidth = Math.max(0, underlineTargetRight - underlineTargetX);
         ClickGui clickGui = ClientManagers.moduleManager.clickGui;
         boolean tabAnim = clickGui.anim(clickGui.tabAnimations);
         long underlineNow = System.currentTimeMillis();
         if (!tabAnim || this.underlineX != this.underlineX || this.underlineWidth != this.underlineWidth) {
            this.underlineX = (float)underlineTargetX;
            this.underlineWidth = (float)underlineTargetWidth;
         } else {
            this.underlineX = (float)GuiAnimations.approach(this.underlineX, underlineTargetX, this.lastUnderlineTimeMs, underlineNow, clickGui.animSpeed(clickGui.tabSpeed));
            this.underlineWidth = (float)GuiAnimations.approach(this.underlineWidth, underlineTargetWidth, this.lastUnderlineTimeMs, underlineNow, clickGui.animSpeed(clickGui.tabSpeed));
         }
         this.lastUnderlineTimeMs = underlineNow;
         RenderUtil.drawLine2(
            Math.round(this.underlineX),
            this.selectedCategory2.bottom - this.selectedCategory2.getPaddingY(),
            Math.round(this.underlineX + this.underlineWidth),
            this.selectedCategory2.bottom - this.selectedCategory2.getPaddingY(),
            2.0F,
            colorInt2
         );
         SmoothScrollBar categoryScrollBar2 = this.categoryScrollBar;
         int n6 = this.getWidth() - this.cornerRadius;
         int n7 = 220 - this.categoryScrollOffset;
         int n8 = ((CategoryTabButton)this.categoryTabs.get(this.categoryTabs.size() - 1)).right - 220;
         categoryScrollBar2.drawHorizontalBar((short)220, (byte)75, n6, (byte)85, n7, n8, colorInt);
         SmoothScrollBar categoryScrollBar3 = this.categoryScrollBar;
         int n12 = ((CategoryTabButton)this.categoryTabs.get(this.categoryTabs.size() - 1)).right - 220;
         int n13 = this.getWidth() - this.cornerRadius;
         n8 = this.categoryScrollOffset;
         int n14 = this.getWidth() - this.cornerRadius - 220;
         this.categoryScrollOffset = categoryScrollBar3.updateScrollOffset(n12, (short)220, n13, n8, (short)220, (byte)35, n14, (byte)50, n, n2);
         RenderUtil.scissorRectScaled(
            (float)this.getX(),
            (float)(this.getY() + 30),
            (float)(this.getX() + 195),
            (float)(this.getY() + this.getHeight() - this.cornerRadius),
            1.0
         );
         int n19 = 0;
         List<Module> visibleModules = this.getVisibleModules();
         String listKey = (this.selectedCategory2 != null ? this.selectedCategory2.getCategorys().name() : "") + "|" + this.getSearchQuery();
         if (!listKey.equals(this.lastModuleListKey)) {
            this.lastModuleListKey = listKey;
            this.moduleListAnimationStartMs = System.currentTimeMillis();
         }
         boolean listAnim = clickGui.anim(clickGui.moduleListAnimations);
         long listNow = System.currentTimeMillis();
         double listSpeed = clickGui.animSpeed(null);
         int moduleIndex = 0;

         for (Module module2 : visibleModules) {
            if (!module2.isHiddenInGui()) {
               int offsetX = 0;
               if (listAnim) {
                  double elapsed = (double)(listNow - this.moduleListAnimationStartMs) - (double)moduleIndex * Math.max(0.0, clickGui.moduleListDelay.getValue());
                  double progress = GuiAnimations.progress(0L, Math.max(1.0, clickGui.moduleListDuration.getValue()) / listSpeed, (long)elapsed);
                  String renderName = module2.equals(this.selectedModule) ? "> " + module2.getName2() : module2.getName2();
                  int slideDistance = (int)Math.ceil((double)this.moduleFont.getStringWidth(renderName)) + 24;
                  offsetX = -(int)Math.round((double)slideDistance * (1.0 - GuiAnimations.easeOutCubic(progress)));
               }
               n7 = 40 + n19 + this.moduleScrollOffset;
               boolean flag2 = this.hoveringModuleContextMenu;
               CustomFontUtil moduleFont4 = this.moduleFont;
               module2.renderInClickGui(n, n2, 20 + offsetX, n7, this.selectedModule, moduleFont4, flag2);
               n19 += (int)this.moduleFont.getFontHeight() + 5;
               moduleIndex++;
               if (!module2.equals(this.selectedModule) && !module2.equals(this.secondaryModule)) {
                  module2.setBindingKey(false);
               }
            }
         }

         if (visibleModules.isEmpty()) {
            this.moduleFont.drawString("No module found", 20.0, 40.0, ColorUtil.applyAlphaMask(colorInt2, 150));
         }

         categoryScrollBar2 = this.moduleScrollBar;
         n13 = this.getHeight() - this.cornerRadius;
         categoryScrollBar2.drawVerticalBar((short)185, (byte)40, (short)195, n13, 40 - this.moduleScrollOffset, n19, colorInt);
         SmoothScrollBar moduleScrollBar2 = this.moduleScrollBar;
         n13 = this.getHeight() - this.cornerRadius;
         n8 = this.moduleScrollOffset;
         int cornerRadius2 = this.cornerRadius;
         n14 = 200 - this.cornerRadius;
         this.moduleScrollOffset = moduleScrollBar2.updateScrollOffset(n19, (byte)40, n13, n8, cornerRadius2, (byte)30, n14, this.getHeight() - this.cornerRadius - 30, n, n2);
         int settingsW = this.getSettingsAvailableWidth();
         int settingsH = this.getHeight() - SETTINGS_Y - this.cornerRadius;
         int paneW = this.getSettingsPaneWidth();
         int secondaryPaneW = this.getSecondarySettingsPaneWidth();
         if (Augustus.getInstance().getMouseWheelTracker().lastDelta != 0
            && RenderUtil.isHovered((float)SETTINGS_X, (float)SETTINGS_Y, (float)settingsW, (float)settingsH, n, n2)) {
            this.contextMenuSetting = null;
         }
         boolean flag4 = this.hoveringModuleContextMenu;
         this.settingsPanel.beforeDraw(this.selectedModule);
         RenderUtil.scissorRectScaled(
            (float)(this.getX() + SETTINGS_X),
            (float)(this.getY() + SETTINGS_Y),
            (float)(this.getX() + SETTINGS_X + paneW),
            (float)(this.getY() + SETTINGS_Y + settingsH),
            1.0
         );
         GL11.glPushMatrix();
         GL11.glTranslatef((float)SETTINGS_X, (float)SETTINGS_Y, 0.0F);
         this.settingsPanel.drawPanel(
            n - SETTINGS_X,
            n2 - SETTINGS_Y,
            paneW,
            settingsH,
            this.getX() + SETTINGS_X,
            this.getY() + SETTINGS_Y,
            this.cornerRadius,
            this.selectedModule,
            flag4
         );
         if (this.isSettingsSplit()) {
            // The panel leaves its content scissor enabled; release it before drawing the close label.
            GL11.glDisable(3089);
            this.drawSplitClose(this.settingsPanel, paneW, settingsH, colorInt2);
         }
         GL11.glPopMatrix();
         if (this.isSettingsSplit()) {
            int secondaryX = this.getSecondarySettingsX();
            int splitX = this.getSplitDividerX();
            RenderUtil.drawLine2(splitX, SETTINGS_Y, splitX, this.getHeight() - this.cornerRadius, 2.0F, colorInt);
            this.secondarySettingsPanel.beforeDraw(this.secondaryModule);
            GL11.glEnable(3089);
            RenderUtil.scissorRectScaled(
               (float)(this.getX() + secondaryX),
               (float)(this.getY() + SETTINGS_Y),
               (float)(this.getX() + secondaryX + secondaryPaneW),
               (float)(this.getY() + SETTINGS_Y + settingsH),
               1.0
            );
            GL11.glPushMatrix();
            GL11.glTranslatef((float)secondaryX, (float)SETTINGS_Y, 0.0F);
            this.secondarySettingsPanel.drawPanel(
               n - secondaryX,
               n2 - SETTINGS_Y,
               secondaryPaneW,
               settingsH,
               this.getX() + secondaryX,
               this.getY() + SETTINGS_Y,
               this.cornerRadius,
               this.secondaryModule,
               flag4
            );
            GL11.glDisable(3089);
            this.drawSplitClose(this.secondarySettingsPanel, secondaryPaneW, settingsH, colorInt2);
            GL11.glPopMatrix();
         }
         GL11.glDisable(3089);
         n19 = 0;
         if (ClientManagers.moduleManager.clickGui.moduleDescriptions.getValue()) {
            n7 = this.getHeight() - this.cornerRadius - 30;
            if (this.isMouseOver((byte)0, (byte)30, (short)195, n7, n, n2)) {
               if (Augustus.getInstance().getMouseWheelTracker().lastDelta != 0) {
                  this.contextMenuModule = null;
               }

               boolean flag5 = false;

               for (Module module3 : visibleModules) {
                  if (!module3.isHiddenInGui()) {
                     n6 = 40 + n19 + this.moduleScrollOffset;
                     n7 = (int)(this.moduleFont.getFontHeight() + 2.0F);
                     if (this.isMouseOver((byte)18, n6, (short)160, n7, n, n2)) {
                        flag5 = true;
                        if (this.hoveredModule == null || !this.hoveredModule.equals(module3)) {
                           this.timeHelper.reset();
                           this.tooltipX = -1337;
                           this.tooltipY = -1337;
                        }

                        this.hoveredModule = module3;
                     }

                     if (!module3.getDescription().isEmpty()) {
                        if (this.timeHelper.reached2(750L)) {
                           n6 = 40 + n19 + this.moduleScrollOffset;
                           n7 = (int)(this.moduleFont.getFontHeight() + 2.0F);
                           if (this.isMouseOver((byte)18, n6, (short)160, n7, n, n2)) {
                              if (this.tooltipX == -1337 && this.tooltipY == -1337) {
                                 this.tooltipX = n;
                                 this.tooltipY = n2;
                              }

                              CustomFontUtil consolas30 = FontManager.consolas30;
                              String description = module3.getDescription();
                              int tooltipY2 = this.tooltipY;
                              drawTooltip(consolas30, description, this.tooltipX, tooltipY2);
                           }
                        }
                     }

                     n19 += (int)(this.moduleFont.getFontHeight() + 5.0F);
                  }
               }

               if (!flag5) {
                  this.timeHelper.reset();
                  this.tooltipX = -1337;
                  this.tooltipY = -1337;
               }
            }
         }

         if (this.contextMenuModule != null) {
            this.drawModuleContextMenu(n, n2);
         }

         if (this.contextMenuCategory != null) {
            this.drawCategoryContextMenu(n, n2);
         }

         if (this.contextMenuSetting != null) {
            this.drawSettingContextMenu(n, n2);
         }

         GL11.glPopMatrix();
         GL11.glDisable(3089);
         GL11.glPopMatrix();
      }
   }

   public void updatePanel() {

      while (!PENDING_SETTING_LISTENERS.isEmpty()) {
         SettingChangeListener listener = (SettingChangeListener)PENDING_SETTING_LISTENERS.poll();
         if (listener != null) {
            listener.onChanged();
         }
      }

      if (this.selectedModule != null) {
         for (Setting setting : (Iterable<Setting>)(this.selectedModule.getSettings())) {
            setting.updateVisibility();
         }
      }
      if (this.secondaryModule != null) {
         for (Setting setting : (Iterable<Setting>)(this.secondaryModule.getSettings())) {
            setting.updateVisibility();
         }
      }
   }

   private int getModuleContextMenuHeight() {
      return this.contextMenuProfile >= 0 ? 78 : 59;
   }

   private void handleModuleContextMenuClick(int n, int n2) {
      if (this.contextMenuModule != null) {
         if (Augustus.getInstance().isConfigEditingEnabled()) {
            if (RenderUtil.isHovered((float)this.contextMenuX, (float)this.contextMenuY, 130.0F, 19.0F, n, n2)) {
               if (!ClipboardConfigCodec.importModule(this.contextMenuModule, this.contextMenuProfile)) {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                  ChatUtil.sendChat3("Failed to import " + this.contextMenuModule.getName() + " to clipboard");
               }
            } else if (RenderUtil.isHovered((float)this.contextMenuX, (float)(this.contextMenuY + 21), 130.0F, 19.0F, n, n2)) {
               if (!ClipboardConfigCodec.exportModule(this.contextMenuModule)) {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                  ChatUtil.sendChat3("Failed to export " + this.contextMenuModule.getName() + " to clipboard");
               }
            } else if (RenderUtil.isHovered((float)this.contextMenuX, (float)(this.contextMenuY + 40), 130.0F, 19.0F, n, n2)) {
               int targetProfile = this.contextMenuProfile >= 0 ? this.contextMenuProfile : this.contextMenuModule.getActiveProfile();
               int profile = this.contextMenuModule.duplicateProfile(targetProfile);
               if (profile < 0) {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                  ChatUtil.sendChat3("Profile limit reached for " + this.contextMenuModule.getName() + " (max 10)");
               } else {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
               }
            } else if (this.contextMenuProfile >= 0 && RenderUtil.isHovered((float)this.contextMenuX, (float)(this.contextMenuY + 59), 130.0F, 19.0F, n, n2)) {
               int targetProfile = this.contextMenuProfile >= 0 ? this.contextMenuProfile : this.contextMenuModule.getActiveProfile();
               if (!this.contextMenuModule.deleteProfile(targetProfile)) {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
                  ChatUtil.sendChat3("Cannot delete the last profile for " + this.contextMenuModule.getName());
               } else {
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE2);
                  this.contextMenuModule = null;
                  this.contextMenuProfile = -1;
               }
            }

            return;
         }

         Augustus.getInstance().getClass();
      }
   }

   private void drawSettingContextMenu(int n, int n2) {
      if (!Augustus.getInstance().isConfigEditingEnabled()) {
         Augustus.getInstance().getClass();
      } else {
         RenderUtil.drawRect6(this.contextMenuX, this.contextMenuY, this.contextMenuX + 130, this.contextMenuY + 40, 40, 39, 3);
         RenderUtil.drawRectOutline((double)this.contextMenuX, (double)this.contextMenuY, (double)(this.contextMenuX + 130), (double)(this.contextMenuY + 40), 1.0F, Color.BLACK);
         int colorInt = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
         CustomFontUtil consolas30 = FontManager.consolas30;
         double d = (double)(this.contextMenuX + 2);
         double d2 = (double)(this.contextMenuY + 2);
         int hoveredColor = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY, 130, 19);
         double d3 = d2;
         double d4 = d;
         consolas30.drawString(SettingNameManager.translate("Import Settings"), d4, d3, hoveredColor);
         consolas30 = FontManager.consolas30;
         d = (double)(this.contextMenuX + 2);
         d2 = (double)(this.contextMenuY + 2 + 19);
         int hoveredColor2 = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY + 21, 130, 19);
         double d5 = d2;
         double d6 = d;
         consolas30.drawString(SettingNameManager.translate("Export Settings"), d6, d5, hoveredColor2);
      }
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      super.keyTyped(typedChar, keyCode);
      ModuleSettingsPanel target = this.settingsPanel;
      if (this.isSettingsSplit() && this.secondarySettingsPanel != null) {
         boolean primaryActive = this.settingsPanel.isAnySettingFocused() || this.selectedModule != null && this.selectedModule.isBindingKey();
         boolean secondaryActive = this.secondarySettingsPanel.isAnySettingFocused() || this.secondaryModule.isBindingKey();
         if (secondaryActive && !primaryActive
            || secondaryActive && primaryActive && this.activeSettingsPanel == this.secondarySettingsPanel
            || !secondaryActive && !primaryActive && this.activeSettingsPanel == this.secondarySettingsPanel) {
            target = this.secondarySettingsPanel;
         }
      }
      target.keyTyped(typedChar, keyCode);
      ClickGuiListener.onClickGui3();
   }

   public void onClose() {
      this.restoreSecondaryConfigPreviewBackup();
      this.settingsPanel.onClose();
      if (this.secondarySettingsPanel != null) {
         this.secondarySettingsPanel.onClose();
      }
      this.contextMenuModule = null;
      this.contextMenuProfile = -1;
      this.contextMenuCategory = null;
      this.draggingSplitVertical = false;
      this.searchField.setFocused(false);
      this.clearSearch();
   }

   @Override
   public void closeWindow() {
      // Hiding the window through its own title bar buttons must release the search field too,
      // otherwise it comes back focused the next time the window is opened from the dock.
      this.restoreSecondaryConfigPreviewBackup();
      this.searchField.setFocused(false);
      super.closeWindow();
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      ScaledResolution sr = new ScaledResolution(mc);
      GL11.glPushMatrix();
      GL11.glScaled(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
      mouseX *= sr.getScaleFactor();
      mouseY *= sr.getScaleFactor();
      GL11.glPushMatrix();
      mouseX -= this.getX();
      mouseY -= this.getY();
      GL11.glTranslatef((float)this.getX(), (float)this.getY(), 0.0F);
      if (this.draggingSplitVertical) {
         if (this.isSettingsSplit()) {
            int available = this.getSettingsAvailableWidth();
            int maxLeft = Math.max(MIN_SETTINGS_PANE_WIDTH, available - SPLIT_GAP - MIN_SETTINGS_PANE_WIDTH);
            int left = MathHelper.clamp_int(mouseX - SETTINGS_X - SPLIT_GAP / 2, MIN_SETTINGS_PANE_WIDTH, maxLeft);
            this.splitPaneWidth.setValue(left);
         }
         GL11.glPopMatrix();
         GL11.glPopMatrix();
         return;
      }
      int panelX = SETTINGS_X;
      ModuleSettingsPanel panel = this.settingsPanel;
      if (this.isSettingsSplit() && this.activeSettingsPanel == this.secondarySettingsPanel) {
         panelX = this.getSecondarySettingsX();
         panel = this.secondarySettingsPanel;
      }
      GL11.glTranslatef((float)panelX, (float)SETTINGS_Y, 0.0F);
      mouseX -= panelX;
      mouseY -= SETTINGS_Y;
      if (!this.hoveringModuleContextMenu && panel != null) {
         panel.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      }

      GL11.glPopMatrix();
      GL11.glPopMatrix();
   }


   private int getSearchToggleX() {
      // Keep the controls clear of the window title on the left and of the close/maximise buttons on the right.
      return Math.max(84, this.getWidth() - 138 - 10 - SEARCH_WIDTH - SEARCH_GAP - SEARCH_TOGGLE_WIDTH);
   }

   private int getSearchX() {
      return this.getSearchToggleX() + SEARCH_TOGGLE_WIDTH + SEARCH_GAP;
   }

   private int getSearchY() {
      return (30 - SEARCH_HEIGHT) / 2;
   }

   private boolean isSearchFieldHit(int mouseX, int mouseY) {
      return mouseX >= this.getSearchX()
         && mouseY >= this.getSearchY()
         && mouseX < this.getSearchX() + SEARCH_WIDTH
         && mouseY < this.getSearchY() + SEARCH_HEIGHT;
   }

   private boolean isSearchToggleHit(int mouseX, int mouseY) {
      return mouseX >= this.getSearchToggleX()
         && mouseY >= this.getSearchY()
         && mouseX < this.getSearchToggleX() + SEARCH_TOGGLE_WIDTH
         && mouseY < this.getSearchY() + SEARCH_HEIGHT;
   }

   public boolean isSearchFocused() {
      return this.searchField.isFocused();
   }

   /**
    * True while the module search is in use: the search field has keyboard focus or a query is
    * still filtering the module list.
    */
   public boolean isSearchActive() {
      return this.searchField.isFocused() || !this.getSearchQuery().isEmpty();
   }

   public void unfocusSearch() {
      this.searchField.setFocused(false);
   }

   public String getSearchQuery() {
      return this.searchField.getText().trim();
   }

   private boolean isSearching() {
      return !this.getSearchQuery().isEmpty();
   }

   public void clearSearch() {
      this.searchField.setText("");
      this.lastSearchText = "";
      this.moduleScrollOffset = 0;
      this.moduleScrollBar.resetPendingScroll();
   }

   private static boolean isSubsequence(String query, String value) {
      int index = 0;

      for (int i = 0; i < value.length() && index < query.length(); i++) {
         if (value.charAt(i) == query.charAt(index)) {
            index++;
         }
      }

      return index == query.length();
   }

   private boolean matchesSearch(Module module, String query) {
      String name = module.getName2().toLowerCase(Locale.ROOT);
      if (name.contains(query)) {
         return true;
      }

      if (module.getCategorys().name().toLowerCase(Locale.ROOT).contains(query)) {
         return true;
      }

      // Short subsequences match almost everything, only use them once the query is specific enough.
      return query.length() >= 3 && isSubsequence(query, name);
   }

   /**
    * The modules the left column currently lists. Without a query this is the selected category,
    * with a query it is every matching module of the selected category, or of all categories when
    * the global toggle is enabled.
    */
   private List<Module> getVisibleModules() {
      List<Module> modules = new ArrayList<>();
      String query = this.getSearchQuery().toLowerCase(Locale.ROOT);
      if (query.isEmpty()) {
         modules.addAll(this.selectedCategory2.getModules());
         return modules;
      }

      Iterable source = globalSearch ? ClientManagers.moduleManager.getModules() : this.selectedCategory2.getModules();
      for (Object object : source) {
         Module module = (Module)object;
         if (!module.isHiddenInGui() && this.matchesSearch(module, query)) {
            modules.add(module);
         }
      }

      return modules;
   }

   @Override
   protected boolean isHeaderWidget(int mouseX, int mouseY) {
      return this.isSearchFieldHit(mouseX, mouseY) || this.isSearchToggleHit(mouseX, mouseY);
   }

   @Override
   protected void drawHeaderWidgets(int mouseX, int mouseY) {
      ClickGui clickGui = ClientManagers.moduleManager.clickGui;
      int textColor = clickGui.textColor.getColorInt((byte)0);
      this.drawSearchToggle(mouseX, mouseY, textColor);
      String counter = this.searchField.getText().isEmpty() ? "" : String.valueOf(this.getVisibleModules().size());
      this.searchField.draw(
         this.getSearchX(),
         this.getSearchY(),
         SEARCH_WIDTH,
         SEARCH_HEIGHT,
         this.getX(),
         this.getY(),
         FontManager.consolas30,
         textColor,
         "Search modules...",
         this.isSearchFieldHit(mouseX, mouseY),
         counter
      );
   }

   /**
    * The scope toggle in front of the search field: global searches every category, otherwise only
    * the modules of the selected tab are filtered. It is a plain label that brightens on hover, like
    * the other text controls of the ClickGui.
    */
   private void drawSearchToggle(int mouseX, int mouseY, int textColor) {
      CustomFontUtil font = FontManager.consolas30;
      String label = globalSearch ? "Global" : "Category";
      int labelX = this.getSearchToggleX() + SEARCH_TOGGLE_WIDTH - 4 - (int)Math.ceil((double)font.getStringWidth(label));
      int labelY = this.getSearchY() + (SEARCH_HEIGHT - (int)font.getFontHeight()) / 2 + 1;
      int labelColor = this.isSearchToggleHit(mouseX, mouseY) ? RenderUtil.adjustColorBrightness(textColor, 0.2) : textColor;
      font.drawString(label, (double)labelX, (double)labelY, labelColor);
   }

   /**
    * Feeds the search controls. Returns true when the click was consumed, so the module list below
    * does not also react to it.
    */
   private boolean handleSearchClick(int mouseX, int mouseY, int mouseButton) {
      if (this.isSearchToggleHit(mouseX, mouseY)) {
         if (mouseButton == 0) {
            globalSearch = !globalSearch;
            this.moduleScrollOffset = 0;
            this.moduleScrollBar.resetPendingScroll();
            ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
         }

         return true;
      }

      if (this.isSearchFieldHit(mouseX, mouseY)) {
         if (!this.searchField.getText().isEmpty() && mouseX >= this.getSearchX() + SEARCH_WIDTH - 20) {
            this.clearSearch();
            this.searchField.setFocused(true);
            return true;
         }

         if (mouseButton == 0) {
            if (this.selectedModule != null) {
               // Otherwise the module would keep waiting for a bind key while the search box takes the typing.
               this.selectedModule.setBindingKey(false);
            }

            this.searchField.mouseClicked(
               this.getSearchX(), this.getSearchY(), SEARCH_WIDTH, SEARCH_HEIGHT, mouseX, mouseY, mouseButton, FontManager.consolas30
            );
         }

         return true;
      }

      if (this.searchField.isFocused()) {
         this.searchField.setFocused(false);
      }

      return false;
   }

   public void searchKeyTyped(char typedChar, int keyCode) {
      if (keyCode == 1) {
         if (!this.searchField.getText().isEmpty()) {
            this.clearSearch();
         } else {
            this.searchField.setFocused(false);
         }

         return;
      }

      if (keyCode == 28 || keyCode == 156) {
         this.searchField.setFocused(false);
         return;
      }

      String before = this.searchField.getText();
      if (!this.searchField.keyTyped(typedChar, keyCode)) {
         return;
      }

      String after = this.searchField.getText();
      if (!after.equals(before) && !after.equals(this.lastSearchText)) {
         this.lastSearchText = after;
         this.moduleScrollOffset = 0;
         this.moduleScrollBar.resetPendingScroll();
      }
   }

   public MainClickGuiWindow(String str, int n, int n2, int n3, int n4) {
       super(str, n, n2, n3, n4);
      this.categoryTabs = new ArrayList();
      this.moduleScrollBar = new SmoothScrollBar();
      this.categoryScrollBar = new SmoothScrollBar();
      this.splitPaneWidth = new IntegerProperty(this, "SplitWidth", 0);
      this.settingsPanel = new ModuleSettingsPanel();
      this.secondarySettingsPanel = new ModuleSettingsPanel();
      ModuleSettingsPanel.ProfileClickHandler profileClickHandler = (module, profileIndex, mouseX, mouseY) -> this.openProfileContextMenu(
         module, profileIndex, mouseX, mouseY
      );
      this.settingsPanel.setProfileClickHandler(profileClickHandler);
      this.secondarySettingsPanel.setProfileClickHandler(profileClickHandler);
      this.activeSettingsPanel = this.settingsPanel;
      this.moduleScrollOffset = 0;
      this.categoryScrollOffset = 0;
      this.timeHelper = new TimeHelper();
      this.hoveredModule = null;
      this.contextMenuModule = null;
      this.searchField = new SearchField();
      this.lastSearchText = "";
      StringProperty stringProperty2 = (StringProperty)new StringProperty(this, "SelectedModule", "").withValueSupplier(() -> this.getSelectedModuleName());
      Consumer consumer = obj -> {
         this.setSelectedModule(ClientManagers.moduleManager.getModuleByName((String)obj));
      };
      this.selectedModule2 = (StringProperty)stringProperty2.withOnValueChanged(consumer);
      StringProperty stringProperty4 = (StringProperty)new StringProperty(this, "SelectedCategory", "").withValueSupplier(() -> this.getSelectedCategory().getCategorys().name());
      Consumer consumer2 = obj2 -> {

         for (CategoryTabButton categoryTabButton : (Iterable<CategoryTabButton>)(this.getCategoryTabs())) {
            if (categoryTabButton.getCategorys().name().equals(obj2)) {
               this.setSelectedCategory(categoryTabButton);
               break;
            }
         }
      };
      this.selectedCategory = (StringProperty)stringProperty4.withOnValueChanged(consumer2);
      this.hoveringModuleContextMenu = false;
      this.hoveringCategoryContextMenu = false;
      this.moduleFont = FontManager.consolas32;
      int n5 = 0;

      for (Categorys categorys : Categorys.values()) {
         if (!categorys.hidden) {
            CategoryTabButton categoryTabButton2 = new CategoryTabButton(220 + n5, 50, 11, 7, categorys, this.moduleFont);
            this.categoryTabs.add(categoryTabButton2);
            n5 += categoryTabButton2.getTextWidth() + 30;
         }
      }

      this.selectedCategory2 = (CategoryTabButton)this.categoryTabs.get(0);
      this.selectedModule = (Module)this.selectedCategory2.getModules().get(0);
   }

   public CustomFontUtil getModuleFont() {
      return this.moduleFont;
   }

   public void setSelectedCategory(CategoryTabButton categoryTabButton) {
      this.selectedCategory2 = categoryTabButton;
      this.moduleListAnimationStartMs = System.currentTimeMillis();
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.draggingSplitVertical = false;
      ScaledResolution sr = new ScaledResolution(mc);
      GL11.glPushMatrix();
      GL11.glScaled(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
      mouseX *= sr.getScaleFactor();
      mouseY *= sr.getScaleFactor();
      GL11.glPushMatrix();
      mouseX -= this.getX();
      mouseY -= this.getY();
      this.categoryScrollBar.mouseReleased(mouseX, mouseY, state);
      this.moduleScrollBar.mouseReleased(mouseX, mouseY, state);
      int panelX = SETTINGS_X;
      ModuleSettingsPanel panel = this.settingsPanel;
      if (this.isSettingsSplit() && this.activeSettingsPanel == this.secondarySettingsPanel) {
         panelX = this.getSecondarySettingsX();
         panel = this.secondarySettingsPanel;
      }
      GL11.glTranslatef((float)(this.getX() + panelX), (float)(this.getY() + SETTINGS_Y), 0.0F);
      mouseX -= panelX;
      mouseY -= SETTINGS_Y;
      if (panel != null) {
         panel.mouseReleased(mouseX, mouseY, state);
      }
      GL11.glPopMatrix();
      GL11.glPopMatrix();
      ClickGuiListener.onClickGui3();
   }

   private void drawModuleContextMenu(int n, int n2) {
      if (!Augustus.getInstance().isConfigEditingEnabled()) {
         Augustus.getInstance().getClass();
      } else {
         int menuHeight = this.getModuleContextMenuHeight();
         RenderUtil.drawRect6(this.contextMenuX, this.contextMenuY, this.contextMenuX + 130, this.contextMenuY + menuHeight, 40, 39, 3);
         RenderUtil.drawRectOutline((double)this.contextMenuX, (double)this.contextMenuY, (double)(this.contextMenuX + 130), (double)(this.contextMenuY + menuHeight), 1.0F, Color.BLACK);
         int colorInt = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
         CustomFontUtil consolas30 = FontManager.consolas30;
         double d = (double)(this.contextMenuX + 2);
         double d2 = (double)(this.contextMenuY + 2);
         int hoveredColor = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY, 130, 19);
         double d3 = d2;
         double d4 = d;
         consolas30.drawString(SettingNameManager.translate("Import Settings"), d4, d3, hoveredColor);
         consolas30 = FontManager.consolas30;
         d = (double)(this.contextMenuX + 2);
         d2 = (double)(this.contextMenuY + 2 + 19);
         int hoveredColor2 = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY + 21, 130, 19);
         double d5 = d2;
         double d6 = d;
         consolas30.drawString(SettingNameManager.translate("Export Settings"), d6, d5, hoveredColor2);
         consolas30 = FontManager.consolas30;
         d = (double)(this.contextMenuX + 2);
         d2 = (double)(this.contextMenuY + 2 + 38);
         int hoveredColor3 = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY + 40, 130, 19);
         consolas30.drawString(SettingNameManager.translate("Split"), d, d2, hoveredColor3);
         if (this.contextMenuProfile >= 0) {
            d = (double)(this.contextMenuX + 2);
            d2 = (double)(this.contextMenuY + 2 + 57);
            int hoveredColor4 = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY + 59, 130, 19);
            consolas30.drawString(SettingNameManager.translate("Delete"), d, d2, hoveredColor4);
         }
      }
   }

   public ModuleSettingsPanel getSettingsPanel() {
      return this.settingsPanel;
   }

   public static void drawTooltip(CustomFontUtil customFontUtil, String str, int n, int n2) {
      TooltipRenderer.drawTooltip(customFontUtil, str, n, n2, Augustus.getInstance().getClickGui().getMainWindow().getWidth() - 240 - Augustus.getInstance().getClickGui().getMainWindow().cornerRadius - n);
   }

   public CategoryTabButton getSelectedCategory() {
      return this.selectedCategory2;
   }

   @Override
   public void mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      if (this.isVisible()) {
         super.mouseClicked(mouseX, mouseY, mouseButton);
         ScaledResolution sr = new ScaledResolution(mc);
         GL11.glPushMatrix();
         GL11.glScaled(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
         mouseX *= sr.getScaleFactor();
         mouseY *= sr.getScaleFactor();
         GL11.glPushMatrix();
         mouseX -= this.getX();
         mouseY -= this.getY();
         GL11.glTranslatef((float)this.getX(), (float)this.getY(), 0.0F);
         if (this.handleSearchClick(mouseX, mouseY, mouseButton)) {
            // The click landed in the title bar search field, nothing below should react to it.
            GL11.glPopMatrix();
            GL11.glPopMatrix();
            return;
         }

         int cornerRadius2 = this.cornerRadius;
         int n = Math.max(this.cornerRadius, 30);
         int n2 = this.getWidth() - this.cornerRadius * 2;
         int n3 = this.getHeight() - this.cornerRadius - Math.max(this.cornerRadius, 30);
         if (!this.isMouseOver(cornerRadius2, n, n2, n3, mouseX, mouseY)) {
            GL11.glPopMatrix();
            GL11.glPopMatrix();
         } else {
            int settingsH = this.getHeight() - SETTINGS_Y - this.cornerRadius;
            int paneW = this.getSettingsPaneWidth();
            int secondaryPaneW = this.getSecondarySettingsPaneWidth();
            int gap = SPLIT_GAP;
            int localX = mouseX - SETTINGS_X;
            int localY = mouseY - SETTINGS_Y;
            if (this.isSettingsSplit() && mouseButton == 0) {
               if (localY >= 0 && localY < settingsH && this.isOverSplitClose(localX, localY, this.settingsPanel, paneW, settingsH)
                  || localY >= 0 && localY < settingsH && localX >= paneW + gap && localX < paneW + gap + secondaryPaneW
                     && this.isOverSplitClose(localX - paneW - gap, localY, this.secondarySettingsPanel, secondaryPaneW, settingsH)) {
                  this.closeSplitPane();
                  this.contextMenuModule = null;
                  this.contextMenuCategory = null;
                  this.contextMenuSetting = null;
                  ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE);
                  GL11.glPopMatrix();
                  GL11.glPopMatrix();
                  return;
               }
               if (localX >= paneW + gap / 2 - 6 && localX <= paneW + gap / 2 + 6 && localY >= 0 && localY <= settingsH) {
                  this.draggingSplitVertical = true;
                  this.contextMenuModule = null;
                  this.contextMenuCategory = null;
                  this.contextMenuSetting = null;
                  GL11.glPopMatrix();
                  GL11.glPopMatrix();
                  return;
               }
            }
            if ((mouseButton == 1 || mouseButton == 0) && !this.hoveringCategoryContextMenu) {
               this.contextMenuCategory = null;
            }

            n2 = this.getWidth() - this.cornerRadius - 210;
            if (this.isMouseOver((short)210, (byte)30, n2, (byte)60, mouseX, mouseY) && !this.hoveringModuleContextMenu) {
               for (CategoryTabButton categoryTabButton : (Iterable<CategoryTabButton>)(this.categoryTabs)) {
                  int height2 = categoryTabButton.height;
                  int width2 = categoryTabButton.width;
                  int top = categoryTabButton.top;
                  if (this.isMouseOver(categoryTabButton.left, top, width2, height2, mouseX, mouseY)) {
                     if (this.selectedCategory2 == categoryTabButton && mouseButton == 1) {
                        this.contextMenuCategory = categoryTabButton;
                        this.contextMenuX = mouseX;
                        this.contextMenuY = mouseY;
                        this.contextMenuModule = null;
                     } else if (!this.hoveringCategoryContextMenu) {
                        boolean wasSearching = this.isSearching();
                        this.searchField.setText("");
                        this.lastSearchText = "";
                        int moduleScrollOffset2 = this.moduleScrollOffset;
                        this.selectedCategory2.setScrollOffset(moduleScrollOffset2);
                        this.selectedCategory2 = categoryTabButton;
                        this.moduleScrollOffset = wasSearching ? 0 : categoryTabButton.getScrollOffset();
                        this.moduleScrollBar.resetPendingScroll();
                     }
                     break;
                  }
               }
            }

            if ((mouseButton == 1 || mouseButton == 0) && !this.hoveringModuleContextMenu) {
               this.contextMenuModule = null;
               this.contextMenuProfile = -1;
            }

            boolean shiftDown = GuiScreen.isShiftKeyDown();
            for (Module module : this.getVisibleModules()) {
               if (!module.isHiddenInGui()) {
                  int n9 = module.getGuiX() - 2;
                  n = module.getGuiY();
                  n3 = module.getGuiHeight() + 2;
                  if (this.isMouseOver(n9, n, (short)160, n3, mouseX, mouseY)) {
                     if (mouseButton == 1) {
                        if (shiftDown) {
                           this.toggleSplitModule(module);
                           break;
                        }
                        if (this.selectedModule == module && !(module instanceof ClientAntiCheat)) {
                           this.contextMenuX = mouseX;
                           this.contextMenuY = mouseY;
                           this.contextMenuModule = module;
                           this.contextMenuProfile = -1;
                           this.contextMenuCategory = null;
                        }

                        this.selectedModule = module;
                        if (this.secondaryModule == module) {
                           this.closeSplitPane();
                        }
                        break;
                     }

                     if (mouseButton == 0 && !this.hoveringModuleContextMenu) {
                        module.toggle();
                        break;
                     }
                  }
               }
            }

            if (this.hoveringCategoryContextMenu && mouseButton == 0) {
               this.handleCategoryContextMenuClick(mouseX, mouseY);
            }

            if (!this.hoveringModuleContextMenu) {
               this.categoryScrollBar.mouseClicked(mouseX, mouseY, mouseButton);
               this.moduleScrollBar.mouseClicked(mouseX, mouseY, mouseButton);
            } else if (mouseButton == 0) {
               this.handleModuleContextMenuClick(mouseX, mouseY);
            }

            if (localY >= 0 && localY < settingsH) {
               ModuleSettingsPanel panel = null;
               int panelOffset = 0;
               if (localX >= 0 && localX < paneW) {
                  panel = this.settingsPanel;
               } else if (this.isSettingsSplit() && localX >= paneW + gap && localX < paneW + gap + secondaryPaneW) {
                  panel = this.secondarySettingsPanel;
                  panelOffset = paneW + gap;
               }
               if (panel != null) {
                  this.settingsInteractionOffsetX = SETTINGS_X + panelOffset;
                  this.settingsInteractionOffsetY = SETTINGS_Y;
                  this.activeSettingsPanel = panel;
                  int activePaneWidth = panel == this.secondarySettingsPanel ? secondaryPaneW : paneW;
                  int panelMouseX = localX - panelOffset;
                  int panelMouseY = localY;
                  if (!this.hoveringModuleContextMenu) {
                     int clickWidth = activePaneWidth - (panel.verticalScrollVisible ? 15 : 0);
                     int clickHeight = settingsH - (panel.horizontalScrollVisible ? 15 : 0);
                     if (panelMouseX >= 0 && panelMouseX < clickWidth && panelMouseY >= 0 && panelMouseY < clickHeight) {
                        boolean flag;
                        exitBlock: {
                           if (this.contextMenuSetting != null) {
                              if (this.contextMenuSetting.mouseClicked(panelMouseX, panelMouseY, mouseButton)) {
                                 flag = true;
                                 break exitBlock;
                              }
                           }

                           flag = false;
                        }

                        if (!flag) {
                           panel.mouseClicked(panelMouseX, panelMouseY, mouseButton);
                        }
                     }

                     if (panelMouseX >= 0 && panelMouseX < activePaneWidth && panelMouseY >= 0 && panelMouseY < settingsH) {
                        panel.handleScrollBarClick(panelMouseX, panelMouseY, mouseButton);
                     }
                  }
               }
            }

            GL11.glPopMatrix();
            GL11.glPopMatrix();
            ClickGuiListener.onClickGui3();
         }
      }
   }

   public boolean isHoveringModuleContextMenu() {
      return this.hoveringModuleContextMenu;
   }

   private void drawCategoryContextMenu(int n, int n2) {
      if (!Augustus.getInstance().isConfigEditingEnabled()) {
         Augustus.getInstance().getClass();
      } else {
         RenderUtil.drawRect6(this.contextMenuX, this.contextMenuY, this.contextMenuX + 130, this.contextMenuY + 78, 40, 39, 39);
         RenderUtil.drawRectOutline((double)this.contextMenuX, (double)this.contextMenuY, (double)(this.contextMenuX + 130), (double)(this.contextMenuY + 78), 1.0F, Color.BLACK);
         int colorInt = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
         CustomFontUtil consolas30 = FontManager.consolas30;
         double d = (double)(this.contextMenuX + 2);
         double d2 = (double)(this.contextMenuY + 2);
         int hoveredColor = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY, 130, 19);
         double d3 = d2;
         double d4 = d;
         consolas30.drawString(SettingNameManager.translate("Import Settings"), d4, d3, hoveredColor);
         consolas30 = FontManager.consolas30;
         d = (double)(this.contextMenuX + 2);
         d2 = (double)(this.contextMenuY + 21);
         int hoveredColor2 = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY + 21, 130, 19);
         double d5 = d2;
         double d6 = d;
         consolas30.drawString(SettingNameManager.translate("Export Settings"), d6, d5, hoveredColor2);
         consolas30 = FontManager.consolas30;
         d = (double)(this.contextMenuX + 2);
         d2 = (double)(this.contextMenuY + 40);
         int hoveredColor3 = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY + 40, 130, 19);
         double d7 = d2;
         double d8 = d;
         consolas30.drawString(SettingNameManager.translate("LoadFromConfig"), d8, d7, hoveredColor3);
         consolas30 = FontManager.consolas30;
         d = (double)(this.contextMenuX + 2);
         d2 = (double)(this.contextMenuY + 59);
         int hoveredColor4 = RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, this.contextMenuX, this.contextMenuY + 59, 130, 19);
         double d9 = d2;
         double d10 = d;
         consolas30.drawString(SettingNameManager.translate("ShowInArrayList"), d10, d9, hoveredColor4);
      }
   }

   public Module getSelectedModule() {
      return this.selectedModule;
   }

   private String getSelectedModuleName() {
      return this.getSelectedModule().getName();
   }

   public ArrayList getCategoryTabs() {
      return this.categoryTabs;
   }

   public void setSelectedModule(Module module) {
      if (module != null) {
         this.selectedModule = module;
         if (this.secondaryModule == module) {
            this.closeSplitPane();
         }
      }
   }

}

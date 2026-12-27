package net.augustus.settings;

import java.awt.Color;
import java.io.IOException;
import java.util.ArrayList;
import net.augustus.modules.Module;
import net.augustus.modules.misc.Dummy;
import net.augustus.font.CustomFontUtil;
import net.augustus.clickgui.GuiAnimations;
import net.augustus.clickgui.ModuleSettingsPanel;
import net.augustus.ClientManagers;
import net.augustus.utils.ChatUtil;
import net.augustus.settings.property.BooleanProperty;
import net.augustus.config.ClipboardConfigCodec;
import net.augustus.utils.audio.ClientSounds;
import net.augustus.render.RenderUtil;
import net.augustus.Augustus;
import net.augustus.modules.render.ClickGui;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.opengl.GL11;

public class SettingGroup extends Setting {
   private static final Color TREE_LINE_COLOR = new Color(166, 136, 97);
   private static final Color HEADER_COLOR = new Color(217, 156, 46);
   private int maxChildWidth;
   private final BooleanProperty b;
   private float labelWidth;
   private final ArrayList visibleChildren;
   private int renderedHeight;
   private int measuredChildrenHeight;
   private int visibleChildCount;
   private final ArrayList children;
   private boolean openAnimationInitialized;
   private float openProgress;
   private float animationStartProgress;
   private float animationTargetProgress;
   private long animationStartMs;
   private static boolean revealClipActive;
   private static int revealClipLeft;
   private static int revealClipTop;
   private static int revealClipRight;
   private static int revealClipBottom;

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      if (this.isExpanded()) {
         int n = 20;

         for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
            Setting setting = (Setting)this.visibleChildren.get(i);
            if (setting.isVisible() && setting.isCachedVisible()) {
               if (this.renderY + n + setting.getHeight() > -20 && this.renderY + n < this.boundsHeight + 20) {
                  setting.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
               }

               n += setting.getHeight();
            }
         }
      }
   }

   public SettingGroup(Module module, String str, SettingGroup doubleValue) {
      super(module, doubleValue, str + "Groupygroupy");
      this.children = new ArrayList();
      this.renderedHeight = 0;
      this.maxChildWidth = 0;
      this.b = new BooleanProperty(this, "B", false);
      this.labelWidth = -1.0F;
      this.visibleChildren = new ArrayList();
      this.visibleChildCount = 0;
      this.withDisplayName(str);
      if (module != null && !(module instanceof Dummy)) {
         ClientManagers.settingManager.registerSetting(this);
         doubleValue.getChildren().removeIf(obj -> this.matchesGroupName((Setting)obj));
         doubleValue.getChildren().add(this);
      }
   }

   @Override
   public void resetToDefault() {
      this.b.resetToDefault();
   }

   public SettingGroup visibleWhen(SettingVisibilityCondition condition) {
      return (SettingGroup)super.withVisibility(condition);
   }

   private boolean matchesGroupName(Setting setting) {
      return setting.getName().equals(this.getName());
   }

   public SettingGroup(Module module, String str, boolean flag) {
      super(module, null, str + "Groupygroupy");
      this.children = new ArrayList();
      this.renderedHeight = 0;
      this.maxChildWidth = 0;
      this.b = new BooleanProperty(this, "B", false);
      this.labelWidth = -1.0F;
      this.visibleChildren = new ArrayList();
      this.visibleChildCount = 0;
      this.withDisplayName(str);
      this.setExpanded(flag);
      this.b.setDefaultValue(flag);
      if (module != null && !(module instanceof Dummy)) {
         ClientManagers.settingManager.registerSetting(this);
         this.getParentModule().getSettings().removeIf(obj -> this.matchesGroupName((Setting)obj));
         this.getParentModule().getSettings().add(this);
      }
   }

   @Override
   public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      boolean flag = false;
      int n = 20;
      if (this.isExpanded() && Augustus.getInstance().getClickGui().getMainWindow().contextMenuSetting != this) {
         for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
            Setting setting = (Setting)this.visibleChildren.get(i);
            if (this.isChildRendered(setting)) {
               if (this.renderY + n + setting.getHeight() > -20 && this.renderY + n < this.boundsHeight + 20) {
                  if (setting.mouseClicked(mouseX, mouseY, mouseButton)) {
                     flag = true;
                     break;
                  }
               }

               n += setting.getHeight();
            }
         }
      }

      if (mouseButton == 0 || mouseButton == 1) {
         float f = this.labelWidth + 20.0F;
         if (RenderUtil.isHovered((float)this.renderX, (float)this.renderY, f, this.renderFont.getFontHeight(), mouseX, mouseY)
            && this != Augustus.getInstance().getClickGui().getMainWindow().contextMenuSetting) {
            if (mouseButton == 0) {
               this.setExpanded(!this.isExpanded());
            } else {
               int offsetX = Augustus.getInstance().getClickGui().getMainWindow().getSettingsInteractionOffsetX();
               int offsetY = Augustus.getInstance().getClickGui().getMainWindow().getSettingsInteractionOffsetY();
               Augustus.getInstance().getClickGui().getMainWindow().contextMenuX = mouseX + offsetX;
               Augustus.getInstance().getClickGui().getMainWindow().contextMenuY = mouseY + offsetY;
               Augustus.getInstance().getClickGui().getMainWindow().contextMenuSetting = this;
            }

            flag = true;
         } else if (this == Augustus.getInstance().getClickGui().getMainWindow().contextMenuSetting) {
            int offsetX = Augustus.getInstance().getClickGui().getMainWindow().getSettingsInteractionOffsetX();
            int offsetY = Augustus.getInstance().getClickGui().getMainWindow().getSettingsInteractionOffsetY();
            if (RenderUtil.isHovered(
               (float)Augustus.getInstance().getClickGui().getMainWindow().contextMenuX,
               (float)Augustus.getInstance().getClickGui().getMainWindow().contextMenuY,
               130.0F,
               59.0F,
               mouseX + offsetX,
               mouseY + offsetY
            )) {
               this.handleContextMenuClick(mouseX + offsetX, mouseY + offsetY);
               flag = true;
            } else {
               Augustus.getInstance().getClickGui().getMainWindow().contextMenuSetting = null;
            }
         }
      }

      return flag;
   }

   public boolean hasVisibleChildren() {
      return this.visibleChildCount != 0;
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      super.keyTyped(typedChar, keyCode);
      if (this.isExpanded()) {
         int n = 20;

         for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
            Setting setting = (Setting)this.visibleChildren.get(i);
            if (setting.isVisible() && setting.isCachedVisible()) {
               if (this.renderY + n + setting.getHeight() > -20 && this.renderY + n < this.boundsHeight + 20) {
                  setting.keyTyped(typedChar, keyCode);
               }

               n += setting.getHeight();
            }
         }
      }
   }

   @Override
   public Setting withVisibility(SettingVisibilityCondition condition) {
      return this.visibleWhen(condition);
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      if (this.isExpanded()) {
         int n = 20;

         for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
            Setting setting = (Setting)this.visibleChildren.get(i);
            if (setting.isVisible() && setting.isCachedVisible()) {
               if (this.renderY + n + setting.getHeight() > -20 && this.renderY + n < this.boundsHeight + 20) {
                  setting.mouseReleased(mouseX, mouseY, state);
               }

               n += setting.getHeight();
            }
         }
      }
   }

   private void handleContextMenuClick(int n, int n2) {
      if (Augustus.getInstance().getClickGui().getMainWindow().contextMenuSetting == this && Augustus.getInstance().isConfigEditingEnabled()) {
         int contextMenuX = Augustus.getInstance().getClickGui().getMainWindow().contextMenuX;
         int contextMenuY = Augustus.getInstance().getClickGui().getMainWindow().contextMenuY;
         if (RenderUtil.isHovered((float)contextMenuX, (float)contextMenuY, 130.0F, 19.0F, n, n2)) {
            if (!ClipboardConfigCodec.importSettingGroupFromClipboard(this.getParentModule(), this)) {
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
               ChatUtil.sendChat3("Failed to import " + this.getName() + " to clipboard");
            }
         } else if (RenderUtil.isHovered((float)contextMenuX, (float)(contextMenuY + 21), 130.0F, 19.0F, n, n2)) {
            if (!ClipboardConfigCodec.exportSettingGroup(this.getParentModule(), this)) {
               ClientSounds.playSound(ClientSounds.AUGUSTUS_TEXTURE6);
               ChatUtil.sendChat3("Failed to export " + this.getName() + " to clipboard");
            }
         }
      }
   }

   public boolean isExpanded() {
      return (Boolean)this.b.getValue();
   }

   public void restartOpenAnimation() {
      this.openAnimationInitialized = false;
      this.openProgress = 0.0F;
      this.animationStartProgress = 0.0F;
      this.animationTargetProgress = this.isExpanded() ? 1.0F : 0.0F;
      this.animationStartMs = System.currentTimeMillis();
      for (Object obj : this.children) {
         if (obj instanceof SettingGroup) {
            ((SettingGroup)obj).restartOpenAnimation();
         }
      }
   }

   @Override
   public void renderTooltip() {
      this.drawDescriptionTooltip((int)(this.labelWidth + 20.0F));
      boolean childrenVisible = this.isExpanded() || this.openProgress > 0.001F;

      for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
         Setting setting = (Setting)this.visibleChildren.get(i);
         if (childrenVisible && this.isChildRendered(setting)) {
            setting.renderTooltip();
         } else {
            setting.clearTooltipHover();
         }
      }
   }

   public SettingGroup(Module module, String str) {
      super(module, null, str + "Groupygroupy");
      this.children = new ArrayList();
      this.renderedHeight = 0;
      this.maxChildWidth = 0;
      this.b = new BooleanProperty(this, "B", false);
      this.labelWidth = -1.0F;
      this.visibleChildren = new ArrayList();
      this.visibleChildCount = 0;
      this.withDisplayName(str);
      if (module != null && !(module instanceof Dummy)) {
         ClientManagers.settingManager.registerSetting(this);
         this.getParentModule().getSettings().removeIf(obj -> this.matchesGroupName((Setting)obj));
         this.getParentModule().getSettings().add(this);
      }
   }

   public void setExpanded(boolean flag) {
      this.b.setValue(flag);
   }

   @Override
   public int getHeight() {
      return this.renderedHeight;
   }

   private boolean isChildRendered(Setting setting) {
      return setting.isVisible()
         && setting.isCachedVisible()
         && (setting.isVisualOnly() || !this.getParentModule().isLoadFromConfig() || Augustus.getInstance().isConfigEditingEnabled());
   }

   private void drawTreeLines(Setting setting, int childCount, int n3, int n4, int topOffset, CustomFontUtil customFontUtil) {
      boolean last = setting.equals((Setting)this.visibleChildren.get(childCount - 1));
      float midY = (float)n4 + customFontUtil.getFontHeight() / 2.0F + (float)topOffset;
      RenderUtil.drawRect((double)(n3 + 5), (double)midY, (double)(n3 + (last ? 8 : 7)), (double)(midY - 2.0F), TREE_LINE_COLOR.getRGB());
      RenderUtil.drawRect(
         (double)(n3 + 3),
         (double)((float)n4 + customFontUtil.getFontHeight()),
         (double)(n3 + 5),
         (double)(last ? midY : (float)n4 + customFontUtil.getFontHeight() + (float)topOffset),
         TREE_LINE_COLOR.getRGB()
      );
   }

   @Override
   public void render(int n, int n2, int n3, int n4, int n5, int n6, CustomFontUtil customFontUtil, boolean flag) {
      super.render(n, n2, n3, n4, n5, n6, customFontUtil, flag);
      String displayName2 = this.getDisplayName();
      if (this.consumeLabelDirty(this.labelWidth == -1.0F)) {
         this.labelWidth = (int)customFontUtil.getStringWidth(displayName2);
      }

      long now = System.currentTimeMillis();
      ClickGui gui = GuiAnimations.clickGui();
      boolean animations = gui != null && gui.anim(gui.groupAnimations);
      float targetProgress = this.isExpanded() ? 1.0F : 0.0F;
      if (!this.openAnimationInitialized) {
         this.openAnimationInitialized = true;
         if (animations && targetProgress > 0.0F) {
            this.openProgress = 0.0F;
            this.animationStartProgress = 0.0F;
            this.animationTargetProgress = targetProgress;
            this.animationStartMs = now;
         } else {
            this.openProgress = targetProgress;
            this.animationStartProgress = targetProgress;
            this.animationTargetProgress = targetProgress;
         }
      } else if (this.animationTargetProgress != targetProgress) {
         this.animationStartProgress = this.openProgress;
         this.animationTargetProgress = targetProgress;
         this.animationStartMs = now;
      }

      boolean groupOpening = targetProgress > 0.0F;
      double groupDuration = gui == null ? 220.0 : (groupOpening ? gui.groupOpenDuration.getValue() : gui.groupCloseDuration.getValue());
      double animDuration = Math.max(1.0, groupDuration / (gui == null ? 1.0 : gui.animSpeed(null)));
      if (!animations) {
         this.openProgress = targetProgress;
         this.animationStartProgress = targetProgress;
         this.animationTargetProgress = targetProgress;
      } else if (this.openProgress != targetProgress) {
         double t = GuiAnimations.progress(this.animationStartMs, animDuration, now);
         this.openProgress = (float)(this.animationStartProgress + (targetProgress - this.animationStartProgress) * GuiAnimations.easeOutCubic(t));
         if (t >= 1.0) {
            this.openProgress = targetProgress;
         }
      }

      float easedOpen = (float)GuiAnimations.easeOutCubic(this.openProgress);
      if (flag) {
         int hoveredColor = RenderUtil.getHoveredColor(HEADER_COLOR.getRGB(), 0.149, n, n2, this.renderX, this.renderY, (int)(this.labelWidth + 20.0F), (int)customFontUtil.getFontHeight());
         customFontUtil.drawString(displayName2, (double)n3, (double)n4, hoveredColor);
         float f = (float)n3 + this.labelWidth + 11.0F;
         float f2 = (float)(n4 + 8);
         if (animations && gui.groupTriangleRotation.getValue()) {
            GL11.glPushMatrix();
            GlStateManager.translate(f, f2, 0.0F);
            GlStateManager.rotate(180.0F * (1.0F - easedOpen), 0.0F, 0.0F, 1.0F);
            GlStateManager.translate(-f, -f2, 0.0F);
            RenderUtil.drawFilledTriangle(f, f2, 10.0F, hoveredColor);
            GL11.glPopMatrix();
         } else {
            if (!this.isExpanded()) {
               GL11.glPushMatrix();
               GlStateManager.translate(f, f2, 0.0F);
               GlStateManager.rotate(180.0F, 0.0F, 0.0F, 1.0F);
               GlStateManager.translate(-f, -f2, 0.0F);
            }

            RenderUtil.drawFilledTriangle(f, f2, 10.0F, hoveredColor);
            if (!this.isExpanded()) {
               GL11.glPopMatrix();
            }
         }
      }

      String animationMode = gui == null || gui.groupAnimation.getSelectedValue() == null ? "Reveal" : gui.groupAnimation.getSelectedValue();
      if (animations && "Reveal".equals(animationMode)) {
         int estimatedChildHeight = 0;
         for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
            Setting setting = (Setting)this.visibleChildren.get(i);
            if (this.isChildRendered(setting)) {
               estimatedChildHeight += Math.max(1, setting.getHeight());
            }
         }

         int clipChildHeight = Math.max(estimatedChildHeight, this.measuredChildrenHeight);
         this.renderedHeight = 20 + Math.round(7.0F * (1.0F - easedOpen)) + Math.round((float)clipChildHeight * easedOpen);
         if (this.openProgress > 0.001F || this.isExpanded()) {
            int actualChildHeight = this.renderRevealChildren(n, n2, n3, n4, n5, n6, customFontUtil, flag, easedOpen, clipChildHeight);
            this.measuredChildrenHeight = actualChildHeight;
            this.renderedHeight = 20 + Math.round(7.0F * (1.0F - easedOpen)) + Math.round((float)actualChildHeight * easedOpen);
         }

         return;
      }

      this.renderedHeight = 20 + Math.round(7.0F * (1.0F - easedOpen));
      if (this.openProgress > 0.001F || this.isExpanded()) {
         double delayMs = gui == null ? 0.0 : Math.max(0.0, gui.groupDelay.getValue());
         double childDuration = Math.max(1.0, animDuration * 0.75);
         double slideDistance = gui == null ? 0.0 : Math.max(0.0, gui.groupSlideDistance.getValue());
         for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
            Setting setting = (Setting)this.visibleChildren.get(i);
            if (this.isChildRendered(setting)) {
               float childProgress = 1.0F;
               if (animations) {
                  if (this.animationTargetProgress > 0.0F) {
                     double childElapsed = (double)(now - this.animationStartMs) - (double)i * delayMs;
                     childProgress = (float)GuiAnimations.easeOutCubic(childElapsed / childDuration);
                  } else {
                     childProgress = this.openProgress;
                  }
               }

               if (childProgress <= 0.001F) {
                  continue;
               }

               int childX = n3 + 11;
               int childY = n4 + this.renderedHeight;
               float slide = (float)(slideDistance * (double)(1.0F - childProgress));
               float offsetX = animationMode.equals("Left") ? -slide : (animationMode.equals("Right") ? slide : 0.0F);
               float offsetY = animationMode.equals("Down") ? slide : (animationMode.equals("Up") ? -slide : (animationMode.equals("Left") || animationMode.equals("Right") ? 0.0F : slide * 0.4F));
               GL11.glPushMatrix();
               GL11.glTranslatef(offsetX, (float)childY + offsetY, 0.0F);
               GL11.glScalef(1.0F, Math.max(0.01F, childProgress), 1.0F);
               GL11.glTranslatef(0.0F, -(float)childY, 0.0F);
               setting.render(n, n2, childX, childY, n5 - 10, n6, customFontUtil, flag);
               GL11.glPopMatrix();
               int allocatedHeight = Math.max(1, Math.round((float)setting.getHeight() * childProgress));
               if (this.openProgress >= 0.999F && childProgress >= 0.999F) {
                  this.drawTreeLines(setting, this.visibleChildCount, n3, n4, this.renderedHeight, customFontUtil);
               }

               this.renderedHeight += allocatedHeight;
               if (this.maxChildWidth < setting.getContentWidth()) {
                  this.maxChildWidth = setting.getContentWidth();
               }
            }
         }
      }
   }

   private int renderRevealChildren(int n, int n2, int n3, int n4, int n5, int n6, CustomFontUtil customFontUtil, boolean flag, float easedOpen, int totalChildHeight) {
      boolean previousClipActive = revealClipActive;
      int previousLeft = revealClipLeft;
      int previousTop = revealClipTop;
      int previousRight = revealClipRight;
      int previousBottom = revealClipBottom;
      boolean clipSet = false;
      boolean clipEmpty = false;
      if (easedOpen < 0.999F && totalChildHeight > 0) {
         int panelX = ModuleSettingsPanel.getActivePanelScreenX();
         int panelY = ModuleSettingsPanel.getActivePanelScreenY();
         int left = panelX - 3;
         int right = panelX + ModuleSettingsPanel.getActivePanelWidth();
         int top = Math.max(panelY + ModuleSettingsPanel.getActivePanelContentTop() - 5, panelY + n4);
         int bottom = Math.min(panelY + ModuleSettingsPanel.getActivePanelHeight(), panelY + n4 + this.renderedHeight);
         if (previousClipActive) {
            left = Math.max(left, previousLeft);
            top = Math.max(top, previousTop);
            right = Math.min(right, previousRight);
            bottom = Math.min(bottom, previousBottom);
         }

         if (bottom <= top || right <= left) {
            clipEmpty = true;
         } else {
            RenderUtil.scissorRectScaled((float)left, (float)top, (float)right, (float)bottom, 1.0);
            revealClipActive = true;
            revealClipLeft = left;
            revealClipTop = top;
            revealClipRight = right;
            revealClipBottom = bottom;
            clipSet = true;
         }
      }

      int actualChildrenHeight = 0;
      if (!clipEmpty) {
         int childY = n4 + 20;
         for (int i = 0; i < this.visibleChildCount && i < this.visibleChildren.size(); i++) {
            Setting setting = (Setting)this.visibleChildren.get(i);
            if (this.isChildRendered(setting)) {
               setting.render(n, n2, n3 + 11, childY, n5 - 10, n6, customFontUtil, flag);
               int childHeight = Math.max(1, setting.getHeight());
               this.drawTreeLines(setting, this.visibleChildCount, n3, n4, childY - n4, customFontUtil);
               childY += childHeight;
               actualChildrenHeight += childHeight;
               if (this.maxChildWidth < setting.getContentWidth()) {
                  this.maxChildWidth = setting.getContentWidth();
               }
            }
         }
      } else {
         actualChildrenHeight = this.measuredChildrenHeight;
      }

      if (clipSet) {
         if (previousClipActive) {
            RenderUtil.scissorRectScaled((float)previousLeft, (float)previousTop, (float)previousRight, (float)previousBottom, 1.0);
         } else {
            int panelX = ModuleSettingsPanel.getActivePanelScreenX();
            int panelY = ModuleSettingsPanel.getActivePanelScreenY();
            RenderUtil.scissorRectScaled(
               (float)panelX,
               (float)(panelY + ModuleSettingsPanel.getActivePanelContentTop() - 5),
               (float)(panelX + ModuleSettingsPanel.getActivePanelWidth()),
               (float)(panelY + ModuleSettingsPanel.getActivePanelHeight()),
               1.0
            );
         }

         revealClipActive = previousClipActive;
         revealClipLeft = previousLeft;
         revealClipTop = previousTop;
         revealClipRight = previousRight;
         revealClipBottom = previousBottom;
      }
      return actualChildrenHeight;
   }

   public SettingGroup(Module module, String str, boolean flag, SettingGroup doubleValue) {
      super(module, doubleValue, str + "Groupygroupy");
      this.children = new ArrayList();
      this.renderedHeight = 0;
      this.maxChildWidth = 0;
      this.b = new BooleanProperty(this, "B", false);
      this.labelWidth = -1.0F;
      this.visibleChildren = new ArrayList();
      this.visibleChildCount = 0;
      this.withDisplayName(str);
      this.setExpanded(flag);
      this.b.setDefaultValue(flag);
      if (module != null && !(module instanceof Dummy)) {
         ClientManagers.settingManager.registerSetting(this);
         doubleValue.getChildren().removeIf(obj -> this.matchesGroupName((Setting)obj));
         doubleValue.getChildren().add(this);
      }
   }

   public ArrayList getChildren() {
      return this.children;
   }

   @Override
   public int getContentWidth() {
      return this.maxChildWidth;
   }

   @Override
   public void updateVisibility() {
      super.updateVisibility();
      this.visibleChildCount = 0;

      for (Setting setting : (Iterable<Setting>)(this.children)) {
         setting.setCachedVisible(setting.isVisible());
         setting.setRenderFont(this.renderFont);
         if (setting.isVisible() && setting.isCachedVisible() && (setting.isVisualOnly() || !this.getParentModule().isLoadFromConfig() || Augustus.getInstance().isConfigEditingEnabled())) {
            if (this.visibleChildren.size() <= this.visibleChildCount) {
               this.visibleChildren.add(setting);
            } else {
               this.visibleChildren.set(this.visibleChildCount, setting);
            }

            this.visibleChildCount++;
         }
      }

      for (Setting setting2 : (Iterable<Setting>)(this.children)) {
         setting2.updateVisibility();
      }
   }
}

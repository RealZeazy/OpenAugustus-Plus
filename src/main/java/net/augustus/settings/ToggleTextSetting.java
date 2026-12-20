package net.augustus.settings;

import java.io.IOException;
import net.augustus.ClientManagers;
import net.augustus.font.CustomFontUtil;
import net.augustus.modules.Module;
import net.augustus.render.RenderUtil;
import net.augustus.settings.property.BooleanProperty;

public class ToggleTextSetting extends Setting {
   private final BooleanProperty b;
   private final String enabledLabel;
   private final String disabledLabel;
   private int labelWidth = -1;
   private int valueWidth = 0;

   public ToggleTextSetting(Module module, SettingGroup parent, String name, boolean defaultValue) {
      this(module, parent, name, defaultValue, "Swapped", "Normal");
   }

   public ToggleTextSetting(Module module, SettingGroup parent, String name, boolean defaultValue, String enabledLabel, String disabledLabel) {
      super(module, parent, name);
      this.enabledLabel = enabledLabel;
      this.disabledLabel = disabledLabel;
      this.b = new BooleanProperty(this, "B", defaultValue);
      this.b.setDefaultValue(defaultValue);
   }

   public boolean getValue() {
      return (Boolean)this.b.getValue();
   }

   public void setValue(boolean flag) {
      if (this.getValue() != flag) {
         this.notifyValueChanged();
      }

      this.b.setValue(flag);
   }

   @Override
   public void resetToDefault() {
      this.setValue((Boolean)this.b.getDefaultValue());
   }

   @Override
   public int getHeight() {
      return 27;
   }

   @Override
   public void render(int n, int n2, int n3, int n4, int n5, int n6, CustomFontUtil customFontUtil, boolean flag) {
      super.render(n, n2, n3, n4, n5, n6, customFontUtil, flag);
      String label = this.getDisplayName() + ": ";
      if (this.consumeLabelDirty(this.labelWidth == -1)) {
         this.labelWidth = (int)customFontUtil.getStringWidth(label);
      }

      if (flag) {
         int textColor = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
         customFontUtil.drawString(label, (double)n3, (double)n4, textColor);
         String valueText = SettingNameManager.translate(this.getValue() ? this.enabledLabel : this.disabledLabel);
         int baseColor = this.getValue()
            ? ClientManagers.moduleManager.clickGui.enabledColor.getColorInt((byte)0)
            : ClientManagers.moduleManager.clickGui.disabledColor.getColorInt((byte)0);
         int hoverColor = RenderUtil.getHoveredColor(
            baseColor,
            0.16,
            n,
            n2,
            n3 + this.labelWidth - 8,
            n4 - 4,
            (int)customFontUtil.getStringWidth(valueText) + 16,
            (int)(customFontUtil.getFontHeight() + 5.0F)
         );
         customFontUtil.drawString(valueText, (double)(n3 + this.labelWidth), (double)n4, hoverColor);
         this.valueWidth = (int)customFontUtil.getStringWidth(valueText);
         this.contentWidth = this.labelWidth + this.valueWidth + 20;
      }
   }

   @Override
   public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      if (mouseButton == 0
         && RenderUtil.isHovered(
            (float)(this.renderX + this.labelWidth - 8),
            (float)(this.renderY - 4),
            (float)(this.valueWidth + 16),
            (float)((int)this.renderFont.getFontHeight() + 5),
            mouseX,
            mouseY
         )) {
         this.setValue(!this.getValue());
         this.notifyUserChanged();
         return true;
      }

      return false;
   }

   @Override
   public void renderTooltip() {
      this.drawDescriptionTooltip(this.labelWidth + this.valueWidth);
   }
}

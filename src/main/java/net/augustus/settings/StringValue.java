package net.augustus.settings;

import java.io.IOException;
import java.util.Arrays;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;
import net.augustus.modules.Module;
import net.augustus.font.CustomFontUtil;
import net.augustus.ClientManagers;
import net.augustus.font.FontManager;
import net.augustus.settings.property.StringProperty;
import net.augustus.render.RenderUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.network.PacketThreadUtil;

public class StringValue extends Setting {
   private final ConcurrentHashMap optionWidthCache;
   private int labelWidth;
   private final StringProperty s;
   private static final int SEPARATOR_WIDTH;
   private int renderedHeight;
   private String[] options;
   private TextInputSetting customInput;
   private boolean inlineCustomInput;

   public String getSelectedValue() {
      return (String)this.s.getValue();
   }

   @Override
   public boolean isFocused() {
      return this.inlineCustomInput && this.customInput != null && this.customInput.isFocused();
   }

   @Override
   public void onGuiClosed() {
      if (this.inlineCustomInput && this.customInput != null) {
         this.customInput.unfocusTextField();
      }
   }

   @Override
   public void updateVisibility() {
      super.updateVisibility();
      if (this.inlineCustomInput && this.customInput != null && !this.isVisible()) {
         this.customInput.unfocusTextField();
      }
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      super.keyTyped(typedChar, keyCode);
      if (this.inlineCustomInput && this.customInput != null) {
         this.customInput.keyTyped(typedChar, keyCode);
         this.customInput.syncTextFieldValue();
      }
   }

   private boolean isInlineCustomOption(String option) {
      return this.inlineCustomInput && this.customInput != null && "Custom".equals(option);
   }

   private String getOptionLabel(String option) {
      if (this.isInlineCustomOption(option)) {
         String custom = this.customInput.getValue();
         if (custom != null && !custom.isEmpty()) {
            return custom;
         }
      }

      return SettingNameManager.displayOption(this, option);
   }

   private int getOptionWidth(String option) {
      if (this.isInlineCustomOption(option)) {
         int width = (int)FontManager.consolas30Booleans.getStringWidth(this.getOptionLabel(option));
         this.optionWidthCache.put(option, width);
         return width;
      }

      Integer cached = (Integer)this.optionWidthCache.get(option);
      if (cached == null) {
         int width = (int)FontManager.consolas30Booleans.getStringWidth(this.getOptionLabel(option));
         this.optionWidthCache.put(option, width);
         return width;
      }

      return cached;
   }

   @Override
   public int getHeight() {
      return this.renderedHeight;
   }

   public StringValue(Module module, String str, String str2, String[] strings, SettingGroup doubleValue) {
       this(str, module, doubleValue, str2, strings);
   }

   public void setOptions(String[] strings) {
      if (Minecraft.getMinecraft().isCallingFromMinecraftThread()) {
         this.applyOptions(strings);
      } else {
         PacketThreadUtil.runOnMainThreadImmediate(() -> {
            this.applyOptions(strings);
         });
      }
   }

   private void updateLabelWidth() {
      if (this.consumeLabelDirty(this.labelWidth == -1)) {
         this.labelWidth = (int)FontManager.consolas30Booleans.getStringWidth(this.getDisplayName() + ": ");
         if (this.options != null) {
            this.applyOptions(this.options);
         }
      }
   }

   public StringValue(Module module, String str, String str2, String[] strings) {
       this(str, module, null, str2, strings);
   }

   @Override
   public void resetToDefault() {
      this.setSelectedValue((String)this.s.getDefaultValue());
   }

   public void setSelectedValue(String str) {
      if (!str.equals(this.getSelectedValue())) {
         this.notifyValueChanged();
      }

      this.s.setValue(str);
   }

   @Override
   public void render(int n, int n2, int n3, int n4, int n5, int n6, CustomFontUtil customFontUtil, boolean flag) {

      try {
         customFontUtil = FontManager.consolas30Booleans;
         super.render(n, n2, n3, n4, n5, n6, customFontUtil, flag);
         this.updateLabelWidth();
         if (flag) {
            String str = this.getDisplayName() + ": ";
            int colorInt = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
            int colorInt2 = ClientManagers.moduleManager.clickGui.hoverTextColor.getColorInt((byte)0);
            double d = (double)n3;
            customFontUtil.drawString(str, d, (double)n4, colorInt);
            int n7 = n3 + this.labelWidth;
            int n8 = n4;
            int n9 = 0;
            int customOptionX = 0;
            int customOptionY = 0;
            boolean customOptionVisible = false;

            for (String str2 : this.getOptions()) {
               try {
                  int num = this.getOptionWidth(str2);
                  if (n7 + num + (n9 < this.getOptions().length - 1 ? SEPARATOR_WIDTH : 0) > n5) {
                     n8 += (int)(customFontUtil.getFontHeight() + 1.0F);
                     n7 = n3 + this.labelWidth;
                  }

                  boolean customEditing = this.isInlineCustomOption(str2) && this.customInput.isFocused();
                  if (this.isInlineCustomOption(str2)) {
                     customOptionX = n7;
                     customOptionY = n8;
                     customOptionVisible = true;
                  }

                  int n10 = str2.equals(this.getSelectedValue())
                     ? RenderUtil.getHoveredColor(colorInt2, 0.1294, n, n2, n7 - 6, n8, num + 12, (int)(customFontUtil.getFontHeight() + 1.0F))
                     : RenderUtil.getHoveredColor(colorInt, 0.2, n, n2, n7 - 6, n8, num + 12, (int)(customFontUtil.getFontHeight() + 1.0F));
                  boolean flag3 = n9 < this.getOptions().length - 1;
                  d = (double)n7;
                  if (!customEditing) {
                     customFontUtil.drawString(this.getOptionLabel(str2), d, (double)n8, n10);
                  }

                  n7 += num;
                  if (flag3) {
                     d = (double)n7;
                     double d6 = (double)n8;
                     double d7 = d;
                     customFontUtil.drawString(", ", d7, d6, colorInt);
                     n7 += SEPARATOR_WIDTH;
                  }

                  if (n9 > 150) {
                     customFontUtil = FontManager.consolas30Default;
                  }

                  n9++;
               } catch (Exception e) {
                  String str4 = this.getName() + " " + this.getParentModuleName() + " " + Arrays.toString((Object[])this.getOptions()) + " " + customFontUtil;
                  throw new RuntimeException(str4, e);
               }
            }

            if (this.inlineCustomInput && this.customInput != null && this.customInput.isFocused() && customOptionVisible) {
               this.customInput.renderInline(customOptionX, customOptionY, n, n2, customFontUtil, colorInt);
            }

            this.renderedHeight = (int)((float)n8 + customFontUtil.getFontHeight() + 12.0F - (float)n4);
            this.contentWidth = 150;
         }
      } catch (Exception e2) {
         String str5 = this.getName() + " " + this.getParentModuleName() + " " + Arrays.toString((Object[])this.getOptions()) + " " + customFontUtil;
         throw new RuntimeException(str5, e2);
      }
   }

   @Override
   public void randomize() {
      if (!this.getBaseDisplayName().contains("Point selection mode")) {
         this.setSelectedValue(this.options[ThreadLocalRandom.current().nextInt(this.options.length)]);
      }
   }

   private StringValue(String str, Module module, SettingGroup doubleValue, String str2, String[] strings) {
       super(module, doubleValue, str);
      this.s = (StringProperty)new StringProperty(this, "S", "").withOnValueChanged(obj -> this.setSelectedValue((String)obj));
      this.renderedHeight = 0;
      this.labelWidth = -1;
      this.optionWidthCache = new ConcurrentHashMap();
      this.s.setValue(str2);
      this.s.setDefaultValue(str2);
      this.setOptions(strings);
   }

   static {
      String str = ", ";
      SEPARATOR_WIDTH = (int)FontManager.consolas30Booleans.getStringWidth(str);
   }

   public int getSelectedIndex() {
      return Arrays.asList(this.options).indexOf(this.getSelectedValue());
   }

   public String[] getOptions() {
      return this.options;
   }

   @Override
   public void renderTooltip() {
      this.drawDescriptionTooltip(this.labelWidth);
   }

   private void applyOptions(String[] strings) {
      this.options = strings;
      this.optionWidthCache.clear();

      for (String str : strings) {
         if (str != null) {
            this.optionWidthCache.put(str, (int)FontManager.consolas30Booleans.getStringWidth(SettingNameManager.displayOption(this, str)));
         }
      }
   }

   public StringValue withCustomInput(TextInputSetting setting) {
      return this.withCustomInput(setting, false);
   }

   public StringValue withCustomInput(TextInputSetting setting, boolean inline) {
      this.customInput = setting;
      this.inlineCustomInput = inline;
      return this;
   }

   @Override
   public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      boolean flag = false;
      if (mouseButton == 0 || mouseButton == 1) {
         int n = this.renderX + this.labelWidth;
         int renderY2 = this.renderY;
         int n2 = 0;
         boolean clickedOption = false;

         for (String str : this.getOptions()) {
            int num = this.getOptionWidth(str);
            if (n + num + (n2 < this.getOptions().length - 1 ? SEPARATOR_WIDTH : 0) > this.boundsWidth) {
               renderY2 += (int)(this.renderFont.getFontHeight() + 1.0F);
               n = this.renderX + this.labelWidth;
            }

            if (RenderUtil.isHovered((float)(n - 6), (float)renderY2, (float)(num + 12), (float)((int)(this.renderFont.getFontHeight() + 1.0F)), mouseX, mouseY)) {
               clickedOption = true;
               this.notifyUserChanged();
               this.setSelectedValue(str);
               if ("Custom".equals(str) && this.customInput != null) {
                  if (this.inlineCustomInput) {
                     this.customInput.focusInlineTextField();
                  } else if (mouseButton == 1) {
                     this.customInput.focusTextField();
                  }
               } else if (this.inlineCustomInput && this.customInput != null) {
                  this.customInput.unfocusTextField();
               }

               flag = true;
               break;
            }

            n += num;
            if (n2 < this.getOptions().length - 1) {
               n += SEPARATOR_WIDTH;
            }

            n2++;
         }

         if (!clickedOption && this.inlineCustomInput && this.customInput != null) {
            this.customInput.unfocusTextField();
         }
      }

      return flag;
   }

}

package net.augustus.settings;

import java.io.IOException;
import java.util.Objects;
import net.augustus.modules.Module;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.clickgui.components.SliderComponent;
import net.augustus.clickgui.components.TextFieldComponent;
import net.augustus.modules.render.ClickGui;
import net.augustus.utils.input.KeyboardInputUtil;
import net.augustus.font.CustomFontUtil;
import net.augustus.ClientManagers;
import net.augustus.settings.property.DoubleProperty;
import net.augustus.font.FontManager;
import net.augustus.utils.math.MathStatisticsUtil;
import net.augustus.render.RenderUtil;
import net.augustus.Augustus;
import net.minecraft.util.MathHelper;

public class DoubleValue extends Setting {
   private final TextFieldComponent textField;
   private int decimalPlaces;
   private boolean wasArrowAdjusting;
   private long arrowPressStartTimeMs;
   private long lastArrowRepeatTimeMs;
   private boolean scrollAdjusted;
   private final SliderComponent slider;
   private double minValue;
   private int labelWidth;
   private final DoubleProperty v;
   private double lastSyncedValue;
   private boolean arrowAdjusting;
   private double maxValue;
   private double step = 0.0;
   private long valueAnimationStartMs;
   private int valueAnimationGeneration = -1;
   private boolean valueAnimating;
   private double animatedValue;
   private static final int DEFAULT_SLIDER_WIDTH = 200;
   private static final int INLINE_TOGGLE_WIDTH = 46;
   private static final int INLINE_TOGGLE_GAP = 4;
   private ToggleTextSetting inlineToggle;

   @Override
   public int getHeight() {
      return 27;
   }

   public DoubleValue visibleWhen(SettingVisibilityCondition condition) {
      this.visibilityCondition = condition;
      return this;
   }

   @Override
   public void render(int n, int n2, int n3, int n4, int n5, int n6, CustomFontUtil customFontUtil, boolean flag) {
      customFontUtil = FontManager.consolas30TextField;
      super.render(n, n2, n3, n4, n5, n6, customFontUtil, flag);
      String str = this.getDisplayName() + ": ";
      this.wasArrowAdjusting = this.arrowAdjusting;
      if (this.consumeLabelDirty(this.labelWidth == -1)) {
         this.labelWidth = (int)customFontUtil.getStringWidth(str);
      }

      if (flag) {
         int colorInt = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
         int colorInt2 = ClientManagers.moduleManager.clickGui.hoverTextColor.getColorInt((byte)0);
         customFontUtil.drawString(str, (double)n3, (double)n4, colorInt);
         n3 += this.labelWidth;
         int sliderWidth = this.inlineToggle != null ? DEFAULT_SLIDER_WIDTH - INLINE_TOGGLE_WIDTH - INLINE_TOGGLE_GAP : DEFAULT_SLIDER_WIDTH;
         int hoveredColor = RenderUtil.getHoveredColor(
            colorInt,
            0.2,
            n,
            n2,
            (int)((float)n3 + (float)(sliderWidth - this.textField.getTextWidth()) / 2.0F) - 4,
            n4,
            this.textField.getTextWidth() + 8,
            (int)(customFontUtil.getFontHeight() + 1.0F)
         );
         if (RenderUtil.isHovered((float)this.slider.getX(), (float)this.slider.getY(), (float)this.slider.getSliderWidth(), (float)this.slider.getSliderHeight(), n, n2)) {
            if (this.arrowAdjusting
               && (KeyboardInputUtil.isKeyDown(203) || KeyboardInputUtil.isKeyDown(205))
               && System.currentTimeMillis() - this.arrowPressStartTimeMs >= 400L
               && System.currentTimeMillis() - this.lastArrowRepeatTimeMs >= 50L) {
               double d4 = this.getIncrement() * (double)(KeyboardInputUtil.isKeyDown(203) ? -1 : 1);
               double next = this.normalizeUserValue(this.getValue() + d4);
               if (next != this.getValue() && next >= this.minValue && next <= this.maxValue) {
                  this.setValue(next);
                  this.notifyValueChanged();
                  this.notifyUserChanged();
               }

               this.lastArrowRepeatTimeMs = System.currentTimeMillis();
            }

            this.scrollAdjusted = false;
            if (KeyboardInputUtil.isCtrlDown()) {
               int lastDelta = Augustus.getInstance().getMouseWheelTracker().lastDelta;
               if (lastDelta != 0) {
                  lastDelta = lastDelta > 0 ? 1 : -1;
                  double d6 = this.getIncrement() * (double)lastDelta;
                  double next = this.normalizeUserValue(this.getValue() + d6);
                  if (next != this.getValue() && next <= this.maxValue && next >= this.minValue) {
                     this.setValue(next);
                     this.notifyValueChanged();
                     this.notifyUserChanged();
                     this.scrollAdjusted = true;
                  }
               }
            }
         }

         if (!KeyboardInputUtil.isKeyDown(203) && !KeyboardInputUtil.isKeyDown(205)) {
            this.arrowAdjusting = false;
         }

         int colorInt3 = ClientManagers.moduleManager.clickGui.headerColor.getColorInt((byte)0);
         ClickGui clickGui = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
         boolean onlyBarFill = clickGui != null && clickGui.onlyBarFill != null && clickGui.onlyBarFill.getValue();
         boolean animating = this.updateValueAnimation();
         double visualValue = animating ? this.animatedValue : this.getValue();
         double d11 = this.slider.drawSlider(n3, n4 - 2, (short)sliderWidth, (byte)20, n, n2, visualValue, this.minValue, this.maxValue, this.decimalPlaces, customFontUtil, colorInt3, RenderUtil.getHoveredColor(colorInt2, 0.1294, n, n2, n3, n4 - 2, sliderWidth, 20));
         if (!animating) {
            if (d11 != this.getValue()) {
               this.notifyValueChanged();
               this.notifyUserChanged();
            }

            this.setValue(d11);
         }

         if (animating && !this.textField.isFocused()) {
            if (onlyBarFill) {
               String actualText = this.formatValue(this.roundToDecimals(this.getValue(), this.decimalPlaces));
               if (!actualText.equals(this.textField.getText())) {
                  this.textField.setText(actualText);
               }
            } else {
               this.textField.setText(this.formatValue(this.roundToDecimals(this.animatedValue, this.decimalPlaces)));
            }
         }

         int n10 = (int)((float)n3 + (float)(sliderWidth - this.textField.getTextWidth()) / 2.0F);
         this.textField.drawTextField(n10, n4, n, n2, customFontUtil, hoveredColor);
         if (this.inlineToggle != null) {
            int toggleX = n3 + sliderWidth + INLINE_TOGGLE_GAP;
            int toggleY = n4 - 2;
            RenderUtil.drawRectOutline2((double)toggleX, (double)toggleY, (double)(toggleX + INLINE_TOGGLE_WIDTH), (double)(toggleY + 20), 2.0F, colorInt3);
            String toggleLabel = this.inlineToggle.getDisplayName();
            int stateColor = this.inlineToggle.getValue()
               ? ClientManagers.moduleManager.clickGui.enabledColor.getColorInt((byte)0)
               : ClientManagers.moduleManager.clickGui.disabledColor.getColorInt((byte)0);
            int toggleTextColor = RenderUtil.getHoveredColor(stateColor, 0.16, n, n2, toggleX, toggleY, INLINE_TOGGLE_WIDTH, 20);
            int toggleTextWidth = (int)customFontUtil.getStringWidth(toggleLabel);
            customFontUtil.drawString(toggleLabel, (double)(toggleX + (INLINE_TOGGLE_WIDTH - toggleTextWidth) / 2), (double)n4, toggleTextColor);
         }
         if (!animating) {
            if (this.textField.isFocused()) {
               if (!Objects.equals(this.textField.getText(), "")) {
                  if (!this.textField.getText().equals("-") && !this.textField.getText().endsWith("-") && !this.textField.getText().endsWith("E")) {
                     Double d12 = this.tryParseDouble(this.textField.getText());
                     if (d12 != null) {
                        double d13 = d12;
                        double d15 = this.normalizeTypedValue(d13);
                        if (d15 != this.getValue()) {
                           this.notifyValueChanged();
                           this.notifyUserChanged();
                        }

                        this.setValue(d15);
                     }
                  } else {
                     this.setValue(1.7976931348623157E308);
                  }
               }
            } else {
               double value2 = this.getValue();
               Double d17;
               if (this.textField.getText() != null && !this.textField.getText().isEmpty()) {
                  d17 = this.tryParseDouble(this.textField.getText());
               } else {
                  d17 = null;
               }

               Double d18 = d17;
               if (this.lastSyncedValue != value2 || d18 != null && d18 != value2) {
                  this.textField.setText(this.formatValue(value2));
               } else if (this.textField.getText() != null && this.textField.getText().isEmpty()) {
                  this.textField.setText(this.formatValue(this.lastSyncedValue));
               }

               this.lastSyncedValue = this.getValue();
            }
         }

         this.setFocused(this.textField.isFocused() || this.slider.isDragging());
         this.contentWidth = n3 + 220;
      }
   }

   public TextFieldComponent getTextField() {
      return this.textField;
   }

   public void setValue(double d) {
      DoubleProperty doubleProperty = this.v;
      Double d2 = d;
      doubleProperty.setValue(d2);
   }

   public DoubleValue withStep(double step) {
      this.step = Math.max(0.0, step);
      if (this.slider != null) {
         this.slider.setStep(this.step);
      }
      return this;
   }

   public DoubleValue withInlineToggle(ToggleTextSetting toggle) {
      this.inlineToggle = toggle;
      if (toggle != null) {
         toggle.setVisibilityCondition(() -> false);
      }
      return this;
   }

   public double getStep() {
      return this.step;
   }

   private double getIncrement() {
      return this.step > 0.0 ? this.step : 1.0 / Math.pow(10.0, (double)Math.min(this.decimalPlaces, 3));
   }

   private double normalizeUserValue(double value) {
      double clamped = MathHelper.clamp_double(value, Math.min(this.minValue, this.maxValue), Math.max(this.minValue, this.maxValue));
      if (this.step > 0.0) {
         clamped = this.minValue + Math.round((clamped - this.minValue) / this.step) * this.step;
      }

      return this.roundToDecimals(MathHelper.clamp_double(clamped, Math.min(this.minValue, this.maxValue), Math.max(this.minValue, this.maxValue)), this.decimalPlaces);
   }

   private double normalizeTypedValue(double value) {
      double normalized = value;
      if (this.step > 0.0) {
         normalized = this.minValue + Math.round((normalized - this.minValue) / this.step) * this.step;
      }

      return this.roundToDecimals(normalized, this.decimalPlaces);
   }

   public void setMaxValue(double d) {
      this.maxValue = d;
   }

   public void setMinValue(double d) {
      this.minValue = d;
   }

   private String formatValue(double value) {
      int intValue = (int)value;
      return (double)intValue == value ? String.valueOf(intValue) : String.valueOf(value);
   }

   private boolean updateValueAnimation() {
      ClickGui clickGui = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.clickGui : null;
      int generation = ClickGuiScreen.openAnimationGeneration;
      if (clickGui == null || !clickGui.animation.getValue() || !clickGui.valueAnimation.getValue() || this.textField.isFocused() || this.slider.isDragging()) {
         this.stopValueAnimation();
         return false;
      }

      if (this.valueAnimationGeneration != generation) {
         this.valueAnimationGeneration = generation;
         this.valueAnimationStartMs = System.currentTimeMillis();
         this.valueAnimating = this.getValue() != this.minValue;
         this.animatedValue = this.minValue;
         if (!this.valueAnimating) {
            this.lastSyncedValue = Double.NaN;
            return false;
         }

         return true;
      }

      if (!this.valueAnimating) {
         return false;
      }

      long duration = (long)Math.max(50.0, clickGui.valueAnimationDuration.getValue());
      double progress = Math.min(1.0, (double)(System.currentTimeMillis() - this.valueAnimationStartMs) / (double)duration);
      double eased = 1.0 - Math.pow(1.0 - progress, 3.0);
      double actualValue = this.getValue();
      this.animatedValue = this.minValue + (actualValue - this.minValue) * eased;
      if (progress >= 1.0) {
         this.animatedValue = actualValue;
         this.valueAnimating = false;
         this.lastSyncedValue = Double.NaN;
         return false;
      }

      return true;
   }

   private void stopValueAnimation() {
      if (this.valueAnimating) {
         this.valueAnimating = false;
         this.lastSyncedValue = Double.NaN;
      }
   }

   private double roundToDecimals(double d, int n) {
      if (n == 0) {
         return (double)((int)d);
      } else {
         double d2 = Math.pow(10.0, (double)n);
         return (double)Math.round(d * d2) / d2;
      }
   }

   private DoubleValue(String str, Module module, SettingGroup doubleValue, double d, double d2, double d3, int n) {
       super(module, doubleValue, str);
      this.v = new DoubleProperty(this, "V", 0.0);
      this.slider = new SliderComponent();
      this.lastArrowRepeatTimeMs = 0L;
      this.arrowPressStartTimeMs = 0L;
      this.arrowAdjusting = false;
      this.labelWidth = -1;
      this.lastSyncedValue = 0.0;
      this.wasArrowAdjusting = false;
      this.scrollAdjusted = false;
      this.setValue(d);
      DoubleProperty doubleProperty = this.v;
      Double d4 = d;
      doubleProperty.setDefaultValue(d4);
      this.minValue = d2;
      this.maxValue = d3;
      this.decimalPlaces = n;
      this.textField = new TextFieldComponent(String.valueOf(d), StringInputMode.NUMERIC);
   }

   public DoubleValue(String str, double d, double d2, double d3, int n) {
       this(str, null, null, d, d2, d3, n);
   }

   public DoubleValue named(String str) {
      this.setDisplayName(str);
      return this;
   }

   public DoubleValue(Module module, String str, double d, double d2, double d3, int n) {
       this(str, module, null, d, d2, d3, n);
   }

   @Override
   public void resetToDefault() {
      this.v.resetToDefault();
   }

   public double getMaxValue() {
      return this.maxValue;
   }

   private Double tryParseDouble(String str) {
      try {
         return Double.parseDouble(str);
      } catch (NumberFormatException e) {
         return null;
      }
   }

   public double getValue() {
      return (Double)this.v.getValue();
   }

   @Override
   public void randomize() {
      if (this.getName().contains("frequency")) {
         this.setValue(MathStatisticsUtil.lerp(this.minValue, 5.0, Math.random()));
      } else if (this.getBaseDisplayName().contains("Rate of change")) {
         this.setValue(MathStatisticsUtil.lerp(this.minValue, 5.0, Math.random()));
      } else {
         this.setValue(MathStatisticsUtil.lerp(this.minValue, this.maxValue, Math.random()));
      }
   }

   @Override
   public void mouseClickMove(int mouseX, int mouseY, int clickedMouseButton, long timeSinceLastClick) {
      super.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
      this.slider.mouseClickMove(mouseX, mouseY, clickedMouseButton, timeSinceLastClick);
   }

   public double getMinValue() {
      return this.minValue;
   }

   @Override
   public void mouseReleased(int mouseX, int mouseY, int state) {
      super.mouseReleased(mouseX, mouseY, state);
      this.slider.mouseReleased(mouseX, mouseY, state);
   }

   @Override
   public void renderTooltip() {
      this.drawDescriptionTooltip(this.labelWidth);
   }

   public void setDecimalPlaces(int n) {
      this.decimalPlaces = n;
   }

   public boolean isWasArrowAdjusting() {
      return this.wasArrowAdjusting;
   }

   public double getValue(boolean flag) {
      return flag ? MathHelper.clamp_double(this.getValue(), this.minValue, this.maxValue) : this.getValue();
   }

   public int getDecimalPlaces() {
      return this.decimalPlaces;
   }

   @Override
   public Setting withDisplayName(String str) {
      return this.named(str);
   }

   public SliderComponent getSlider() {
      return this.slider;
   }

   @Override
   public Setting withVisibility(SettingVisibilityCondition condition) {
      return this.visibleWhen(condition);
   }

   @Override
   public boolean mouseClicked(int mouseX, int mouseY, int mouseButton) throws IOException {
      super.mouseClicked(mouseX, mouseY, mouseButton);
      if (this.inlineToggle != null && mouseButton == 0 && this.isOverInlineToggle(mouseX, mouseY)) {
         this.inlineToggle.setValue(!this.inlineToggle.getValue());
         this.inlineToggle.notifyUserChanged();
         return true;
      }

      boolean overSlider = RenderUtil.isHovered(
         (float)this.slider.getX(), (float)this.slider.getY(), (float)this.slider.getSliderWidth(), (float)this.slider.getSliderHeight(), mouseX, mouseY
      );
      if (mouseButton == 1 && overSlider) {
         this.stopValueAnimation();
         this.slider.setDragging(false);
         this.textField.setText(this.formatValue(this.getValue()));
         this.textField.setFocused(true);
         this.textField.selectAll();
         this.setFocused(true);
         return true;
      }

      if (mouseButton == 0 && overSlider) {
         this.stopValueAnimation();
      }

      this.textField.mouseClicked(mouseX, mouseY, mouseButton);
      this.slider.mouseClicked(mouseX, mouseY, mouseButton);
      return false;
   }

   public DoubleValue(Module module, String str, double d, double d2, double d3, int n, SettingGroup doubleValue) {
       this(str, module, doubleValue, d, d2, d3, n);
   }

   private boolean isOverInlineToggle(int mouseX, int mouseY) {
      int toggleX = this.slider.getX() + this.slider.getSliderWidth() + INLINE_TOGGLE_GAP;
      int toggleY = this.slider.getY();
      return RenderUtil.isHovered((float)toggleX, (float)toggleY, (float)INLINE_TOGGLE_WIDTH, 20.0F, mouseX, mouseY);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      super.keyTyped(typedChar, keyCode);
      this.stopValueAnimation();
      boolean wasFocused = this.textField.isFocused();
      this.textField.keyTyped(typedChar, keyCode);
      if (wasFocused && keyCode == 28 && !this.textField.isFocused()) {
         Double parsed = this.tryParseDouble(this.textField.getText());
         if (parsed != null) {
            double normalized = this.normalizeTypedValue(parsed);
            if (normalized != this.getValue()) {
               this.notifyValueChanged();
               this.notifyUserChanged();
               this.setValue(normalized);
               this.lastSyncedValue = Double.NaN;
            }
         }
      }

      this.slider.keyTyped(typedChar, keyCode);
      if (RenderUtil.isHovered(
            (float)this.slider.getX(), (float)this.slider.getY(), (float)this.slider.getSliderWidth(), (float)this.slider.getSliderHeight(), this.lastMouseX, this.lastMouseY
         )
         && (keyCode == 203 || keyCode == 205)) {
         this.arrowAdjusting = true;
         this.arrowPressStartTimeMs = System.currentTimeMillis();
         this.lastArrowRepeatTimeMs = System.currentTimeMillis();
         double d = this.getIncrement() * (double)(keyCode == 203 ? -1 : 1);
         double next = this.normalizeUserValue(this.getValue() + d);
         if (next != this.getValue() && next >= this.minValue && next <= this.maxValue) {
            this.setValue(next);
            this.notifyValueChanged();
            this.notifyUserChanged();
         }
      }
   }

   public boolean isScrollAdjusted() {
      return this.scrollAdjusted;
   }


}

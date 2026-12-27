package net.augustus.settings;

import java.io.IOException;
import java.util.Locale;
import net.augustus.modules.Module;
import net.augustus.clickgui.components.SliderComponent;
import net.augustus.clickgui.components.TextFieldComponent;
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
   private static final double SWING_BASE_DURATION_MS = 300.0;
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
   private boolean attackDurationSwap;
   private boolean altMode;
   private double altValue;
   private int altLabelX;
   private int altLabelY;
   private int altLabelWidth;
   private int altLabelHeight;

   @Override
   public int getHeight() {
      return 27;
   }

   public DoubleValue visibleWhen(SettingVisibilityCondition condition) {
      this.visibilityCondition = condition;
      return this;
   }

   /** Lets the user swap this slider between speed and the resulting attack duration in milliseconds. */
   public DoubleValue withAttackDurationSwap() {
      this.attackDurationSwap = true;
      return this;
   }

   public boolean isAttackDurationSwap() {
      return this.attackDurationSwap;
   }

   private boolean hasAltUnit() {
      return this.attackDurationSwap;
   }

   private double getDisplayMin() {
      if (this.altMode) {
         if (this.attackDurationSwap) {
            return this.maxValue > 0.0 ? SWING_BASE_DURATION_MS / this.maxValue : 0.0;
         }
      }
      return this.minValue;
   }

   private double getDisplayMax() {
      if (this.altMode) {
         if (this.attackDurationSwap) {
            return this.minValue > 0.0 ? SWING_BASE_DURATION_MS / this.minValue : SWING_BASE_DURATION_MS * 100.0;
         }
      }
      return this.maxValue;
   }

   private int getDisplayDecimals() {
      return this.altMode ? 0 : this.decimalPlaces;
   }

   private double getDisplayValue() {
      return this.altMode ? this.altValue : this.getValue();
   }

   private void setFromDisplayValue(double displayed, boolean notify) {
      if (!Double.isFinite(displayed)) {
         return;
      }
      double rounded = this.roundToDecimals(displayed, this.getDisplayDecimals());
      if (this.altMode) {
         if (this.altValue == rounded) {
            return;
         }
         this.altValue = rounded;
         double canonical;
         if (this.attackDurationSwap) {
            canonical = rounded == 0.0 ? this.maxValue : SWING_BASE_DURATION_MS / rounded;
         } else {
            canonical = rounded;
         }
         if (!Double.isFinite(canonical)) {
            canonical = this.getValue();
         }
         if (canonical != this.getValue()) {
            if (notify) {
               this.notifyValueChanged();
               this.notifyUserChanged();
            }
            this.setValue(canonical);
         }
      } else if (rounded != this.getValue()) {
         if (notify) {
            this.notifyValueChanged();
            this.notifyUserChanged();
         }
         this.setValue(rounded);
      }
   }

   private String formatDisplayValue() {
      double shown = this.getDisplayValue();
      if (this.altMode) {
         return String.valueOf((long)Math.rint(shown));
      }
      return this.formatNumber(shown, this.decimalPlaces);
   }

   private String formatNumber(double value, int decimals) {
      if (!Double.isFinite(value)) {
         return "0";
      }
      double rounded = this.roundToDecimals(value, decimals);
      if (rounded == Math.rint(rounded) && Math.abs(rounded) < 9.0E15) {
         return String.valueOf((long)rounded);
      }
      return String.valueOf(rounded);
   }

   private String getAltLabelText() {
      if (this.attackDurationSwap) {
         if (!this.altMode) {
            double speed = this.getValue();
            if (!Double.isFinite(speed) || Math.abs(speed) < 1.0E-6) {
               return "---ms";
            }
            return Math.round(Math.abs(SWING_BASE_DURATION_MS / speed)) + "ms";
         }
         double speed = this.getValue();
         if (!Double.isFinite(speed)) {
            return "---x";
         }
         return String.format(Locale.ROOT, "%.1fx", speed);
      }
      return "";
   }

   private void toggleAltMode() {
      if (!this.hasAltUnit()) {
         return;
      }
      if (!this.altMode) {
         double speed = this.getValue();
         this.altValue = Math.abs(speed) < 1.0E-6 ? this.getDisplayMax() : this.roundToDecimals(SWING_BASE_DURATION_MS / speed, 0);
         this.altMode = true;
      } else {
         this.altMode = false;
      }
      this.textField.setText(this.formatDisplayValue());
      this.lastSyncedValue = this.getValue();
   }

   private void beginTextEdit() {
      this.textField.setText(this.formatDisplayValue());
      this.textField.setFocused(true);
      this.textField.selectAll();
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
         int sliderX = n3 + this.labelWidth;
         int sliderY = n4 - 2;
         int hoveredColor = RenderUtil.getHoveredColor(
            colorInt,
            0.2,
            n,
            n2,
            (int)((float)sliderX + (float)(200 - this.textField.getTextWidth()) / 2.0F) - 4,
            n4 - 2,
            this.textField.getTextWidth() + 8,
            16
         );
         boolean sliderHovered = RenderUtil.isHovered((float)this.slider.getX(), (float)this.slider.getY(), (float)this.slider.getSliderWidth(), (float)this.slider.getSliderHeight(), n, n2);
         if (sliderHovered) {
            if (this.arrowAdjusting
               && (KeyboardInputUtil.isKeyDown(203) || KeyboardInputUtil.isKeyDown(205))
               && System.currentTimeMillis() - this.arrowPressStartTimeMs >= 400L
               && System.currentTimeMillis() - this.lastArrowRepeatTimeMs >= 50L) {
               double step = 1.0 / Math.pow(10.0, (double)Math.min(this.getDisplayDecimals(), 3));
               this.nudgeDisplayValue((KeyboardInputUtil.isKeyDown(203) ? -1 : 1) * step);
               this.lastArrowRepeatTimeMs = System.currentTimeMillis();
            }

            this.scrollAdjusted = false;
            if (KeyboardInputUtil.isCtrlDown()) {
               int lastDelta = Augustus.getInstance().getMouseWheelTracker().lastDelta;
               if (lastDelta != 0) {
                  int dir = lastDelta > 0 ? 1 : -1;
                  double step = 1.0 / Math.pow(10.0, (double)Math.min(this.getDisplayDecimals(), 3)) * (double)dir;
                  if (this.nudgeDisplayValue(step)) {
                     this.scrollAdjusted = true;
                  }
               }
            }
         }

         if (!KeyboardInputUtil.isKeyDown(203) && !KeyboardInputUtil.isKeyDown(205)) {
            this.arrowAdjusting = false;
         }

         int colorInt3 = ClientManagers.moduleManager.clickGui.headerColor.getColorInt((byte)0);
         double shownValue = this.getDisplayValue();
         double returned = this.slider.drawSlider(
            sliderX,
            sliderY,
            (short)200,
            (byte)20,
            n,
            n2,
            shownValue,
            this.getDisplayMin(),
            this.getDisplayMax(),
            this.getDisplayDecimals(),
            customFontUtil,
            colorInt3,
            RenderUtil.getHoveredColor(colorInt2, 0.1294, n, n2, sliderX, sliderY, 200, 20)
         );
         if (returned != shownValue) {
            this.setFromDisplayValue(returned, true);
         }

         int textX = (int)((float)sliderX + (float)(200 - this.textField.getTextWidth()) / 2.0F);
         this.textField.drawTextField(textX, n4, n, n2, customFontUtil, hoveredColor);

         if (this.textField.isFocused()) {
            String text = this.textField.getText();
            if (text != null && !text.isEmpty() && !text.equals("-") && !text.endsWith("-") && !text.endsWith("E") && !text.endsWith("e")) {
               Double parsed = this.tryParseDouble(text);
               if (parsed != null && Double.isFinite(parsed)) {
                  this.setFromDisplayValue(parsed, true);
               }
            }
         } else {
            String expected = this.formatDisplayValue();
            if (!expected.equals(this.textField.getText())) {
               this.textField.setText(expected);
            }
            this.lastSyncedValue = this.getValue();
         }

         int extraWidth = 0;
         if (this.hasAltUnit()) {
            this.altLabelX = sliderX + 204;
            this.altLabelY = n4 + 1;
            String altText = this.getAltLabelText();
            this.altLabelWidth = (int)customFontUtil.getStringWidth(altText) + 4;
            this.altLabelHeight = (int)customFontUtil.getFontHeight() + 2;
            boolean altHovered = RenderUtil.isHovered((float)this.altLabelX, (float)this.altLabelY, (float)this.altLabelWidth, (float)this.altLabelHeight, n, n2);
            customFontUtil.drawString(altText, (double)this.altLabelX, (double)n4, altHovered ? colorInt2 : colorInt);
            extraWidth = 8 + this.altLabelWidth;
         } else {
            this.altLabelWidth = 0;
         }

         this.setFocused(this.textField.isFocused() || this.slider.isDragging());
         this.contentWidth = sliderX + 200 + extraWidth;
      }
   }

   private boolean nudgeDisplayValue(double step) {
      double target = this.getDisplayValue() + step;
      if (target < this.getDisplayMin() || target > this.getDisplayMax()) {
         return false;
      }
      double before = this.getValue();
      this.setFromDisplayValue(target, true);
      return this.getValue() != before || this.altMode && this.altValue == this.roundToDecimals(target, this.getDisplayDecimals());
   }

   public TextFieldComponent getTextField() {
      return this.textField;
   }

   public void setValue(double d) {
      if (!Double.isFinite(d)) {
         return;
      }
      this.v.setValue(d);
   }

   public void setMaxValue(double d) {
      this.maxValue = d;
   }

   public void setMinValue(double d) {
      this.minValue = d;
   }

   private double roundToDecimals(double d, int n) {
      if (!Double.isFinite(d)) {
         return d;
      }
      if (n <= 0) {
         return Math.rint(d);
      }
      double d2 = Math.pow(10.0, (double)n);
      double scaled = d * d2;
      if (!Double.isFinite(scaled) || Math.abs(scaled) > 9.0E15) {
         return d;
      }
      return (double)Math.round(scaled) / d2;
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
      this.altValue = d;
      this.setValue(d);
      this.v.setDefaultValue(d);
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
      this.altMode = false;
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
      this.lastMouseX = mouseX;
      this.lastMouseY = mouseY;
      if (this.hasAltUnit()
         && this.altLabelWidth > 0
         && RenderUtil.isHovered((float)this.altLabelX, (float)this.altLabelY, (float)this.altLabelWidth, (float)this.altLabelHeight, mouseX, mouseY)) {
         this.toggleAltMode();
         return true;
      }
      boolean overSlider = RenderUtil.isHovered((float)this.slider.getX(), (float)this.slider.getY(), (float)this.slider.getSliderWidth(), (float)this.slider.getSliderHeight(), mouseX, mouseY);
      if (mouseButton == 1 && overSlider) {
         this.beginTextEdit();
         return true;
      }
      this.slider.mouseClicked(mouseX, mouseY, mouseButton);
      this.textField.mouseClicked(mouseX, mouseY, mouseButton);
      return false;
   }

   public DoubleValue(Module module, String str, double d, double d2, double d3, int n, SettingGroup doubleValue) {
      this(str, module, doubleValue, d, d2, d3, n);
   }

   @Override
   public void keyTyped(char typedChar, int keyCode) throws IOException {
      super.keyTyped(typedChar, keyCode);
      this.textField.keyTyped(typedChar, keyCode);
      this.slider.keyTyped(typedChar, keyCode);
      if (RenderUtil.isHovered(
            (float)this.slider.getX(), (float)this.slider.getY(), (float)this.slider.getSliderWidth(), (float)this.slider.getSliderHeight(), this.lastMouseX, this.lastMouseY
         )
         && (keyCode == 203 || keyCode == 205)) {
         this.arrowAdjusting = true;
         this.arrowPressStartTimeMs = System.currentTimeMillis();
         this.lastArrowRepeatTimeMs = System.currentTimeMillis();
         double step = 1.0 / Math.pow(10.0, (double)Math.min(this.getDisplayDecimals(), 3)) * (double)(keyCode == 203 ? -1 : 1);
         this.nudgeDisplayValue(step);
      }
   }

   public boolean isScrollAdjusted() {
      return this.scrollAdjusted;
   }
}

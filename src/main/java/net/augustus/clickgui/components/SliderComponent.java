package net.augustus.clickgui.components;

import net.augustus.font.CustomFontUtil;
import net.augustus.render.RenderUtil;
import java.io.IOException;
import net.minecraft.util.MathHelper;

public class SliderComponent extends GuiComponent {
   public int sliderWidth;
   public boolean dragging = false;
   public int clickY;
   public int sliderHeight;
   public int clickX = 0;
   private double stepSize = 0.0;
   private double animatedDisplayValue;
   private double animationTargetValue;
   private boolean hasAnimatedDisplayValue = false;
   private boolean valueAnimating = false;
   private long lastAnimationFrameNs = 0L;

   public void mouseClickMove(int mouseX2, int mouseY2, int clickedMouseButton, long timeSinceLastClick) {
      if (clickedMouseButton == 0 && RenderUtil.isHovered((float)this.x, (float)this.y, (float)this.sliderWidth, (float)this.sliderHeight, this.clickX, this.clickY)) {
         this.dragging = true;
      }
   }

   public int getClickX() {
      return this.clickX;
   }

   public double drawSlider(
      int n,
      int n2,
      int n3,
      int n4,
      int n5,
      int n6,
      double d,
      double d2,
      double d3,
      int n7,
      CustomFontUtil customFontUtil,
      int n8,
      int n9
   ) {
      super.updateLayout(n, n2, n5, n6, customFontUtil);
      this.sliderWidth = n3;
      this.sliderHeight = n4;
      RenderUtil.drawRectOutline2((double)n, (double)n2, (double)(n + n3), (double)(n2 + n4), 2.0F, n8);
      if (d == 1.7976931348623157E308) {
         d = 0.0;
      }

      boolean draggingNow = this.dragging && RenderUtil.isHovered((float)n, (float)n2, (float)n3, (float)n4, this.clickX, this.clickY);
      double returnValue = d;
      if (draggingNow) {
         double raw = d2 + MathHelper.clamp_double((double)(n5 - n) / (double)n3, 0.0, 1.0) * (d3 - d2);
         raw = this.applyStep(raw, d2, d3);
         raw = this.roundToDecimalPlaces(raw, n7);
         returnValue = raw;
         if (!this.valueAnimating) {
            this.animatedDisplayValue = d;
            this.animationTargetValue = raw;
            this.valueAnimating = true;
            this.hasAnimatedDisplayValue = true;
            this.lastAnimationFrameNs = 0L;
         } else if (Math.abs(raw - this.animationTargetValue) > 1.0E-6) {
            this.animationTargetValue = raw;
            this.lastAnimationFrameNs = 0L;
         }
      }

      double displayValue;
      if (this.valueAnimating) {
         long now = System.nanoTime();
         double deltaSeconds = this.lastAnimationFrameNs == 0L ? 0.016 : Math.min(0.1, (double)(now - this.lastAnimationFrameNs) / 1.0E9);
         this.lastAnimationFrameNs = now;
         double alpha = 1.0 - Math.exp(-deltaSeconds / 0.045);
         this.animatedDisplayValue += (this.animationTargetValue - this.animatedDisplayValue) * alpha;
         double epsilon = Math.max(1.0E-4, Math.abs(d3 - d2) * 0.0002);
         if (Math.abs(this.animationTargetValue - this.animatedDisplayValue) <= epsilon) {
            this.animatedDisplayValue = this.animationTargetValue;
            if (!draggingNow) {
               this.valueAnimating = false;
               this.hasAnimatedDisplayValue = false;
               this.lastAnimationFrameNs = 0L;
            }
         }
         displayValue = this.hasAnimatedDisplayValue ? this.animatedDisplayValue : d;
      } else {
         displayValue = d;
         this.lastAnimationFrameNs = 0L;
      }

      double range = d3 - d2;
      double fraction = range == 0.0 ? 0.0 : MathHelper.clamp_double((displayValue - d2) / range, 0.0, 1.0);
      RenderUtil.drawRect((double)(n + 2), (double)(n2 + 2), (double)(n + 2) + fraction * (double)(n3 - 3), (double)(n2 + n4 - 2), n9);
      return returnValue;
   }

   public void mouseClicked(int mouseX2, int mouseY2, int mouseButton) throws IOException {
      this.clickX = mouseX2;
      this.clickY = mouseY2;
   }

   public void setDragging(boolean flag) {
      this.dragging = flag;
   }

   public int getSliderHeight() {
      return this.sliderHeight;
   }

   public boolean isDragging() {
      return this.dragging;
   }

   public double getStepSize() {
      return this.stepSize;
   }

   public void setStep(double step) {
      this.stepSize = Math.max(0.0, step);
   }

   public SliderComponent() {
      this.clickY = 0;
   }

   private double applyStep(double value, double min, double max) {
      double clamped = MathHelper.clamp_double(value, Math.min(min, max), Math.max(min, max));
      if (this.stepSize <= 0.0) {
         return clamped;
      }

      double snapped = min + Math.round((clamped - min) / this.stepSize) * this.stepSize;
      return MathHelper.clamp_double(snapped, Math.min(min, max), Math.max(min, max));
   }

   private double roundToDecimalPlaces(double d, int n) {
      if (n == 0) {
         return (double)((int)d);
      } else {
         double d2 = Math.pow(10.0, (double)n);
         return (double)Math.round(d * d2) / d2;
      }
   }

   public void mouseReleased(int mouseX2, int mouseY2, int state) {
      this.dragging = false;
      this.clickX = 2147483647;
      this.clickY = 2147483647;
   }

   public int getSliderWidth() {
      return this.sliderWidth;
   }

   public void keyTyped(char typedChar, int keyCode) throws IOException {
      if (keyCode == 1) {
         this.dragging = false;
         this.resetAnimation();
      }
   }

   public void onClose() {
      this.dragging = false;
      this.clickX = 2147483647;
      this.clickY = 2147483647;
      this.resetAnimation();
   }

   private void resetAnimation() {
      this.valueAnimating = false;
      this.hasAnimatedDisplayValue = false;
      this.lastAnimationFrameNs = 0L;
   }

   public int getClickY() {
      return this.clickY;
   }
}

package net.augustus.clickgui.components;

import net.augustus.clickgui.GuiAnimations;
import net.augustus.font.CustomFontUtil;
import net.augustus.modules.render.ClickGui;
import net.augustus.render.RenderUtil;
import java.io.IOException;
import net.minecraft.util.MathHelper;

public class SliderComponent extends GuiComponent {
   public int sliderWidth;
   public boolean dragging = false;
   public int clickY;
   public int sliderHeight;
   public int clickX = 0;
   private double animatedProgress = -1.0;
   private long lastAnimationTimeMs;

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
      if (!Double.isFinite(d)) {
         d = d2;
      }

      if (this.dragging && RenderUtil.isHovered((float)n, (float)n2, (float)n3, (float)n4, this.clickX, this.clickY) && n3 > 0) {
         d = d2 + MathHelper.clamp_double((double)(n5 - n) / (double)n3, 0.0, 1.0) * (d3 - d2);
      }

      d = this.roundToDecimalPlaces(d, n7);
      double range = d3 - d2;
      double progress = range == 0.0 || !Double.isFinite(range) ? 0.0 : MathHelper.clamp_double((d - d2) / range, 0.0, 1.0);
      if (Double.isNaN(progress)) {
         progress = 0.0;
      }

      long now = System.currentTimeMillis();
      ClickGui gui = GuiAnimations.clickGui();
      boolean animate = gui != null && gui.anim(gui.sliderAnimations);
      if (!animate || this.dragging || this.animatedProgress < 0.0) {
         this.animatedProgress = progress;
      } else {
         this.animatedProgress = GuiAnimations.approach(this.animatedProgress, progress, this.lastAnimationTimeMs, now, gui.animSpeed(gui.sliderSpeed));
      }

      this.lastAnimationTimeMs = now;
      RenderUtil.drawRect(
         (double)(n + 2),
         (double)(n2 + 2),
         (double)(n + 2) + MathHelper.clamp_double(this.animatedProgress, 0.0, 1.0) * (double)Math.max(0, n3 - 4),
         (double)(n2 + n4 - 2),
         n9
      );
      return d;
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

   public SliderComponent() {
      this.clickY = 0;
   }

   private double roundToDecimalPlaces(double d, int n) {
      if (!Double.isFinite(d)) {
         return 0.0;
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
      }
   }

   public void onClose() {
      this.dragging = false;
      this.clickX = 2147483647;
      this.clickY = 2147483647;
   }

   public int getClickY() {
      return this.clickY;
   }
}

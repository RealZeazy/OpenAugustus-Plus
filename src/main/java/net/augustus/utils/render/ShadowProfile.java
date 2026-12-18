package net.augustus.utils.render;

import java.util.Locale;

public final class ShadowProfile {
   public final String mode;
   public final float sigma;
   public final boolean customColor;
   public final int colorRgb;
   public final String key;

   public ShadowProfile(String mode, float sigma, int colorRgb, boolean customColor) {
      this.mode = "Box".equalsIgnoreCase(mode) ? "Box" : "Gaussian";
      this.sigma = Math.max(0.0F, Math.min(30.0F, sigma));
      this.customColor = customColor;
      this.colorRgb = colorRgb & 16777215;
      this.key = this.mode + ":" + String.format(Locale.ROOT, "%.2f", this.sigma) + ":" + (this.customColor ? "c" + this.colorRgb : "d");
   }

   @Override
   public String toString() {
      return this.key;
   }
}

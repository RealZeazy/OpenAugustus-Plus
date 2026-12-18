package net.augustus.utils.render;

public final class BlurProfile {
   public final String mode;
   public final int sigma;
   public final String key;

   public BlurProfile(String mode, int sigma) {
      this.mode = canonicalMode(mode);
      this.sigma = Math.max(1, Math.min(30, sigma));
      this.key = this.mode + ":" + this.sigma;
   }

   private static String canonicalMode(String mode) {
      if ("Box".equalsIgnoreCase(mode)) {
         return "Box";
      } else {
         return "Gaussian".equalsIgnoreCase(mode) ? "Gaussian" : "Kawase";
      }
   }

   @Override
   public String toString() {
      return this.key;
   }
}

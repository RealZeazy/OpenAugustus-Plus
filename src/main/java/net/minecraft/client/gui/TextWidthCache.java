package net.minecraft.client.gui;

import java.util.Arrays;
import java.util.function.ToDoubleFunction;

/** Render-thread only. Only glyph metrics and the exact measured text determine the result. */
final class TextWidthCache {
   private final String[] keys = new String[512];
   private final double[] widths = new double[this.keys.length];
   private final ToDoubleFunction<String> measure;

   TextWidthCache(ToDoubleFunction<String> measure) {
      this.measure = measure;
   }

   double get(String text) {
      if (text.length() > 128) {
         return this.measure.applyAsDouble(text);
      }

      int hash = text.hashCode();
      int slot = (hash ^ hash >>> 16) & (this.keys.length - 1);
      if (!text.equals(this.keys[slot])) {
         this.widths[slot] = this.measure.applyAsDouble(text);
         this.keys[slot] = text;
      }

      return this.widths[slot];
   }

   void clear() {
      Arrays.fill(this.keys, null);
   }
}

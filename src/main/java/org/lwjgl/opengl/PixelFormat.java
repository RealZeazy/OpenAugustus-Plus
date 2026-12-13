package org.lwjgl.opengl;

public final class PixelFormat {
   final int depth;
   final int samples;
   final boolean debug;

   public PixelFormat() {
      this(24, 0, false);
   }

   private PixelFormat(int depth, int samples, boolean debug) {
      if (depth < 0 || samples < 0) throw new IllegalArgumentException("Invalid pixel format");
      this.depth = depth;
      this.samples = samples;
      this.debug = debug;
   }

   public PixelFormat withDepthBits(int bits) {
      return new PixelFormat(bits, samples, debug);
   }

   public PixelFormat withSamples(int count) {
      return new PixelFormat(depth, count, debug);
   }

   public PixelFormat withDebug(boolean enabled) {
      return new PixelFormat(depth, samples, enabled);
   }
}

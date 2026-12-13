package org.lwjgl.opengl;

import org.lwjgl.glfw.GLFWVidMode;

public final class DisplayMode {
   private final int width;
   private final int height;
   private final int bits;
   private final int frequency;

   public DisplayMode(int width, int height) {
      this(width, height, 0, 0);
   }

   DisplayMode(GLFWVidMode mode) {
      this(mode.width(), mode.height(), mode.redBits() + mode.greenBits() + mode.blueBits(), mode.refreshRate());
   }

   private DisplayMode(int width, int height, int bits, int frequency) {
      if (width <= 0 || height <= 0) {
         throw new IllegalArgumentException("Invalid display size " + width + "x" + height);
      }
      this.width = width;
      this.height = height;
      this.bits = bits == 24 ? 32 : bits;
      this.frequency = frequency;
   }

   public int getWidth() {
      return width;
   }

   public int getHeight() {
      return height;
   }

   public int getBitsPerPixel() {
      return bits;
   }

   public int getFrequency() {
      return frequency;
   }

   public boolean isFullscreenCapable() {
      return bits != 0;
   }

   @Override
   public boolean equals(Object obj) {
      if (!(obj instanceof DisplayMode)) return false;
      DisplayMode other = (DisplayMode)obj;
      return width == other.width && height == other.height && bits == other.bits && frequency == other.frequency;
   }

   @Override
   public int hashCode() {
      return ((width * 31 + height) * 31 + bits) * 31 + frequency;
   }

   @Override
   public String toString() {
      return width + " x " + height + " x " + bits + " @" + frequency + "Hz";
   }
}

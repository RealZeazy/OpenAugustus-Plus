package net.minecraft.client.gui;

import java.util.Arrays;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.WorldRenderer;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;

final class HudGlyphAtlas {
   private static final int TILE = 256, SIDE = 4, SIZE = TILE * SIDE;
   private final int[] slots = new int[257];
   final WorldRenderer scratch = new WorldRenderer(4096);
   private GLCapabilities context;
   private int texture, used;

   int[] pack(FontRenderer font, int[] vertices) {
      if (this.context != GL.getCapabilities()) {
         this.release();
         this.context = GL.getCapabilities();
      }
      for (int i = 2; i < vertices.length; i += 24) {
         int page = (int)Float.intBitsToFloat(vertices[i]);
         if (this.slots[page] == 0) {
            this.slots[page] = this.used < SIDE * SIDE && this.copyPage(font, page) ? ++this.used : -1;
         }
         if (this.slots[page] < 0) return null;
      }
      return remap(vertices, this.slots);
   }

   static int[] remap(int[] vertices, int[] slots) {
      int[] packed = new int[vertices.length];
      int out = 0;
      for (int layer = 0; layer < 2; layer++) {
         for (int i = 0; i < vertices.length; i += 24) {
            int page = (int)Float.intBitsToFloat(vertices[i + 2]);
            if ((page == 0) != (layer == 1)) continue;
            int slot = slots[page] - 1;
            int x = slot % SIDE * TILE, y = slot / SIDE * TILE;
            int size = page == 0 ? 128 : TILE;
            for (int v = i; v < i + 24; v += 6) {
               packed[out++] = vertices[v];
               packed[out++] = vertices[v + 1];
               packed[out++] = 0;
               packed[out++] = Float.floatToRawIntBits((x + size * Float.intBitsToFloat(vertices[v + 3])) / SIZE);
               packed[out++] = Float.floatToRawIntBits((y + size * Float.intBitsToFloat(vertices[v + 4])) / SIZE);
               packed[out++] = vertices[v + 5];
            }
         }
      }
      return packed;
   }

   private boolean copyPage(FontRenderer font, int page) {
      int previous = GlStateManager.getBoundTexture();
      int read = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      int fbo = GL30.glGenFramebuffers();
      if (fbo == 0) return false;
      try {
         font.bindNameTagPage(page);
         int size = page == 0 ? 128 : TILE;
         if (GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) != size
            || GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT) != size
            || GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER) != GL11.GL_NEAREST
            || GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER) != GL11.GL_NEAREST) return false;
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
         GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D,
            GlStateManager.getBoundTexture(), 0);
         if (GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) return false;
         if (this.texture == 0) {
            this.texture = GlStateManager.generateTexture();
            if (this.texture == 0) return false;
            this.bind();
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, SIZE, SIZE, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
         } else {
            this.bind();
         }
         GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, this.used % SIDE * TILE, this.used / SIDE * TILE, 0, 0, size, size);
         return true;
      } finally {
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, read);
         GL30.glDeleteFramebuffers(fbo);
         GlStateManager.bindTexture(previous);
      }
   }

   void bind() {
      GlStateManager.bindTexture(this.texture);
   }

   void release() {
      if (this.texture != 0 && Display.isCreated() && this.context == GL.getCapabilities()) {
         GlStateManager.deleteTexture(this.texture);
      }
      this.texture = this.used = 0;
      this.context = null;
      Arrays.fill(this.slots, 0);
   }
}

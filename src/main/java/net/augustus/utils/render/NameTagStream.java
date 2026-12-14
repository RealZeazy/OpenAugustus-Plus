package net.augustus.utils.render;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;

final class NameTagStream {
   static final int TAGS = 64;
   private static final int FIRST_GLYPH = TAGS * 4;
   private static final int MAX_VERTICES = FIRST_GLYPH + TAGS * NameTagMesh.MAX_LENGTH * 8;
   // xyz, uv, translucent and opaque RGBA, packed light.
   private static final int STRIDE = 32;
   private static final int OPAQUE = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN ? 0xFF000000 : 0xFF;
   private static final int BLACK = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN ? 0x3F000000 : 0x3F;
   private final ByteBuffer data = BufferUtils.createByteBuffer(MAX_VERTICES * STRIDE);
   private int buffer;
   private int next;

   boolean ready() {
      if (this.buffer == 0) {
         this.buffer = GL15.glGenBuffers();
      }
      return this.buffer != 0;
   }

   void release(boolean current) {
      if (current && this.buffer != 0) {
         GL15.glDeleteBuffers(this.buffer);
      }
      this.buffer = 0;
   }

   void append(NameTagView view, int index, int half, int line, int[] glyphs) {
      int u = (int)OpenGlHelper.lastBrightnessX;
      int v = (int)OpenGlHelper.lastBrightnessY;
      int light = ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN ? u | v << 16 : u << 16 | v;
      if (index == 0) {
         this.data.clear();
         this.next = FIRST_GLYPH;
      }
      this.data.position(index * 4 * STRIDE);
      this.vertex(view, -half - 1, line - 1, 0, 0, BLACK, light);
      this.vertex(view, -half - 1, line + 8, 0, 0, BLACK, light);
      this.vertex(view, half + 1, line + 8, 0, 0, BLACK, light);
      this.vertex(view, half + 1, line - 1, 0, 0, BLACK, light);

      this.data.position(this.next * STRIDE);
      for (int i = 0; i < glyphs.length; i += 6) {
         this.vertex(view, Float.intBitsToFloat(glyphs[i]), Float.intBitsToFloat(glyphs[i + 1]) + line,
            glyphs[i + 3], glyphs[i + 4], glyphs[i + 5], light);
      }
      this.next += glyphs.length / 6;
   }

   private void vertex(NameTagView view, float x, float y, int u, int v, int color, int light) {
      this.data.putFloat(view.x(x, y)).putFloat(view.y(x, y)).putFloat(view.z(x, y));
      this.data.putInt(u).putInt(v).putInt(color).putInt(color | OPAQUE).putInt(light);
   }

   void draw(int tags) {
      this.data.flip();
      GL11.glPushMatrix();
      GL11.glPushAttrib(GL11.GL_CURRENT_BIT | GL11.GL_ENABLE_BIT | GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
      GL11.glPushClientAttrib(GL11.GL_CLIENT_VERTEX_ARRAY_BIT);
      try {
         this.drawLayers(tags);
      } finally {
         GL11.glPopClientAttrib();
         GL11.glPopAttrib();
         GL11.glPopMatrix();
      }
   }

   private void drawLayers(int tags) {
      boolean vertex = GL11.glIsEnabled(GL11.GL_VERTEX_ARRAY);
      boolean color = GL11.glIsEnabled(GL11.GL_COLOR_ARRAY);
      OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
      boolean light = GL11.glIsEnabled(GL11.GL_TEXTURE_COORD_ARRAY);
      OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
      boolean texture = GL11.glIsEnabled(GL11.GL_TEXTURE_COORD_ARRAY);
      try {
         GL11.glLoadIdentity();
         GL11.glDisable(GL11.GL_LIGHTING);
         GL11.glEnable(GL11.GL_BLEND);
         GL11.glEnable(GL11.GL_ALPHA_TEST);
         GL11.glAlphaFunc(GL11.GL_GREATER, 0.1F);
         GL11.glDisable(GL11.GL_DEPTH_TEST);
         GL11.glDepthMask(false);
         OpenGlHelper.glBlendFunc(770, 771, 1, 0);

         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
         GL15.glBufferData(GL15.GL_ARRAY_BUFFER, this.data, GL15.GL_STREAM_DRAW);
         GL11.glVertexPointer(3, GL11.GL_FLOAT, STRIDE, 0L);
         GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
         GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 20L);
         GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
         OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
         GL11.glTexCoordPointer(2, GL11.GL_SHORT, STRIDE, 28L);
         GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
         OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
         GL11.glTexCoordPointer(2, GL11.GL_FLOAT, STRIDE, 12L);
         GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);

         GL11.glDisable(GL11.GL_TEXTURE_2D);
         GL11.glDrawArrays(GL11.GL_QUADS, 0, tags * 4);
         GL11.glEnable(GL11.GL_TEXTURE_2D);
         GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
         GL11.glDrawArrays(GL11.GL_QUADS, FIRST_GLYPH, this.next - FIRST_GLYPH);
         GL11.glEnable(GL11.GL_DEPTH_TEST);
         GL11.glDepthMask(true);
         GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, STRIDE, 24L);
         GL11.glDrawArrays(GL11.GL_QUADS, FIRST_GLYPH, this.next - FIRST_GLYPH);
      } finally {
         // NVIDIA restores pointers but not array enables on a nonzero compatibility VAO.
         if (!vertex) GL11.glDisableClientState(GL11.GL_VERTEX_ARRAY);
         if (!color) GL11.glDisableClientState(GL11.GL_COLOR_ARRAY);
         if (!texture) GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
         if (!light) {
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
            GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
         }
      }
   }
}

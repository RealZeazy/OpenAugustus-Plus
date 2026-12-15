package net.augustus.utils.render;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;

public final class NameTagMesh {
   static final int MAX_LENGTH = 64;
   private final int vertices;
   private final boolean depthLayer;
   private int array;
   private int buffer;

   private NameTagMesh(int vertices, boolean depthLayer) {
      this.depthLayer = depthLayer;
      this.vertices = vertices;
   }

   // Only passes fully represented by POSITION_TEX_COLOR can be replayed as arrays.
   public static boolean accepts(String text) {
      return accepts(text, false);
   }

   public static boolean accepts(String text, boolean unicodePages) {
      if (text.length() > MAX_LENGTH) {
         return false;
      }

      boolean visible = false;
      for (int i = 0; i < text.length(); i++) {
         char ch = text.charAt(i);
         if (ch == '§') {
            if (++i == text.length() || "0123456789abcdeflor".indexOf(Character.toLowerCase(text.charAt(i))) < 0) {
               return false;
            }
         } else if (ch < ' ' || ch > '~' && (!unicodePages || Character.isISOControl(ch) || Character.isSurrogate(ch))) {
            return false;
         } else if (ch != ' ') {
            visible = true;
         }
      }
      return visible;
   }

   static int capacity() {
      // Two layers, at most two quads per character (bold).
      return 2 * MAX_LENGTH * 8 * DefaultVertexFormats.POSITION_TEX_COLOR.getNextOffset();
   }

   public static void reuseOpaqueLayer(WorldRenderer renderer, int vertices) {
      // begin() resets the writer but keeps the first layer's positions, UVs and RGB in order.
      ByteBuffer data = renderer.getByteBuffer();
      VertexFormat format = renderer.getVertexFormat();
      int stride = format.getNextOffset();
      int alpha = format.getColorOffset() + (ByteOrder.nativeOrder() == ByteOrder.LITTLE_ENDIAN ? 3 : 0);
      for (int i = alpha; i < vertices * stride; i += stride) {
         data.put(i, (byte)255);
      }
      renderer.vertexCount = vertices;
   }

   static NameTagMesh upload(ByteBuffer data, boolean depthLayer) {
      VertexFormat format = DefaultVertexFormats.POSITION_TEX_COLOR;
      int stride = format.getNextOffset();
      NameTagMesh mesh = new NameTagMesh(data.remaining() / stride / (depthLayer ? 2 : 1), depthLayer);
      int previousArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
      int previousTexture = GL11.glGetInteger(GL13.GL_CLIENT_ACTIVE_TEXTURE);
      boolean ready = false;
      try {
         mesh.array = GL30.glGenVertexArrays();
         mesh.buffer = OpenGlHelper.glGenBuffers();
         if (mesh.array == 0 || mesh.buffer == 0) {
            return null;
         }

         GL30.glBindVertexArray(mesh.array);
         OpenGlHelper.glBindBuffer(GL15.GL_ARRAY_BUFFER, mesh.buffer);
         OpenGlHelper.glBufferData(GL15.GL_ARRAY_BUFFER, data, GL15.GL_STATIC_DRAW);
         if (GL15.glGetBufferParameteri(GL15.GL_ARRAY_BUFFER, GL15.GL_BUFFER_SIZE) != data.remaining()) {
            return null;
         }

         OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
         GL11.glVertexPointer(3, GL11.GL_FLOAT, stride, (long)format.getOffset(0));
         GL11.glTexCoordPointer(2, GL11.GL_FLOAT, stride, (long)format.getOffset(1));
         GL11.glColorPointer(4, GL11.GL_UNSIGNED_BYTE, stride, (long)format.getOffset(2));
         GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
         GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
         GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
         ready = true;
         return mesh;
      } finally {
         GL30.glBindVertexArray(previousArray);
         OpenGlHelper.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
         OpenGlHelper.setClientActiveTexture(previousTexture);
         if (!ready) {
            mesh.delete();
         }
      }
   }

   public void draw() {
      int previous = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      try {
         GL30.glBindVertexArray(this.array);
         GL11.glDrawArrays(GL11.GL_QUADS, 0, this.vertices);
         if (this.depthLayer) {
            GlStateManager.enableDepth();
            GlStateManager.depthMask(true);
            GL11.glDrawArrays(GL11.GL_QUADS, this.vertices, this.vertices);
         }
      } finally {
         GL30.glBindVertexArray(previous);
      }
   }

   void delete() {
      if (this.array != 0) {
         GL30.glDeleteVertexArrays(this.array);
      }
      if (this.buffer != 0) {
         OpenGlHelper.glDeleteBuffers(this.buffer);
      }
   }
}

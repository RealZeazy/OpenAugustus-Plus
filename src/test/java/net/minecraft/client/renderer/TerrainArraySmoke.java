package net.minecraft.client.renderer;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.FloatBuffer;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VboRegion;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL40;

public final class TerrainArraySmoke {
   public static void main(String[] args) throws Exception {
      VertexBuffer carried = new VertexBuffer(DefaultVertexFormats.BLOCK);
      VboRegion region = new VboRegion(EnumWorldBlockLayer.SOLID);
      VertexBuffer shared = new VertexBuffer(DefaultVertexFormats.BLOCK);
      shared.setVboRegion(region);
      for (int i = 0; i < 2; ++i) {
         Display.setVisible(false);
         Display.setDisplayMode(new DisplayMode(64, 64));
         Display.create();
         try {
            check(GL.getCapabilities().OpenGL30 || GL.getCapabilities().GL_ARB_vertex_array_object, "VAO support");
            OpenGlHelper.GL_ARRAY_BUFFER = GL15.GL_ARRAY_BUFFER;
            OpenGlHelper.GL_STATIC_DRAW = GL15.GL_STATIC_DRAW;
            OpenGlHelper.GL_COPY_READ_BUFFER = GL31.GL_COPY_READ_BUFFER;
            OpenGlHelper.defaultTexUnit = GL13.GL_TEXTURE0;
            OpenGlHelper.lightmapTexUnit = GL13.GL_TEXTURE1;
            checkSectionTransform();
            VboRenderList list = new VboRenderList();
            if (i == 0) {
               carried.bufferData(quad(255, 0));
               draw(carried, list);
               GL30.glBindVertexArray(0);
            } else {
               checkRecreatedContext(carried, list);
            }
            checkBuffers();
            checkRegion(region, shared, i == 1);
         } finally {
            Display.destroy();
         }
      }
      System.out.println("TerrainArraySmoke OK: two contexts, reuse, lightmap, order, reupload and discard");
   }

   private static void checkSectionTransform() {
      RenderChunk section = new RenderChunk(null, null, new BlockPos(0, 0, 0), 0);
      int list = GLAllocation.generateDisplayLists(1);
      GL11.glMatrixMode(GL11.GL_MODELVIEW);
      GL11.glPushMatrix();
      try {
         GL11.glTranslatef(17, -5, 9);
         GL11.glNewList(list, GL11.GL_COMPILE);
         try {
            section.multModelviewMatrix();
         } finally {
            GL11.glEndList();
         }
         GL11.glLoadIdentity();
         GL11.glCallList(list);
         FloatBuffer result = GLAllocation.createDirectFloatBuffer(16);
         GL11.glGetFloatv(GL11.GL_MODELVIEW_MATRIX, result);
         for (int i = 0; i < 3; ++i) {
            check(result.get(12 + i) == (1.000001F - 1) * 8, "section captured the camera: " + result.get(12 + i));
            check(result.get(i * 5) == 1.000001F, "section scale");
         }
      } finally {
         GL11.glPopMatrix();
         GLAllocation.deleteDisplayLists(list);
      }
   }

   private static void checkRecreatedContext(VertexBuffer carried, VboRenderList list) {
      VertexBuffer current = new VertexBuffer(DefaultVertexFormats.BLOCK);
      try {
         current.bufferData(quad(255, 0));
         int currentArray = draw(current, list);
         int currentBuffer = GL11.glGetInteger(GL15.GL_VERTEX_ARRAY_BUFFER_BINDING);
         carried.bufferData(quad(0, 255));
         check(draw(carried, list) != currentArray, "recreated context must not share VAO names");
         pixel(0, 255);
         carried.deleteGlBuffers();
         check(GL30.glIsVertexArray(currentArray) && GL15.glIsBuffer(currentBuffer), "current resources still owned");
         draw(current, list);
         pixel(255, 0);
      } finally {
         GL30.glBindVertexArray(0);
         carried.deleteGlBuffers();
         current.deleteGlBuffers();
      }
   }

   private static void checkRegion(VboRegion region, VertexBuffer a, boolean last) {
      VboRenderList list = new VboRenderList();
      VertexBuffer b = new VertexBuffer(DefaultVertexFormats.BLOCK);
      b.setVboRegion(region);
      int commands = 0;
      try {
         a.bufferData(quad(255, 0));
         b.bufferData(quad(0, 255));
         b.drawArrays(GL11.GL_QUADS);
         a.drawArrays(GL11.GL_QUADS);
         check(region.drawCount() == 2, "reversed ranges");
         region.finishDraw(list, true);
         pixel(255, 0);
         int array = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
         int buffer = GL11.glGetInteger(GL15.GL_VERTEX_ARRAY_BUFFER_BINDING);
         check(array != 0 && buffer != 0, "region bindings");
         checkTexture(buffer, GL11.GL_FLOAT);
         GL13.glClientActiveTexture(GL13.GL_TEXTURE1);
         checkTexture(buffer, GL11.GL_SHORT);
         GL13.glClientActiveTexture(GL13.GL_TEXTURE0);
         GL30.glBindVertexArray(0);
         b.drawArrays(GL11.GL_QUADS);
         region.finishDraw(list, true);
         check(GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING) == array, "shared region array");
         pixel(0, 255);
         GL30.glBindVertexArray(0);
         if (GL.getCapabilities().OpenGL43) {
            b.drawArrays(GL11.GL_QUADS);
            a.drawArrays(GL11.GL_QUADS);
            region.finishDraw(list, true, EnumWorldBlockLayer.SOLID);
            pixel(255, 0);
            commands = GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING);
            check(commands != 0, "indirect buffer");
            b.drawArrays(GL11.GL_QUADS);
            b.drawArrays(GL11.GL_QUADS);
            region.finishDraw(list, true, EnumWorldBlockLayer.SOLID);
            pixel(0, 255);
            check(GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING) == commands, "reuse updated draw commands");
            GL15.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, 0);
            GL30.glBindVertexArray(0);
         }
         if (GL.getCapabilities().OpenGL31 || GL.getCapabilities().GL_ARB_copy_buffer) {
            b.bufferData(ByteBuffer.allocateDirect(8192 * 28));
            check(!GL30.glIsVertexArray(array) && !GL15.glIsBuffer(buffer), "retire replaced arena");
            a.drawArrays(GL11.GL_QUADS);
            region.finishDraw(list, true);
            pixel(255, 0);
         }
      } finally {
         GL30.glBindVertexArray(0);
         b.deleteGlBuffers();
         if (last) {
            a.deleteGlBuffers();
            region.deleteGlBuffers();
         }
      }
      if (last && commands != 0) check(!GL15.glIsBuffer(commands), "release command buffer");
      check(GL11.glGetError() == GL11.GL_NO_ERROR, "region GL state");
   }

   private static void checkBuffers() {
      VboRenderList list = new VboRenderList();
      VertexBuffer a = new VertexBuffer(DefaultVertexFormats.BLOCK);
      VertexBuffer b = new VertexBuffer(DefaultVertexFormats.BLOCK);
      VboRegion region = new VboRegion(EnumWorldBlockLayer.SOLID);
      try {
         a.bufferData(quad(255, 0));
         b.bufferData(quad(0, 255));
         int first = draw(a, list);
         int second = draw(b, list);
         check(first != second, "distinct VBOs");
         pixel(0, 255);
         check(draw(a, list) == first, "reuse");
         pixel(255, 0);
         a.bufferData(quad(0, 255));
         check(draw(a, list) == first, "same buffer name after upload");
         pixel(0, 255);
         a.discard();
         check(!GL30.glIsVertexArray(first), "discard");
         a.bufferData(quad(255, 0));
         int replacement = draw(a, list);
         pixel(255, 0);
         a.setVboRegion(region);
         check(!GL30.glIsVertexArray(replacement), "region reassignment");
         b.deleteGlBuffers();
         check(!GL30.glIsVertexArray(second), "release");
      } finally {
         GL30.glBindVertexArray(0);
         a.deleteGlBuffers();
         b.deleteGlBuffers();
         region.deleteGlBuffers();
      }
      check(GL11.glGetError() == GL11.GL_NO_ERROR, "GL state");
   }

   private static int draw(VertexBuffer buffer, VboRenderList list) {
      buffer.bindTerrainArray(list);
      int array = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      int vertex = GL11.glGetInteger(GL15.GL_VERTEX_ARRAY_BUFFER_BINDING);
      check(array != 0 && vertex != 0, "bindings");
      check(GL11.glIsEnabled(GL11.GL_VERTEX_ARRAY) && GL11.glIsEnabled(GL11.GL_COLOR_ARRAY), "position and color");
      check(GL11.glGetInteger(GL15.GL_COLOR_ARRAY_BUFFER_BINDING) == vertex, "color buffer");
      checkTexture(vertex, GL11.GL_FLOAT);
      GL13.glClientActiveTexture(GL13.GL_TEXTURE1);
      checkTexture(vertex, GL11.GL_SHORT);
      GL13.glClientActiveTexture(GL13.GL_TEXTURE0);
      buffer.drawArrays(GL11.GL_QUADS);
      return array;
   }

   private static void checkTexture(int vertex, int type) {
      check(GL11.glIsEnabled(GL11.GL_TEXTURE_COORD_ARRAY), "enabled UV");
      check(GL11.glGetInteger(GL11.GL_TEXTURE_COORD_ARRAY_TYPE) == type, "UV type");
      check(GL11.glGetInteger(GL15.GL_TEXTURE_COORD_ARRAY_BUFFER_BINDING) == vertex, "UV buffer");
   }

   private static ByteBuffer quad(int red, int green) {
      ByteBuffer data = ByteBuffer.allocateDirect(4 * 28).order(ByteOrder.nativeOrder());
      for (int i = 0; i < 4; ++i) {
         data.putFloat(i == 0 || i == 3 ? -1 : 1).putFloat(i < 2 ? -1 : 1).putFloat(0);
         data.put((byte)red).put((byte)green).put((byte)0).put((byte)255);
         data.putFloat(0).putFloat(0).putShort((short)240).putShort((short)240);
      }
      ((Buffer)data).flip();
      return data;
   }

   private static void pixel(int red, int green) {
      ByteBuffer data = ByteBuffer.allocateDirect(4);
      GL11.glReadPixels(32, 32, 1, 1, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, data);
      check((data.get(0) & 255) == red && (data.get(1) & 255) == green, "draw order");
   }

   private static void check(boolean ok, String label) {
      if (!ok) throw new AssertionError(label);
   }
}

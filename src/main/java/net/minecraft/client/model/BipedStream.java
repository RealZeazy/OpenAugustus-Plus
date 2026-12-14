package net.minecraft.client.model;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Arrays;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.settings.VideoSettings;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL32;
import org.lwjgl.opengl.GL44;
import org.lwjgl.opengl.GLCapabilities;

public final class BipedStream {
   private static final int PAGE_VERTICES = 32768;
   private static final int FLAGS = GL30.GL_MAP_WRITE_BIT | GL44.GL_MAP_PERSISTENT_BIT | GL44.GL_MAP_COHERENT_BIT;
   private static BipedStream active;
   // Two pairs keep two intervening passes before we poll the fence for a pair.
   private final long[] fences = new long[2];
   private GLCapabilities context;
   private int array;
   private int buffer;
   private FloatBuffer mapped;
   private int page;
   private int used;
   private boolean unavailable;

   public boolean begin() {
      if (active != null || !OpenGlHelper.vboSupported || !VideoSettings.current().useVbo || ShaderPipeline.shaderPackLoaded) {
         return false;
      }

      Display.requireCurrent();
      GLCapabilities gl = GL.getCapabilities();
      if (this.context != gl) {
         this.release();
         this.context = gl;
      }
      if (this.unavailable || !gl.OpenGL32 || !(gl.OpenGL44 || gl.GL_ARB_buffer_storage)) {
         return false;
      }

      // Never wait for the GPU or overwrite a page that is still in use.
      int pair = this.page / 2;
      long fence = this.fences[pair];
      if (fence != 0L) {
         int state = GL32.glClientWaitSync(fence, 0, 0L);
         if (state != GL32.GL_ALREADY_SIGNALED && state != GL32.GL_CONDITION_SATISFIED) {
            return false;
         }
         GL32.glDeleteSync(fence);
         this.fences[pair] = 0L;
      }

      this.used = 0;
      active = this;
      return true;
   }

   public void end() {
      if (active == this) {
         active = null;
         if (this.used == 0) {
            return;
         }

         // Draws stay immediate. A fence after the second page covers both pages in order.
         if ((this.page & 1) != 0) {
            this.unavailable = true;
            long fence = GL32.glFenceSync(GL32.GL_SYNC_GPU_COMMANDS_COMPLETE, 0);
            if (fence == 0L) {
               return;
            }
            this.fences[this.page / 2] = fence;
            this.unavailable = false;
         }
         this.page = (this.page + 1) % (2 * this.fences.length);
      }
   }

   private void allocate(int previousArray) {
      int previousBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
      int previousTexture = GL11.glGetInteger(GL13.GL_CLIENT_ACTIVE_TEXTURE);
      try {
         this.buffer = OpenGlHelper.glGenBuffers();
         this.array = GL30.glGenVertexArrays();
         if (this.buffer == 0 || this.array == 0) {
            return;
         }
         GL30.glBindVertexArray(this.array);
         OpenGlHelper.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
         long bytes = 2L * PAGE_VERTICES * this.fences.length * BipedBatch.STRIDE * Float.BYTES;
         GL44.glBufferStorage(GL15.GL_ARRAY_BUFFER, bytes, FLAGS);
         ByteBuffer memory = GL30.glMapBufferRange(GL15.GL_ARRAY_BUFFER, 0L, bytes, FLAGS);
         if (memory != null) {
            OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
            GL11.glInterleavedArrays(GL11.GL_T2F_N3F_V3F, 0, 0L);
            this.mapped = memory.asFloatBuffer();
         }
      } finally {
         GL30.glBindVertexArray(previousArray);
         OpenGlHelper.glBindBuffer(GL15.GL_ARRAY_BUFFER, previousBuffer);
         OpenGlHelper.setClientActiveTexture(previousTexture);
         if (this.mapped == null) {
            this.release();
            this.context = GL.getCapabilities();
            this.unavailable = true;
         }
      }
   }

   static boolean isActive() {
      return active != null;
   }

   static boolean submit(FloatBuffer vertices) {
      BipedStream stream = active;
      int count = vertices.remaining() / BipedBatch.STRIDE;
      if (stream == null || count > PAGE_VERTICES - stream.used) {
         return false;
      }
      int previous = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      if (stream.mapped == null) {
         stream.allocate(previous);
         if (stream.mapped == null) {
            return false;
         }
      }

      int first = stream.page * PAGE_VERTICES + stream.used;
      stream.mapped.position(first * BipedBatch.STRIDE);
      stream.mapped.put(vertices);
      stream.used += count;
      GL30.glBindVertexArray(stream.array);
      try {
         GlStateManager.glDrawArrays(GL11.GL_QUADS, first, count);
      } finally {
         GL30.glBindVertexArray(previous);
      }
      return true;
   }

   public void release() {
      if (active == this) {
         active = null;
      }
      if (this.context != null && Display.isCreated() && GL.getCapabilities() == this.context) {
         Display.requireCurrent();
         for (long fence : this.fences) {
            if (fence != 0L) {
               GL32.glDeleteSync(fence);
            }
         }
         if (this.array != 0) {
            GL30.glDeleteVertexArrays(this.array);
         }
         if (this.buffer != 0) {
            // Deletion also unmaps the buffer. No GL names survive a context switch.
            OpenGlHelper.glDeleteBuffers(this.buffer);
         }
      }
      Arrays.fill(this.fences, 0L);
      this.context = null;
      this.mapped = null;
      this.buffer = this.array = this.page = this.used = 0;
      this.unavailable = false;
   }
}

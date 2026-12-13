package net.minecraft.client.model;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.VideoSettings;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.PixelFormat;

import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL30.*;

/** Run with the packaged client and test classes, without a player profile. */
public final class BipedStreamSmoke {
   private static void check(boolean ok, String what) {
      if (!ok) throw new AssertionError(what);
   }

   public static void main(String[] args) throws Exception {
      VideoSettings.init(new GameSettings());
      BipedStream stream = new BipedStream();
      ModelPlayer player = new ModelPlayer(0.0F, false);
      BipedBatch batch = new BipedBatch();
      for (int pass = 0; pass < 2; ++pass) {
         try {
            Display.setVisible(false);
            Display.setDisplayMode(new DisplayMode(128, 128));
            Display.create(new PixelFormat().withDepthBits(24));
            OpenGlHelper.defaultTexUnit = GL_TEXTURE0;
            OpenGlHelper.lightmapTexUnit = GL_TEXTURE1;
            OpenGlHelper.vboSupported = true;
            OpenGlHelper.GL_ARRAY_BUFFER = GL_ARRAY_BUFFER;
            VideoSettings.current().useVbo = false;
            check(!stream.begin(), "VBO disabled");
            VideoSettings.current().useVbo = true;
            if (!GL.getCapabilities().OpenGL32 || !(GL.getCapabilities().OpenGL44 || GL.getCapabilities().GL_ARB_buffer_storage)) {
               check(!stream.begin(), "No persistent storage");
               System.out.println("BipedStream: unsupported context fallback OK");
               return;
            }
            glViewport(0, 0, 128, 128);
            glClearColor(0, 0, 0, 1);
            glMatrixMode(GL_PROJECTION);
            glLoadIdentity();
            glOrtho(-1, 1, 1, -1, -2, 2);
            glMatrixMode(GL_MODELVIEW);
            glLoadIdentity();
            glEnable(GL_DEPTH_TEST);
            int array = glGenVertexArrays();
            int buffer = glGenBuffers();
            glBindVertexArray(array);
            glBindBuffer(GL_ARRAY_BUFFER, buffer);
            glBufferData(GL_ARRAY_BUFFER, 1024L, GL_STATIC_DRAW);
            glVertexPointer(3, GL_FLOAT, 20, 0L);
            glEnableClientState(GL_VERTEX_ARRAY);
            glClientActiveTexture(GL_TEXTURE1);
            ByteBuffer pixel = BufferUtils.createByteBuffer(4);
            for (int frame = 0; frame < 7; ++frame) {
               check(stream.begin() && !stream.begin(), "One active pass");
               try {
                  glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                  glColor3f(frame % 2, 1 - frame % 2, 0);
                  FloatBuffer vertices = batch.prepare(player, true, false);
                  check(BipedStream.submit(vertices), "Mapped submission");
                  check(glGetInteger(GL_VERTEX_ARRAY_BINDING) == array && glGetInteger(GL_ARRAY_BUFFER_BINDING) == buffer, "Bindings");
                  check(glGetInteger(GL_CLIENT_ACTIVE_TEXTURE) == GL_TEXTURE1, "Client texture");
                  glReadPixels(64, 48, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, pixel);
                  check((pixel.get(1 - frame % 2) & 255) == 255 && pixel.get(frame % 2) == 0, "Current instance color");
                  if (frame == 3) {
                     int submitted = 0;
                     while (BipedStream.submit(batch.prepare(player, true, false))) {
                        check(++submitted < 256, "Page never filled");
                     }
                     glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
                     glColor3f(0, 0, 1);
                     BipedBatch.draw(batch.prepare(player, true, false));
                     glReadPixels(64, 48, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, pixel);
                     check(glGetError() == GL_NO_ERROR && (pixel.get(2) & 255) == 255, "Overflow draw");
                     check(glGetInteger(GL_VERTEX_ARRAY_BINDING) == array && glGetInteger(GL_ARRAY_BUFFER_BINDING) == buffer, "Overflow bindings");
                     check(glGetInteger(GL_VERTEX_ARRAY_BUFFER_BINDING) == buffer && glGetInteger(GL_VERTEX_ARRAY_STRIDE) == 20, "External pointer");
                     check(glIsEnabled(GL_VERTEX_ARRAY) && !glIsEnabled(GL_NORMAL_ARRAY) && glGetInteger(GL_CLIENT_ACTIVE_TEXTURE) == GL_TEXTURE1, "External arrays");
                  }
               } finally {
                  stream.end();
               }
               check(!BipedStream.isActive(), "Closed pass");
               glFinish();
               if (frame == 4) {
                  stream.release();
                  stream.release();
               }
            }
            glBindBuffer(GL_ARRAY_BUFFER, 0);
            glBindVertexArray(0);
            glDeleteBuffers(buffer);
            glDeleteVertexArrays(array);
            check(glGetError() == GL_NO_ERROR, "GL state");
         } finally {
            // The first context is deliberately lost without notification.
            if (pass != 0) stream.release();
            Display.destroy();
         }
      }
      System.out.println("BipedStream: page rotation, colors, external bindings, reload and context replacement OK");
   }
}

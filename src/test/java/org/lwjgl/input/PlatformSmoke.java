package org.lwjgl.input;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import net.minecraft.client.audio.OpenALContext;
import net.minecraft.client.audio.SoundManager;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.shader.ShaderSamplerSmoke;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.client.shader.Framebuffer;
import org.lwjgl.BufferUtils;
import org.lwjgl.Sys;
import org.lwjgl.glfw.GLFWCharCallback;
import org.lwjgl.glfw.GLFWCursorPosCallback;
import org.lwjgl.glfw.GLFWFramebufferSizeCallback;
import org.lwjgl.glfw.GLFWKeyCallback;
import org.lwjgl.glfw.GLFWMouseButtonCallback;
import org.lwjgl.glfw.GLFWScrollCallback;
import org.lwjgl.glfw.GLFWWindowFocusCallback;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.PixelFormat;
import org.lwjgl.util.glu.GLU;
import org.newdawn.slick.UnicodeFont;
import org.newdawn.slick.font.effects.ColorEffect;
import paulscode.sound.SoundSystem;
import paulscode.sound.libraries.LibraryLWJGLOpenAL;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.nanovg.NanoVGGL2.*;
import static org.lwjgl.openal.AL10.*;
import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.opengl.GL11.*;

/** Exercises the packaged jar without starting the game or sending input to the desktop. */
public final class PlatformSmoke {
   private static void check(boolean condition, String what) {
      if (!condition) throw new AssertionError(what);
   }

   public static void main(String[] args) throws Exception {
      System.out.println("Java " + System.getProperty("java.version") + " LWJGL " + Sys.getVersion());
      for (int pass = 0; pass < 2; pass++) {
         try {
            Display.setVisible(false);
            Display.setTitle("Platform smoke");
            Display.setIcon(new ByteBuffer[]{ByteBuffer.allocate(16 * 16 * 4)});
            Display.setResizable(true);
            Display.setDisplayMode(new DisplayMode(176, 128));
            check(Display.getAvailableDisplayModes().length != 0, "Monitor modes");
            Display.create(new PixelFormat().withDepthBits(24));
            long window = glfwGetCurrentContext();
            check(window != 0L && Display.isCreated() && !Display.isVisible(), "Hidden GLFW window");
            check(Keyboard.isCreated() && Mouse.isCreated() && !Display.isCloseRequested(), "Input attached");
            System.out.println(glfwGetVersionString() + " GL " + glGetString(GL_VERSION) + " " + glGetString(GL_RENDERER));
            Display.setVSyncEnabled(true);
            Display.update();
            Display.setVSyncEnabled(false);
            int old = Display.getWidth();
            Display.setDisplayMode(new DisplayMode(232, 152));
            Display.update();
            check(Display.getWidth() != old && Display.getHeight() > 0 && Display.wasResized() && !Display.wasResized(), "Resize");
            check(glfwGetCurrentContext() == window, "Context survived resize");
            check(!GlStateManager.isBlendEnabled() && !glIsEnabled(GL_BLEND), "Fresh context blend state");
            check(GlStateManager.isDepthMaskEnabled() && glGetBoolean(GL_DEPTH_WRITEMASK)
               && glGetInteger(GL_DEPTH_WRITEMASK) == GL_TRUE, "Fresh context depth mask");
            check(GlStateManager.getActiveShadeModel() == GL_SMOOTH && glGetInteger(GL_SHADE_MODEL) == GL_SMOOTH,
               "Fresh context shade model");
            check(GlStateManager.getBoundTexture() == 0 && glGetInteger(GL_TEXTURE_BINDING_2D) == 0, "Fresh context texture");
            checkRenderThread(window);
            framebuffers();
            graphics();
            shader();
            font();
            input(window);
            // Leave non-default state and a bound texture for the next context to catch.
            GlStateManager.enableBlend();
            GlStateManager.depthMask(false);
            GlStateManager.shadeModel(GL_FLAT);
            GlStateManager.bindTexture(GlStateManager.generateTexture());
            check(glGetError() == GL_NO_ERROR, "State before context teardown");
            glfwSetWindowShouldClose(window, true);
            check(Display.isCloseRequested(), "Close flag");
         } finally {
            Display.destroy();
            Display.destroy();
         }
         check(!Display.isCreated() && !Keyboard.isCreated() && !Mouse.isCreated(), "Window cleanup");
         rejectGL(Display::requireCurrent);
         System.out.println("Window pass " + pass + ": GL guards, framebuffer, fixed, shader, NanoVG, glyphs, resize, scaled input and cleanup OK");
      }
      sound();
      System.out.println("Platform smoke OK");
   }

   private static void rejectGL(Runnable action) {
      try {
         action.run();
         throw new AssertionError("GL operation allowed without a current display");
      } catch (IllegalStateException expected) {
         check(expected.getMessage().contains("display context"), "Expected display guard");
      }
   }

   private static void checkRenderThread(long window) throws Exception {
      glfwMakeContextCurrent(0L);
      try {
         rejectGL(Display::requireCurrent);
      } finally {
         glfwMakeContextCurrent(window);
      }
      FutureTask<Boolean> worker = new FutureTask<>(() -> {
         Display.setTitle("Async display update");
         Display.setIcon(new ByteBuffer[]{ByteBuffer.allocate(32 * 32 * 4)});
         Display.setVSyncEnabled(false);
         rejectGL(Display::update);
         rejectGL(GlStateManager::generateTexture);
         rejectGL(() -> GLAllocation.generateDisplayLists(1));
         rejectGL(OpenGlHelper::glGenBuffers);
         return GLAllocation.createDirectIntBuffer(4).isDirect();
      });
      new Thread(worker, "Window thread check").start();
      check(worker.get(5, TimeUnit.SECONDS), "CPU buffers on workers");
      int texture = GlStateManager.generateTexture();
      check(texture != 0, "Render thread texture");
      GlStateManager.deleteTexture(texture);
      GLAllocation.deleteDisplayLists(GLAllocation.generateDisplayLists(1));
      int buffer = OpenGlHelper.glGenBuffers();
      check(buffer != 0, "Render thread buffer");
      OpenGlHelper.glDeleteBuffers(buffer);
      check(glGetError() == GL_NO_ERROR, "Resource lifecycle");
      Display.update();
   }

   private static int compile(int type, String source) {
      int shader = GL20.glCreateShader(type);
      byte[] bytes = source.getBytes(StandardCharsets.US_ASCII);
      ByteBuffer buf = BufferUtils.createByteBuffer(1 + bytes.length);
      buf.put((byte)'!').put(bytes).flip();
      buf.position(1);
      OpenGlHelper.glShaderSource(shader, buf);
      GL20.glCompileShader(shader);
      if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == GL_FALSE) {
         String log = GL20.glGetShaderInfoLog(shader);
         GL20.glDeleteShader(shader);
         throw new AssertionError(log);
      }
      return shader;
   }

   private static void shader() {
      int program = GL20.glCreateProgram();
      int vertex = 0, fragment = 0;
      try {
         vertex = compile(GL20.GL_VERTEX_SHADER, "#version 120\nvoid main(){gl_Position=gl_Vertex;}");
         fragment = compile(GL20.GL_FRAGMENT_SHADER, "#version 120\nuniform vec4 tint;\n"
            + "uniform int shadow, gaux1, noisetex, depthtex1, depthtex2, colortex7;\n"
            + "void main(){ if(shadow+gaux1+noisetex+depthtex1+depthtex2+colortex7<0) discard; gl_FragColor=tint; }");
         GL20.glAttachShader(program, vertex);
         GL20.glAttachShader(program, fragment);
         GL20.glLinkProgram(program);
         if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == GL_FALSE) {
            throw new AssertionError(GL20.glGetProgramInfoLog(program));
         }
         GL20.glUseProgram(program);
         ShaderSamplerSmoke.check(program);
         FloatBuffer tint = BufferUtils.createFloatBuffer(4);
         tint.put(0).put(1).put(0).put(1).flip();
         OpenGlHelper.glUniform4(GL20.glGetUniformLocation(program, "tint"), tint);
         glBegin(GL_TRIANGLES);
         glVertex2f(-1, -1);
         glVertex2f(1, -1);
         glVertex2f(0, 1);
         glEnd();
         ByteBuffer rgba = BufferUtils.createByteBuffer(4);
         glReadPixels(Display.getWidth() / 2, Display.getHeight() / 2, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
         check((rgba.get(1) & 255) > 240 && rgba.get(0) == 0, "Shader uniform readback");
      } finally {
         GL20.glUseProgram(0);
         GL20.glDeleteProgram(program);
         if (vertex != 0) GL20.glDeleteShader(vertex);
         if (fragment != 0) GL20.glDeleteShader(fragment);
      }
      check(glGetError() == GL_NO_ERROR, "Shader cleanup");
   }

   private static void framebuffers() {
      VideoSettings.init(new GameSettings());
      OpenGlHelper.defaultTexUnit = GL13.GL_TEXTURE0;
      OpenGlHelper.lightmapTexUnit = GL13.GL_TEXTURE1;
      OpenGlHelper.framebufferSupported = GL.getCapabilities().OpenGL30;
      OpenGlHelper.GL_FRAMEBUFFER = GL30.GL_FRAMEBUFFER;
      OpenGlHelper.GL_RENDERBUFFER = GL30.GL_RENDERBUFFER;
      OpenGlHelper.GL_COLOR_ATTACHMENT0 = GL30.GL_COLOR_ATTACHMENT0;
      OpenGlHelper.GL_DEPTH_ATTACHMENT = GL30.GL_DEPTH_ATTACHMENT;
      OpenGlHelper.GL_FRAMEBUFFER_COMPLETE = GL30.GL_FRAMEBUFFER_COMPLETE;

      present(false, false);
      if (OpenGlHelper.framebufferSupported) {
         present(true, false);
         present(true, true);
      }
      GlStateManager.clearDepth(1.0);
      GlStateManager.disableTexture2D();
      GlStateManager.disableColorMaterial();
      GlStateManager.matrixMode(GL_PROJECTION);
      GlStateManager.loadIdentity();
      GlStateManager.matrixMode(GL_MODELVIEW);
      GlStateManager.loadIdentity();
   }

   private static void present(boolean enabled, boolean world) {
      int w = Display.getWidth(), h = Display.getHeight();
      int width = world ? w : w / 2, height = world ? h : h / 2;
      Framebuffer target = new Framebuffer(w, h, true) {
         @Override public boolean isFramebufferSupported() {
            return enabled;
         }

         @Override public void checkFramebufferComplete() {
            check(glGetInteger(GL30.GL_FRAMEBUFFER_BINDING) == framebufferObject, "Checked the wrong framebuffer");
            super.checkFramebufferComplete();
         }
      };
      try {
         target.setFramebufferColor(0, 1, 0, 0);
         target.resizeFramebuffer(width, height);
         int texture = target.framebufferTexture;
         target.clearOrResize(width, height);
         check(target.framebufferTexture == texture && !target.needsResize(width, height), "Reused resized target");
         check(enabled == (target.framebufferObject > 0 && target.depthBuffer > 0), "Framebuffer storage");
         GlStateManager.clearColor(1, 0, 0, 1);
         GlStateManager.clearDepth(0.25);
         GlStateManager.clear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
         if (enabled) {
            target.bindFramebuffer(true);
            glEnable(GL_SCISSOR_TEST);
            glScissor(0, 0, width, height / 2);
            GlStateManager.clearColor(0, 0, 1, 0);
            GlStateManager.clear(GL_COLOR_BUFFER_BIT);
            glDisable(GL_SCISSOR_TEST);
            target.unbindFramebuffer();
            glEnableClientState(GL_VERTEX_ARRAY);
            glEnableClientState(GL_TEXTURE_COORD_ARRAY);
            glEnableClientState(GL_COLOR_ARRAY);
            OpenGlHelper.setClientActiveTexture(GL13.GL_TEXTURE1);
            glColor4f(0, 0, 0, 0);
         }
         GlStateManager.enableBlend();
         if (world) {
            target.presentWorld(w, h);
            check(glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING) == 0 && glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING) == 0,
               "Window framebuffer bindings");
         } else {
            target.framebufferRender(w, h);
         }
         ByteBuffer color = BufferUtils.createByteBuffer(4);
         FloatBuffer depth = BufferUtils.createFloatBuffer(1);
         for (int i = 0; i < 2; i++) {
            int y = (i == 0 ? h / 4 : 3 * h / 4);
            glReadPixels(w / 2, y, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, color);
            glReadPixels(w / 2, y, 1, 1, GL_DEPTH_COMPONENT, GL_FLOAT, depth);
            int expected = enabled ? 2 - i : 0;
            for (int c = 0; c < 4; c++) {
               check((color.get(c) & 255) == (c == expected || c == 3 ? 255 : 0), "Presented RGB and alpha");
            }
            check(Math.abs(depth.get(0) - 0.25f) < 0.0001f, "Preserved backbuffer depth");
         }
         check(glIsEnabled(GL_BLEND) != enabled && GlStateManager.isBlendEnabled() != enabled, "Present blend state");
         if (enabled) {
            check(glGetInteger(GL13.GL_CLIENT_ACTIVE_TEXTURE) == GL13.GL_TEXTURE0, "Default client texture");
            check(!glIsEnabled(GL_VERTEX_ARRAY) && !glIsEnabled(GL_TEXTURE_COORD_ARRAY) && !glIsEnabled(GL_COLOR_ARRAY), "Present arrays");
            GlStateManager.enableBlend();
            target.framebufferRenderExt(w, h, false);
            check(GlStateManager.isBlendEnabled() && glIsEnabled(GL_BLEND), "Overlay retained blend");
         }
         check(glGetInteger(GL_DEPTH_WRITEMASK) == GL_TRUE && GlStateManager.isDepthMaskEnabled(), "Restored depth writes");
         glGetBooleanv(GL_COLOR_WRITEMASK, color);
         for (int i = 0; i < 4; i++) check(color.get(i) != 0, "Restored color mask");
         check(glGetInteger(GL_TEXTURE_BINDING_2D) == 0 && GlStateManager.getBoundTexture() == 0, "Unbound framebuffer texture");
      } finally {
         target.deleteFramebuffer();
         GlStateManager.disableBlend();
      }
      check(glGetError() == GL_NO_ERROR, "Framebuffer cleanup");
   }

   private static void graphics() {
      check(GL.getCapabilities().OpenGL21, "OpenGL 2.1");
      int width = Display.getWidth(), height = Display.getHeight();
      glViewport(0, 0, width, height);
      glClearColor(0, 0, 0, 1);
      glClear(GL_COLOR_BUFFER_BIT);
      glMatrixMode(GL_PROJECTION);
      glPushMatrix();
      GLU.gluPerspective(60, 1.0f, 0.1f, 100.0f);
      FloatBuffer matrix = BufferUtils.createFloatBuffer(16);
      glGetFloatv(GL_PROJECTION_MATRIX, matrix);
      check(matrix.get(11) == -1.0f, "GLU perspective");
      glPopMatrix();
      glMatrixMode(GL_MODELVIEW);
      glColor3f(1, 0, 0);
      glBegin(GL_TRIANGLES);
      glVertex2f(-1, -1);
      glVertex2f(1, -1);
      glVertex2f(0, 1);
      glEnd();
      ByteBuffer rgba = BufferUtils.createByteBuffer(4);
      glReadPixels(width / 2, height / 2, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, rgba);
      check((rgba.get(0) & 255) > 240 && rgba.get(1) == 0 && rgba.get(2) == 0, "Fixed pipeline readback");
      check(glGetError() == GL_NO_ERROR, "GL error");
      long vg = nvgCreate(0);
      check(vg != 0, "NanoVG GL2");
      nvgDelete(vg);
      Display.update();
   }

   private static void font() throws Exception {
      UnicodeFont font = new UnicodeFont(new java.awt.Font("Dialog", java.awt.Font.PLAIN, 14));
      try {
         font.getEffects().add(new ColorEffect(java.awt.Color.WHITE));
         font.addGlyphs("Aa9");
         check(font.loadGlyphs(), "Glyph loading");
         font.drawString(0, 0, "Aa9");
         check(font.getWidth("Aa9") > 0, "Font metrics");
      } finally {
         font.destroy();
      }
      check(glGetError() == GL_NO_ERROR, "Slick render");
   }

   private static void input(long window) {
      // Fetch and restore the installed callbacks. No OS input synthesis or desktop focus.
      GLFWKeyCallback key = glfwSetKeyCallback(window, null);
      glfwSetKeyCallback(window, key);
      GLFWCharCallback text = glfwSetCharCallback(window, null);
      glfwSetCharCallback(window, text);
      GLFWCursorPosCallback move = glfwSetCursorPosCallback(window, null);
      glfwSetCursorPosCallback(window, move);
      GLFWMouseButtonCallback button = glfwSetMouseButtonCallback(window, null);
      glfwSetMouseButtonCallback(window, button);
      GLFWScrollCallback wheel = glfwSetScrollCallback(window, null);
      glfwSetScrollCallback(window, wheel);
      GLFWWindowFocusCallback focus = glfwSetWindowFocusCallback(window, null);
      glfwSetWindowFocusCallback(window, focus);
      focus.invoke(window, true);
      key.invoke(window, GLFW_KEY_A, 30, GLFW_PRESS, 0);
      text.invoke(window, 'a');
      check(Keyboard.next() && Keyboard.getEventKey() == 30 && Keyboard.getEventCharacter() == 'a', "Key callback");
      GLFWFramebufferSizeCallback resize = glfwSetFramebufferSizeCallback(window, null);
      glfwSetFramebufferSizeCallback(window, resize);
      int w = Display.getWidth(), h = Display.getHeight();
      resize.invoke(window, Display.getScreenWidth() * 2, Display.getScreenHeight() * 2);
      move.invoke(window, 2.5, 1.5);
      check(Mouse.getX() == 5 && Mouse.getY() == Display.getHeight() - 4, "Scaled position");
      resize.invoke(window, 0, 0);
      check(Display.getWidth() > 0 && Display.getHeight() > 0, "Minimized framebuffer");
      resize.invoke(window, w, h);
      move.invoke(window, 0, 0);
      check(Mouse.getX() == 0 && Mouse.getY() == Display.getHeight() - 1, "Y origin");
      while (Mouse.next()) { /* drain initial position */ }
      button.invoke(window, 1, GLFW_PRESS, 0);
      wheel.invoke(window, 0, -1);
      check(Mouse.next() && Mouse.getEventButton() == 1 && Mouse.getEventButtonState(), "Mouse callback");
      check(Mouse.next() && Mouse.getEventDWheel() == -120, "Wheel callback");
      Mouse.setRawInput(true);
      Mouse.setGrabbed(true);
      check(glfwGetInputMode(window, GLFW_CURSOR) == GLFW_CURSOR_DISABLED, "Capture");
      if (glfwRawMouseMotionSupported()) check(glfwGetInputMode(window, GLFW_RAW_MOUSE_MOTION) == GLFW_TRUE, "Raw");
      focus.invoke(window, false);
      check(!Keyboard.isKeyDown(30) && !Mouse.isButtonDown(1) && Display.wasFocusLost(), "Focus releases");
      check(glfwGetInputMode(window, GLFW_CURSOR) == GLFW_CURSOR_NORMAL, "Capture released");
      check(Mouse.getDX() == 0 && Mouse.getDY() == 0 && !Display.wasFocusLost(), "No stale motion");
      key.invoke(window, GLFW_KEY_A, 30, GLFW_RELEASE, 0);
      button.invoke(window, 1, GLFW_RELEASE, 0);
      check(Keyboard.next() && Keyboard.getEventKey() == 30 && !Keyboard.getEventKeyState() && !Keyboard.next(),
         "One key release across focus loss");
      check(Mouse.next() && Mouse.getEventButton() == 1 && !Mouse.getEventButtonState() && !Mouse.next(),
         "One button release across focus loss");

      // Input may arrive after deactivation (e.g. scrolling over the background window).
      key.invoke(window, GLFW_KEY_A, 30, GLFW_REPEAT, 0);
      text.invoke(window, 'a');
      key.invoke(window, GLFW_KEY_W, 17, GLFW_PRESS, 0);
      button.invoke(window, 1, GLFW_PRESS, 0);
      wheel.invoke(window, 0, 0.5);
      move.invoke(window, 14, 16);
      check(!Keyboard.isKeyDown(30) && !Keyboard.isKeyDown(17) && !Keyboard.next(), "Inactive keyboard input");
      check(!Mouse.isButtonDown(1) && Mouse.getDWheel() == 0 && !Mouse.next(), "Inactive mouse input");
      check(Mouse.getDX() == 0 && Mouse.getDY() == 0, "Inactive camera movement");
      check(Mouse.getX() == Mouse.pixel(14, Display.getScreenWidth(), w)
         && Mouse.getY() == h - 1 - Mouse.pixel(16, Display.getScreenHeight(), h), "Inactive hover position");
      focus.invoke(window, true);
      check(glfwGetInputMode(window, GLFW_CURSOR) == GLFW_CURSOR_DISABLED, "Capture restored");
      check(Mouse.getDX() == 0 && Mouse.getDY() == 0, "Capture restored without a jump");
      key.invoke(window, GLFW_KEY_W, 17, GLFW_PRESS, 0);
      text.invoke(window, 'w');
      key.invoke(window, GLFW_KEY_W, 17, GLFW_RELEASE, 0);
      check(Keyboard.next() && Keyboard.getEventKey() == 17 && Keyboard.getEventCharacter() == 'w'
         && Keyboard.next() && !Keyboard.getEventKeyState() && !Keyboard.next(), "Text after focus gain");
      wheel.invoke(window, 0, 0.25);
      check(Mouse.next() && Mouse.getEventDWheel() == 30 && Mouse.getDWheel() == 30 && !Mouse.next(), "Wheel after focus gain");
      Mouse.setRawInput(false);
      Mouse.endPoll();
      if (glfwRawMouseMotionSupported()) check(glfwGetInputMode(window, GLFW_RAW_MOUSE_MOTION) == GLFW_FALSE, "Raw off");
      Mouse.setGrabbed(false);
   }

   private static void sound() throws Exception {
      try {
         OpenALContext.create();
         long context = alcGetCurrentContext();
         OpenALContext.create();
         check(context != 0 && alcGetCurrentContext() == context, "Shared OpenAL context");
         FutureTask<String> worker = new FutureTask<>(() -> {
            int source = alGenSources();
            check(source != 0, "OpenAL source");
            alDeleteSources(source);
            check(alGetError() == AL_NO_ERROR, "OpenAL worker");
            return alGetString(AL_VERSION);
         });
         new Thread(worker, "OpenAL worker test").start();
         System.out.println("OpenAL " + worker.get(5, TimeUnit.SECONDS));
      } finally {
         OpenALContext.destroy();
         OpenALContext.destroy();
      }
      SoundSystem player = new SoundSystem(LibraryLWJGLOpenAL.class);
      try {
         check(OpenALContext.isCreated(), "Paulscode OpenAL backend");
         player.setMasterVolume(0.5f);
         player.setListenerPosition(0.0f, 1.0f, 2.0f);
      } finally {
         player.cleanup();
      }
      check(!OpenALContext.isCreated() && alcGetCurrentContext() == 0, "OpenAL cleanup");

      SoundManager manager = new SoundManager(null, new GameSettings());
      try {
         SoundSystem first = reload(manager);
         check(reload(manager) != first, "SoundManager replaced the backend");
      } finally {
         manager.unloadSoundSystem();
         manager.unloadSoundSystem();
      }
      check(SoundManager.accessSndSystem(manager) == null && !OpenALContext.isCreated() && alcGetCurrentContext() == 0,
         "SoundManager cleanup");
   }

   private static SoundSystem reload(SoundManager manager) throws InterruptedException {
      manager.reloadSoundSystem();
      long start = System.nanoTime();
      do {
         synchronized (manager) {
            SoundSystem system = SoundManager.accessSndSystem(manager);
            if (system != null) {
               check(OpenALContext.isCreated() && alcGetCurrentContext() != 0, "SoundManager OpenAL backend");
               return system;
            }
         }
         Thread.sleep(10);
      } while (System.nanoTime() - start < TimeUnit.SECONDS.toNanos(10));
      throw new AssertionError("SoundManager did not start");
   }
}

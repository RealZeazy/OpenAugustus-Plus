package org.lwjgl.opengl;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.concurrent.locks.LockSupport;
import net.minecraft.client.renderer.GlStateManager;
import org.lwjgl.BufferUtils;
import org.lwjgl.LWJGLException;
import org.lwjgl.PointerBuffer;
import org.lwjgl.glfw.Callbacks;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.glfw.GLFWVidMode;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.Platform;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.system.MemoryUtil.NULL;

public final class Display {
   private static Thread owner;
   private static GLFWErrorCallback errors, previousErrors;
   private static GLDebugMessageARBCallback debug;
   private static volatile long window;
   private static volatile boolean active, iconified, vsync;
   private static boolean appliedVsync, full, resizable, resized, lostFocus, positioned;
   private static boolean visible = true;
   private static int windowX, windowY;
   private static int screenWidth, screenHeight;
   private static volatile int width, height;
   private static DisplayMode windowed = new DisplayMode(854, 480);
   private static DisplayMode desktop, videoMode;
   private static volatile String title = "";
   private static volatile ByteBuffer[] icons;
   private static String appliedTitle;
   private static ByteBuffer[] appliedIcons;
   private static long nextFrame;

   private Display() {
   }

   private static void initialize() {
      if (owner != null) {
         checkThread();
         return;
      }
      errors = GLFWErrorCallback.createPrint(System.err);
      previousErrors = glfwSetErrorCallback(errors);
      try {
         if (!glfwInit()) throw new OpenGLException("Could not initialize GLFW");
         owner = Thread.currentThread();
         desktop = mode(primary());
      } catch (RuntimeException | Error e) {
         terminate();
         throw e;
      }
   }

   private static void checkThread() {
      if (Thread.currentThread() != owner) throw new IllegalStateException("Not the GLFW render thread");
   }

   /** Fail in Java before a native resource call can dereference an unbound GL dispatch table. */
   public static void requireCurrent() {
      long handle = window;
      if (handle == NULL || owner != Thread.currentThread() || glfwGetCurrentContext() != handle) {
         throw new IllegalStateException("No current display context on the render thread");
      }
      GL.getCapabilities();
   }

   private static long primary() {
      long monitor = glfwGetPrimaryMonitor();
      if (monitor == NULL) throw new OpenGLException("No monitor available");
      return monitor;
   }

   private static DisplayMode mode(long monitor) {
      GLFWVidMode current = glfwGetVideoMode(monitor);
      if (current == null) throw new OpenGLException("No video mode available");
      return new DisplayMode(current);
   }

   public static DisplayMode getDesktopDisplayMode() {
      initialize();
      return desktop;
   }

   public static DisplayMode[] getAvailableDisplayModes() throws LWJGLException {
      initialize();
      long monitor = full && isCreated() ? glfwGetWindowMonitor(window) : NULL;
      GLFWVidMode.Buffer modes = glfwGetVideoModes(monitor != NULL ? monitor : primary());
      if (modes == null || !modes.hasRemaining()) return new DisplayMode[]{desktop};
      DisplayMode[] result = new DisplayMode[modes.remaining()];
      for (int i = 0; i < result.length; i++) result[i] = new DisplayMode(modes.get(i));
      return result;
   }

   public static DisplayMode getDisplayMode() {
      return full ? videoMode : windowed;
   }

   public static void create() throws LWJGLException {
      create(new PixelFormat());
   }

   public static void create(PixelFormat format) throws LWJGLException {
      if (isCreated()) throw new IllegalStateException("Display already created");
      initialize();
      try {
         glfwDefaultWindowHints();
         glfwWindowHint(GLFW_VISIBLE, GLFW_FALSE);
         glfwWindowHint(GLFW_RESIZABLE, resizable ? GLFW_TRUE : GLFW_FALSE);
         // A legacy request lets drivers expose their highest compatibility context.
         glfwWindowHint(GLFW_CONTEXT_VERSION_MAJOR, 2);
         glfwWindowHint(GLFW_CONTEXT_VERSION_MINOR, 1);
         glfwWindowHint(GLFW_OPENGL_PROFILE, GLFW_OPENGL_ANY_PROFILE);
         glfwWindowHint(GLFW_OPENGL_FORWARD_COMPAT, GLFW_FALSE);
         glfwWindowHint(GLFW_OPENGL_DEBUG_CONTEXT, format.debug ? GLFW_TRUE : GLFW_FALSE);
         glfwWindowHint(GLFW_DEPTH_BITS, format.depth);
         glfwWindowHint(GLFW_SAMPLES, format.samples);
         DisplayMode mode = getDisplayMode();
         if (full) glfwWindowHint(GLFW_REFRESH_RATE, refresh(mode));
         appliedTitle = title;
         window = glfwCreateWindow(mode.getWidth(), mode.getHeight(), appliedTitle, full ? primary() : NULL, NULL);
         if (window == NULL) throw new OpenGLException("GLFW window creation failed for " + mode);
         glfwMakeContextCurrent(window);
         if (glfwGetCurrentContext() != window || GL.createCapabilities().glBegin == NULL) {
            throw new OpenGLException("A compatibility OpenGL context is required");
         }
         // WGL can report the previous context's depth write mask until it is set explicitly.
         GL11.glDepthMask(true);
         applyVsync();
         installCallbacks();
         if (icons != null) applyIcons();
         if (visible) glfwShowWindow(window);
         active = glfwGetWindowAttrib(window, GLFW_FOCUSED) == GLFW_TRUE;
         iconified = glfwGetWindowAttrib(window, GLFW_ICONIFIED) == GLFW_TRUE;
         readSize();
         Keyboard.attach(window);
         Mouse.attach(window);
         resized = false;
      } catch (RuntimeException e) {
         destroy();
         throw new LWJGLException("Could not create OpenGL display", e);
      } catch (Error e) {
         destroy();
         throw e;
      }
   }

   private static void installCallbacks() {
      glfwSetWindowSizeCallback(window, (handle, w, h) -> windowSize(w, h));
      glfwSetFramebufferSizeCallback(window, (handle, w, h) -> framebufferSize(w, h));
      glfwSetWindowContentScaleCallback(window, (handle, x, y) -> readSize());
      glfwSetWindowIconifyCallback(window, (handle, minimized) -> iconified = minimized);
      glfwSetWindowFocusCallback(window, (handle, focused) -> {
         active = focused;
         if (!focused) {
            lostFocus = true;
            Keyboard.releaseAll();
         }
         Mouse.focusChanged(focused);
      });
   }

   private static void readSize() {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         IntBuffer w = stack.mallocInt(1);
         IntBuffer h = stack.mallocInt(1);
         glfwGetWindowSize(window, w, h);
         windowSize(w.get(0), h.get(0));
         glfwGetFramebufferSize(window, w, h);
         framebufferSize(w.get(0), h.get(0));
      }
   }

   private static void windowSize(int w, int h) {
      if (w <= 0 || h <= 0) return;
      screenWidth = w;
      screenHeight = h;
      if (!full) windowed = new DisplayMode(w, h);
   }

   private static void framebufferSize(int w, int h) {
      // Keep the last valid framebuffer while the window is iconified.
      if (w <= 0 || h <= 0) return;
      resized |= width != w || height != h;
      width = w;
      height = h;
   }

   public static int getWidth() { return width; }
   public static int getHeight() { return height; }
   public static int getScreenWidth() { return screenWidth; }
   public static int getScreenHeight() { return screenHeight; }
   public static long getWindowHandle() { return window; }

   public static boolean wasResized() {
      boolean result = resized;
      resized = false;
      return result;
   }

   public static boolean wasFocusLost() {
      boolean result = lostFocus;
      lostFocus = false;
      return result;
   }

   public static void setDisplayMode(DisplayMode requested) throws LWJGLException {
      if (requested == null) throw new IllegalArgumentException("Missing display mode");
      if (owner != null) checkThread();
      if (full) {
         videoMode = requested;
         if (isCreated()) switchMonitor(glfwGetWindowMonitor(window), requested);
      } else {
         windowed = requested;
         if (isCreated()) {
            glfwSetWindowSize(window, requested.getWidth(), requested.getHeight());
            readSize();
         }
      }
   }

   private static long nearestMonitor() {
      long selected = primary();
      if (glfwGetPlatform() == GLFW_PLATFORM_WAYLAND) return selected;
      PointerBuffer monitors = glfwGetMonitors();
      if (monitors == null || monitors.remaining() < 2) return selected;
      try (MemoryStack stack = MemoryStack.stackPush()) {
         IntBuffer x = stack.mallocInt(1);
         IntBuffer y = stack.mallocInt(1);
         int best = 0;
         while (monitors.hasRemaining()) {
            long monitor = monitors.get();
            GLFWVidMode m = glfwGetVideoMode(monitor);
            if (m == null) continue;
            glfwGetMonitorPos(monitor, x, y);
            int left = x.get(0), top = y.get(0);
            int w = Math.min(left + m.width(), windowX + screenWidth) - Math.max(left, windowX);
            int h = Math.min(top + m.height(), windowY + screenHeight) - Math.max(top, windowY);
            if (w > 0 && h > 0 && w * h > best) {
               selected = monitor;
               best = w * h;
            }
         }
      }
      return selected;
   }

   public static void setFullscreen(boolean enabled) throws LWJGLException {
      if (full == enabled) return;
      initialize();
      long monitor = NULL;
      if (enabled) {
         if (isCreated() && glfwGetPlatform() != GLFW_PLATFORM_WAYLAND) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
               IntBuffer x = stack.mallocInt(1);
               IntBuffer y = stack.mallocInt(1);
               glfwGetWindowPos(window, x, y);
               windowX = x.get(0);
               windowY = y.get(0);
               positioned = true;
            }
            monitor = nearestMonitor();
         } else {
            monitor = primary();
         }
         videoMode = mode(monitor);
      } else if (!positioned) {
         windowX = Math.max(0, (desktop.getWidth() - windowed.getWidth()) / 2);
         windowY = Math.max(0, (desktop.getHeight() - windowed.getHeight()) / 2);
      }
      full = enabled;
      if (isCreated()) switchMonitor(monitor, getDisplayMode());
   }

   private static int refresh(DisplayMode mode) {
      return mode.getFrequency() > 0 ? mode.getFrequency() : GLFW_DONT_CARE;
   }

   private static void switchMonitor(long monitor, DisplayMode requested) throws LWJGLException {
      glfwSetWindowMonitor(window, monitor, full ? 0 : windowX, full ? 0 : windowY,
         requested.getWidth(), requested.getHeight(), refresh(requested));
      long actual = glfwGetWindowMonitor(window);
      full = actual != NULL;
      if (full) videoMode = mode(actual);
      readSize();
      applyVsync();
      if (actual != monitor) throw new LWJGLException("Could not switch monitor");
   }

   public static boolean isFullscreen() { return full; }

   public static void setVSyncEnabled(boolean enabled) {
      vsync = enabled;
      if (isCreated() && Thread.currentThread() == owner) applyVsync();
   }

   private static void applyVsync() {
      appliedVsync = vsync;
      glfwSwapInterval(appliedVsync ? 1 : 0);
   }

   public static void setResizable(boolean value) {
      resizable = value;
      if (isCreated()) {
         checkThread();
         glfwSetWindowAttrib(window, GLFW_RESIZABLE, value ? GLFW_TRUE : GLFW_FALSE);
      }
   }

   public static void setTitle(String value) {
      if (value == null) throw new IllegalArgumentException("Missing window title");
      title = value;
      if (isCreated() && Thread.currentThread() == owner) applyTitle();
   }

   private static void applyTitle() {
      appliedTitle = title;
      glfwSetWindowTitle(window, appliedTitle);
   }

   public static int setIcon(ByteBuffer[] images) {
      ByteBuffer[] copies = new ByteBuffer[images.length];
      for (int i = 0; i < images.length; i++) {
         ByteBuffer buffer = images[i].duplicate();
         int size = (int)Math.sqrt(buffer.remaining() / 4);
         if (size < 1 || size * size * 4 != buffer.remaining()) throw new IllegalArgumentException("Invalid RGBA icon");
         copies[i] = BufferUtils.createByteBuffer(buffer.remaining());
         copies[i].put(buffer).flip();
      }
      icons = copies;
      if (isCreated() && Thread.currentThread() == owner) applyIcons();
      return images.length;
   }

   private static void applyIcons() {
      appliedIcons = icons;
      if (Platform.get() == Platform.MACOSX || glfwGetPlatform() == GLFW_PLATFORM_WAYLAND) return;
      try (MemoryStack stack = MemoryStack.stackPush()) {
         GLFWImage.Buffer images = GLFWImage.malloc(appliedIcons.length, stack);
         for (int i = 0; i < appliedIcons.length; i++) {
            int size = (int)Math.sqrt(appliedIcons[i].remaining() / 4);
            images.get(i).set(size, size, appliedIcons[i]);
         }
         glfwSetWindowIcon(window, images);
      }
   }

   public static void setVisible(boolean value) {
      visible = value;
      if (isCreated()) {
         checkThread();
         if (value) glfwShowWindow(window); else glfwHideWindow(window);
      }
   }

   public static boolean isVisible() { return isCreated() && visible && !iconified; }
   public static boolean isActive() { return active; }
   public static boolean isCreated() { return window != NULL; }

   public static boolean isCloseRequested() {
      return isCreated() && glfwWindowShouldClose(window);
   }

   public static void update() {
      requireCurrent();
      if (title != appliedTitle) applyTitle();
      if (icons != appliedIcons) applyIcons();
      if (appliedVsync != vsync) applyVsync();
      glfwSwapBuffers(window);
      glfwPollEvents();
      // GLFW detaches the window automatically if its fullscreen monitor is removed.
      if (full && glfwGetWindowMonitor(window) == NULL) {
         full = false;
         videoMode = null;
         readSize();
         applyVsync();
      }
      Keyboard.endPoll();
      Mouse.endPoll();
   }

   public static void sync(int fps) {
      if (fps <= 0) return;
      long interval = 1000000000L / fps;
      long now = System.nanoTime();
      if (nextFrame == 0L || Math.abs(nextFrame - now) > interval) nextFrame = now;
      while (now < nextFrame && !Thread.currentThread().isInterrupted()) {
         long remaining = nextFrame - now;
         if (remaining > 300000L) LockSupport.parkNanos(remaining - 200000L);
         else Thread.yield();
         now = System.nanoTime();
      }
      nextFrame = Math.max(now, nextFrame + interval);
   }

   public static void setDebugCallback(GLDebugMessageARBCallbackI handler) {
      requireCurrent();
      GLDebugMessageARBCallback callback = GLDebugMessageARBCallback.create(handler);
      ARBDebugOutput.glDebugMessageCallbackARB(callback, NULL);
      if (debug != null) debug.free();
      debug = callback;
   }

   public static void destroy() {
      if (owner == null) return;
      checkThread();
      try {
         if (isCreated()) {
            Keyboard.detach();
            Mouse.detach();
            if (debug != null) {
               ARBDebugOutput.glDebugMessageCallbackARB(null, NULL);
               debug.free();
               debug = null;
            }
            Callbacks.glfwFreeCallbacks(window);
            GL.setCapabilities(null);
            glfwMakeContextCurrent(NULL);
            glfwDestroyWindow(window);
            GlStateManager.resetContextState();
         }
      } finally {
         terminate();
      }
   }

   private static void terminate() {
      if (owner != null) glfwTerminate();
      glfwSetErrorCallback(previousErrors);
      errors.free();
      errors = previousErrors = null;
      window = NULL;
      desktop = videoMode = null;
      icons = appliedIcons = null;
      appliedTitle = null;
      visible = true;
      active = full = positioned = resized = iconified = lostFocus = false;
      width = height = screenWidth = screenHeight = 0;
      nextFrame = 0L;
      owner = null;
   }
}

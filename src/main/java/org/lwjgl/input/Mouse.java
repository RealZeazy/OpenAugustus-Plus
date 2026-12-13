package org.lwjgl.input;

import java.nio.DoubleBuffer;
import java.util.ArrayDeque;
import org.lwjgl.opengl.Display;
import org.lwjgl.system.MemoryStack;

import static org.lwjgl.glfw.GLFW.*;
import static org.lwjgl.system.MemoryUtil.NULL;

public final class Mouse {
   private static final ArrayDeque<Event> events = new ArrayDeque<>();
   private static final ArrayDeque<Event> pool = new ArrayDeque<>();
   private static Event current;
   private static Thread owner;
   private static volatile long window;
   private static volatile int buttons;
   private static volatile boolean rawRequested, grabbed, inside;
   private static boolean capturing, rawSupported, rawEnabled;
   private static double x, y, dx, dy, scroll;
   private static double eventFractionX, eventFractionY;
   private static int wheel;

   private Mouse() {
   }

   public static void attach(long handle) {
      owner = Thread.currentThread();
      window = handle;
      rawSupported = glfwRawMouseMotionSupported();
      inside = glfwGetWindowAttrib(window, GLFW_HOVERED) == GLFW_TRUE;
      readPosition();
      glfwSetCursorEnterCallback(window, (w, entered) -> inside = entered);
      glfwSetCursorPosCallback(window, (w, px, py) -> {
         if (Display.isActive()) {
            move(px, py);
         } else {
            // Track hover without feeding motion into the camera or event queue.
            x = px;
            y = py;
         }
      });
      glfwSetMouseButtonCallback(window, (w, button, action, mods) -> {
         if (Display.isActive()) button(button, action == GLFW_PRESS);
      });
      glfwSetScrollCallback(window, (w, horizontal, vertical) -> {
         if (Display.isActive()) scroll(vertical);
      });
   }

   public static void detach() {
      window = NULL;
      owner = null;
      buttons = wheel = 0;
      x = y = dx = dy = scroll = eventFractionX = eventFractionY = 0.0;
      grabbed = capturing = rawSupported = rawEnabled = inside = false;
      events.clear();
      pool.clear();
      current = null;
   }

   private static void readPosition() {
      try (MemoryStack stack = MemoryStack.stackPush()) {
         DoubleBuffer px = stack.mallocDouble(1);
         DoubleBuffer py = stack.mallocDouble(1);
         glfwGetCursorPos(window, px, py);
         x = px.get(0);
         y = py.get(0);
      }
      dx = dy = eventFractionX = eventFractionY = 0.0;
   }

   public static void focusChanged(boolean focused) {
      if (!isCreated()) return;
      if (!focused) {
         for (int button = 0; button <= GLFW_MOUSE_BUTTON_LAST; button++) {
            if (isButtonDown(button)) button(button, false);
         }
         wheel = 0;
         scroll = 0.0;
      }
      capture(focused && grabbed);
      readPosition();
   }

   public static void setGrabbed(boolean value) {
      grabbed = value;
      if (isCreated() && Thread.currentThread() == owner) capture(value && Display.isActive());
   }

   private static void capture(boolean enable) {
      if (capturing != enable) {
         glfwSetInputMode(window, GLFW_CURSOR, enable ? GLFW_CURSOR_DISABLED : GLFW_CURSOR_NORMAL);
         capturing = enable;
         readPosition();
      }

      boolean raw = rawSupported && capturing && rawRequested;
      if (rawEnabled != raw) {
         glfwSetInputMode(window, GLFW_RAW_MOUSE_MOTION, raw ? GLFW_TRUE : GLFW_FALSE);
         rawEnabled = raw;
      }
   }

   public static void setRawInput(boolean enabled) {
      rawRequested = enabled;
   }

   public static void endPoll() {
      capture(grabbed && Display.isActive());
   }

   public static boolean isGrabbed() { return grabbed; }
   public static boolean isInsideWindow() { return inside; }
   public static boolean isCreated() { return window != NULL; }

   public static boolean isButtonDown(int button) {
      return button >= 0 && button <= GLFW_MOUSE_BUTTON_LAST && (buttons & (1 << button)) != 0;
   }

   public static String getButtonName(int button) {
      return button >= 0 && button <= GLFW_MOUSE_BUTTON_LAST ? "BUTTON" + button : null;
   }

   // Screen positions are in GLFW logical units. The client uses bottom-left framebuffer pixels.
   static int pixel(double position, int units, int pixels) {
      if (units <= 0 || pixels <= 0) return 0;
      return Math.min(pixels - 1, Math.max(0, (int)Math.floor(position * pixels / units)));
   }

   public static int getX() {
      return pixel(x, Display.getScreenWidth(), Display.getWidth());
   }

   public static int getY() {
      int height = Display.getHeight();
      return Math.max(0, height - 1 - pixel(y, Display.getScreenHeight(), height));
   }

   public static void setCursorPosition(int px, int py) {
      if (!isCreated() || !Display.isActive() || Display.getWidth() == 0 || Display.getHeight() == 0) return;
      if (Thread.currentThread() != owner) throw new IllegalStateException("Not the GLFW render thread");
      // Wayland compositors prohibit warping an unlocked cursor.
      if (!capturing && glfwGetPlatform() == GLFW_PLATFORM_WAYLAND) return;
      x = (px + 0.5) * Display.getScreenWidth() / Display.getWidth();
      y = (Display.getHeight() - py - 0.5) * Display.getScreenHeight() / Display.getHeight();
      glfwSetCursorPos(window, x, y);
      readPosition();
   }

   static void move(double px, double py) {
      double mx = px - x, my = y - py;
      x = px;
      y = py;
      if (mx == 0.0 && my == 0.0) return;
      dx += mx;
      dy += my;
      // Event consumers and the camera poll independently. Carry subpixel motion
      // across callbacks without consuming the camera's accumulated deltas.
      eventFractionX += mx;
      eventFractionY += my;
      int eventX = (int)eventFractionX, eventY = (int)eventFractionY;
      eventFractionX -= eventX;
      eventFractionY -= eventY;
      enqueue(-1, false, 0, eventX, eventY);
   }

   static void button(int button, boolean down) {
      if (button < 0 || button > GLFW_MOUSE_BUTTON_LAST || isButtonDown(button) == down) return;
      if (down) buttons |= 1 << button; else buttons &= ~(1 << button);
      enqueue(button, down, 0, 0, 0);
   }

   static void scroll(double vertical) {
      scroll += 120.0 * vertical;
      int ticks = (int)scroll;
      scroll -= ticks;
      if (ticks != 0) {
         wheel += ticks;
         enqueue(-1, false, ticks, 0, 0);
      }
   }

   public static int getDX() {
      int value = (int)dx;
      dx -= value;
      return value;
   }

   public static int getDY() {
      int value = (int)dy;
      dy -= value;
      return value;
   }

   public static int getDWheel() {
      int value = wheel;
      wheel = 0;
      return value;
   }

   private static void enqueue(int button, boolean down, int ticks, int mx, int my) {
      Event event = pool.pollFirst();
      if (event == null) event = new Event();
      event.button = button;
      event.down = down;
      event.wheel = ticks;
      event.x = getX();
      event.y = getY();
      event.dx = mx;
      event.dy = my;
      events.addLast(event);
   }

   public static boolean next() {
      if (current != null && pool.size() < 512) pool.addLast(current);
      current = events.pollFirst();
      return current != null;
   }

   public static int getEventButton() { return current == null ? -1 : current.button; }
   public static boolean getEventButtonState() { return current != null && current.down; }
   public static int getEventX() { return current == null ? getX() : current.x; }
   public static int getEventY() { return current == null ? getY() : current.y; }
   public static int getEventDX() { return current == null ? 0 : current.dx; }
   public static int getEventDY() { return current == null ? 0 : current.dy; }
   public static int getEventDWheel() { return current == null ? 0 : current.wheel; }

   private static final class Event {
      int button, x, y, dx, dy, wheel;
      boolean down;
   }
}

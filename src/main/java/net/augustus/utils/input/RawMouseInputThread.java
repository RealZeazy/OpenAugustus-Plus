package net.augustus.utils.input;

import net.augustus.utils.ChatUtil;
import java.lang.reflect.Constructor;
import net.augustus.modules.misc.RawMouseInput;
import net.java.games.input.Controller;
import net.java.games.input.ControllerEnvironment;
import net.java.games.input.Mouse;
import net.java.games.input.Controller.Type;
import net.minecraft.client.Minecraft;

public class RawMouseInputThread {
   private static final long SCAN_INTERVAL_MS = 500L;
   private static final Object DELTA_LOCK = new Object();
   private static double pendingDeltaX = 0.0;
   private static double pendingDeltaY = 0.0;
   private static int deltaX = 0;
   private static int deltaY = 0;
   public ControllerEnvironment controllerEnvironment = createDefaultControllerEnvironment();
   public static final RawMouseInputThread INSTANCE = new RawMouseInputThread();
   private volatile Mouse mouseDevice;
   private volatile boolean rawInputAvailable = false;
   private long lastScanTime = 0L;
   private boolean warnedNoMouse = false;

   private void pollLoop() {
      while (!Thread.currentThread().isInterrupted()) {
         try {
            if (RawMouseInput.isActive()) {
               this.pollRawMouse();
            } else {
               this.resetState();
            }
         } catch (Throwable t) {
            this.setMouseDevice(null);
            clearDeltas();
         }

         try {
            Thread.sleep(1L);
         } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
         }
      }
   }

   private void pollRawMouse() {
      Mouse mouse = this.mouseDevice;
      if (mouse != null) {
         if (!mouse.poll()) {
            this.setMouseDevice(null);
            return;
         }

         this.addDelta((double)mouse.getX().getPollData(), (double)mouse.getY().getPollData());
         return;
      }

      long now = System.currentTimeMillis();
      if (now - this.lastScanTime < SCAN_INTERVAL_MS) {
         return;
      }
      this.lastScanTime = now;

      Controller[] controllers;
      try {
         controllers = this.controllerEnvironment.getControllers();
      } catch (Throwable t) {
         controllers = null;
      }
      if (controllers == null) {
         return;
      }

      boolean hasMouseController = false;
      for (int i = 0; i < controllers.length; i++) {
         if (controllers[i].getType() != Type.MOUSE) {
            continue;
         }
         hasMouseController = true;
         if (!controllers[i].poll()) {
            continue;
         }

         Mouse candidate = (Mouse)controllers[i];
         double x = (double)candidate.getX().getPollData();
         double y = (double)candidate.getY().getPollData();
         if (x != 0.0 || y != 0.0) {
            this.setMouseDevice(candidate);
            this.addDelta(x, y);
            ChatUtil.sendChat3("Found mouse");
            return;
         }
      }

      if (!hasMouseController && !this.warnedNoMouse) {
         Minecraft mc = Minecraft.getMinecraft();
         if (mc != null && mc.thePlayer != null) {
            this.warnedNoMouse = true;
            ChatUtil.sendChat3("No raw mouse device found. Using normal mouse input.");
         }
      }
   }

   private void addDelta(double dx, double dy) {
      synchronized (DELTA_LOCK) {
         pendingDeltaX += dx;
         pendingDeltaY += dy;
         int wholeX = (int)pendingDeltaX;
         int wholeY = (int)pendingDeltaY;
         if (wholeX != 0) {
            pendingDeltaX -= (double)wholeX;
            deltaX += wholeX;
         }
         if (wholeY != 0) {
            pendingDeltaY -= (double)wholeY;
            deltaY += wholeY;
         }
      }
   }

   private void resetState() {
      if (this.mouseDevice != null || this.rawInputAvailable) {
         this.setMouseDevice(null);
      }
      this.warnedNoMouse = false;
      this.lastScanTime = 0L;
   }

   public static void clearDeltas() {
      synchronized (DELTA_LOCK) {
         pendingDeltaX = 0.0;
         pendingDeltaY = 0.0;
         deltaX = 0;
         deltaY = 0;
      }
   }

   public static int consumeDeltaX() {
      synchronized (DELTA_LOCK) {
         int value = deltaX;
         deltaX = 0;
         return value;
      }
   }

   public static int consumeDeltaY() {
      synchronized (DELTA_LOCK) {
         int value = deltaY;
         deltaY = 0;
         return value;
      }
   }

   public boolean isRawInputAvailable() {
      return this.rawInputAvailable;
   }

   public static ControllerEnvironment createDefaultControllerEnvironment() {
      try {
         Class<?> cls = Class.forName("net.java.games.input.DefaultControllerEnvironment");
         Constructor<?> ctor = cls.getDeclaredConstructor();
         ctor.setAccessible(true);
         return (ControllerEnvironment)ctor.newInstance();
      } catch (Throwable e) {
         return ControllerEnvironment.getDefaultEnvironment();
      }
   }

   public synchronized void setMouseDevice(Mouse mouse) {
      this.mouseDevice = mouse;
      this.rawInputAvailable = mouse != null;
      if (mouse == null) {
         clearDeltas();
      }
   }

   public void start() {
      Thread thread = new Thread(() -> this.pollLoop());
      thread.setName("inputThread");
      thread.setDaemon(true);
      thread.start();
   }

}

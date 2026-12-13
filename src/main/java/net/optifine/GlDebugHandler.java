package net.optifine;

import java.nio.IntBuffer;
import net.optifine.config.Config;
import org.lwjgl.LWJGLException;
import org.lwjgl.opengl.ARBDebugOutput;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GLDebugMessageARBCallback;
import org.lwjgl.opengl.PixelFormat;

public class GlDebugHandler {

   private String getUnknown(int n) {
      return "Unknown (0x" + Integer.toHexString(n).toUpperCase() + ")";
   }

   public String getType(int n) {
      switch (n) {
         case 33356:
            return "ERROR";
         case 33357:
            return "DEPRECATED";
         case 33358:
            return "UNDEFINED";
         case 33359:
            return "PORTABILITY";
         case 33360:
            return "PERFORMANCE";
         case 33361:
            return "OTHER";
         default:
            return this.getUnknown(n);
      }
   }

   public String getSource(int n) {
      switch (n) {
         case 33350:
            return "API";
         case 33351:
            return "WIN";
         case 33352:
            return "SHADER";
         case 33353:
            return "EXT";
         case 33354:
            return "APP";
         case 33355:
            return "OTHER";
         default:
            return this.getUnknown(n);
      }
   }

   public String getSeverity(int n) {
      switch (n) {
         case 37190:
            return "HIGH";
         case 37191:
            return "MEDIUM";
         case 37192:
            return "LOW";
         default:
            return this.getUnknown(n);
      }
   }

   public static void createDisplayDebug() throws LWJGLException {
      Display.create(new PixelFormat().withDepthBits(24).withDebug(true));
      if (!GL.getCapabilities().GL_ARB_debug_output) return;
      GlDebugHandler handler = new GlDebugHandler();
      Display.setDebugCallback((source, type, id, severity, length, message, data) ->
         handler.handleMessage(source, type, id, severity, GLDebugMessageARBCallback.getMessage(length, message)));
      ARBDebugOutput.glDebugMessageControlARB(4352, 4352, 4352, (IntBuffer)null, true);
      GL11.glEnable(33346);
   }

   public void handleMessage(int n, int n2, int n3, int n4, String str) {
      if (!str.contains("glBindFramebuffer") && !str.contains("Wide lines") && !str.contains("shader recompiled")) {
         Config.dbg(
            "[LWJGL] source: " + this.getSource(n) + ", type: " + this.getType(n2) + ", id: " + n3 + ", severity: " + this.getSeverity(n4) + ", message: " + str
         );
         new Throwable("StackTrace").printStackTrace();
      }
   }
}

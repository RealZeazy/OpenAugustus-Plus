package net.minecraft.client.audio;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import org.lwjgl.LWJGLException;
import org.lwjgl.openal.AL;
import org.lwjgl.openal.ALC;
import org.lwjgl.openal.ALCCapabilities;
import org.lwjgl.openal.ALCapabilities;

import static org.lwjgl.openal.ALC10.*;
import static org.lwjgl.system.MemoryUtil.NULL;

/** Process-wide context shared by the Paulscode command and streaming threads. */
public final class OpenALContext {
   private static long device;
   private static long context;

   private OpenALContext() {
   }

   public static synchronized boolean isCreated() {
      return context != NULL;
   }

   public static synchronized void create() throws LWJGLException {
      if (isCreated()) return;
      try {
         device = alcOpenDevice((ByteBuffer)null);
         if (device == NULL) throw new LWJGLException("No OpenAL playback device");
         ALCCapabilities deviceCaps = ALC.createCapabilities(device);
         context = alcCreateContext(device, (IntBuffer)null);
         if (context == NULL || !alcMakeContextCurrent(context)) {
            throw new LWJGLException("Could not create or activate OpenAL context: " + alcGetError(device));
         }
         ALCapabilities capabilities = AL.createCapabilities(deviceCaps);
         if (!capabilities.OpenAL10) throw new LWJGLException("OpenAL 1.0 unavailable");
         AL.setCurrentProcess(capabilities);
      } catch (LWJGLException e) {
         destroy();
         throw e;
      } catch (RuntimeException | LinkageError e) {
         destroy();
         throw new LWJGLException("Could not initialize OpenAL", e);
      }
   }

   public static synchronized void destroy() {
      try {
         if (context != NULL) {
            alcMakeContextCurrent(NULL);
            AL.setCurrentProcess(null);
            alcDestroyContext(context);
         }
      } finally {
         context = NULL;
         long closing = device;
         device = NULL;
         if (closing != NULL) alcCloseDevice(closing);
      }
   }
}

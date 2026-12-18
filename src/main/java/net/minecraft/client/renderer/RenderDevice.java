package net.minecraft.client.renderer;

import java.awt.Dimension;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.client.LoadingScreenRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.shader.config.ShaderMacros;
import net.minecraft.client.renderer.texture.TextureUtils;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.settings.VideoSettings;
import org.lwjgl.LWJGLException;
import org.lwjgl.Sys;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

public final class RenderDevice {
   public static String openGlVersion = null;
   public static String openGlRenderer = null;
   public static String openGlVendor = null;
   private static boolean fancyFogAvailable = false;
   private static boolean notify64BitJava = false;
   private static Thread minecraftThread = null;
   private static DisplayMode desktopDisplayMode = null;
   private static DisplayMode[] displayModes = null;
   private static int antialiasingLevel = 0;
   private static int availableProcessors = 0;
   private static boolean fullscreenModeChecked = false;
   private static boolean desktopModeChecked = false;

   private RenderDevice() {
   }

   public static String[] getFullscreenModes() {
      DisplayMode[] displayModes2 = getDisplayModes();
      String[] strings = new String[displayModes2.length];

      for (int i = 0; i < displayModes2.length; i++) {
         DisplayMode displayMode = displayModes2[i];
         strings[i] = displayMode.getWidth() + "x" + displayMode.getHeight();
      }

      return strings;
   }

   public static DisplayMode[] getDisplayModes(DisplayMode[] displayModes2, Dimension dimension) {
      ArrayList list = new ArrayList();

      for (int i = 0; i < displayModes2.length; i++) {
         DisplayMode displayMode = displayModes2[i];
         if ((double)displayMode.getWidth() == dimension.getWidth() && (double)displayMode.getHeight() == dimension.getHeight()) {
            list.add(displayMode);
         }
      }

      return (DisplayMode[])list.toArray(new DisplayMode[list.size()]);
   }

   public static DisplayMode[] getDisplayModes() {
      if (displayModes == null) {
         try {
            if (desktopDisplayMode == null) desktopDisplayMode = Display.getDesktopDisplayMode();
            DisplayMode[] availableDisplayModes = Display.getAvailableDisplayModes();
            Set displayModeDimensions = getDisplayModeDimensions(availableDisplayModes);
            ArrayList list = new ArrayList();

            for (Dimension dimension : (Iterable<Dimension>)(displayModeDimensions)) {
               DisplayMode displayMode = getDisplayMode(getDisplayModes(availableDisplayModes, dimension), desktopDisplayMode);
               if (displayMode != null) {
                  list.add(displayMode);
               }
            }

            DisplayMode[] displayModes3 = (DisplayMode[])list.toArray(new DisplayMode[list.size()]);
            Arrays.sort(displayModes3, new DisplayModeComparator());
            return displayModes3;
         } catch (Exception e) {
            e.printStackTrace();
            displayModes = new DisplayMode[]{desktopDisplayMode};
         }
      }

      return displayModes;
   }

   public static boolean isNotify64BitJava() {
      return notify64BitJava;
   }

   private static Set getDisplayModeDimensions(DisplayMode[] displayModes2) {
      HashSet set = new HashSet();

      for (int i = 0; i < displayModes2.length; i++) {
         DisplayMode displayMode = displayModes2[i];
         set.add(new Dimension(displayMode.getWidth(), displayMode.getHeight()));
      }

      return set;
   }

   public static boolean isAntialiasingConfigured() {
      return VideoSettings.current().ofAaLevel > 0;
   }

   public static DisplayMode getLargestDisplayMode() {
      DisplayMode[] displayModes2 = getDisplayModes();
      if (displayModes2 != null && displayModes2.length >= 1) {
         DisplayMode displayMode = displayModes2[displayModes2.length - 1];
         return desktopDisplayMode.getWidth() > displayMode.getWidth() ? desktopDisplayMode : (desktopDisplayMode.getWidth() == displayMode.getWidth() && desktopDisplayMode.getHeight() > displayMode.getHeight() ? desktopDisplayMode : displayMode);
      } else {
         return desktopDisplayMode;
      }
   }

   public static boolean isAntialiasing() {
      return getAntialiasingLevel() > 0;
   }

   public static void updateThreadPriorities() {
      updateAvailableProcessors();
      if (isSingleProcessor()) {
         if (VideoSettings.current().ofSmoothWorld) {
            minecraftThread.setPriority(10);
            setThreadPriority("Server thread", 1);
         } else {
            minecraftThread.setPriority(5);
            setThreadPriority("Server thread", 5);
         }
      } else {
         minecraftThread.setPriority(10);
         setThreadPriority("Server thread", 5);
      }
   }

   private static Dimension getFullscreenDimension() {
      if (desktopDisplayMode == null) {
         return null;
      } else if (VideoSettings.current() == null) {
         return new Dimension(desktopDisplayMode.getWidth(), desktopDisplayMode.getHeight());
      } else {
         String ofFullscreenMode = VideoSettings.current().ofFullscreenMode;
         if (ofFullscreenMode.equals("Default")) {
            return new Dimension(desktopDisplayMode.getWidth(), desktopDisplayMode.getHeight());
         } else {
            String[] strings = PackValues.tokenize(ofFullscreenMode, " x");
            return strings.length < 2 ? new Dimension(desktopDisplayMode.getWidth(), desktopDisplayMode.getHeight()) : new Dimension(PackValues.parseInt(strings[0], -1), PackValues.parseInt(strings[1], -1));
         }
      }
   }

   public static int getBitsJre() {
      String[] strings = new String[]{"sun.arch.data.model", "com.ibm.vm.bitmode", "os.arch"};

      for (int i = 0; i < strings.length; i++) {
         String property = System.getProperty(strings[i]);
         if (property != null && property.contains("64")) {
            return 64;
         }
      }

      return 32;
   }

   private static int getAvailableProcessors() {
      return availableProcessors;
   }

   public static boolean isMinecraftThread() {
      return Thread.currentThread() == minecraftThread;
   }

   public static boolean isSingleProcessor() {
      return getAvailableProcessors() <= 1;
   }

   public static void checkDisplayMode() {
      try {
         if (Minecraft.getMinecraft().isFullScreen()) {
            if (fullscreenModeChecked) {
               return;
            }

            fullscreenModeChecked = true;
            desktopModeChecked = false;
            DisplayMode displayMode = Display.getDisplayMode();
            if ("Default".equals(VideoSettings.current().ofFullscreenMode)) return;
            Dimension fullscreenDimension = getFullscreenDimension();
            if (fullscreenDimension == null) {
               return;
            }

            if (displayMode.getWidth() == fullscreenDimension.width && displayMode.getHeight() == fullscreenDimension.height) {
               return;
            }

            DisplayMode displayMode2 = getDisplayMode(fullscreenDimension);
            if (displayMode2 == null) {
               return;
            }

            Display.setDisplayMode(displayMode2);
            Minecraft.getMinecraft().displayWidth = Display.getWidth();
            Minecraft.getMinecraft().displayHeight = Display.getHeight();
            if (Minecraft.getMinecraft().displayWidth <= 0) {
               Minecraft.getMinecraft().displayWidth = 1;
            }

            if (Minecraft.getMinecraft().displayHeight <= 0) {
               Minecraft.getMinecraft().displayHeight = 1;
            }

            if (Minecraft.getMinecraft().currentScreen != null) {
               ScaledResolution sr = new ScaledResolution(Minecraft.getMinecraft());
               int scaledWidth = sr.getScaledWidth();
               int scaledHeight = sr.getScaledHeight();
               Minecraft.getMinecraft().currentScreen.setWorldAndResolution(Minecraft.getMinecraft(), scaledWidth, scaledHeight);
            }

            updateFramebufferSize();
            Minecraft.getMinecraft().gameSettings.updateVSync();
            GlStateManager.enableTexture2D();
         } else {
            if (desktopModeChecked) {
               return;
            }

            desktopModeChecked = true;
            fullscreenModeChecked = false;
            Minecraft.getMinecraft().gameSettings.updateVSync();
            GlStateManager.enableTexture2D();
         }
      } catch (Exception e) {
         e.printStackTrace();
         VideoSettings.current().ofFullscreenMode = "Default";
         VideoSettings.current().saveVideoOptions();
      }
   }

   public static String getGlErrorString(int n) {
      switch (n) {
         case 0:
            return "No error";
         case 1280:
            return "Invalid enum";
         case 1281:
            return "Invalid value";
         case 1282:
            return "Invalid operation";
         case 1283:
            return "Stack overflow";
         case 1284:
            return "Stack underflow";
         case 1285:
            return "Out of memory";
         case 1286:
            return "Invalid framebuffer operation";
         default:
            return "Unknown";
      }
   }

   public static int getBitsOs() {
      return System.getenv("ProgramFiles(X86)") != null ? 64 : 32;
   }

   public static void setNotify64BitJava(boolean flag) {
      notify64BitJava = flag;
   }

   private static void checkDisplaySettings() {
      // Recreating the window here would invalidate all GL objects allocated at startup.
      if (Display.isCreated()) {
         antialiasingLevel = GL11.glGetInteger(org.lwjgl.opengl.GL13.GL_SAMPLES);
      }
   }

   public static int getAntialiasingLevel() {
      return antialiasingLevel;
   }

   private static DisplayMode getDisplayMode(Dimension dimension) throws LWJGLException {
      DisplayMode[] displayModes2 = getDisplayModes();

      for (int i = 0; i < displayModes2.length; i++) {
         DisplayMode displayMode = displayModes2[i];
         if (displayMode.getWidth() == dimension.width && displayMode.getHeight() == dimension.height) {
            return displayMode;
         }
      }

      return desktopDisplayMode;
   }

   private static DisplayMode getDisplayMode(DisplayMode[] displayModes2, DisplayMode displayMode) {
      if (displayMode != null) {
         for (int i = 0; i < displayModes2.length; i++) {
            DisplayMode displayMode2 = displayModes2[i];
            if (displayMode2.getBitsPerPixel() == displayMode.getBitsPerPixel() && displayMode2.getFrequency() == displayMode.getFrequency()) {
               return displayMode2;
            }
         }
      }

      if (displayModes2.length <= 0) {
         return null;
      } else {
         Arrays.sort(displayModes2, new DisplayModeComparator());
         return displayModes2[displayModes2.length - 1];
      }
   }

   public static void updateFramebufferSize() {
      Minecraft.getMinecraft().getFramebuffer().createBindFramebuffer(Minecraft.getMinecraft().displayWidth, Minecraft.getMinecraft().displayHeight);
      if (Minecraft.getMinecraft().entityRenderer != null) {
         Minecraft.getMinecraft().entityRenderer.updateShaderGroupSize(Minecraft.getMinecraft().displayWidth, Minecraft.getMinecraft().displayHeight);
      }

      Minecraft.getMinecraft().loadingScreen = new LoadingScreenRenderer(Minecraft.getMinecraft());
   }

   public static void updateAvailableProcessors() {
      availableProcessors = Runtime.getRuntime().availableProcessors();
   }

   public static void prepareDisplay() {
      desktopDisplayMode = Display.getDesktopDisplayMode();
      updateAvailableProcessors();
   }

   private static String[] extensions(GLCapabilities caps) {
      if (caps.OpenGL30) {
         int count = GL11.glGetInteger(GL30.GL_NUM_EXTENSIONS);
         String[] names = new String[count];
         for (int i = 0; i < count; ++i) {
            names[i] = GL30.glGetStringi(GL11.GL_EXTENSIONS, i);
         }
         return names;
      }
      String names = GL11.glGetString(GL11.GL_EXTENSIONS);
      return names == null || names.isEmpty() ? new String[0] : names.split(" ");
   }

   private static void checkOpenGlCaps() {
      RenderLog.log("");
      RenderLog.log("OpenAugustus Plus renderer");
      RenderLog.log("OS: " + System.getProperty("os.name") + " (" + System.getProperty("os.arch") + ") version " + System.getProperty("os.version"));
      RenderLog.log("Java: " + System.getProperty("java.version") + ", " + System.getProperty("java.vendor"));
      RenderLog.log("VM: " + System.getProperty("java.vm.name") + " (" + System.getProperty("java.vm.info") + "), " + System.getProperty("java.vm.vendor"));
      RenderLog.log("LWJGL: " + Sys.getVersion());
      openGlVersion = GL11.glGetString(GL11.GL_VERSION);
      openGlRenderer = GL11.glGetString(GL11.GL_RENDERER);
      openGlVendor = GL11.glGetString(GL11.GL_VENDOR);
      RenderLog.log("OpenGL: " + openGlRenderer + ", version " + openGlVersion + ", " + openGlVendor);
      GLCapabilities caps = GL.getCapabilities();
      ShaderMacros.setContext(openGlVersion, caps.OpenGL20 ? GL11.glGetString(GL20.GL_SHADING_LANGUAGE_VERSION) : null,
         openGlVendor, openGlRenderer, extensions(caps));
      if (!caps.OpenGL12) {
         RenderLog.log("OpenGL Mipmap levels: Not available (GL12.GL_TEXTURE_MAX_LEVEL)");
      }

      fancyFogAvailable = caps.GL_NV_fog_distance;
      if (!fancyFogAvailable) {
         RenderLog.log("OpenGL Fancy fog: Not available (GL_NV_fog_distance)");
      }

      if (!caps.GL_ARB_occlusion_query) {
         RenderLog.log("OpenGL Occlusion culling: Not available (GL_ARB_occlusion_query)");
      }

      int glMaximumTextureSize = TextureUtils.getGLMaximumTextureSize();
      RenderLog.debug("Maximum texture size: " + glMaximumTextureSize + "x" + glMaximumTextureSize);
   }

   public static void initDisplay() {
      checkOpenGlCaps();
      checkDisplaySettings();
      checkDisplayMode();
      minecraftThread = Thread.currentThread();
      updateThreadPriorities();
      ShaderPipeline.startup(Minecraft.getMinecraft());
   }

   private static void setThreadPriority(String str, int n) {
      try {
         ThreadGroup threadGroup = Thread.currentThread().getThreadGroup();
         if (threadGroup == null) {
            return;
         }

         Thread[] threads = new Thread[(threadGroup.activeCount() + 10) * 2];
         threadGroup.enumerate(threads, false);

         for (int i = 0; i < threads.length; i++) {
            Thread thread = threads[i];
            if (thread != null && thread.getName().startsWith(str)) {
               thread.setPriority(n);
            }
         }
      } catch (Throwable e) {
         RenderLog.warn(e.getClass().getName() + ": " + e.getMessage());
      }
   }

   public static boolean isFancyFogAvailable() {
      return fancyFogAvailable;
   }
}

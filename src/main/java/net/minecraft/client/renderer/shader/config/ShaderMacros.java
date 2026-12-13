package net.minecraft.client.renderer.shader.config;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.util.Util;

public final class ShaderMacros {
   private static final Pattern VERSION = Pattern.compile("(\\d+)\\.(\\d+)(?:\\.(\\d+))?");
   private static volatile ShaderMacros current = new ShaderMacros(null, null, null, null, new String[0]);
   private final String fixed;
   private final ShaderMacro[] extensions;

   private ShaderMacros(String gl, String glsl, String vendor, String renderer, String[] names) {
      StringBuilder text = new StringBuilder();
      define(text, "MC_VERSION", 10809);
      define(text, "MC_GL_VERSION", version(gl, 100));
      define(text, "MC_GLSL_VERSION", version(glsl, 110));
      define(text, "MC_OS_" + os());
      define(text, "MC_GL_VENDOR_" + vendor(lower(vendor)));
      define(text, "MC_GL_RENDERER_" + renderer(lower(renderer)));
      this.fixed = text.toString();
      this.extensions = new ShaderMacro[names.length];
      for (int i = 0; i < names.length; ++i) {
         this.extensions[i] = new ShaderMacro(getPrefixMacro() + names[i], "");
      }
   }

   // Capture the driver once on the render thread. Pack parsing never needs a GL context.
   public static void setContext(String gl, String glsl, String vendor, String renderer, String[] extensions) {
      current = new ShaderMacros(gl, glsl, vendor, renderer, extensions);
   }

   public static String getPrefixMacro() {
      return "MC_";
   }

   public static String getFixedMacroLines() {
      return current.fixed;
   }

   public static ShaderMacro[] getExtensions() {
      return current.extensions;
   }

   public static String getOptionMacroLines() {
      StringBuilder text = new StringBuilder();
      if (ShaderPipeline.configAntialiasingLevel > 0) define(text, "MC_FXAA_LEVEL", ShaderPipeline.configAntialiasingLevel);
      if (ShaderPipeline.configNormalMap) define(text, "MC_NORMAL_MAP");
      if (ShaderPipeline.configSpecularMap) define(text, "MC_SPECULAR_MAP");
      define(text, "MC_RENDER_QUALITY", ShaderPipeline.configRenderResMul);
      define(text, "MC_SHADOW_QUALITY", ShaderPipeline.configShadowResMul);
      define(text, "MC_HAND_DEPTH", ShaderPipeline.configHandDepthMul);
      if (ShaderPipeline.isOldHandLight()) define(text, "MC_OLD_HAND_LIGHT");
      if (ShaderPipeline.isOldLighting()) define(text, "MC_OLD_LIGHTING");
      return text.toString();
   }

   private static void define(StringBuilder text, String name) {
      text.append("#define ").append(name).append('\n');
   }

   private static void define(StringBuilder text, String name, Number value) {
      text.append("#define ").append(name).append(' ').append(value).append('\n');
   }

   private static int version(String value, int fallback) {
      if (value == null) return fallback;
      Matcher match = VERSION.matcher(value);
      if (!match.find()) return fallback;
      try {
         int major = Integer.parseInt(match.group(1));
         int minor = Integer.parseInt(match.group(2));
         int patch = match.group(3) == null ? 0 : Integer.parseInt(match.group(3));
         return major * 100 + (minor > 9 ? minor : minor * 10 + Math.min(patch, 9));
      } catch (NumberFormatException ignored) {
         return fallback;
      }
   }

   private static String lower(String value) {
      return value == null ? "" : value.toLowerCase(Locale.ROOT);
   }

   private static String os() {
      switch (Util.getOSType()) {
         case WINDOWS: return "WINDOWS";
         case OSX: return "MAC";
         case LINUX: return "LINUX";
         default: return "OTHER";
      }
   }

   private static String vendor(String name) {
      if (name.startsWith("ati")) return "ATI";
      if (name.startsWith("intel")) return "INTEL";
      if (name.startsWith("nvidia")) return "NVIDIA";
      if (name.startsWith("x.org")) return "XORG";
      return "OTHER";
   }

   private static String renderer(String name) {
      if (name.startsWith("amd") || name.startsWith("ati") || name.startsWith("radeon")) return "RADEON";
      if (name.startsWith("nvidia") || name.startsWith("geforce")) return "GEFORCE";
      if (name.startsWith("quadro") || name.startsWith("nvs")) return "QUADRO";
      if (name.startsWith("intel")) return "INTEL";
      if (name.startsWith("gallium")) return "GALLIUM";
      if (name.startsWith("mesa")) return "MESA";
      return "OTHER";
   }
}

package net.minecraft.client.settings;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderDevice;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public final class VideoSettings {
   private static GameSettings options;
   public static boolean zoomMode = false;
   public static boolean zoomSmoothCamera = false;
   public static boolean waterOpacityChanged = false;
   public static float renderPartialTicks;
   private static int texturePackClouds = 0;

   private VideoSettings() {
   }

   public static void init(GameSettings settings) {
      options = settings;
      RenderDevice.prepareDisplay();
   }

   public static GameSettings current() {
      return options;
   }

   public static float getAmbientOcclusionLevel() {
      return ShaderPipeline.shaderPackLoaded && ShaderPipeline.aoLevel >= 0.0F ? ShaderPipeline.aoLevel : options.ofAoLevel;
   }

   public static boolean isBetterGrass() {
      return options.ofBetterGrass != 3;
   }

   public static boolean isMultiTexture() {
      return options.ofAfLevel > 1 || RenderDevice.getAntialiasingLevel() > 0;
   }

   public static boolean isTreesSmart() {
      return options.ofTrees == 4;
   }

   public static boolean isDynamicHandLight() {
      return isDynamicLights() && (!ShaderPipeline.shaderPackLoaded || ShaderPipeline.isDynamicHandLight());
   }

   public static int getChunkViewDistance() {
      return options == null ? 10 : options.renderDistanceChunks;
   }

   public static boolean isSunTexture() {
      return options.ofSunMoon && (!ShaderPipeline.shaderPackLoaded || ShaderPipeline.isSun());
   }

   public static boolean isAnimatedLava() {
      return options.ofAnimatedLava != 2;
   }

   public static boolean isFogOn() {
      return options.ofFogType != 3;
   }

   private static int cloudMode() {
      if (options.ofClouds != 0) {
         return options.ofClouds;
      }
      if (ShaderPipeline.shaderPackLoaded && !ShaderPipeline.shaderPackClouds.isDefault()) {
         return ShaderPipeline.shaderPackClouds.isOff() ? 3 : ShaderPipeline.shaderPackClouds.isFancy() ? 2 : 1;
      }
      return texturePackClouds != 0 ? texturePackClouds : options.fancyGraphics ? 2 : 1;
   }

   public static boolean isCloudsOff() {
      return cloudMode() == 3;
   }

   public static boolean isCloudsFancy() {
      return cloudMode() == 2;
   }

   public static boolean isMoonTexture() {
      return options.ofSunMoon && (!ShaderPipeline.shaderPackLoaded || ShaderPipeline.isMoon());
   }

   public static boolean isBetterGrassFancy() {
      return options.ofBetterGrass == 2;
   }

   public static boolean isConnectedTextures() {
      return options.ofConnectedTextures != 3;
   }

   public static boolean isVignetteEnabled() {
      return (!ShaderPipeline.shaderPackLoaded || ShaderPipeline.isVignette()) && (options.ofVignette == 0 ? options.fancyGraphics : options.ofVignette == 2);
   }

   public static boolean isTimeDayOnly() {
      return options.ofTime == 1;
   }

   public static boolean isFogFast() {
      return options.ofFogType == 1;
   }

   public static int getMipmapType() {
      if (isMultiTexture()) {
         if (options.ofMipmapType == 2) return GL11.GL_LINEAR_MIPMAP_NEAREST;
         if (options.ofMipmapType == 3) return GL11.GL_LINEAR_MIPMAP_LINEAR;
      }
      return GL11.GL_NEAREST_MIPMAP_LINEAR;
   }

   public static boolean isFogOff() {
      return options.ofFogType == 3;
   }

   public static boolean isRainOff() {
      return options.ofRain == 3;
   }

   public static boolean isTimeNightOnly() {
      return options.ofTime == 2;
   }

   public static boolean isMipmaps() {
      return options.mipmapLevels > 0;
   }

   public static boolean isTreesFancy() {
      return options.ofTrees == 0 ? options.fancyGraphics : options.ofTrees != 1;
   }

   public static boolean isAnisotropicFiltering() {
      return options.ofAfLevel > 1;
   }

   public static boolean isAnimatedWater() {
      return options.ofAnimatedWater != 2;
   }

   public static boolean isFogFancy() {
      return RenderDevice.isFancyFogAvailable() && options.ofFogType == 2;
   }

   public static boolean isRainFancy() {
      return options.ofRain == 0 ? options.fancyGraphics : options.ofRain == 2;
   }

   public static void updateTexturePackClouds() {
      texturePackClouds = readCloudMode(Minecraft.getMinecraft().getResourceManager());
   }

   static int readCloudMode(IResourceManager resources) {
      if (resources == null) return 0;
      ResourceLocation legacy = new ResourceLocation("mcpatcher/color.properties");
      ResourceLocation modern = new ResourceLocation("optifine/color.properties");
      ResourceLocation path = legacy;
      if (resources instanceof SimpleReloadableResourceManager) {
         // Pack priority precedes the choice of resource directory.
         SimpleReloadableResourceManager manager = (SimpleReloadableResourceManager)resources;
         IResourcePack[] packs = manager.getPackIndex().getPacks();
         for (int i = packs.length - 1; i >= 0; --i) {
            if (packs[i].resourceExists(modern)) {
               path = modern;
               break;
            }
            if (packs[i].resourceExists(legacy)) break;
         }
      }
      try (InputStream in = resources.getResource(path).getInputStream()) {
         Properties properties = new Properties();
         properties.load(in);
         String mode = properties.getProperty("clouds", "").trim();
         if ("fast".equalsIgnoreCase(mode)) return 1;
         if ("fancy".equalsIgnoreCase(mode)) return 2;
         if ("off".equalsIgnoreCase(mode)) return 3;
      } catch (FileNotFoundException missing) {
         return 0;
      } catch (IOException | IllegalArgumentException e) {
         RenderLog.warn("Cannot read " + path + ": " + e.getMessage());
      }
      return 0;
   }

   public static boolean isDroppedItemsFancy() {
      return options.ofDroppedItems == 0 ? options.fancyGraphics : options.ofDroppedItems == 2;
   }

   public static boolean isTimeDefault() {
      return options.ofTime == 0;
   }

   public static boolean isConnectedTexturesFancy() {
      return options.ofConnectedTextures == 2;
   }

   public static boolean isDynamicLightsFast() {
      return options.ofDynamicLights == 1;
   }

   public static boolean isDynamicLights() {
      return options.ofDynamicLights != 3;
   }

   public static boolean isQuadsToTriangles() {
      return ShaderPipeline.shaderPackLoaded && !ShaderPipeline.canRenderQuads();
   }
}

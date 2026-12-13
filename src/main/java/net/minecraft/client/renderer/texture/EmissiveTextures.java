package net.minecraft.client.renderer.texture;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.resources.util.PropertiesOrdered;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.util.ResourceLocation;

public class EmissiveTextures {
   private static String suffixEmissive = null;
   private static String suffixEmissivePng = null;
   private static boolean active = false;
   private static boolean render = false;
   private static boolean hasEmissive = false;
   private static boolean renderEmissive = false;
   private static float lightMapX;
   private static float lightMapY;
   private static final ResourceLocation EMPTY_TEXTURE = new ResourceLocation("mcpatcher/ctm/default/empty.png");

   public static boolean isEmissive(ResourceLocation location) {
      return suffixEmissivePng == null ? false : location.getResourcePath().endsWith(suffixEmissivePng);
   }

   public static void endRenderEmissive() {
      renderEmissive = false;
      OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightMapX, lightMapY);
   }

   public static void beginRender() {
      render = true;
      hasEmissive = false;
   }

   public static void endRender() {
      render = false;
      hasEmissive = false;
   }

   public static ITextureObject getEmissiveTexture(ITextureObject textureObject, Map map) {
      if (!render) {
         return textureObject;
      } else if (!(textureObject instanceof SimpleTexture)) {
         return textureObject;
      } else {
         ResourceLocation locationEmissive = ((SimpleTexture)textureObject).locationEmissive;
         if (!renderEmissive) {
            if (locationEmissive != null) {
               hasEmissive = true;
            }

            return textureObject;
         } else {
            if (locationEmissive == null) {
               locationEmissive = EMPTY_TEXTURE;
            }

            Object obj = (ITextureObject)map.get(locationEmissive);
            if (obj == null) {
               obj = new SimpleTexture(locationEmissive, true);
               if (!Minecraft.getMinecraft().getTextureManager().loadTexture(locationEmissive, (ITextureObject)obj)) {
                  return (ITextureObject)map.get(locationEmissive);
               }
            }

            return (ITextureObject)obj;
         }
      }
   }

   public static String getSuffixEmissive() {
      return suffixEmissive;
   }

   public static boolean isActive() {
      return active;
   }

   public static void beginRenderEmissive() {
      lightMapX = OpenGlHelper.lastBrightnessX;
      lightMapY = OpenGlHelper.lastBrightnessY;
      OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, 240.0F, lightMapY);
      renderEmissive = true;
   }

   public static boolean hasEmissive() {
      return hasEmissive;
   }

   public static void update() {
      update(Minecraft.getMinecraft().getResourceManager());
   }

   static void update(IResourceManager manager) {
      render = false;
      renderEmissive = false;
      hasEmissive = false;
      suffixEmissive = VideoSettings.current() != null && VideoSettings.current().ofEmissiveTextures ? readSuffix(manager) : null;
      suffixEmissivePng = suffixEmissive == null ? null : suffixEmissive + ".png";
      active = suffixEmissivePng != null;
   }

   static String readSuffix(IResourceManager manager) {
      ResourceLocation file = new ResourceLocation("optifine/emissive.properties");
      try (InputStream in = manager.getResource(file).getInputStream()) {
         PropertiesOrdered options = new PropertiesOrdered();
         options.load(in);
         String suffix = options.getProperty("suffix.emissive", "").trim();
         return suffix.isEmpty() ? null : suffix;
      } catch (FileNotFoundException e) {
         return null;
      } catch (IOException | IllegalArgumentException e) {
         RenderLog.warn("Invalid " + file + ": " + e);
         return null;
      }
   }

   public static void loadTexture(ResourceLocation location, SimpleTexture simpleTexture) {
      loadTexture(location, simpleTexture, Minecraft.getMinecraft().getResourceManager());
   }

   static void loadTexture(ResourceLocation location, SimpleTexture simpleTexture, IResourceManager manager) {
      if (location != null && simpleTexture != null) {
         simpleTexture.isEmissive = false;
         simpleTexture.locationEmissive = null;
         if (suffixEmissivePng != null) {
            String resourcePath = location.getResourcePath();
            if (resourcePath.endsWith(".png")) {
               if (resourcePath.endsWith(suffixEmissivePng)) {
                  simpleTexture.isEmissive = true;
               } else {
                  String str = resourcePath.substring(0, resourcePath.length() - ".png".length()) + suffixEmissivePng;
                  ResourceLocation location2 = new ResourceLocation(location.getResourceDomain(), str);
                  if (PackIndex.contains(manager, location2)) {
                     simpleTexture.locationEmissive = location2;
                  }
               }
            }
         }
      }
   }
}

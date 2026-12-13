package net.minecraft.client.renderer.color;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.texture.Blender;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureUtils;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public final class CustomSky {
   private static final Pattern LAYER = Pattern.compile("(?:mcpatcher|optifine)/sky/world(-?[0-9]+)/sky([0-9]+)[.]properties");
   private static volatile Map<Integer, CustomSkyLayer[]> layers = Collections.emptyMap();

   public static void update() {
      if (!VideoSettings.current().ofCustomSky) {
         reset();
         return;
      }
      Map<Integer, CustomSkyLayer[]> next = readLayers(PackIndex.current(), Minecraft.getMinecraft().getResourceManager());
      for (Map.Entry<Integer, CustomSkyLayer[]> entry : next.entrySet()) {
         List<CustomSkyLayer> loaded = new ArrayList<>();
         for (CustomSkyLayer layer : entry.getValue()) {
            ITextureObject texture = TextureUtils.getTexture(new ResourceLocation(layer.source));
            if (texture != null) {
               layer.textureId = texture.getGlTextureId();
               loaded.add(layer);
            }
         }
         entry.setValue(loaded.toArray(new CustomSkyLayer[loaded.size()]));
      }
      layers = next;
   }

   static Map<Integer, CustomSkyLayer[]> readLayers(PackIndex index, IResourceManager manager) {
      Map<Integer, Map<Integer, String>> worlds = new HashMap<>();
      for (String prefix : new String[]{"mcpatcher/sky/world", "optifine/sky/world"}) {
         for (String file : index.find(prefix, ".properties")) {
            Matcher key = LAYER.matcher(file);
            if (!key.matches()) {
               continue;
            }
            try {
               int dimension = Integer.parseInt(key.group(1));
               int number = Integer.parseInt(key.group(2));
               if (number > 0) {
                  worlds.computeIfAbsent(dimension, ignored -> new TreeMap<>()).putIfAbsent(number, file);
               }
            } catch (NumberFormatException e) {
               RenderLog.warn("Invalid sky path " + file);
            }
         }
      }
      Map<Integer, CustomSkyLayer[]> result = new HashMap<>();
      for (Map.Entry<Integer, Map<Integer, String>> world : worlds.entrySet()) {
         List<CustomSkyLayer> list = new ArrayList<>();
         for (String path : world.getValue().values()) {
            try (InputStream input = manager.getResource(new ResourceLocation(path)).getInputStream()) {
               Properties options = new Properties();
               options.load(input);
               String image = path.substring(0, path.length() - ".properties".length()) + ".png";
               CustomSkyLayer layer = new CustomSkyLayer(options, image);
               if (layer.isValid(path)) {
                  list.add(layer);
               }
            } catch (IOException | RuntimeException e) {
               RenderLog.warn("Invalid sky layer " + path + ": " + e);
            }
         }
         result.put(world.getKey(), list.toArray(new CustomSkyLayer[list.size()]));
      }
      return result;
   }

   public static void reset() {
      layers = Collections.emptyMap();
   }

   public static void resetWorld() {
      for (CustomSkyLayer[] group : layers.values()) {
         for (CustomSkyLayer layer : group) {
            layer.resetWorld();
         }
      }
   }

   public static void renderSky(World world, TextureManager textureManager, float partialTick) {
      CustomSkyLayer[] group = layers.get(world.provider.getDimensionId());
      if (group == null || group.length == 0) {
         return;
      }
      int time = (int)Math.floorMod(world.getWorldTime(), 24000L);
      float angle = world.getCelestialAngle(partialTick);
      float rain = world.getRainStrength(partialTick);
      float thunder = world.getThunderStrength(partialTick);
      if (rain > 0.0F) {
         thunder /= rain;
      }
      try {
         for (CustomSkyLayer layer : group) {
            if (layer.isActive(world, time)) {
               layer.render(world, time, angle, rain, thunder);
            }
         }
      } finally {
         Blender.clearBlend(1.0F - rain);
      }
   }

   public static boolean hasSkyLayers(World world) {
      CustomSkyLayer[] group = layers.get(world.provider.getDimensionId());
      return group != null && group.length != 0;
   }
}

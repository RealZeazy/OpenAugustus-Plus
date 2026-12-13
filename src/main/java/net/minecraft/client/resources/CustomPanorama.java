package net.minecraft.client.resources;

import net.minecraft.client.renderer.RenderLog;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import java.util.Random;
import net.minecraft.util.ResourceLocation;
import net.minecraft.client.resources.PackIndex;
import net.optifine.util.PropertiesOrdered;

public class CustomPanorama {
   private static CustomPanoramaProperties customPanoramaProperties = null;
   private static final Random random = new Random();

   static String[] getPanoramaFolders(PackIndex index) {
      String prefix = "optifine/gui/background";
      String suffix = "/panorama_0.png";
      java.util.TreeMap<Integer, String> folders = new java.util.TreeMap<>();
      folders.put(-1, "textures/gui/title/background");
      for (String path : index.find(prefix, suffix)) {
         int end = path.length() - suffix.length();
         int id = PackValues.parseInt(path.substring(prefix.length(), end), -1);
         if (id >= 0) {
            folders.put(id, path.substring(0, end));
         }
      }
      return folders.values().toArray(new String[folders.size()]);
   }

   private static int[] getWeights(Properties[] propertiesArr) {
      int[] ints = new int[propertiesArr.length];

      for (int i = 0; i < ints.length; i++) {
         Properties properties = propertiesArr[i];
         if (properties == null) {
            properties = propertiesArr[0];
         }

         if (properties == null) {
            ints[i] = 1;
         } else {
            ints[i] = PackValues.parseInt(properties.getProperty("weight", (String)null), 1);
         }
      }

      return ints;
   }

   public static CustomPanoramaProperties getCustomPanoramaProperties() {
      return customPanoramaProperties;
   }

   public static void update() {
      customPanoramaProperties = null;
      String[] panoramaFolders = getPanoramaFolders(PackIndex.current());
      if (panoramaFolders.length > 1) {
         Properties[] panoramaProperties = getPanoramaProperties(panoramaFolders);
         int randomIndex = getRandomIndex(getWeights(panoramaProperties));
         String str = panoramaFolders[randomIndex];
         Object obj = panoramaProperties[randomIndex];
         if (obj == null) {
            obj = panoramaProperties[0];
         }

         if (obj == null) {
            obj = new PropertiesOrdered();
         }

         customPanoramaProperties = new CustomPanoramaProperties(str, (Properties)obj);
      }
   }

   private static int getRandomIndex(int[] ints) {
      long sum = 0;
      for (int weight : ints) {
         sum += Math.max(0, weight);
      }
      if (sum == 0) {
         return 0;
      }
      long pick = sum <= Integer.MAX_VALUE ? random.nextInt((int)sum) : (long)(random.nextDouble() * sum);
      for (int i = 0; i < ints.length; i++) {
         pick -= Math.max(0, ints[i]);
         if (pick < 0) {
            return i;
         }
      }
      return 0;
   }

   private static Properties[] getPanoramaProperties(String[] strings) {
      Properties[] propertiesArr = new Properties[strings.length];

      for (int i = 0; i < strings.length; i++) {
         String str = strings[i];
         if (i == 0) {
            str = "optifine/gui";
         } else {
            RenderLog.debug("CustomPanorama: " + str);
         }

         ResourceLocation location = new ResourceLocation(str + "/background.properties");

         try (InputStream resourceStream = RenderResources.getResourceStream(location)) {
            if (resourceStream != null) {
               PropertiesOrdered propertiesOrdered = new PropertiesOrdered();
               propertiesOrdered.load(resourceStream);
               RenderLog.debug("CustomPanorama: " + location.getResourcePath());
               propertiesArr[i] = propertiesOrdered;
            }
         } catch (IOException e) {
         }
      }

      return propertiesArr;
   }
}

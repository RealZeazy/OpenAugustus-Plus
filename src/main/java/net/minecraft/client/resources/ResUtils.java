package net.minecraft.client.resources;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.util.PropertiesOrdered;
import net.minecraft.util.ResourceLocation;

public class ResUtils {

   public static Properties readProperties(String str, String str2) {
      ResourceLocation location = new ResourceLocation(str);

      try (InputStream resourceStream = RenderResources.getResourceStream(location)) {
         if (resourceStream == null) {
            return null;
         } else {
            PropertiesOrdered propertiesOrdered = new PropertiesOrdered();
            propertiesOrdered.load(resourceStream);
            RenderLog.debug("" + str2 + ": Loading " + str);
            return propertiesOrdered;
         }
      } catch (FileNotFoundException e) {
         return null;
      } catch (IOException | IllegalArgumentException e2) {
         RenderLog.warn("" + str2 + ": Error reading " + str);
         return null;
      }
   }

   public static String[] collectFiles(IResourcePack resourcePack, String str, String str2, String[] strings) {
      return collectFiles2(resourcePack, new String[]{str}, new String[]{str2}, strings);
   }

   public static Properties readProperties2(InputStream in, String str) {
      if (in == null) {
         return null;
      } else {
         try (InputStream input = in) {
            PropertiesOrdered propertiesOrdered = new PropertiesOrdered();
            propertiesOrdered.load(input);
            return propertiesOrdered;
         } catch (FileNotFoundException e) {
            return null;
         } catch (IOException | IllegalArgumentException e2) {
            return null;
         }
      }
   }

   public static String[] collectFiles(IResourcePack resourcePack, String[] strings, String[] strings2) {
      return collectFiles2(resourcePack, strings, strings2, (String[])null);
   }

   public static String[] collectFiles2(IResourcePack pack, String[] prefixes, String[] suffixes, String[] defaults) {
      return PackIndex.current().find(pack, prefixes, suffixes, defaults);
   }

   public static String[] collectFiles(String[] prefixes, String[] suffixes) {
      return PackIndex.current().find(prefixes, suffixes);
   }

   public static String[] collectFiles2(String prefix, String suffix) {
      return PackIndex.current().find(prefix, suffix);
   }
}

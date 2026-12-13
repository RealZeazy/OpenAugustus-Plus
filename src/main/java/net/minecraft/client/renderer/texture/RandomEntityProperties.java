package net.minecraft.client.renderer.texture;

import java.util.ArrayList;
import java.util.Properties;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.resources.rules.ConnectedParser;
import net.minecraft.util.ResourceLocation;

public class RandomEntityProperties {
   public String name = null;
   public String basePath = null;
   public ResourceLocation[] resourceLocations = null;
   public RandomEntityRule[] rules = null;

   public RandomEntityProperties(String str, ResourceLocation[] locations) {
      ConnectedParser connectedParser = new ConnectedParser("RandomEntities");
      this.name = connectedParser.parseName(str);
      this.basePath = connectedParser.parseBasePath(str);
      this.resourceLocations = locations;
   }

   public boolean isDefault() {
      return this.rules != null ? false : this.resourceLocations == null;
   }

   public RandomEntityProperties(Properties properties, String str, ResourceLocation location) {
      this(properties, str, location, Minecraft.getMinecraft().getResourceManager());
   }

   RandomEntityProperties(Properties properties, String str, ResourceLocation location, IResourceManager resources) {
      ConnectedParser connectedParser = new ConnectedParser("RandomEntities");
      this.name = connectedParser.parseName(str);
      this.basePath = connectedParser.parseBasePath(str);
      this.rules = this.parseRules(properties, str, location, connectedParser, resources);
   }

   public boolean isValid(String str) {
      if (this.resourceLocations == null && this.rules == null) {
         RenderLog.warn("No skins specified: " + str);
         return false;
      } else {
         if (this.rules != null) {
            for (int i = 0; i < this.rules.length; i++) {
               if (!this.rules[i].isValid(str)) {
                  return false;
               }
            }
         }

         if (this.resourceLocations != null) {
            for (int j = 0; j < this.resourceLocations.length; j++) {
               ResourceLocation location = this.resourceLocations[j];
               if (!PackIndex.contains(Minecraft.getMinecraft().getResourceManager(), location)) {
                  RenderLog.warn("Texture not found: " + location.getResourcePath());
                  return false;
               }
            }
         }

         return true;
      }
   }

   public ResourceLocation getTextureLocation(ResourceLocation location, IRandomEntity randomEntity) {
      if (this.rules != null) {
         for (int i = 0; i < this.rules.length; i++) {
            RandomEntityRule randomEntityRule = this.rules[i];
            if (randomEntityRule.matches(randomEntity)) {
               return randomEntityRule.getTextureLocation(location, randomEntity.getId());
            }
         }
      }

      if (this.resourceLocations != null) {
         int n = Math.floorMod(randomEntity.getId(), this.resourceLocations.length);
         return this.resourceLocations[n];
      } else {
         return location;
      }
   }

   private RandomEntityRule[] parseRules(Properties options, String path, ResourceLocation base, ConnectedParser parser, IResourceManager resources) {
      java.util.TreeSet<Integer> ids = new java.util.TreeSet<>();
      for (String key : options.stringPropertyNames()) {
         if (key.startsWith("textures.") || key.startsWith("skins.")) {
            int id = PackValues.parseInt(key.substring(key.indexOf('.') + 1), -1);
            if (id > 0) {
               ids.add(id);
            }
         }
      }
      ArrayList<RandomEntityRule> valid = new ArrayList<>();
      for (int id : ids) {
         String value = options.getProperty("textures." + id, options.getProperty("skins." + id));
         if (value != null) {
            RandomEntityRule rule = new RandomEntityRule(options, path, base, id, value, parser);
            if (rule.isValid(path, resources)) {
               valid.add(rule);
            }
         }
      }
      return valid.isEmpty() ? null : valid.toArray(new RandomEntityRule[valid.size()]);
   }
}

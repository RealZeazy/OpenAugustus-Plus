package net.minecraft.client.renderer.texture;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.color.CustomColors;
import net.minecraft.client.renderer.color.CustomSky;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.resources.util.IntegratedServerUtils;
import net.minecraft.client.resources.util.PropertiesOrdered;
import net.minecraft.client.resources.util.StrUtils;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.entity.DataWatcher;
import net.minecraft.entity.Entity;
import net.minecraft.entity.passive.EntityHorse;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ResourceLocation;
import net.minecraft.world.World;

public class RandomEntities {
   private static volatile Map<String, RandomEntityProperties> mapProperties = java.util.Collections.emptyMap();
   private static RenderGlobal renderGlobal;
   private static RandomEntity randomEntity = new RandomEntity();
   private static TileEntityRendererDispatcher tileEntityRendererDispatcher;
   private static RandomTileEntity randomTileEntity = new RandomTileEntity();
   private static boolean working = false;
   public static final String SUFFIX_PNG = ".png";
   public static final String SUFFIX_PROPERTIES = ".properties";
   public static final String PREFIX_TEXTURES_ENTITY = "textures/entity/";
   public static final String PREFIX_TEXTURES_PAINTING = "textures/painting/";
   public static final String PREFIX_TEXTURES = "textures/";
   public static final String PREFIX_OPTIFINE_RANDOM = "optifine/random/";
   public static final String PREFIX_MCPATCHER_MOB = "mcpatcher/mob/";
   private static final String[] DEPENDANT_SUFFIXES = new String[]{
      "_armor", "_eyes", "_exploding", "_shooting", "_fur", "_eyes", "_invulnerable", "_angry", "_tame", "_collar"
   };
   private static final String PREFIX_DYNAMIC_TEXTURE_HORSE = "horse/";
   private static final String[] HORSE_TEXTURES = EntityHorse.horseArmorTextures;
   private static final String[] HORSE_TEXTURES_ABBR = EntityHorse.HORSE_ARMOR_TEXTURES_ABBR;

   public static Map<String, RandomEntityProperties> load(PackIndex index, IResourceManager resources) {
      String[] roots = {PREFIX_OPTIFINE_RANDOM, PREFIX_MCPATCHER_MOB};
      String[] suffixes = {SUFFIX_PNG, SUFFIX_PROPERTIES};
      Map<String, RandomEntityProperties> rules = new HashMap<>();
      Set<String> paths = new HashSet<>();
      Map<String, TreeMap<Integer, ResourceLocation>> variants = new HashMap<>();
      for (String file : index.find(roots, suffixes)) {
         String stem = StrUtils.removeSuffix(file, suffixes);
         String base = StrUtils.trimTrailing(stem, "0123456789");
         String path = getPathBase(base + SUFFIX_PNG);
         if (path == null) {
            continue;
         }
         paths.add(path);
         if (file.endsWith(SUFFIX_PNG) && stem.length() > base.length()) {
            int id = PackValues.parseInt(stem.substring(base.length()), -1);
            if (id > 1) {
               variants.computeIfAbsent(base + SUFFIX_PNG, ignored -> new TreeMap<>()).put(id, new ResourceLocation(file));
            }
         }
      }
      for (String path : paths) {
         ResourceLocation base = new ResourceLocation(path);
         if (!PackIndex.contains(resources, base)) {
            continue;
         }
         for (int format = 0; format <= 1; format++) {
            ResourceLocation random = getLocationRandom(base, format == 1);
            if (random == null) {
               continue;
            }
            ResourceLocation config = getLocationProperties(resources, random);
            RandomEntityProperties properties = config == null ? null : parseProperties(resources, config, base);
            if (properties == null) {
               Map<Integer, ResourceLocation> options = variants.get(random.getResourcePath());
               if (options != null) {
                  ArrayList<ResourceLocation> list = new ArrayList<>(options.size() + 1);
                  list.add(base);
                  list.addAll(options.values());
                  properties = new RandomEntityProperties(path, list.toArray(new ResourceLocation[list.size()]));
               }
            }
            if (properties != null) {
               rules.put(path, properties);
               break;
            }
         }
      }
      return rules;
   }

   private static String getHorseTexturePath(String str, int n) {
      if (HORSE_TEXTURES != null && HORSE_TEXTURES_ABBR != null) {
         for (int i = 0; i < HORSE_TEXTURES_ABBR.length; i++) {
            if (str.startsWith(HORSE_TEXTURES_ABBR[i], n)) {
               return HORSE_TEXTURES[i];
            }
         }

         return str;
      } else {
         return str;
      }
   }

   public static ResourceLocation getLocationRandom(ResourceLocation location, boolean flag) {
      String resourceDomain = location.getResourceDomain();
      String resourcePath = location.getResourcePath();
      String str = "textures/";
      String str2 = "optifine/random/";
      if (flag) {
         str = "textures/entity/";
         str2 = "mcpatcher/mob/";
      }

      if (!resourcePath.startsWith(str)) {
         return null;
      } else {
         String str3 = StrUtils.replacePrefix(resourcePath, str, str2);
         return new ResourceLocation(resourceDomain, str3);
      }
   }

   private static String getParentTexturePath(String str) {
      for (int i = 0; i < DEPENDANT_SUFFIXES.length; i++) {
         String str2 = DEPENDANT_SUFFIXES[i];
         if (str.endsWith(str2)) {
            return StrUtils.removeSuffix2(str, str2);
         }
      }

      return null;
   }

   public static ResourceLocation getTextureLocation(ResourceLocation location) {
      Map<String, RandomEntityProperties> rules = mapProperties;
      if (rules.isEmpty() || working) {
         return location;
      }
      String path = location.getResourcePath();
      if (path.startsWith(PREFIX_DYNAMIC_TEXTURE_HORSE)) {
         path = getHorseTexturePath(path, PREFIX_DYNAMIC_TEXTURE_HORSE.length());
      } else if (!"minecraft".equals(location.getResourceDomain())
         || !path.startsWith(PREFIX_TEXTURES_ENTITY) && !path.startsWith(PREFIX_TEXTURES_PAINTING)) {
         return location;
      }
      RandomEntityProperties properties = rules.get(path);
      if (properties == null) {
         return location;
      }
      working = true;
      try {
         IRandomEntity rendered = getRandomEntityRendered();
         return rendered == null ? location : properties.getTextureLocation(location, rendered);
      } finally {
         randomEntity.setEntity(null);
         randomTileEntity.setTileEntity(null);
         working = false;
      }
   }

   public static void warn(String str) {
      RenderLog.warn("RandomEntities: " + str);
   }

   public static void worldChanged(World world, World world2) {
      if (world != world2) {
         CustomSky.resetWorld();
         CustomColors.resetWorld();
      }
      if (world2 != null) {
         List loadedEntityList = world2.getLoadedEntityList();

         for (int i = 0; i < loadedEntityList.size(); i++) {
            entityLoaded((Entity)loadedEntityList.get(i), world2);
         }
      }

      randomEntity.setEntity((Entity)null);
      randomTileEntity.setTileEntity((TileEntity)null);
   }

   public static void entityLoaded(Entity entity, World world) {
      if (world != null) {
         DataWatcher dataWatcher = entity.getDataWatcher();
         dataWatcher.spawnPosition = entity.getPosition();
         dataWatcher.spawnBiome = world.getBiomeGenForCoords(dataWatcher.spawnPosition);
         UUID uniqueID = entity.getUniqueID();
         if (entity instanceof EntityVillager) {
            checkEntityVillager(uniqueID, (EntityVillager)entity);
         }
      }
   }

   private static String getPathBase(String str) {
      return str.startsWith("optifine/random/")
         ? StrUtils.replacePrefix(str, "optifine/random/", "textures/")
         : (str.startsWith("mcpatcher/mob/") ? StrUtils.replacePrefix(str, "mcpatcher/mob/", "textures/entity/") : null);
   }

   public static void entityUnloaded(Entity entity, World world) {
      if (randomEntity.getEntity() == entity) {
         randomEntity.setEntity(null);
      }
   }

   public static void update() {
      renderGlobal = Minecraft.getMinecraft().renderGlobal;
      tileEntityRendererDispatcher = TileEntityRendererDispatcher.instance;
      randomEntity.setEntity(null);
      randomTileEntity.setTileEntity(null);
      mapProperties = VideoSettings.current().ofRandomEntities ? load(PackIndex.current(), Minecraft.getMinecraft().getResourceManager()) : java.util.Collections.emptyMap();
   }

   private static ResourceLocation getLocationProperties(IResourceManager resources, ResourceLocation random) {
      String path = StrUtils.removeSuffix2(random.getResourcePath(), SUFFIX_PNG);
      ResourceLocation config = new ResourceLocation(random.getResourceDomain(), path + SUFFIX_PROPERTIES);
      if (PackIndex.contains(resources, config)) {
         return config;
      }
      String parent = getParentTexturePath(path);
      if (parent == null) {
         return null;
      }
      ResourceLocation shared = new ResourceLocation(random.getResourceDomain(), parent + SUFFIX_PROPERTIES);
      return PackIndex.contains(resources, shared) ? shared : null;
   }

   private static void checkEntityVillager(UUID uuid, EntityVillager entityVillager) {
      Entity entity = IntegratedServerUtils.getEntity(uuid);
      if (entity instanceof EntityVillager) {
         EntityVillager entityVillager2 = (EntityVillager)entity;
         entityVillager.setProfession(entityVillager2.getProfession());
         entityVillager.careerId = entityVillager2.careerId;
         entityVillager.careerLevel = entityVillager2.careerLevel;
      }
   }

   public static void dbg(String str) {
      RenderLog.debug("RandomEntities: " + str);
   }

   private static IRandomEntity getRandomEntityRendered() {
      if (renderGlobal != null && renderGlobal.renderedEntity != null) {
         randomEntity.setEntity(renderGlobal.renderedEntity);
         return randomEntity;
      } else {
         if (tileEntityRendererDispatcher.tileEntityRendered != null) {
            TileEntity tileEntityRendered = tileEntityRendererDispatcher.tileEntityRendered;
            if (tileEntityRendered.getWorldObj() != null) {
               randomTileEntity.setTileEntity(tileEntityRendered);
               return randomTileEntity;
            }
         }

         return null;
      }
   }

   private static RandomEntityProperties parseProperties(IResourceManager resources, ResourceLocation path, ResourceLocation base) {
      try (InputStream input = resources.getResource(path).getInputStream()) {
         PropertiesOrdered options = new PropertiesOrdered();
         options.load(input);
         RandomEntityProperties rule = new RandomEntityProperties(options, path.getResourcePath(), base, resources);
         return rule.isDefault() ? null : rule;
      } catch (IOException | RuntimeException e) {
         warn("Invalid random entity rule " + path + ": " + e);
         return null;
      }
   }

   public static ResourceLocation getLocationIndexed(ResourceLocation location, int n) {
      if (location == null) {
         return null;
      } else {
         String resourcePath = location.getResourcePath();
         int n2 = resourcePath.lastIndexOf(46);
         if (n2 < 0) {
            return null;
         } else {
            String str = resourcePath.substring(0, n2);
            String str2 = resourcePath.substring(n2);
            String str3 = str + n + str2;
            return new ResourceLocation(location.getResourceDomain(), str3);
         }
      }
   }
}

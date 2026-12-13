package net.minecraft.client.resources.model;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.block.model.ItemModelGenerator;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.client.renderer.shader.ShaderPasses;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.texture.Blender;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.rules.NbtTagValue;
import net.minecraft.client.resources.util.PropertiesOrdered;
import net.minecraft.client.resources.util.StrUtils;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.potion.Potion;
import net.minecraft.util.ResourceLocation;

public final class CustomItems {
   private static final String[] ROOTS = {"mcpatcher/cit/", "optifine/cit/"};
   private static final String[] TYPES = {".properties", ".png"};
   private static final Comparator<CustomItemProperties> ORDER = new EntryComparator();
   private static final CustomItems EMPTY = new CustomItems(Collections.emptyList(), true);
   private static volatile CustomItems current = EMPTY;
   private static Map<String, int[]> mapPotionIds;
   private final CustomItemProperties[][] items;
   private final CustomItemProperties[][] enchantments;
   private final CustomItemProperties[] rules;
   private final boolean useGlint;

   CustomItems(List<CustomItemProperties> parsed, boolean useGlint) {
      this.useGlint = useGlint;
      rules = parsed.toArray(new CustomItemProperties[parsed.size()]);
      Arrays.sort(rules, ORDER);
      List<List<CustomItemProperties>> byItem = new ArrayList<>();
      List<List<CustomItemProperties>> byEffect = new ArrayList<>();
      for (CustomItemProperties rule : rules) {
         if (rule.type == CustomItemProperties.TYPE_ENCHANTMENT) {
            if (rule.enchantmentIds != null) {
               for (int id = 0; id < 256; id++) {
                  if (rule.enchantmentIds.isInRange(id)) {
                     add(byEffect, id, rule);
                  }
               }
            }
         } else if (rule.items != null) {
            for (int id : rule.items) {
               if (id > 0 && id <= 65535) {
                  add(byItem, id, rule);
               }
            }
         }
      }
      items = freeze(byItem);
      enchantments = freeze(byEffect);
   }

   private static void add(List<List<CustomItemProperties>> table, int id, CustomItemProperties rule) {
      while (table.size() <= id) {
         table.add(null);
      }
      if (table.get(id) == null) {
         table.set(id, new ArrayList<>());
      }
      table.get(id).add(rule);
   }

   private static CustomItemProperties[][] freeze(List<List<CustomItemProperties>> table) {
      CustomItemProperties[][] result = new CustomItemProperties[table.size()][];
      for (int id = 0; id < table.size(); id++) {
         List<CustomItemProperties> group = table.get(id);
         if (group != null) {
            result[id] = group.toArray(new CustomItemProperties[group.size()]);
         }
      }
      return result;
   }

   public static final class EntryComparator implements Comparator<CustomItemProperties> {
      @Override
      public int compare(CustomItemProperties a, CustomItemProperties b) {
         int c = Integer.compare(a.layer, b.layer);
         if (c == 0) {
            c = Integer.compare(b.weight, a.weight);
         }
         if (c == 0) {
            c = a.basePath.compareTo(b.basePath);
         }
         return c != 0 ? c : a.name.compareTo(b.name);
      }
   }

   public static void update() {
      update(Minecraft.getMinecraft().getResourceManager());
   }

   static void update(IResourceManager resources) {
      current = VideoSettings.current().ofCustomItems ? load(resources) : EMPTY;
   }

   static CustomItems load(IResourceManager manager) {
      PackIndex index = manager instanceof SimpleReloadableResourceManager
         ? ((SimpleReloadableResourceManager)manager).getPackIndex() : PackIndex.current();
      List<CustomItemProperties> parsed = new ArrayList<>();
      Set<String> claimed = new HashSet<>();
      IResourcePack[] stack = index.getPacks();
      for (int i = stack.length - 1; i >= 0; i--) {
         IResourcePack pack = stack[i];
         Map<String, String> generated = new HashMap<>();
         Set<String> files = new TreeSet<>();
         for (String path : index.find(pack, ROOTS, TYPES, null)) {
            if (path.endsWith(".properties")) {
               files.add(path);
            } else if (isPotion(path)) {
               generated.put(path.substring(0, path.length() - 4) + ".properties", path);
            }
         }
         generated.keySet().removeAll(files);
         files.addAll(generated.keySet());
         for (String path : files) {
            if (!claimed.add(path)) {
               continue;
            }
            try {
               Properties properties;
               String image = generated.get(path);
               if (image != null) {
                  int slash = image.lastIndexOf('/');
                  String kind = image.substring(image.lastIndexOf('/', slash - 1) + 1, slash);
                  String name = image.substring(slash + 1, image.length() - 4);
                  properties = makePotionProperties(name, kind, Item.getIdFromItem(Items.potionitem), image);
                  if (properties == null) {
                     continue;
                  }
               } else {
                  properties = new PropertiesOrdered();
                  try (InputStream in = pack.getInputStream(new ResourceLocation(path))) {
                     properties.load(in);
                  }
               }
               CustomItemProperties rule = new CustomItemProperties(properties, path);
               if (rule.isValid(path)) {
                  parsed.add(rule);
               }
            } catch (IOException | RuntimeException e) {
               RenderLog.warn("Invalid CIT rule " + pack.getPackName() + ":" + path + ": " + e);
            }
         }
      }
      return new CustomItems(parsed, readGlint(manager));
   }

   private static boolean readGlint(IResourceManager manager) {
      for (String root : ROOTS) {
         ResourceLocation location = new ResourceLocation(root.substring(0, root.length() - 1) + ".properties");
         try (InputStream input = manager.getResource(location).getInputStream()) {
            Properties properties = new Properties();
            properties.load(input);
            return PackValues.parseOptionalBoolean(properties.getProperty("useGlint"), true);
         } catch (FileNotFoundException absent) {
            continue;
         } catch (IOException | IllegalArgumentException e) {
            RenderLog.warn("Invalid " + location + ": " + e);
         }
      }
      return true;
   }

   private static boolean isPotion(String path) {
      String relative = path.substring(path.indexOf("/cit/") + 5);
      if (!relative.startsWith("potion/") && !relative.startsWith("Potion/")) {
         return false;
      }
      String tail = relative.substring(7);
      return tail.startsWith("normal/") || tail.startsWith("splash/") || tail.startsWith("linger/");
   }

   public static boolean isUseGlint() {
      return current.useGlint;
   }

   public static void loadModels(ModelBakery bakery) {
      for (CustomItemProperties rule : current.rules) {
         rule.loadModels(bakery);
      }
   }

   public static void updateIcons(TextureMap atlas) {
      for (CustomItemProperties rule : current.rules) {
         rule.updateIcons(atlas);
      }
   }

   static void bakeTextures(TextureMap atlas) {
      ItemModelGenerator generator = new ItemModelGenerator();
      for (CustomItemProperties rule : current.rules) {
         if (rule.type == CustomItemProperties.TYPE_ITEM) {
            rule.updateModelTexture(atlas, generator);
         }
      }
   }

   public static void updateModels() {
      bindModels(Minecraft.getMinecraft().getRenderItem().modelManager);
   }

   static void bindModels(ModelManager models) {
      for (CustomItemProperties rule : current.rules) {
         if (rule.type == CustomItemProperties.TYPE_ITEM) {
            rule.updateModelsFull(models);
         }
      }
   }

   public static IBakedModel getCustomItemModel(ItemStack stack, IBakedModel model, ResourceLocation location, boolean full) {
      if (!full && model.isGui3d()) {
         return model;
      }
      CustomItemProperties rule = current.select(stack, CustomItemProperties.TYPE_ITEM);
      IBakedModel replacement = rule != null ? rule.getBakedModel(location, full) : null;
      return replacement != null ? replacement : model;
   }

   public static boolean bindCustomArmorTexture(ItemStack stack, int layer, String suffix) {
      ResourceLocation location = getCustomArmorLocation(stack, layer, suffix);
      if (location == null) {
         return false;
      }
      Minecraft.getMinecraft().getTextureManager().bindTexture(location);
      return true;
   }

   CustomItemProperties select(ItemStack stack, int type) {
      if (items.length == 0 || stack == null) {
         return null;
      }
      int id = Item.getIdFromItem(stack.getItem());
      if (id < 0 || id >= items.length || items[id] == null) {
         return null;
      }
      NBTTagList tags = null;
      for (CustomItemProperties rule : items[id]) {
         if (rule.type == type) {
            if (tags == null && (rule.enchantmentIds != null || rule.enchantmentLevels != null)) {
               tags = enchantments(stack);
            }
            if (matches(rule, stack, tags)) {
               return rule;
            }
         }
      }
      return null;
   }

   private static NBTTagList enchantments(ItemStack stack) {
      return stack.getItem() == Items.enchanted_book ? Items.enchanted_book.getEnchantments(stack) : stack.getEnchantmentTagList();
   }

   private static boolean matches(CustomItemProperties rule, ItemStack stack, NBTTagList tags) {
      if (rule.hand == CustomItemProperties.HAND_OFF || rule.stackSize != null && !rule.stackSize.isInRange(stack.stackSize)) {
         return false;
      }
      if (rule.damage != null) {
         int damage = stack.getItemDamage();
         if (rule.damageMask != 0) {
            damage &= rule.damageMask;
         }
         if (rule.damagePercent) {
            damage = (int)(damage * 100.0 / stack.getItem().getMaxDamage());
         }
         if (!rule.damage.isInRange(damage)) {
            return false;
         }
      }
      boolean id = rule.enchantmentIds == null;
      boolean level = rule.enchantmentLevels == null;
      if (!id || !level) {
         if (tags == null) {
            return false;
         }
         for (int i = 0; i < tags.tagCount() && (!id || !level); i++) {
            NBTTagCompound tag = tags.getCompoundTagAt(i);
            id = id || rule.enchantmentIds.isInRange(tag.getShort("id"));
            level = level || rule.enchantmentLevels.isInRange(tag.getShort("lvl"));
         }
         if (!id || !level) {
            return false;
         }
      }
      if (rule.nbtTagValues != null) {
         for (NbtTagValue condition : rule.nbtTagValues) {
            if (!condition.matches(stack.getTagCompound())) {
               return false;
            }
         }
      }
      return true;
   }

   private CustomItemProperties effect(int id, ItemStack stack, NBTTagList tags) {
      if (id >= 0 && id < enchantments.length && enchantments[id] != null) {
         for (CustomItemProperties rule : enchantments[id]) {
            if (rule.textureLocation != null && matches(rule, stack, tags)) {
               return rule;
            }
         }
      }
      return null;
   }

   private static boolean repeated(NBTTagList tags, int index, int id) {
      for (int i = 0; i < index; i++) {
         if (tags.getCompoundTagAt(i).getShort("id") == id) {
            return true;
         }
      }
      return false;
   }

   private static ResourceLocation getCustomArmorLocation(ItemStack stack, int n, String str) {
      CustomItemProperties customItemProperties = current.select(stack, CustomItemProperties.TYPE_ARMOR);
      if (customItemProperties == null) {
         return null;
      } else if (customItemProperties.mapTextureLocations == null) {
         return customItemProperties.textureLocation;
      } else {
         Item item = stack.getItem();
         if (!(item instanceof ItemArmor)) {
            return null;
         } else {
            String name = ((ItemArmor)item).getArmorMaterial().getName();
            StringBuffer sb = new StringBuffer();
            sb.append("texture.");
            sb.append(name);
            sb.append("_layer_");
            sb.append(n);
            if (str != null) {
               sb.append("_");
               sb.append(str);
            }

            String str2 = sb.toString();
            ResourceLocation location = (ResourceLocation)customItemProperties.mapTextureLocations.get(str2);
            return location == null ? customItemProperties.textureLocation : location;
         }
      }
   }

   public static boolean renderCustomEffect(RenderItem renderItem, ItemStack stack, IBakedModel bakedModel) {
      CustomItems active = current;
      if (stack == null || active.enchantments.length == 0) {
         return false;
      }
      NBTTagList tags = enchantments(stack);
      if (tags == null || tags.tagCount() == 0) {
         return false;
      }
      boolean flag = false;
      TextureManager textureManager = Minecraft.getMinecraft().getTextureManager();
      try {
         for (int i = 0; i < tags.tagCount(); i++) {
            int id = tags.getCompoundTagAt(i).getShort("id");
            CustomItemProperties rule = active.effect(id, stack, tags);
            if (rule == null || repeated(tags, i, id)) {
               continue;
            }
            textureManager.bindTexture(rule.textureLocation);
            float textureWidth = rule.getTextureWidth(textureManager);
            if (!flag) {
               flag = true;
               GlStateManager.depthMask(false);
               GlStateManager.depthFunc(514);
               GlStateManager.disableLighting();
               GlStateManager.matrixMode(5890);
            }

            Blender.setupBlend(rule.blend, 1.0F);
            GlStateManager.pushMatrix();
            try {
               GlStateManager.scale(textureWidth / 2.0F, textureWidth / 2.0F, textureWidth / 2.0F);
               GlStateManager.translate(rule.speed * (float)(Minecraft.getSystemTime() % 3000L) / 3000.0F / 8.0F, 0.0F, 0.0F);
               GlStateManager.rotate(rule.rotation, 0.0F, 0.0F, 1.0F);
               renderItem.renderModel(bakedModel, -1);
            } finally {
               GlStateManager.popMatrix();
            }
         }
         return flag;
      } finally {
         if (flag) {
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(770, 771);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.matrixMode(5888);
            GlStateManager.enableLighting();
            GlStateManager.depthFunc(515);
            GlStateManager.depthMask(true);
            textureManager.bindTexture(TextureMap.locationBlocksTexture);
         }
      }
   }

   public static boolean renderCustomArmorEffect(
      EntityLivingBase entity, ItemStack stack, ModelBase modelBase, float f, float f2, float f3, float f4, float f5, float f6, float f7
   ) {
      CustomItems active = current;
      if (stack == null || active.enchantments.length == 0 || ShaderPipeline.shaderPackLoaded && ShaderPipeline.isShadowPass) {
         return false;
      }
      NBTTagList tags = enchantments(stack);
      if (tags == null || tags.tagCount() == 0) {
         return false;
      }
      boolean flag = false;
      TextureManager textureManager = Minecraft.getMinecraft().getTextureManager();
      try {
         for (int i = 0; i < tags.tagCount(); i++) {
            int id = tags.getCompoundTagAt(i).getShort("id");
            CustomItemProperties rule = active.effect(id, stack, tags);
            if (rule == null || repeated(tags, i, id)) {
               continue;
            }
            textureManager.bindTexture(rule.textureLocation);
            float textureWidth = rule.getTextureWidth(textureManager);
            if (!flag) {
               flag = true;
               if (ShaderPipeline.shaderPackLoaded) {
                  ShaderPasses.renderEnchantedGlintBegin();
               }

               GlStateManager.enableBlend();
               GlStateManager.depthFunc(514);
               GlStateManager.depthMask(false);
            }

            Blender.setupBlend(rule.blend, 1.0F);
            GlStateManager.disableLighting();
            GlStateManager.matrixMode(5890);
            GlStateManager.loadIdentity();
            GlStateManager.rotate(rule.rotation, 0.0F, 0.0F, 1.0F);
            float f8 = textureWidth / 8.0F;
            GlStateManager.scale(f8, f8 / 2.0F, f8);
            float f9 = rule.speed * (float)(Minecraft.getSystemTime() % 3000L) / 3000.0F / 8.0F;
            GlStateManager.translate(0.0F, f9, 0.0F);
            GlStateManager.matrixMode(5888);
            modelBase.render(entity, f, f2, f4, f5, f6, f7, true);
         }
         return flag;
      } finally {
         if (flag) {
            GlStateManager.enableAlpha();
            GlStateManager.enableBlend();
            GlStateManager.blendFunc(770, 771);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            GlStateManager.matrixMode(5890);
            GlStateManager.loadIdentity();
            GlStateManager.matrixMode(5888);
            GlStateManager.enableLighting();
            GlStateManager.depthMask(true);
            GlStateManager.depthFunc(515);
            GlStateManager.disableBlend();
            if (ShaderPipeline.shaderPackLoaded) {
               ShaderPasses.renderEnchantedGlintEnd();
            }
         }
      }
   }

   public static final int MASK_POTION_SPLASH = 16384;
   public static final int MASK_POTION_NAME = 63;
   public static final int MASK_POTION_EXTENDED = 64;

   private static Properties makePotionProperties(String str, String str2, int n, String str3) {
      if (StrUtils.endsWith(str, new String[]{"_n", "_s"})) {
         return null;
      } else if (str.equals("empty") && str2.equals("normal")) {
         n = Item.getIdFromItem(Items.glass_bottle);
         PropertiesOrdered propertiesOrdered = new PropertiesOrdered();
         propertiesOrdered.put("type", "item");
         propertiesOrdered.put("items", "" + n);
         return propertiesOrdered;
      } else {
         int[] ints = getMapPotionIds().get(str);
         if (ints == null) {
            RenderLog.warn("Potion not found for image: " + str3);
            return null;
         } else {
            StringBuffer sb = new StringBuffer();

            for (int i = 0; i < ints.length; i++) {
               int n2 = ints[i];
               if (str2.equals("splash")) {
                  n2 |= 16384;
               }

               if (i > 0) {
                  sb.append(" ");
               }

               sb.append(n2);
            }

            int n3 = 16447;
            if (str.equals("water") || str.equals("mundane")) {
               n3 |= 64;
            }

            PropertiesOrdered propertiesOrdered2 = new PropertiesOrdered();
            propertiesOrdered2.put("type", "item");
            propertiesOrdered2.put("items", "" + n);
            propertiesOrdered2.put("damage", "" + sb.toString());
            propertiesOrdered2.put("damageMask", "" + n3);
            if (str2.equals("splash")) {
               propertiesOrdered2.put("texture.potion_bottle_splash", str);
            } else {
               propertiesOrdered2.put("texture.potion_bottle_drinkable", str);
            }

            return propertiesOrdered2;
         }
      }
   }

   private static Map<String, int[]> getMapPotionIds() {
      if (mapPotionIds == null) {
         mapPotionIds = new LinkedHashMap<>();
         mapPotionIds.put("water", getPotionIds(0, 0));
         mapPotionIds.put("awkward", getPotionIds(0, 1));
         mapPotionIds.put("thick", getPotionIds(0, 2));
         mapPotionIds.put("potent", getPotionIds(0, 3));
         mapPotionIds.put("regeneration", getPotionIds(1));
         mapPotionIds.put("movespeed", getPotionIds(2));
         mapPotionIds.put("fireresistance", getPotionIds(3));
         mapPotionIds.put("poison", getPotionIds(4));
         mapPotionIds.put("heal", getPotionIds(5));
         mapPotionIds.put("nightvision", getPotionIds(6));
         mapPotionIds.put("clear", getPotionIds(7, 0));
         mapPotionIds.put("bungling", getPotionIds(7, 1));
         mapPotionIds.put("charming", getPotionIds(7, 2));
         mapPotionIds.put("rank", getPotionIds(7, 3));
         mapPotionIds.put("weakness", getPotionIds(8));
         mapPotionIds.put("damageboost", getPotionIds(9));
         mapPotionIds.put("moveslowdown", getPotionIds(10));
         mapPotionIds.put("leaping", getPotionIds(11));
         mapPotionIds.put("harm", getPotionIds(12));
         mapPotionIds.put("waterbreathing", getPotionIds(13));
         mapPotionIds.put("invisibility", getPotionIds(14));
         mapPotionIds.put("thin", getPotionIds(15, 0));
         mapPotionIds.put("debonair", getPotionIds(15, 1));
         mapPotionIds.put("sparkling", getPotionIds(15, 2));
         mapPotionIds.put("stinky", getPotionIds(15, 3));
         mapPotionIds.put("mundane", getPotionIds(0, 4));
         mapPotionIds.put("speed", mapPotionIds.get("movespeed"));
         mapPotionIds.put("fire_resistance", mapPotionIds.get("fireresistance"));
         mapPotionIds.put("instant_health", mapPotionIds.get("heal"));
         mapPotionIds.put("night_vision", mapPotionIds.get("nightvision"));
         mapPotionIds.put("strength", mapPotionIds.get("damageboost"));
         mapPotionIds.put("slowness", mapPotionIds.get("moveslowdown"));
         mapPotionIds.put("instant_damage", mapPotionIds.get("harm"));
         mapPotionIds.put("water_breathing", mapPotionIds.get("waterbreathing"));
      }

      return mapPotionIds;
   }

   private static int[] getPotionIds(int n) {
      return new int[]{n, n + 16, n + 32, n + 48};
   }

   private static int[] getPotionIds(int n, int n2) {
      return new int[]{n + n2 * 16};
   }

}

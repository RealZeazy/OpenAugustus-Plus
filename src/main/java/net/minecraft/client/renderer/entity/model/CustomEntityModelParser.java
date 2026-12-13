package net.minecraft.client.renderer.entity.model;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map.Entry;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.entity.cosmetic.PlayerItemParser;
import net.minecraft.client.renderer.entity.model.anim.ModelUpdater;
import net.minecraft.client.renderer.entity.model.anim.ModelVariableUpdater;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.rules.ConnectedParser;
import net.minecraft.client.resources.util.Json;
import net.minecraft.util.ResourceLocation;

public class CustomEntityModelParser {
   public static final String ENTITY = null;
   public static final String TEXTURE = null;
   public static final String SHADOW_SIZE = null;
   public static final String ITEM_TYPE = null;
   public static final String ITEM_TEXTURE_SIZE = null;
   public static final String ITEM_USE_PLAYER_TEXTURE = null;
   public static final String ITEM_MODELS = null;
   public static final String ITEM_ANIMATIONS = null;
   public static final String MODEL_ID = null;
   public static final String MODEL_BASE_ID = null;
   public static final String MODEL_MODEL = null;
   public static final String MODEL_TYPE = null;
   public static final String MODEL_PART = null;
   public static final String MODEL_ATTACH = null;
   public static final String MODEL_INVERT_AXIS = null;
   public static final String MODEL_MIRROR_TEXTURE = null;
   public static final String MODEL_TRANSLATE = null;
   public static final String MODEL_ROTATE = null;
   public static final String MODEL_SCALE = null;
   public static final String MODEL_BOXES = null;
   public static final String MODEL_SPRITES = null;
   public static final String MODEL_SUBMODEL = null;
   public static final String MODEL_SUBMODELS = null;
   public static final String BOX_TEXTURE_OFFSET = null;
   public static final String BOX_COORDINATES = null;
   public static final String BOX_SIZE_ADD = null;
   public static final String ENTITY_MODEL = null;
   public static final String ENTITY_MODEL_PART = null;

   private static void copyJsonElements(JsonObject json, JsonObject json2) {
      for (Entry entry : json.entrySet()) {
         if (!((String)entry.getKey()).equals("id") && !json2.has((String)entry.getKey())) {
            json2.add((String)entry.getKey(), (JsonElement)entry.getValue());
         }
      }
   }

   public static JsonObject loadJson(ResourceLocation location) throws IOException, JsonParseException {
      return loadJson(Minecraft.getMinecraft().getResourceManager(), location);
   }

   static JsonObject loadJson(IResourceManager resources, ResourceLocation location) throws IOException {
      try (InputStream stream = resources.getResource(location).getInputStream()) {
         if (stream == null) {
            return null;
         }
         JsonElement root = new JsonParser().parse(new InputStreamReader(stream, StandardCharsets.UTF_8));
         if (!root.isJsonObject()) {
            throw new JsonParseException("Expected model object: " + location);
         }
         return root.getAsJsonObject();
      }
   }

   public static CustomEntityRenderer parseEntityRender(JsonObject json, String str) {
      return parseEntityRender(json, str, new Parts(Minecraft.getMinecraft().getResourceManager()));
   }

   static CustomEntityRenderer parseEntityRender(JsonObject json, String str, Parts parts) {
      ConnectedParser connectedParser = new ConnectedParser("CustomEntityModels");
      String str2 = connectedParser.parseName(str);
      String str3 = connectedParser.parseBasePath(str);
      String string = Json.getString(json, "texture");
      int[] ints = Json.parseIntArray(json.get("textureSize"), 2);
      float f = Json.getFloat(json, "shadowSize", -1.0F);
      JsonArray array = (JsonArray)json.get("models");
      checkNull(array, "Missing models");
      HashMap map = new HashMap();
      ArrayList list = new ArrayList();

      for (int i = 0; i < array.size(); i++) {
         JsonObject json2 = (JsonObject)array.get(i);
         processBaseId(json2, map);
         parts.apply(json2, str3);
         processId(json2, map);
         CustomModelRenderer customModelRenderer = parseCustomModelRenderer(json2, ints, str3);
         if (customModelRenderer != null) {
            list.add(customModelRenderer);
         }
      }

      CustomModelRenderer[] customModelRenderers = (CustomModelRenderer[])list.toArray(new CustomModelRenderer[list.size()]);
      ResourceLocation location = null;
      if (string != null) {
         location = parseResourceLocation(str3, string, ".png");
      }

      return new CustomEntityRenderer(str2, str3, location, customModelRenderers, f);
   }

   public static ResourceLocation parseResourceLocation(String str, String str2, String str3) {
      if (!str2.endsWith(str3)) {
         str2 = str2 + str3;
      }

      if (!str2.contains("/")) {
         str2 = str + "/" + str2;
      } else if (str2.startsWith("./")) {
         str2 = str + "/" + str2.substring(2);
      } else if (str2.startsWith("~/")) {
         str2 = "optifine/" + str2.substring(2);
      }

      return new ResourceLocation(str2);
   }

   private static void checkNull(Object obj, String str) {
      if (obj == null) {
         throw new JsonParseException(str);
      }
   }

   private static void processBaseId(JsonObject json, Map map) {
      String string = Json.getString(json, "baseId");
      if (string != null) {
         JsonObject json2 = (JsonObject)map.get(string);
         if (json2 == null) {
            RenderLog.warn("BaseID not found: " + string);
         } else {
            copyJsonElements(json2, json);
         }
      }
   }

   private static void processId(JsonObject json, Map map) {
      String string = Json.getString(json, "id");
      if (string != null) {
         if (string.length() < 1) {
            RenderLog.warn("Empty model ID: " + string);
         } else if (map.containsKey(string)) {
            RenderLog.warn("Duplicate model ID: " + string);
         } else {
            map.put(string, json);
         }
      }
   }

   static final class Parts {
      private final IResourceManager resources;
      private final Map<ResourceLocation, JsonObject> models = new HashMap<>();

      Parts(IResourceManager resources) {
         this.resources = resources;
      }

      void apply(JsonObject model, String basePath) {
         String path = Json.getString(model, "model");
         if (path == null) {
            return;
         }
         ResourceLocation location = parseResourceLocation(basePath, path, ".jpm");
         JsonObject defaults = models.get(location);
         if (defaults == null) {
            try {
               defaults = loadJson(resources, location);
            } catch (IOException e) {
               throw new JsonParseException("Cannot read part " + location, e);
            }
            if (defaults == null) {
               throw new JsonParseException("Missing part: " + location);
            }
            models.put(location, defaults);
         }
         copyJsonElements(defaults, model);
      }
   }

   public static CustomModelRenderer parseCustomModelRenderer(JsonObject json, int[] ints, String str) {
      String string = Json.getString(json, "part");
      checkNull(string, "Model part not specified, missing \"replace\" or \"attachTo\".");
      boolean flag = Json.getBoolean(json, "attach", false);
      CustomEntityModel customEntityModel = new CustomEntityModel();
      if (ints != null) {
         customEntityModel.textureWidth = ints[0];
         customEntityModel.textureHeight = ints[1];
      }

      ModelUpdater modelUpdater = null;
      JsonArray array = (JsonArray)json.get("animations");
      if (array != null) {
         ArrayList list = new ArrayList();

         for (int i = 0; i < array.size(); i++) {

            for (Entry entry : ((JsonObject)array.get(i)).entrySet()) {
               String key = (String)entry.getKey();
               String asString = ((JsonElement)entry.getValue()).getAsString();
               list.add(new ModelVariableUpdater(key, asString));
            }
         }

         if (list.size() > 0) {
            ModelVariableUpdater[] modelVariableUpdaters = (ModelVariableUpdater[])list.toArray(new ModelVariableUpdater[list.size()]);
            modelUpdater = new ModelUpdater(modelVariableUpdaters);
         }
      }

      ModelRenderer modelRenderer = PlayerItemParser.parseModelRenderer(json, customEntityModel, ints, str);
      return new CustomModelRenderer(string, flag, modelRenderer, modelUpdater);
   }
}

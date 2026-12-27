package net.augustus.config;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.io.File;
import java.lang.reflect.Constructor;
import java.util.HashMap;
import java.util.Map;
import net.augustus.Augustus;
import net.augustus.ClientManagers;
import net.augustus.modules.FeatureBase;
import net.augustus.modules.Module;
import net.augustus.settings.Setting;
import net.augustus.settings.SettingVisibilityRegistry;
import net.augustus.settings.property.ConfigProperty;
import net.augustus.settings.property.codec.JsonCodecRegistryHolder;

/** Shared helpers for temporary config previews and saving one previewed module back to its config. */
public final class ConfigPreviewHelper {
   private ConfigPreviewHelper() {
   }

   private static boolean isPreviewSettingProperty(ConfigProperty property) {
      if (property instanceof Setting) {
         return true;
      }
      FeatureBase base = property.getFeatureBase();
      for (int i = 0; base != null && i < 16; i++) {
         if (base instanceof Setting) {
            return true;
         }
         if (!(base instanceof ConfigProperty)) {
            break;
         }
         base = ((ConfigProperty)base).getFeatureBase();
      }
      return false;
   }

   private static Boolean shouldPreviewProperty(ConfigProperty property, Module module) {
      if (property instanceof Module) {
         return property == module;
      }
      return isPreviewSettingProperty(property);
   }

   public static void updateVisibility(Module module) {
      if (module == null) {
         return;
      }
      SettingVisibilityRegistry.registerAll();
      for (Object obj : module.getSettings()) {
         if (obj instanceof Setting) {
            ((Setting)obj).updateVisibility();
         }
      }
   }

   public static JsonObject serializePreviewModule(Module module) {
      if (module == null) {
         return null;
      }
      return module.serialize(
         JsonCodecRegistryHolder.GSON_SERIALIZER_PROVIDER, new JsonObject(), property -> shouldPreviewProperty((ConfigProperty)property, module)
      );
   }

   public static void deserializePreviewModule(JsonObject json, Module module) {
      if (json == null || module == null) {
         return;
      }
      module.deserialize(
         JsonCodecRegistryHolder.GSON_SERIALIZER_PROVIDER, json, true, property -> shouldPreviewProperty((ConfigProperty)property, module)
      );
      updateVisibility(module);
   }

   /** Creates a temporary module instance for config preview, without registering it in the live client. */
   public static Module createPreviewModule(Module source) {
      if (source == null) {
         return null;
      }
      Module preview;
      try {
         Constructor<?> constructor = source.getClass().getDeclaredConstructor();
         constructor.setAccessible(true);
         preview = (Module)constructor.newInstance();
      } catch (Throwable e) {
         System.err.println("[OpenAugustus] Failed to create config preview for " + source.getName());
         e.printStackTrace();
         return null;
      }
      try {
         if (Augustus.getInstance().getModuleRegistry() != null) {
            Augustus.getInstance().getModuleRegistry().getModules().remove(preview);
            Augustus.getInstance().getModuleRegistry().getSortedModules().remove(preview);
         }
      } catch (Throwable e) {
         e.printStackTrace();
      }
      try {
         preview.getCategorys().getModules().remove(preview);
         preview.getCategorys().getDisplayModules().remove(preview);
      } catch (Throwable e) {
         e.printStackTrace();
      }
      try {
         ModuleSettingsConfigSection.abstractFeature.getProperties().remove(preview);
      } catch (Throwable e) {
         e.printStackTrace();
      }
      try {
         if (ClientManagers.settingManager != null) {
            ClientManagers.settingManager.getSettings().removeIf(obj -> obj instanceof Setting && ((Setting)obj).getParentModule() == preview);
         }
      } catch (Throwable e) {
         e.printStackTrace();
      }
      preview.setKeyCode(0);
      return preview;
   }

   private static void applyActiveProfileToPreviewSection(JsonObject moduleSection) {
      if (moduleSection == null || !moduleSection.has("M_Profiles") || !moduleSection.get("M_Profiles").isJsonObject()) {
         return;
      }
      JsonObject profiles = moduleSection.getAsJsonObject("M_Profiles");
      if (!profiles.has("Active") || !profiles.has("List")) {
         return;
      }
      int active;
      try {
         active = profiles.get("Active").getAsInt();
      } catch (Exception e) {
         return;
      }
      if (active <= 0) {
         return;
      }
      JsonElement listElement = profiles.get("List");
      if (listElement == null || !listElement.isJsonArray()) {
         return;
      }
      JsonArray list = listElement.getAsJsonArray();
      if (active >= list.size() || !list.get(active).isJsonObject()) {
         return;
      }
      JsonObject snapshot = list.get(active).getAsJsonObject();
      for (Map.Entry<String, JsonElement> entry : snapshot.entrySet()) {
         if (!entry.getKey().startsWith("M_")) {
            moduleSection.add(entry.getKey(), entry.getValue());
         }
      }
   }

   private static JsonObject readConfiguration(String configName, String subDirectory) {
      if (configName == null || subDirectory == null) {
         return null;
      }
      JsonObject configJson = Augustus.getInstance().getConfigManager().moduleConfigStorage.readConfigJson(subDirectory, configName);
      if (configJson == null || !configJson.has("Configuration") || !configJson.get("Configuration").isJsonObject()) {
         return null;
      }
      JsonObject configuration = configJson.getAsJsonObject("Configuration");
      ConfigMigration.migrateTimerRange(configuration);
      return configuration;
   }

   public static boolean loadModuleFromConfig(Module module, String configName, String subDirectory) {
      if (module == null) {
         return false;
      }
      JsonObject configuration = readConfiguration(configName, subDirectory);
      if (configuration == null || !configuration.has(module.getName()) || !configuration.get(module.getName()).isJsonObject()) {
         return false;
      }
      JsonObject moduleSection = configuration.getAsJsonObject(module.getName());
      applyActiveProfileToPreviewSection(moduleSection);
      deserializePreviewModule(configuration, module);
      module.setScrollOffsetY(0);
      module.setScrollOffsetX(0);
      return true;
   }

   public static Map<String, Boolean> readModuleToggles(String configName, String subDirectory) {
      Map<String, Boolean> toggles = new HashMap<>();
      JsonObject configuration = readConfiguration(configName, subDirectory);
      if (configuration != null) {
         for (Map.Entry<String, JsonElement> entry : configuration.entrySet()) {
            if (entry.getValue() == null || !entry.getValue().isJsonObject()) {
               continue;
            }
            JsonObject section = entry.getValue().getAsJsonObject();
            boolean enabled = false;
            try {
               if (section.has("M_T") && section.get("M_T").isJsonPrimitive()) {
                  enabled = section.get("M_T").getAsBoolean();
               }
            } catch (Exception e) {
               enabled = false;
            }
            toggles.put(entry.getKey(), enabled);
         }
      }
      return toggles;
   }

   public static boolean saveModuleToConfig(Module module, String configName, String subDirectory) {
      if (module == null || configName == null || subDirectory == null) {
         return false;
      }
      try {
         ModuleConfigStorage storage = Augustus.getInstance().getConfigManager().moduleConfigStorage;
         JsonObject configJson = storage.readConfigJson(subDirectory, configName);
         if (configJson == null || !configJson.has("Configuration") || !configJson.get("Configuration").isJsonObject()) {
            return false;
         }
         JsonObject configuration = configJson.getAsJsonObject("Configuration");
         ConfigMigration.migrateTimerRange(configuration);
         JsonObject moduleSection;
         if (configuration.has(module.getName()) && configuration.get(module.getName()).isJsonObject()) {
            moduleSection = configuration.getAsJsonObject(module.getName());
         } else {
            moduleSection = new JsonObject();
            configuration.add(module.getName(), moduleSection);
         }
         JsonObject serialized = serializePreviewModule(module);
         if (serialized == null || !serialized.has(module.getName()) || !serialized.get(module.getName()).isJsonObject()) {
            return false;
         }
         JsonObject settings = serialized.getAsJsonObject(module.getName());
         boolean updatedActiveProfile = false;
         if (moduleSection.has("M_Profiles") && moduleSection.get("M_Profiles").isJsonObject()) {
            JsonObject profiles = moduleSection.getAsJsonObject("M_Profiles");
            int active = 0;
            try {
               if (profiles.has("Active")) {
                  active = profiles.get("Active").getAsInt();
               }
            } catch (Exception e) {
               active = 0;
            }
            if (active > 0 && profiles.has("List") && profiles.get("List").isJsonArray()) {
               JsonArray list = profiles.getAsJsonArray("List");
               if (active < list.size() && list.get(active).isJsonObject()) {
                  JsonObject snapshot = list.get(active).getAsJsonObject();
                  for (Map.Entry<String, JsonElement> entry : settings.entrySet()) {
                     snapshot.add(entry.getKey(), entry.getValue());
                  }
                  updatedActiveProfile = true;
               }
            }
         }
         if (!updatedActiveProfile) {
            for (Map.Entry<String, JsonElement> entry : settings.entrySet()) {
               moduleSection.add(entry.getKey(), entry.getValue());
            }
         }
         if ("TimerRange".equals(module.getName())) {
            ConfigMigration.writeLegacyTimerRange(configuration);
         }
         File file = new File(storage.getDirectoryPath() + subDirectory, configName + ".json");
         storage.writeJsonFile(file, configJson);
         return true;
      } catch (Throwable e) {
         System.err.println("[OpenAugustus] Failed to save previewed module to config: " + configName);
         e.printStackTrace();
         return false;
      }
   }
}

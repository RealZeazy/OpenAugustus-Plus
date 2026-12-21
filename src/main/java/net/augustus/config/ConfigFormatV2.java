package net.augustus.config;

import net.augustus.Augustus;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.settings.property.ConfigProperty;
import net.augustus.settings.property.codec.JsonCodecRegistryHolder;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.GregorianCalendar;
import java.util.Map.Entry;
import java.util.Set;
import net.augustus.modules.AbstractFeature;
import net.augustus.modules.FeatureBase;
import net.augustus.modules.Module;
import net.augustus.modules.ModuleManager;

public class ConfigFormatV2 implements ModuleConfigCodec {
   private static int[] formatFlags;

   @Override
   public String[] readHeaderInfo(JsonObject json) {
      Set entries = json.get("Config_Header").getAsJsonObject().entrySet();
      ArrayList list = new ArrayList();

      for (Object obj : entries) {
         Entry entry = (Entry)obj;
         if (!((String)entry.getKey()).equals("Config_Version")) {
            list.add(((JsonElement)entry.getValue()).getAsString());
         }
      }

      return (String[])list.toArray(new String[0]);
   }

   private static Boolean shouldLoadProperty(ConfigProperty configProperty) {
      FeatureBase featureBase = configProperty.getFeatureBase();
      if (!(featureBase instanceof Module)) {
         return true;
      } else {
         if (!(configProperty instanceof AbstractFeature)) {
            if (configProperty.getName().equals("M_T")) {
               return ((Module)featureBase).isLoadFromConfig();
            } else {
               return Augustus.getInstance().getModuleManager().clientSettings.loadKeysFromConfigs.getValue() && configProperty.getName().equals("M_K")
                  ? ((Module)featureBase).isLoadFromConfig()
                  : false;
            }
         } else {
            String name = configProperty.getName();
            ModuleManager moduleManager = Augustus.getInstance().getModuleManager();
            // The GUI language is a personal choice, so loading a config must not reset it.
            if (configProperty == moduleManager.clickGui.language) {
               return false;
            } else if (name.endsWith("Groupygroupy")) {
               return false;
            } else if (name.contains("Blur")) {
               return moduleManager.blur.isLoadFromConfig();
            } else {
               return name.contains("Shadow") ? moduleManager.shadow.isLoadFromConfig() : ((Module)featureBase).isLoadFromConfig();
            }
         }
      }
   }

   @Override
   public JsonObject encodeConfig(String str, String str2, boolean flag) {
      JsonObject json = new JsonObject();
      JsonObject json2 = new JsonObject();
      GregorianCalendar gregorianCalendar = new GregorianCalendar();
      DateFormat dateInstance = DateFormat.getDateInstance(2);
      DateFormat timeInstance = DateFormat.getTimeInstance(3);
      json2.addProperty("Config_Version", Integer.valueOf(2));
      json2.addProperty("Config_Name", str);
      json2.addProperty("Config_Date", dateInstance.format(gregorianCalendar.getTime()));
      json2.addProperty("Config_Time", timeInstance.format(gregorianCalendar.getTime()));
      json2.addProperty("Config_Editable", String.valueOf(flag));
      json2.addProperty("Config_Author", str2 != null && str2.length() != 0 ? str2 : "No_Author");
      json.add("Config_Header", json2);
      JsonObject json3 = ModuleSettingsConfigSection.abstractFeature.serialize(JsonCodecRegistryHolder.GSON_SERIALIZER_PROVIDER, new JsonObject(), var -> shouldSaveProperty((ConfigProperty)var));
      json.add("Configuration", json3);
      return json;
   }

   private static Boolean shouldSaveProperty(ConfigProperty configProperty) {
      if (!(configProperty instanceof Module)) {
         return true;
      } else {
         Module module = (Module)configProperty;
         return !module.isHiddenFromConfig() && !module.getCategorys().special;
      }
   }

   @Override
   public void applyConfig(JsonObject json) {
      JsonElement elem = json.get("Configuration");
      if (elem != null && elem.isJsonObject()) {
         JsonElement elem2 = json.get("Config_Header");
         if (elem2 != null && elem2.isJsonObject()) {
            JsonObject asJsonObject = elem2.getAsJsonObject();
            boolean flag = !asJsonObject.has("Config_Editable") || Boolean.parseBoolean(asJsonObject.get("Config_Editable").getAsString());
            Augustus.getInstance().setConfigEditingEnabled(true);
            ClickGuiScreen.configEditable = flag;
            ClickGuiScreen.protectedConfigCreator = false;
            JsonObject asJsonObject2 = json.get("Configuration").getAsJsonObject();
            migratePingFlushConditions(asJsonObject2);
            migrateVelocityLag(asJsonObject2);
            migrateTimerRangeModes(asJsonObject2);
            migrateScaffoldPitchMode(asJsonObject2);
            migrateAirStuckPolarMode(asJsonObject2);
            migrateMoveHelperHitSelect(asJsonObject2);
            migrateMoveHelperHitSelectRange(asJsonObject2);
            migrateRadiusSettings(asJsonObject2);
            ModuleSettingsConfigSection.abstractFeature.deserialize(JsonCodecRegistryHolder.GSON_SERIALIZER_PROVIDER, asJsonObject2, true, var -> shouldLoadProperty((ConfigProperty)var));
         }
      }
   }

   public static void migratePingFlushConditions(JsonObject configuration) {
      JsonElement pingElement = configuration.get("Ping");
      if (pingElement != null && pingElement.isJsonObject()) {
         JsonElement flushElement = pingElement.getAsJsonObject().get("FlushConditions");
         if (flushElement != null && flushElement.isJsonObject()) {
            JsonObject flush = flushElement.getAsJsonObject();
            if (flush.has("Velocity")) {
               JsonElement velocity = flush.get("Velocity");
               if (!flush.has("PlayerVelocity")) {
                  flush.add("PlayerVelocity", velocity);
               }

               flush.remove("Velocity");
            }
         }
      }
   }

   public static void migrateVelocityLag(JsonObject configuration) {
      JsonElement velocityElement = configuration.get("Velocity");
      if (velocityElement != null && velocityElement.isJsonObject()) {
         JsonObject velocity = velocityElement.getAsJsonObject();
         if (!velocity.has("LagTimingsExplosion")) {
            JsonElement lagTimings = velocity.get("LagTimings");
            if (lagTimings != null) {
               velocity.add("LagTimingsExplosion", lagTimings.deepCopy());
            }
         }
      }
   }

   public static void migrateScaffoldPitchMode(JsonObject configuration) {
      JsonElement scaffoldElement = configuration.get("Scaffold");
      if (scaffoldElement == null || !scaffoldElement.isJsonObject()) {
         return;
      }

      JsonObject scaffold = scaffoldElement.getAsJsonObject();
      scaffold.remove("LessPitchFactor");
      JsonElement pitchMode = scaffold.get("PitchMode");
      if (pitchMode == null) {
         return;
      }

      if (pitchMode.isJsonPrimitive()) {
         String value = pitchMode.getAsString();
         if ("Default".equals(value) || "LessPitch".equals(value)) {
            scaffold.addProperty("PitchMode", "Off");
         }
      } else if (pitchMode.isJsonObject()) {
         JsonObject pitchModeObject = pitchMode.getAsJsonObject();
         JsonElement value = pitchModeObject.get("S");
         if (value != null && value.isJsonPrimitive()) {
            String mode = value.getAsString();
            if ("Default".equals(mode) || "LessPitch".equals(mode)) {
               pitchModeObject.addProperty("S", "Off");
            }
         }
      }
   }

   public static void migrateAirStuckPolarMode(JsonObject configuration) {
      JsonElement airStuckElement = configuration.get("AirStuck");
      if (airStuckElement == null || !airStuckElement.isJsonObject()) {
         return;
      }

      JsonObject airStuck = airStuckElement.getAsJsonObject();
      JsonElement polarModeElement = airStuck.get("PolarMode");
      if (polarModeElement == null) {
         return;
      }

      String polarMode = readStringSetting(polarModeElement);
      if ("Grim".equalsIgnoreCase(polarMode) && "Polar".equalsIgnoreCase(readStringSetting(airStuck.get("Mode")))) {
         setStringSetting(airStuck, "Mode", "Grim");
      }

      airStuck.remove("PolarMode");
   }

   public static void migrateMoveHelperHitSelect(JsonObject configuration) {
      JsonElement moveHelperElement = configuration.get("MoveHelper");
      if (moveHelperElement == null || !moveHelperElement.isJsonObject()) {
         return;
      }

      JsonObject moveHelper = moveHelperElement.getAsJsonObject();
      JsonElement legacyElement = moveHelper.get("HitSelect");
      if (legacyElement == null) {
         return;
      }

      boolean enabled = readBooleanSetting(legacyElement, false);
      moveHelper.remove("HitSelect");
      JsonElement modesElement = moveHelper.get("Modes");
      JsonObject modes;
      if (modesElement != null && modesElement.isJsonObject()) {
         modes = modesElement.getAsJsonObject();
      } else {
         if (!enabled) {
            return;
         }

         modes = new JsonObject();
         moveHelper.add("Modes", modes);
      }

      if (!modes.has("HitSelect")) {
         modes.addProperty("HitSelect", enabled);
      }
   }

   public static void migrateMoveHelperHitSelectRange(JsonObject configuration) {
      JsonElement moveHelperElement = configuration.get("MoveHelper");
      if (moveHelperElement == null || !moveHelperElement.isJsonObject()) {
         return;
      }

      JsonObject moveHelper = moveHelperElement.getAsJsonObject();
      JsonElement legacyElement = moveHelper.get("HitSelectRange");
      if (legacyElement == null) {
         return;
      }

      moveHelper.remove("HitSelectRange");
      if (moveHelper.has("HitSelectMaxRange")) {
         return;
      }

      double value = 4.0;
      JsonElement valueElement = null;
      if (legacyElement.isJsonObject()) {
         valueElement = legacyElement.getAsJsonObject().get("V");
      } else if (legacyElement.isJsonPrimitive()) {
         valueElement = legacyElement;
      }

      if (valueElement != null && valueElement.isJsonPrimitive()) {
         try {
            value = valueElement.getAsDouble();
         } catch (NumberFormatException ignored) {
         }
      }

      JsonObject maxRange = new JsonObject();
      maxRange.addProperty("V", value);
      moveHelper.add("HitSelectMaxRange", maxRange);
   }

   public static void migrateRadiusSettings(JsonObject configuration) {
      JsonElement radiusElement = configuration.get("Radius");
      if (radiusElement == null || !radiusElement.isJsonObject()) {
         return;
      }

      JsonObject radius = radiusElement.getAsJsonObject();
      if (!radius.has("Show")) {
         JsonObject show = new JsonObject();
         show.addProperty("Enemy", readBooleanSetting(radius.get("EnemyCircle"), true));
         show.addProperty("Mine", readBooleanSetting(radius.get("MineCircle"), true));
         radius.add("Show", show);
      }

      if (!radius.has("Thickness")) {
         JsonElement thickness = radius.get("EnemyThickness");
         if (thickness == null) {
            thickness = radius.get("MineThickness");
         }

         if (thickness != null) {
            radius.add("Thickness", thickness.deepCopy());
         }
      }

      if (!radius.has("Fill")) {
         boolean fill = readBooleanSetting(radius.get("EnemyFill"), false)
            || readBooleanSetting(radius.get("MineFill"), false);
         JsonObject fillObject = new JsonObject();
         fillObject.addProperty("B", fill);
         radius.add("Fill", fillObject);
      }

      copyRadiusColor(radius, "Color", "EnemyColor");
      copyRadiusColor(radius, "EnemyCanHitColor", "EnemyInsideColor");
      copyRadiusColor(radius, "ICanHitColor", "EnemyMeColor");
      copyRadiusColor(radius, "BothCanHitColor", "EnemyBothColor");
      migrateRadiusInRange(radius, "EnemyInRange", "EnemyCanHit");
      migrateRadiusInRange(radius, "MineInRange", "ICanHit");
      String[] legacyKeys = new String[]{
         "EnemyCircle",
         "MineCircle",
         "EnemyRadius",
         "MineRadius",
         "EnemyThickness",
         "MineThickness",
         "EnemyFill",
         "MineFill",
         "EnemyColor",
         "EnemyInsideColor",
         "EnemyMeColor",
         "EnemyBothColor",
         "MineColor",
         "MineInsideColor",
         "MineEnemyColor",
         "MineBothColor",
         "PingFactor",
         "PingMaxBonus",
         "EnemyGroupygroupy",
         "MineGroupygroupy"
      };

      for (String key : legacyKeys) {
         radius.remove(key);
      }
   }

   private static void copyRadiusColor(JsonObject radius, String newKey, String oldKey) {
      if (!radius.has(newKey) && radius.has(oldKey)) {
         JsonElement oldColor = radius.get(oldKey);
         if (oldColor != null) {
            radius.add(newKey, oldColor.deepCopy());
         }
      }
   }

   private static void migrateRadiusInRange(JsonObject radius, String key, String fallback) {
      JsonElement element = radius.get(key);
      if (element == null) {
         return;
      }

      String legacy = null;
      if (element.isJsonPrimitive()) {
         legacy = element.getAsString();
      } else if (element.isJsonObject()) {
         JsonObject object = element.getAsJsonObject();
         if (object.has("ICanHit") || object.has("EnemyCanHit") || object.has("EnemyOnly") || object.has("BothCanHit")) {
            return;
         }

         JsonElement selected = object.get("S");
         if (selected != null && selected.isJsonPrimitive()) {
            legacy = selected.getAsString();
         }
      }

      if (legacy == null) {
         legacy = fallback;
      }

      JsonObject migrated = new JsonObject();
      migrated.addProperty("ICanHit", "ICanHit".equals(legacy));
      migrated.addProperty("EnemyCanHit", "EnemyCanHit".equals(legacy));
      migrated.addProperty("EnemyOnly", "EnemyOnly".equals(legacy));
      migrated.addProperty("BothCanHit", "BothCanHit".equals(legacy));
      radius.add(key, migrated);
   }

   private static void migrateTimerRangeModes(JsonObject configuration) {
      JsonElement timerRangeElement = configuration.get("TimerRange");
      if (timerRangeElement == null || !timerRangeElement.isJsonObject()) {
         return;
      }

      JsonObject timerRange = timerRangeElement.getAsJsonObject();
      JsonElement modesElement = timerRange.get("Modes");
      if (modesElement != null && modesElement.isJsonObject()) {
         timerRange.remove("V1Enabled");
         timerRange.remove("V2Enabled");
         timerRange.remove("V3Enabled");
         return;
      }

      boolean v1 = readBooleanSetting(timerRange.get("V1Enabled"), readModuleToggle(configuration, "TimerRange"));
      boolean v2 = readBooleanSetting(timerRange.get("V2Enabled"), readModuleToggle(configuration, "TimerRangeV2"));
      boolean v3 = readBooleanSetting(timerRange.get("V3Enabled"), readModuleToggle(configuration, "TimerRangeV3"));
      JsonObject modes = new JsonObject();
      modes.addProperty("V1", v1);
      modes.addProperty("V2", v2);
      modes.addProperty("V3", v3);
      timerRange.add("Modes", modes);
      timerRange.remove("V1Enabled");
      timerRange.remove("V2Enabled");
      timerRange.remove("V3Enabled");
   }

   private static String readStringSetting(JsonElement element) {
      if (element != null) {
         if (element.isJsonPrimitive()) {
            try {
               return element.getAsString();
            } catch (RuntimeException ignored) {
            }
         } else if (element.isJsonObject()) {
            JsonElement value = element.getAsJsonObject().get("S");
            if (value != null && value.isJsonPrimitive()) {
               try {
                  return value.getAsString();
               } catch (RuntimeException ignored) {
               }
            }
         }
      }

      return null;
   }

   private static void setStringSetting(JsonObject module, String key, String value) {
      JsonElement element = module.get(key);
      if (element != null && element.isJsonObject()) {
         element.getAsJsonObject().addProperty("S", value);
      } else {
         JsonObject object = new JsonObject();
         object.addProperty("S", value);
         module.add(key, object);
      }
   }

   private static boolean readBooleanSetting(JsonElement element, boolean fallback) {
      if (element != null) {
         if (element.isJsonPrimitive()) {
            try {
               return element.getAsBoolean();
            } catch (RuntimeException ignored) {
            }
         } else if (element.isJsonObject()) {
            JsonElement value = element.getAsJsonObject().get("B");
            if (value != null && value.isJsonPrimitive()) {
               try {
                  return value.getAsBoolean();
               } catch (RuntimeException ignored) {
               }
            }
         }
      }

      return fallback;
   }

   private static boolean readModuleToggle(JsonObject configuration, String moduleName) {
      JsonElement moduleElement = configuration.get(moduleName);
      if (moduleElement != null && moduleElement.isJsonObject()) {
         JsonElement toggle = moduleElement.getAsJsonObject().get("M_T");
         if (toggle != null && toggle.isJsonPrimitive()) {
            try {
               return toggle.getAsBoolean();
            } catch (RuntimeException ignored) {
            }
         }
      }

      return false;
   }

   public static void setFormatFlags(int[] ints) {
      formatFlags = ints;
   }

   public static int[] getFormatFlags() {
      return formatFlags;
   }
}

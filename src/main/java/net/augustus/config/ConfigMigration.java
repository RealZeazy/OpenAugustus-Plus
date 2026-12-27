package net.augustus.config;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.Map.Entry;

/**
 * Converts between the old separate TimerRange modules and the combined TimerRange module.
 */
public final class ConfigMigration {
   private ConfigMigration() {
   }

   public static void migrateTimerRange(JsonObject root) {
      if (root == null) {
         return;
      }
      try {
         JsonObject target = null;
         boolean legacyV1Enabled = false;
         if (root.has("TimerRange") && root.get("TimerRange").isJsonObject()) {
            JsonObject existing = root.getAsJsonObject("TimerRange");
            if (existing.has("Modes")) {
               target = existing;
            } else {
               legacyV1Enabled = getBoolean(existing, "M_T", false);
               target = new JsonObject();
               copyModuleMeta(existing, target);
               if (existing.has("M_Profiles")) {
                  target.add("M_Profiles", existing.get("M_Profiles"));
               }
               target.addProperty("M_T", legacyV1Enabled);
               for (Entry<String, JsonElement> entry : existing.entrySet()) {
                  String key = entry.getKey();
                  if (!key.startsWith("M_")) {
                     target.add("V1" + key, entry.getValue());
                  }
               }
               JsonObject modes = new JsonObject();
               modes.addProperty("V1", true);
               modes.addProperty("V2", false);
               modes.addProperty("V3", false);
               target.add("Modes", modes);
               root.add("TimerRange", target);
            }
         }

         int legacyCount = 0;
         if (root.has("TimerRangeV2") && root.get("TimerRangeV2").isJsonObject()) {
            legacyCount++;
         }
         if (root.has("TimerRangeV3") && root.get("TimerRangeV3").isJsonObject()) {
            legacyCount++;
         }
         if (legacyCount == 0) {
            return;
         }
         if (target == null) {
            target = new JsonObject();
            JsonObject modes = new JsonObject();
            modes.addProperty("V1", true);
            modes.addProperty("V2", false);
            modes.addProperty("V3", false);
            target.add("Modes", modes);
            root.add("TimerRange", target);
         }

         JsonObject modes = target.getAsJsonObject("Modes");
         boolean mergedEnabled = false;
         boolean anyOtherEnabled = false;
         boolean otherEnabled = mergeLegacy(root, target, modes, "TimerRangeV2", "V2");
         anyOtherEnabled |= otherEnabled;
         mergedEnabled |= otherEnabled;
         otherEnabled = mergeLegacy(root, target, modes, "TimerRangeV3", "V3");
         anyOtherEnabled |= otherEnabled;
         mergedEnabled |= otherEnabled;
         if (mergedEnabled) {
            target.addProperty("M_T", true);
         }
         // Old separate V1 module disabled while V2/V3 was enabled: keep V1 mode off.
         if (!legacyV1Enabled && anyOtherEnabled) {
            modes.addProperty("V1", false);
         }
      } catch (Throwable e) {
         System.err.println("[OpenAugustus] Failed to migrate legacy TimerRange config");
         e.printStackTrace();
      }
   }

   /** Writes the combined TimerRange section in the old three-module layout for older clients. */
   public static void writeLegacyTimerRange(JsonObject root) {
      if (root == null || !root.has("TimerRange") || !root.get("TimerRange").isJsonObject()) {
         return;
      }
      try {
         JsonObject combined = root.getAsJsonObject("TimerRange");
         if (!combined.has("Modes") || !combined.get("Modes").isJsonObject()) {
            return;
         }
         JsonObject modes = combined.getAsJsonObject("Modes");
         boolean moduleEnabled = getBoolean(combined, "M_T", false);
         JsonObject legacyV1 = new JsonObject();
         JsonObject legacyV2 = new JsonObject();
         JsonObject legacyV3 = new JsonObject();
         copyModuleMeta(combined, legacyV1);
         copyModuleMeta(combined, legacyV2);
         copyModuleMeta(combined, legacyV3);
         if (combined.has("M_Profiles")) {
            legacyV1.add("M_Profiles", combined.get("M_Profiles"));
         }
         for (Entry<String, JsonElement> entry : combined.entrySet()) {
            String key = entry.getKey();
            if (key.startsWith("M_") || key.startsWith("Modes")) {
               continue;
            }
            if (key.startsWith("V1")) {
               legacyV1.add(key.substring(2), entry.getValue());
            } else if (key.startsWith("V2")) {
               legacyV2.add(key.substring(2), entry.getValue());
            } else if (key.startsWith("V3")) {
               legacyV3.add(key.substring(2), entry.getValue());
            }
         }
         legacyV1.addProperty("M_T", moduleEnabled && getBoolean(modes, "V1", true));
         legacyV2.addProperty("M_T", moduleEnabled && getBoolean(modes, "V2", false));
         legacyV3.addProperty("M_T", moduleEnabled && getBoolean(modes, "V3", false));
         root.add("TimerRange", legacyV1);
         root.add("TimerRangeV2", legacyV2);
         root.add("TimerRangeV3", legacyV3);
      } catch (Throwable e) {
         System.err.println("[OpenAugustus] Failed to write legacy TimerRange config");
         e.printStackTrace();
      }
   }

   private static boolean mergeLegacy(JsonObject root, JsonObject target, JsonObject modes, String legacyName, String modeName) {
      if (!root.has(legacyName) || !root.get(legacyName).isJsonObject()) {
         return false;
      }
      JsonObject legacy = root.getAsJsonObject(legacyName);
      boolean enabled = getBoolean(legacy, "M_T", false);
      boolean wasEnabled = modes.has(modeName) && modes.get(modeName).getAsBoolean();
      modes.addProperty(modeName, wasEnabled || enabled);
      copyModuleMeta(legacy, target);
      for (Entry<String, JsonElement> entry : legacy.entrySet()) {
         String key = entry.getKey();
         if (!key.startsWith("M_")) {
            target.add(modeName + key, entry.getValue());
         }
      }
      root.remove(legacyName);
      return enabled;
   }

   private static void copyModuleMeta(JsonObject from, JsonObject to) {
      for (String key : new String[]{"M_C", "M_A", "M_S", "M_KM", "M_K"}) {
         if (from.has(key) && !to.has(key)) {
            to.add(key, from.get(key));
         }
      }
   }

   private static boolean getBoolean(JsonObject object, String key, boolean fallback) {
      try {
         return object.has(key) ? object.get(key).getAsBoolean() : fallback;
      } catch (Throwable e) {
         return fallback;
      }
   }
}

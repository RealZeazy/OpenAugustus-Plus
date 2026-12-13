package net.minecraft.client.resources;

import java.util.HashMap;
import java.util.Properties;
import net.minecraft.network.PacketThreadUtil;
import net.optifine.config.Config;
import net.minecraft.client.resources.PackIndex;
import net.optifine.util.ResUtils;

public class CustomLoadingScreens {
   private static volatile java.util.Map<Integer, CustomLoadingScreen> screens = java.util.Collections.emptyMap();

   static java.util.Map<Integer, CustomLoadingScreen> parseScreens(PackIndex index, Properties properties) {
      String root = "optifine/gui/loading/background";
      HashMap<Integer, CustomLoadingScreen> parsed = new HashMap<>();
      for (String path : index.find(root, ".png")) {
         int world = Config.parseInt(path.substring(root.length(), path.length() - 4), Integer.MIN_VALUE);
         if (world == Integer.MIN_VALUE) {
            warn("Invalid dimension ID in " + path);
         } else {
            parsed.put(world, CustomLoadingScreen.parseScreen(path, world, properties));
         }
      }
      return parsed;
   }

   public static CustomLoadingScreen getCustomLoadingScreen() {
      return screens.get(PacketThreadUtil.lastDimensionId);
   }

   public static void dbg(String str) {
      Config.dbg("CustomLoadingScreen: " + str);
   }

   public static void warn(String str) {
      Config.warn("CustomLoadingScreen: " + str);
   }

   public static void update() {
      screens = parseScreens(PackIndex.current(), ResUtils.readProperties("optifine/gui/loading/loading.properties", "CustomLoadingScreens"));
   }
}

package net.augustus.config;

import net.augustus.settings.property.BooleanProperty;

/** Client-only toggles stored in Client_Settings.json. Module configs never touch these properties. */
public final class ConfigToggles {
   public static final BooleanProperty renderModulesLoading = new BooleanProperty(
      ClientSettingsConfigFile.abstractFeature, "RenderModulesLoading", true
   );

   private ConfigToggles() {
   }

   public static boolean isRenderModulesLoadingEnabled() {
      try {
         return Boolean.TRUE.equals(renderModulesLoading.getValue());
      } catch (Throwable e) {
         return true;
      }
   }

   public static void toggleRenderModulesLoading() {
      renderModulesLoading.setValue(!isRenderModulesLoadingEnabled());
   }
}

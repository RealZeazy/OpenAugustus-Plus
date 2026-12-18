package net.augustus.settings;

import java.awt.Color;
import net.augustus.ClientManagers;
import net.augustus.modules.Module;
import net.augustus.utils.render.BlurProfile;
import net.augustus.utils.render.ShadowProfile;
import net.augustus.utils.render.ShaderRenderPass;

public class BlurShadowSettings extends SettingComposite {
   private static final String[] MODE_OPTIONS = new String[]{"Off", "Default", "Custom"};
   private static final String[] BLUR_MODE_OPTIONS = new String[]{"Kawase", "Gaussian", "Box"};
   private static final String[] SHADOW_MODE_OPTIONS = new String[]{"Gaussian", "Box"};
   private static final String MODE_OFF = "Off";
   private static final String MODE_DEFAULT = "Default";
   private static final String MODE_CUSTOM = "Custom";

   private final SettingGroup parentGroup;
   private final String namePrefix;
   private final Module parentModule;
   private StringValue shadow;
   private ColorSetting customShadowColor;
   private StringValue blur;
   private BooleanValue useCustomShadowColor;
   private StringValue customBlurMode;
   private DoubleValue customBlurSigma;
   private StringValue customShadowMode;
   private DoubleValue customShadowSigma;

   public BlurShadowSettings withCustomShadowColor(Color color) {
      Setting setting = new BooleanValue(this.parentModule, this.namePrefix + "CustomShadowColor", false, this.parentGroup)
         .withVisibility(() -> this.isCustomShadow());
      this.useCustomShadowColor = (BooleanValue)this.registerNamedSetting("CustomShadowColor", setting);
      Setting setting2 = new ColorSetting(this.parentModule, this.namePrefix + "CustomShadowColorValue", color, this.parentGroup)
         .withDisplayName("CustomShadowColor")
         .withVisibility(() -> this.isCustomShadow() && this.useCustomShadowColor != null && this.useCustomShadowColor.getValue());
      this.customShadowColor = (ColorSetting)this.registerNamedSetting("CustomShadowColorValue", setting2);
      return this;
   }

   public BlurShadowSettings(Module module, SettingGroup doubleValue) {
      this(module, "", doubleValue);
   }

   public BlurShadowSettings(Module module, String str, SettingGroup doubleValue) {
      super();
      this.useCustomShadowColor = null;
      this.customShadowColor = null;
      this.namePrefix = str == null ? "" : str;
      this.parentGroup = doubleValue;
      this.parentModule = module;
      StringValue blurSetting = new StringValue(module, this.namePrefix + "Blur", MODE_DEFAULT, MODE_OPTIONS, doubleValue);
      this.blur = (StringValue)this.registerNamedSetting("Blur", blurSetting);
      StringValue shadowSetting = new StringValue(module, this.namePrefix + "Shadow", MODE_DEFAULT, MODE_OPTIONS, doubleValue);
      this.shadow = (StringValue)this.registerNamedSetting("Shadow", shadowSetting);
      StringValue blurModeSetting = (StringValue)new StringValue(
            module, this.namePrefix + "CustomBlurMode", "Box", BLUR_MODE_OPTIONS, doubleValue
         )
         .withVisibility(() -> this.isCustomBlur());
      this.customBlurMode = (StringValue)this.registerNamedSetting("CustomBlurMode", blurModeSetting);
      DoubleValue blurSigmaSetting = (DoubleValue)new DoubleValue(
            module, this.namePrefix + "CustomBlurSigma", 8.0, 1.0, 30.0, 1, doubleValue
         )
         .withVisibility(() -> this.isCustomBlur());
      this.customBlurSigma = (DoubleValue)this.registerNamedSetting("CustomBlurSigma", blurSigmaSetting);
      StringValue shadowModeSetting = (StringValue)new StringValue(
            module, this.namePrefix + "CustomShadowMode", "Box", SHADOW_MODE_OPTIONS, doubleValue
         )
         .withVisibility(() -> this.isCustomShadow());
      this.customShadowMode = (StringValue)this.registerNamedSetting("CustomShadowMode", shadowModeSetting);
      DoubleValue shadowSigmaSetting = (DoubleValue)new DoubleValue(
            module, this.namePrefix + "CustomShadowSigma", 5.0, 0.0, 30.0, 1, doubleValue
         )
         .withVisibility(() -> this.isCustomShadow());
      this.customShadowSigma = (DoubleValue)this.registerNamedSetting("CustomShadowSigma", shadowSigmaSetting);
   }

   public BlurShadowSettings(Module module) {
      this(module, "", null);
   }

   public BlurShadowSettings(Module module, String str) {
      this(module, str, null);
   }

   private static String normalizeMode(String raw, String fallback) {
      if (raw == null) {
         return fallback;
      } else if ("true".equalsIgnoreCase(raw)) {
         return MODE_DEFAULT;
      } else if ("false".equalsIgnoreCase(raw)) {
         return MODE_OFF;
      } else if (MODE_OFF.equalsIgnoreCase(raw)) {
         return MODE_OFF;
      } else if (MODE_DEFAULT.equalsIgnoreCase(raw)) {
         return MODE_DEFAULT;
      } else {
         return MODE_CUSTOM.equalsIgnoreCase(raw) ? MODE_CUSTOM : fallback;
      }
   }

   private String getBlurMode() {
      return this.blur == null ? MODE_OFF : normalizeMode(this.blur.getSelectedValue(), MODE_DEFAULT);
   }

   private String getShadowMode() {
      return this.shadow == null ? MODE_OFF : normalizeMode(this.shadow.getSelectedValue(), MODE_DEFAULT);
   }

   public boolean isCustomBlur() {
      return this.blur != null && MODE_CUSTOM.equals(this.getBlurMode());
   }

   public boolean isCustomShadow() {
      return this.shadow != null && MODE_CUSTOM.equals(this.getShadowMode());
   }

   private boolean isCustomShadowColorActive() {
      return this.isCustomShadow()
         && this.useCustomShadowColor != null
         && this.useCustomShadowColor.getValue()
         && this.customShadowColor != null;
   }

   public BlurProfile getBlurProfile() {
      if (!this.isBlurActive()) {
         return null;
      }

      if (this.isCustomBlur()) {
         String mode = this.customBlurMode != null ? this.customBlurMode.getSelectedValue() : "Box";
         int sigma = 8;
         if (this.customBlurSigma != null) {
            sigma = (int)Math.round(this.customBlurSigma.getValue());
         }

         return new BlurProfile(mode, sigma);
      } else {
         if (ClientManagers.moduleManager == null || ClientManagers.moduleManager.blur == null) {
            return null;
         }

         int sigma = (int)ClientManagers.moduleManager.blur.sigma.getValue();
         return new BlurProfile(ClientManagers.moduleManager.blur.modesNew.getSelectedValue(), sigma);
      }
   }

   public ShadowProfile getShadowProfile() {
      if (!this.isShadowActive()) {
         return null;
      }

      if (this.isCustomShadow()) {
         String mode = this.customShadowMode != null ? this.customShadowMode.getSelectedValue() : "Box";
         float sigma = 5.0F;
         if (this.customShadowSigma != null) {
            sigma = (float)this.customShadowSigma.getValue();
         }

         boolean useColor = this.useCustomShadowColor != null && this.useCustomShadowColor.getValue() && this.customShadowColor != null;
         int rgb = useColor ? this.customShadowColor.getColorInt((byte)0) & 16777215 : 0;
         return new ShadowProfile(mode, sigma, rgb, useColor);
      } else {
         if (ClientManagers.moduleManager == null || ClientManagers.moduleManager.shadow == null) {
            return null;
         }

         return ClientManagers.moduleManager.shadow.getGlobalShadowProfile();
      }
   }

   public int resolveShadowColor(int n) {
      if (this.isCustomShadowColorActive()) {
         return this.customShadowColor.getColorInt((byte)0);
      } else {
         return n;
      }
   }

   public int resolveShadowColor(int n, int n2) {
      return this.isCustomShadowColorActive() ? this.customShadowColor.getColorInt(n2) : n;
   }

   public int resolvePassColor(ShaderRenderPass shaderRenderPass, int n) {
      if (shaderRenderPass == ShaderRenderPass.SHADOW && this.isCustomShadowColorActive()) {
         return this.customShadowColor.getColorInt((byte)0);
      } else {
         return n;
      }
   }

   public int resolvePassColor(ShaderRenderPass shaderRenderPass, int n, int n2) {
      return shaderRenderPass == ShaderRenderPass.SHADOW && this.isCustomShadowColorActive()
         ? this.customShadowColor.getColorInt(n2)
         : n;
   }

   public boolean isBlurActive() {
      return this.blur != null
         && !MODE_OFF.equals(this.getBlurMode())
         && ClientManagers.moduleManager != null
         && ClientManagers.moduleManager.blur != null
         && ClientManagers.moduleManager.blur.isToggled();
   }

   public boolean isShadowActive() {
      return this.shadow != null
         && !MODE_OFF.equals(this.getShadowMode())
         && ClientManagers.moduleManager != null
         && ClientManagers.moduleManager.shadow != null
         && ClientManagers.moduleManager.shadow.isToggled();
   }

   public BlurShadowSettings withCustomShadowColor2(int n) {
      return this.withCustomShadowColor(new Color(n));
   }

   public BlurShadowSettings disableBlurByDefault() {
      if (this.blur != null) {
         this.blur.setSelectedValue(MODE_OFF);
         this.blur.setDefaultValue(MODE_OFF);
      }

      return this;
   }

   public BlurShadowSettings disableShadowByDefault() {
      if (this.shadow != null) {
         this.shadow.setSelectedValue(MODE_OFF);
         this.shadow.setDefaultValue(MODE_OFF);
      }

      return this;
   }

   public BlurShadowSettings disableBothByDefault() {
      this.disableShadowByDefault();
      this.disableBlurByDefault();
      return this;
   }

   private void removeSetting(Setting setting) {
      if (setting != null) {
         ClientManagers.settingManager.getSettings().remove(setting);
         if (this.parentGroup != null) {
            this.parentGroup.getChildren().remove(setting);
         } else if (this.parentModule != null) {
            this.parentModule.getSettings().remove(setting);
         }
      }
   }

   public BlurShadowSettings removeShadowSetting(long l) {
      this.removeSetting(this.shadow);
      this.removeSetting(this.customShadowMode);
      this.removeSetting(this.customShadowSigma);
      this.removeSetting(this.useCustomShadowColor);
      this.removeSetting(this.customShadowColor);
      this.shadow = null;
      this.customShadowMode = null;
      this.customShadowSigma = null;
      this.useCustomShadowColor = null;
      this.customShadowColor = null;
      return this;
   }

   public BlurShadowSettings removeBlurSetting() {
      this.removeSetting(this.blur);
      this.removeSetting(this.customBlurMode);
      this.removeSetting(this.customBlurSigma);
      this.blur = null;
      this.customBlurMode = null;
      this.customBlurSigma = null;
      return this;
   }
}

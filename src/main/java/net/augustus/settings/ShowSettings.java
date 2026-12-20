package net.augustus.settings;

import java.awt.Color;
import net.augustus.font.CustomFontUtil;
import net.augustus.font.FontManager;
import net.augustus.modules.Module;
import net.augustus.render.RenderUtil;
import net.augustus.utils.render.BlurShadowManager;
import net.augustus.utils.render.ColorUtil;
import net.augustus.utils.render.ShaderRenderPass;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;

/**
 * Shared implementation of the per-module "Show" settings and HUD.
 */
public class ShowSettings {
   private final Module module;
   public final SettingGroup group;
   public final BooleanValue arrayList;
   public final StringValue arrayListMode;
   public final StringValue arrayListText;
   public final TextInputSetting arrayListCustomText;
   public final StringValue arrayListMs;
   public final StringValue arrayListIdle;
   public final TextInputSetting arrayListIdleCustom;
   public final BooleanValue hud;
   public final StringValue hudMode;
   public final StringValue hudText;
   public final TextInputSetting hudCustomText;
   public final StringValue hudMs;
   public final StringValue hudIdle;
   public final TextInputSetting hudIdleCustom;
   public final DoubleValue xPos;
   public final DoubleValue yPos;
   public final ColorSetting textColor;
   public final ColorSetting backgroundColor;
   public final BlurShadowSettings blurShadow;
   private final boolean hasText;
   private final boolean hasMode;
   private final boolean hasMs;
   private int hudCachedBoxWidth;

   public ShowSettings(
      Module module,
      SettingGroup parent,
      boolean hasText,
      String[] textOptions,
      String defaultText,
      boolean hasMode,
      String[] modeOptions,
      String defaultMode,
      boolean hasMs,
      String[] msOptions,
      String defaultMs
   ) {
      this.module = module;
      this.hasText = hasText;
      this.hasMode = hasMode;
      this.hasMs = hasMs;
      this.group = parent != null ? new SettingGroup(module, "Show", false, parent) : new SettingGroup(module, "Show", false);

      this.arrayList = (BooleanValue)new BooleanValue(module, "ShowArrayList", true, this.group).withDisplayName("ArrayList");
      if (hasMode) {
         this.arrayListMode = (StringValue)new StringValue(module, "ShowMode", defaultMode, modeOptions, this.group)
            .withDisplayName("Mode")
            .withVisibility(() -> this.arrayList.getValue());
      } else {
         this.arrayListMode = null;
      }

      if (hasText) {
         this.arrayListText = (StringValue)new StringValue(module, "ShowText", defaultText, textOptions, this.group)
            .withDisplayName("Text")
            .withVisibility(this::isArrayListTextVisible);
         this.arrayListCustomText = (TextInputSetting)new TextInputSetting(module, "ShowCustomText", "", this.group)
            .withDisplayName("CustomText")
            .withVisibility(this::isArrayListCustomTextVisible);
         this.arrayListText.withCustomInput(this.arrayListCustomText);
      } else {
         this.arrayListText = null;
         this.arrayListCustomText = null;
      }

      if (hasMs) {
         this.arrayListMs = (StringValue)new StringValue(module, "ShowMS", defaultMs, msOptions, this.group)
            .withDisplayName("MS")
            .withVisibility(this::isArrayListMsVisible);
      } else {
         this.arrayListMs = null;
      }

      this.arrayListIdle = (StringValue)new StringValue(module, "ShowIdle", "None", new String[]{"None", "Custom"}, this.group)
         .withDisplayName("Idle")
         .withVisibility(() -> this.arrayList.getValue());
      this.arrayListIdleCustom = (TextInputSetting)new TextInputSetting(module, "ShowIdleCustom", "", this.group)
         .withDisplayName("IdleCustom")
         .withVisibility(() -> false);
      this.arrayListIdle.withCustomInput(this.arrayListIdleCustom, true);

      this.hud = (BooleanValue)new BooleanValue(module, "ShowHud", true, this.group).withDisplayName("HUD");
      if (hasMode) {
         this.hudMode = (StringValue)new StringValue(module, "ShowHudMode", defaultMode, modeOptions, this.group)
            .withDisplayName("Mode")
            .withVisibility(() -> this.hud.getValue());
      } else {
         this.hudMode = null;
      }

      if (hasText) {
         this.hudText = (StringValue)new StringValue(module, "ShowHudText", defaultText, textOptions, this.group)
            .withDisplayName("Text")
            .withVisibility(this::isHudTextVisible);
         this.hudCustomText = (TextInputSetting)new TextInputSetting(module, "ShowHudCustomText", "", this.group)
            .withDisplayName("CustomText")
            .withVisibility(this::isHudCustomTextVisible);
         this.hudText.withCustomInput(this.hudCustomText);
      } else {
         this.hudText = null;
         this.hudCustomText = null;
      }

      if (hasMs) {
         this.hudMs = (StringValue)new StringValue(module, "ShowHudMS", defaultMs, msOptions, this.group)
            .withDisplayName("MS")
            .withVisibility(this::isHudMsVisible);
      } else {
         this.hudMs = null;
      }

      this.hudIdle = (StringValue)new StringValue(module, "ShowHudIdle", "None", new String[]{"None", "Custom"}, this.group)
         .withDisplayName("Idle")
         .withVisibility(() -> this.hud.getValue());
      this.hudIdleCustom = (TextInputSetting)new TextInputSetting(module, "ShowHudIdleCustom", "", this.group)
         .withDisplayName("IdleCustom")
         .withVisibility(() -> false);
      this.hudIdle.withCustomInput(this.hudIdleCustom, true);

      this.xPos = (DoubleValue)new DoubleValue(module, "ShowXPos", 50.0, 0.0, 100.0, 2, this.group)
         .withDisplayName("X-Pos")
         .withVisibility(() -> this.hud.getValue());
      this.yPos = (DoubleValue)new DoubleValue(module, "ShowYPos", 50.0, 0.0, 100.0, 2, this.group)
         .withDisplayName("Y-Pos")
         .withVisibility(() -> this.hud.getValue());
      this.textColor = (ColorSetting)new ColorSetting(module, "ShowTextColor", Color.WHITE, this.group)
         .withDisplayName("TextColor")
         .withVisibility(() -> this.hud.getValue());
      this.backgroundColor = (ColorSetting)new ColorSetting(module, "ShowBackgroundColor", new Color(0, 0, 0, 120), this.group)
         .withDisplayName("BackgroundColor")
         .withVisibility(() -> this.hud.getValue());
      this.blurShadow = (BlurShadowSettings)new BlurShadowSettings(module, "ShowHud", this.group)
         .withChildDisplayNames("Blur", "Shadow")
         .disableBothByDefault()
         .withVisibility(() -> this.hud.getValue());
   }

   private boolean isArrayListTextVisible() {
      if (!this.arrayList.getValue()) {
         return false;
      }

      return !this.hasMode || "Text".equals(this.arrayListMode.getSelectedValue());
   }

   private boolean isArrayListCustomTextVisible() {
      return this.isArrayListTextVisible() && this.arrayListText != null && "Custom".equals(this.arrayListText.getSelectedValue());
   }

   private boolean isArrayListMsVisible() {
      return this.arrayList.getValue() && this.hasMode && "MS".equals(this.arrayListMode.getSelectedValue());
   }

   private boolean isHudTextVisible() {
      if (!this.hud.getValue()) {
         return false;
      }

      return !this.hasMode || "Text".equals(this.hudMode.getSelectedValue());
   }

   private boolean isHudCustomTextVisible() {
      return this.isHudTextVisible() && this.hudText != null && "Custom".equals(this.hudText.getSelectedValue());
   }

   private boolean isHudMsVisible() {
      return this.hud.getValue() && this.hasMode && "MS".equals(this.hudMode.getSelectedValue());
   }

   public void updateArrayList(Module module, boolean active, String msLeft, String msHolding, String range) {
      if (!this.arrayList.getValue()) {
         module.setSuffix("");
         return;
      }

      String value = this.resolveValue(false, active, msLeft, msHolding, range);
      module.setSuffix(value == null ? "" : value);
   }

   private String resolveValue(boolean forHud, boolean active, String msLeft, String msHolding, String range) {
      if (!active) {
         StringValue idle = forHud ? this.hudIdle : this.arrayListIdle;
         if (idle == null || "None".equals(idle.getSelectedValue())) {
            return null;
         }

         TextInputSetting custom = forHud ? this.hudIdleCustom : this.arrayListIdleCustom;
         String value = custom != null ? custom.getValue() : "";
         return value == null ? "" : value;
      }

      if (this.hasMode) {
         StringValue modeSetting = forHud ? this.hudMode : this.arrayListMode;
         String mode = modeSetting != null ? modeSetting.getSelectedValue() : "";
         if ("Text".equals(mode)) {
            return this.resolveText(forHud);
         }

         if ("MS".equals(mode)) {
            if (this.hasMs) {
               StringValue msSetting = forHud ? this.hudMs : this.arrayListMs;
               if (msSetting != null && "Holding".equals(msSetting.getSelectedValue())) {
                  return msHolding != null ? msHolding : "0 ms";
               }

               return msLeft != null ? msLeft : "0 ms";
            }

            return msLeft != null ? msLeft : (msHolding != null ? msHolding : "0 ms");
         }

         if ("Range".equals(mode)) {
            return range != null ? range : "0.00 blocks";
         }

         return null;
      }

      if (this.hasText) {
         return this.resolveText(forHud);
      }

      return null;
   }

   private String resolveText(boolean forHud) {
      StringValue textSetting = forHud ? this.hudText : this.arrayListText;
      if (textSetting == null) {
         return null;
      }

      if ("Custom".equals(textSetting.getSelectedValue())) {
         TextInputSetting custom = forHud ? this.hudCustomText : this.arrayListCustomText;
         String value = custom != null ? custom.getValue() : "";
         return value == null ? "" : value;
      }

      return textSetting.getSelectedValue();
   }

   public void renderHud(ScaledResolution sr, boolean active, String msLeft, String msHolding, String range) {
      Minecraft mc = Minecraft.getMinecraft();
      if (!this.hud.getValue() || mc.thePlayer == null) {
         return;
      }

      String text = this.resolveValue(true, active, msLeft, msHolding, range);
      if (text == null || text.isEmpty()) {
         return;
      }

      CustomFontUtil font = FontManager.consolas30;
      float scaleFactor = Math.max(1.0F, (float)sr.getScaleFactor());
      GlStateManager.pushMatrix();
      GlStateManager.scale(1.0 / (double)scaleFactor, 1.0 / (double)scaleFactor, 1.0);
      int screenW = mc.displayWidth;
      int screenH = mc.displayHeight;
      float textWidth = font.getStringWidth(text);
      float textHeight = font.getFontHeight();
      int actualBoxWidth = (int)Math.ceil((double)textWidth) + 8;
      if (actualBoxWidth > this.hudCachedBoxWidth) {
         this.hudCachedBoxWidth = actualBoxWidth;
      }
      int boxWidth = this.hudCachedBoxWidth;
      int boxHeight = (int)Math.ceil((double)textHeight) + 6;
      int x = (int)((double)(screenW - boxWidth) * (this.xPos.getValue() / 100.0));
      int y = (int)((double)(screenH - boxHeight) * (this.yPos.getValue() / 100.0));
      int bgColor = this.backgroundColor.getColorInt((byte)0);
      if (ColorUtil.getAlpha(bgColor) > 0) {
         BlurShadowManager.enableOneShotPass(this.blurShadow.isBlurActive(), this.blurShadow.isShadowActive());
         BlurShadowManager.submitRenderTask(false, shaderRenderPass -> {
            int color = this.backgroundColor.getColorInt((byte)0);
            int passColor = shaderRenderPass == ShaderRenderPass.SHADOW
               ? this.blurShadow.resolveShadowColor(ColorUtil.withAlpha(color, 255))
               : color;
            RenderUtil.drawRoundedRect((float)x, (float)y, (float)(x + boxWidth), (float)(y + boxHeight), 3.0F, 1, passColor);
         });
      }

      int textColorInt = this.textColor.getColorInt((byte)0);
      font.drawString(text, (double)(x + 4), (double)(y + 3), textColorInt, this.blurShadow.isShadowActive());
      GlStateManager.popMatrix();
      RenderUtil.resetGlColorState();
   }
}

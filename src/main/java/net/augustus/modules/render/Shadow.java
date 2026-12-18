package net.augustus.modules.render;

import com.google.gson.JsonObject;
import java.awt.Color;
import java.util.HashMap;
import java.util.Map;
import net.augustus.ClientManagers;
import net.augustus.events.EventRenderEntity;
import net.augustus.events.listeners.RenderEntityListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.render.FramebufferStack;
import net.augustus.render.RenderPassTask;
import net.augustus.render.StencilUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.settings.StringValue;
import net.augustus.settings.TargetSelectionSettings;
import net.augustus.settings.options.EspRenderModeOption;
import net.augustus.settings.options.ShadowItemOption;
import net.augustus.settings.property.ConfigSerializerProvider;
import net.augustus.utils.UnaryFunction;
import net.augustus.utils.combat.TargetFilterPresets;
import net.augustus.utils.render.BlurShadowManager;
import net.augustus.utils.render.ResizableFramebuffer;
import net.augustus.utils.render.ShadowProfile;
import net.augustus.utils.render.ShaderRenderPass;
import net.augustus.utils.shader.ResourceShaderProgram;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.EntityLivingBase;
import net.optifine.config.Config;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

public class Shadow extends Module implements TickListener, RenderEntityListener {
   public final StringValue shadowMode;
   public final BooleanValue customColor;
   public final ColorSetting shadowColor;
   public final DoubleValue sigma;
   public final BooleanValue shadowEntities;
   private final TargetSelectionSettings entities;
   private final MultiOptionSetting itemsToShadow;
   private final Framebuffer horizontalPassFramebuffer;
   private final Framebuffer verticalPassFramebuffer;
   public final Framebuffer shadowMaskFramebuffer;
   private final Map<String, Framebuffer> extraShadowMasks = new HashMap<>();
   private final Map<String, ResourceShaderProgram> shaderCache = new HashMap<>();

   public Shadow() {
      super("Shadow", "Schatten", new Color(170, 181, 182, 255), Categorys.RENDER);
      this.shadowMode = new StringValue(this, "ShadowMode", "Gaussian", new String[]{"Gaussian", "Box"});
      this.customColor = new BooleanValue(this, "CustomColor", true);
      ColorSetting colorSetting = new ColorSetting(this, "Color", new Color(0, 0, 0, 1));
      BooleanValue customColor2 = this.customColor;
      this.customColor.getClass();
      BooleanValue booleanValue = customColor2;
      this.shadowColor = (ColorSetting)colorSetting.withVisibility(() -> booleanValue.getValue());
      this.sigma = new DoubleValue(this, "Sigma", 5.0, 0.0, 30.0, 1);
      this.shadowEntities = new BooleanValue(this, "ShadowEntities", false);
      TargetSelectionSettings targetSelectionSettings2 = new TargetSelectionSettings(
         this, TargetFilterPresets.createRenderFilterWithSelf()
      ).withTargetsDisplayName("Entities");
      customColor2 = this.shadowEntities;
      this.shadowEntities.getClass();
      BooleanValue booleanValue2 = customColor2;
      this.entities = targetSelectionSettings2.withVisibility(() -> booleanValue2.getValue());
      this.itemsToShadow = new MultiOptionSetting(this, "ItemsToShadow", ShadowItemOption.values());
      this.horizontalPassFramebuffer = new ResizableFramebuffer(mc.displayWidth, mc.displayHeight, false);
      this.verticalPassFramebuffer = new ResizableFramebuffer(mc.displayWidth, mc.displayHeight, false);
      this.shadowMaskFramebuffer = new ResizableFramebuffer(mc.displayWidth, mc.displayHeight, true);
   }

   public String getShadowMode() {
      return this.shadowMode.getSelectedValue();
   }

   public float getShadowSigma() {
      return (float)this.sigma.getValue();
   }

   public ShadowProfile getGlobalShadowProfile() {
      boolean useCustomColor = this.customColor.getValue();
      int rgb = useCustomColor ? this.shadowColor.getColorInt((byte)0) & 16777215 : 0;
      return new ShadowProfile(this.getShadowMode(), this.getShadowSigma(), rgb, useCustomColor);
   }

   public Framebuffer getShadowMask(ShadowProfile profile) {
      if (profile == null) {
         return this.shadowMaskFramebuffer;
      }

      ShadowProfile global = this.getGlobalShadowProfile();
      if (profile.key.equals(global.key)) {
         return this.shadowMaskFramebuffer;
      }

      Framebuffer mask = this.extraShadowMasks.get(profile.key);
      if (mask == null) {
         mask = new ResizableFramebuffer(mc.displayWidth, mc.displayHeight, true);
         this.extraShadowMasks.put(profile.key, mask);
      }

      return mask;
   }

   public void clearShadowMask(Framebuffer mask) {
      if (mask != null && Display.isActive()) {
         mask.bindFramebuffer(true);
         mask.clearBoundFramebuffer();
         mc.getFramebuffer().bindFramebuffer(false);
      }
   }

   private String getFragmentShaderPath(String mode, boolean useCustomColor) {
      if ("Box".equalsIgnoreCase(mode)) {
         return useCustomColor ? "boxShadow2.glsl" : "boxShadow.glsl";
      } else {
         return useCustomColor ? "alphaBlur2.glsl" : "alphaBlur.glsl";
      }
   }

   private ResourceShaderProgram getShaderFor(String mode, boolean useCustomColor) {
      String path = this.getFragmentShaderPath(mode, useCustomColor);
      ResourceShaderProgram shader = this.shaderCache.get(path);
      if (shader == null) {
         shader = new ResourceShaderProgram("vertex.vert", path);
         this.shaderCache.put(path, shader);
      }

      return shader;
   }

   @Override
   public void onEnable() {
      BlurShadowManager.shouldWarnIncompatibleSettings = true;
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)31);
   }

   @Override
   public JsonObject serialize(ConfigSerializerProvider configSerializerProvider, JsonObject json, UnaryFunction unaryFunction) {
      return super.serialize(configSerializerProvider, json, unaryFunction);
   }

   @Override
   public void deserialize(ConfigSerializerProvider configSerializerProvider, JsonObject json, boolean flag, UnaryFunction unaryFunction) {
      super.deserialize(configSerializerProvider, json, flag, unaryFunction);
   }

   @Override
   public void onTick2() {
   }

   @Override
   public void onRenderEntity(EventRenderEntity event) {
      if (this.shadowEntities.getValue()
         && (!ClientManagers.moduleManager.esp.isToggled() || !EspRenderModeOption.VANILLA.isSelected())) {
         EntityLivingBase entity = event.getEntity();
         if (this.entities.getTargetFilter().matches(entity)) {
            BlurShadowManager.enableShadowOnce();
            BlurShadowManager.disableNormalPass();
            EntityLivingBase entity2 = event.getEntity();
            RendererLivingEntity renderer = event.getRenderer();
            boolean flag = !entity.isRenderNameTag();
            RenderPassTask renderPassTask = shaderRenderPass -> {
               event.renderEntityModel(
                  entity2,
                  renderer,
                  entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * (double)mc.getTimer().renderPartialTicks,
                  entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * (double)mc.getTimer().renderPartialTicks,
                  entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * (double)mc.getTimer().renderPartialTicks,
                  true
               );
               BlurShadowManager.disableNormalPass();
            };
            BlurShadowManager.submitRenderTask(flag, renderPassTask);
         }
      }
   }

   private void renderToShadowMask(Framebuffer mask, Runnable runnable, boolean flag) {
      if (Display.isActive()) {
         this.bindShadowMaskFramebuffer(mask);
         runnable.run();
         this.unbindShadowMaskFramebuffer();
         if (flag) {
            runnable.run();
         }
      }
   }

   public void bindShadowMaskFramebuffer() {
      this.bindShadowMaskFramebuffer(this.shadowMaskFramebuffer);
   }

   public void bindShadowMaskFramebuffer(Framebuffer mask) {
      if (Config.isShaderPackLoaded()) {
         FramebufferStack.pushFramebuffer();
      }

      mask.bindFramebuffer(false);
   }

   public void unbindShadowMaskFramebuffer() {
      if (Config.isShaderPackLoaded()) {
         FramebufferStack.popFramebuffer();
      } else {
         mc.getFramebuffer().bindFramebuffer(true);
      }
   }

   public void renderShadowOverlay(ScaledResolution sr) {
      this.renderShadowOverlay(sr, this.shadowMaskFramebuffer, this.getGlobalShadowProfile());
   }

   public void renderShadowOverlay(ScaledResolution sr, Framebuffer maskFramebuffer, ShadowProfile profile) {
      if (Display.isActive() && maskFramebuffer != null && profile != null) {
         this.renderToShadowMask(maskFramebuffer, () -> Gui.drawRect(-2001, -2001, -2000, -2000, Color.red.getRGB()), false);
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         GlStateManager.pushMatrix();
         GlStateManager.enableAlpha();
         GlStateManager.alphaFunc(516, 0.0F);
         GlStateManager.blendFunc(770, 771);
         GlStateManager.enableDepth();
         GlStateManager.enableTexture2D();
         GlStateManager.disableLighting();
         double scaledWidthDouble = sr.getScaledWidth_double();
         double scaledHeightDouble = sr.getScaledHeight_double();
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         ResourceShaderProgram shadowShader = this.getShaderFor(profile.mode, profile.customColor);
         shadowShader.bind();
         this.uploadShaderUniforms(shadowShader, profile.mode, profile.sigma, profile.colorRgb, profile.customColor);
         float width = (float)scaledWidthDouble;
         float height = (float)scaledHeightDouble;
         this.renderBlurPass(shadowShader, 0, maskFramebuffer.framebufferTexture, this.horizontalPassFramebuffer, width, height);
         this.renderBlurPass(shadowShader, 1, this.horizontalPassFramebuffer.framebufferTexture, this.verticalPassFramebuffer, width, height);
         shadowShader.unbind();
         StencilUtil.initStencilToWrite();
         StencilUtil.beginStencilWrite();
         this.drawFullscreenTexture(maskFramebuffer.framebufferTexture, scaledWidthDouble, scaledHeightDouble);
         StencilUtil.readStencilBuffer(0);
         this.drawFullscreenTexture(this.verticalPassFramebuffer.framebufferTexture, scaledWidthDouble, scaledHeightDouble);
         StencilUtil.uninitStencilBuffer();
         GlStateManager.bindTexture(0);
         GlStateManager.alphaFunc(516, 0.2F);
         GlStateManager.disableAlpha();
         GlStateManager.popMatrix();
         GlStateManager.disableBlend();
         maskFramebuffer.bindFramebuffer(true);
         maskFramebuffer.clearBoundFramebuffer();
         mc.getFramebuffer().bindFramebuffer(false);
         GlStateManager.resetColor();
      }
   }

   public void renderBlurPass(int n, int n2, Framebuffer framebuffer, float width, float height) {
      this.renderBlurPass(this.getShaderFor(this.getShadowMode(), this.customColor.getValue()), n, n2, framebuffer, width, height);
   }

   private void renderBlurPass(ResourceShaderProgram shadowShader, int n, int n2, Framebuffer framebuffer, float width, float height) {
      framebuffer.bindFramebuffer(true);
      framebuffer.clearBoundFramebuffer();
      GL20.glUniform2f(shadowShader.getUniformLocation("direction"), (float)(1 - n), (float)n);
      GL11.glBindTexture(3553, n2);
      shadowShader.drawFullscreenQuad(width, height);
   }

   public void uploadShaderUniforms() {
      boolean useCustomColor = this.customColor.getValue();
      int rgb = useCustomColor ? this.shadowColor.getColorInt((byte)0) & 16777215 : 0;
      this.uploadShaderUniforms(
         this.getShaderFor(this.getShadowMode(), useCustomColor), this.getShadowMode(), this.getShadowSigma(), rgb, useCustomColor
      );
   }

   private void uploadShaderUniforms(ResourceShaderProgram shadowShader, String mode, float sigmaValue, int colorRgb, boolean useCustomColor) {
      GL20.glUniform2f(shadowShader.getUniformLocation("texelSize"), 1.0F / (float)mc.displayWidth, 1.0F / (float)mc.displayHeight);
      GL20.glUniform1i(shadowShader.getUniformLocation("texture"), 0);
      if ("Box".equalsIgnoreCase(mode)) {
         GL20.glUniform1f(shadowShader.getUniformLocation("radius"), sigmaValue);
      } else {
         GL20.glUniform1f(shadowShader.getUniformLocation("sigma"), sigmaValue);
      }

      if (useCustomColor) {
         float red = (float)(colorRgb >> 16 & 255) / 255.0F;
         float green = (float)(colorRgb >> 8 & 255) / 255.0F;
         float blue = (float)(colorRgb & 255) / 255.0F;
         GL20.glUniform3f(shadowShader.getUniformLocation("startColor"), red, green, blue);
      }
   }

   private void drawFullscreenTexture(int n, double d, double d2) {
      GlStateManager.enableBlend();
      GL11.glBindTexture(3553, n);
      GL11.glBegin(7);
      GL11.glTexCoord2d(0.0, 1.0);
      GL11.glVertex2d(0.0, 0.0);
      GL11.glTexCoord2d(0.0, 0.0);
      GL11.glVertex2d(0.0, d2);
      GL11.glTexCoord2d(1.0, 0.0);
      GL11.glVertex2d(d, d2);
      GL11.glTexCoord2d(1.0, 1.0);
      GL11.glVertex2d(d, 0.0);
      GL11.glEnd();
   }
}

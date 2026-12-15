package net.augustus.modules.render;

import com.google.gson.JsonObject;
import java.awt.Color;
import net.augustus.ClientManagers;
import net.augustus.events.EventRenderEntity;
import net.augustus.events.listeners.RenderEntityListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.render.FramebufferStack;
import net.augustus.render.RenderPassTask;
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
import net.augustus.utils.shader.ResourceShaderProgram;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.RendererLivingEntity;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.Display;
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
   private boolean shadowMaskDirty;
   public final Framebuffer shadowMaskFramebuffer;
   private ResourceShaderProgram shadowShader;
   private boolean lastCustomColorEnabled;
   private String lastShadowMode;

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
      TargetSelectionSettings targetSelectionSettings2 = new TargetSelectionSettings(this, TargetFilterPresets.createRenderFilterWithSelf()).withTargetsDisplayName("Entities");
      customColor2 = this.shadowEntities;
      this.shadowEntities.getClass();
      BooleanValue booleanValue2 = customColor2;
      this.entities = targetSelectionSettings2.withVisibility(() -> booleanValue2.getValue());
      this.itemsToShadow = new MultiOptionSetting(this, "ItemsToShadow", ShadowItemOption.values());
      this.horizontalPassFramebuffer = new ResizableFramebuffer(mc.displayWidth, mc.displayHeight, false);
      this.shadowMaskFramebuffer = new ResizableFramebuffer(mc.displayWidth, mc.displayHeight, true);
      this.lastShadowMode = "";
      this.shadowShader = new ResourceShaderProgram("vertex.vert", this.getFragmentShaderPath());
   }

   private String getFragmentShaderPath() {
      if (this.shadowMode.getSelectedValue().equals("Box")) {
         String str;
         if (this.customColor.getValue()) {
            str = "boxShadow2.glsl";
         } else {
            short s = 15295;
            str = "boxShadow.glsl";
         }

         return str;
      } else {
         return this.customColor.getValue() ? "alphaBlur2.glsl" : "alphaBlur.glsl";
      }
   }

   private String getShadowMode() {
      return this.shadowMode.getSelectedValue();
   }

   @Override
   public void onEnable() {
      this.shadowShader = new ResourceShaderProgram("vertex.vert", this.getFragmentShaderPath());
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
      JsonObject json2 = super.serialize(configSerializerProvider, json, unaryFunction);
      if (!mc.isCallingFromMinecraftThread()) {
         return json2;
      } else {
         this.shadowShader = new ResourceShaderProgram("vertex.vert", this.getFragmentShaderPath());
         return json2;
      }
   }

   @Override
   public void deserialize(ConfigSerializerProvider configSerializerProvider, JsonObject json, boolean flag, UnaryFunction unaryFunction) {
      super.deserialize(configSerializerProvider, json, flag, unaryFunction);
      if (mc.isCallingFromMinecraftThread()) {
         this.shadowShader = new ResourceShaderProgram("vertex.vert", this.getFragmentShaderPath());
      }
   }

   @Override
   public void onTick2() {
      String shadowMode2 = this.getShadowMode();
      if (this.lastCustomColorEnabled != this.customColor.getValue() || !this.lastShadowMode.equals(shadowMode2)) {
         this.shadowShader = new ResourceShaderProgram("vertex.vert", this.getFragmentShaderPath());
         this.lastShadowMode = shadowMode2;
      }

      this.lastCustomColorEnabled = this.customColor.getValue();
   }

   @Override
   public boolean needsImmediateRender(EntityLivingBase entity) {
      return this.shadowEntities.getValue();
   }

   @Override
   public void onRenderEntity(EventRenderEntity event) {
      if (this.shadowEntities.getValue() && (!ClientManagers.moduleManager.esp.isToggled() || !EspRenderModeOption.VANILLA.isSelected())) {
         EntityLivingBase entity = event.getEntity();
         if (this.entities.getTargetFilter().matches(entity)) {
            BlurShadowManager.enableShadowOnce();
            BlurShadowManager.disableNormalPass();
            EntityLivingBase entity2 = event.getEntity();
            RendererLivingEntity renderer = event.getRenderer();
            boolean flag = !entity.isRenderNameTag();
            RenderPassTask renderPassTask = shaderRenderPass -> {
               event.renderEntityModel(entity2, renderer, entity.lastTickPosX + (entity.posX - entity.lastTickPosX) * (double)mc.getTimer().renderPartialTicks, entity.lastTickPosY + (entity.posY - entity.lastTickPosY) * (double)mc.getTimer().renderPartialTicks, entity.lastTickPosZ + (entity.posZ - entity.lastTickPosZ) * (double)mc.getTimer().renderPartialTicks, true);
               BlurShadowManager.disableNormalPass();
            };
            BlurShadowManager.submitRenderTask(flag, renderPassTask);
         }
      }
   }

   public void bindShadowMaskFramebuffer() {
      if (ShaderPipeline.shaderPackLoaded) {
         FramebufferStack.pushFramebuffer();
      }

      BlurShadowManager.bindMask(this.shadowMaskFramebuffer, false, !this.shadowMaskDirty);
      this.shadowMaskDirty = true;
   }

   public void unbindShadowMaskFramebuffer() {
      if (ShaderPipeline.shaderPackLoaded) {
         FramebufferStack.popFramebuffer();
      } else {
         mc.getFramebuffer().bindFramebuffer(true);
      }
   }

   public void renderShadowOverlay(ScaledResolution sr) {
      if (!this.shadowMaskDirty || !Display.isActive()) {
         return;
      }

      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.enableAlpha();
      GlStateManager.alphaFunc(516, 0.0F);
      GlStateManager.disableBlend();
      GlStateManager.blendFunc(770, 771);
      GlStateManager.enableDepth();
      GlStateManager.enableTexture2D();
      GlStateManager.disableLighting();
      GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
      int previousMask = GlStateManager.getBoundTexture(1);
      float width = (float)sr.getScaledWidth_double();
      float height = (float)sr.getScaledHeight_double();
      this.shadowShader.bind();
      try {
         this.uploadShaderUniforms();
         this.horizontalPassFramebuffer.bindFramebuffer(true);
         this.horizontalPassFramebuffer.clearBoundFramebuffer();
         this.renderBlurPass(1.0F, 0.0F, this.shadowMaskFramebuffer, width, height);

         mc.getFramebuffer().bindFramebuffer(true);
         GlStateManager.bindTexture(1, this.shadowMaskFramebuffer.framebufferTexture);
         GlStateManager.enableBlend();
         this.renderBlurPass(0.0F, 1.0F, this.horizontalPassFramebuffer, width, height);
      } finally {
         this.shadowShader.unbind();
         GlStateManager.bindTexture(1, previousMask);
         GlStateManager.bindTexture(0);
         GlStateManager.alphaFunc(516, 0.2F);
         GlStateManager.disableAlpha();
         GlStateManager.disableBlend();
         this.shadowMaskDirty = false;
         GlStateManager.resetColor();
      }
   }

   private void renderBlurPass(float x, float y, Framebuffer input, float width, float height) {
      GL20.glUniform2f(this.shadowShader.getUniformLocation("direction"), x, y);
      input.bindFramebufferTexture();
      this.shadowShader.drawFullscreenQuad(width, height);
   }

   public void uploadShaderUniforms() {
      String str = "texelSize";
      GL20.glUniform2f(this.shadowShader.getUniformLocation(str), 1.0F / (float)mc.displayWidth, 1.0F / (float)mc.displayHeight);
      String str2 = "texture";
      GL20.glUniform1i(this.shadowShader.getUniformLocation(str2), 0);
      GL20.glUniform1i(this.shadowShader.getUniformLocation("mask"), 1);
      float value = (float)this.sigma.getValue();
      String shadowMode2 = this.getShadowMode();
      if (shadowMode2.equals("Box")) {
         String str3 = "radius";
         GL20.glUniform1f(this.shadowShader.getUniformLocation(str3), value);
         if (this.customColor.getValue()) {
            this.shadowColor.getColorInt((byte)0);
            String str4 = "startColor";
            GL20.glUniform3f(this.shadowShader.getUniformLocation(str4), this.shadowColor.getRedFloat(), this.shadowColor.getGreenFloat(), this.shadowColor.getBlueFloat());
         }
      } else if (shadowMode2.equals("Gaussian")) {
         String str5 = "sigma";
         GL20.glUniform1f(this.shadowShader.getUniformLocation(str5), value);
         if (this.customColor.getValue()) {
            this.shadowColor.getColorInt((byte)0);
            String str6 = "startColor";
            GL20.glUniform3f(this.shadowShader.getUniformLocation(str6), this.shadowColor.getRedFloat(), this.shadowColor.getGreenFloat(), this.shadowColor.getBlueFloat());
         }
      }
   }
}

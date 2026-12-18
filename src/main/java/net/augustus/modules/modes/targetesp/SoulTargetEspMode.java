package net.augustus.modules.modes.targetesp;

import java.awt.Color;
import net.augustus.modules.render.TargetESP;
import net.augustus.render.RenderUtil;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.utils.render.BlurShadowManager;
import net.augustus.utils.render.ShaderRenderPass;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

public class SoulTargetEspMode extends AbstractColoredTargetEspMode {
   private final DoubleValue soulSpeed;
   private final DoubleValue soulHeight;
   private final DoubleValue soulRadius;
   private final DoubleValue soulSpirals;

   public SoulTargetEspMode(TargetESP targetESP, SettingGroup doubleValue) {
      super(
         targetESP,
         doubleValue,
         "Soul",
         new Color(175, 225, 255, 150),
         new Color(255, 255, 255, 190)
      );
      this.soulSpeed = new DoubleValue(this.parentModule, "SoulSpeed", 1.0, 0.1, 3.0, 2, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
      this.soulHeight = new DoubleValue(this.parentModule, "SoulHeight", 1.8, 0.5, 4.0, 2, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
      this.soulRadius = new DoubleValue(this.parentModule, "SoulRadius", 0.25, 0.0, 1.5, 2, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
      this.soulSpirals = new DoubleValue(this.parentModule, "SoulSpirals", 3.0, 1.0, 5.0, 0, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
   }

   @Override
   public void updateEventSubscriptions() {
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void renderTargetEsp(EntityLivingBase entity) {
      TargetESP targetESP = (TargetESP)this.parentModule;
      BlurShadowManager.enableOneShotPass(
         targetESP.blurShadowSettings, targetESP.blurShadowSettings.isBlurActive(), targetESP.blurShadowSettings.isShadowActive()
      );
      BlurShadowManager.submitRenderTask(false, shaderRenderPass -> this.renderSoul(entity, shaderRenderPass));
   }

   private void renderSoul(EntityLivingBase entity, ShaderRenderPass shaderRenderPass) {
      TargetESP targetESP = (TargetESP)this.parentModule;
      float x = this.getInterpolatedRenderX(entity);
      float y = this.getInterpolatedRenderY(entity);
      float z = this.getInterpolatedRenderZ(entity);
      float time = (float)(System.currentTimeMillis() % 3600000L) / 1000.0F;
      float speed = (float)this.soulSpeed.getValue();
      double baseRadius = Math.max(0.2, (double)entity.width * 0.65 + this.soulRadius.getValue());
      float height = (float)this.soulHeight.getValue();
      int baseColor = this.getTargetColor(entity);
      int spirals = Math.max(1, (int)Math.round(this.soulSpirals.getValue()));
      GlStateManager.pushMatrix();
      GlStateManager.enableBlend();
      GlStateManager.blendFunc(770, 771);
      GlStateManager.disableTexture2D();
      GlStateManager.disableAlpha();
      GlStateManager.disableCull();
      GlStateManager.shadeModel(7425);
      GL11.glLineWidth(2.0F);

      for (int ring = 0; ring < 2; ring++) {
         double radius = baseRadius * (ring == 0 ? 1.0 : 1.35) * (1.0 + 0.05 * Math.sin((double)(time * speed * 2.0F + (float)ring)));
         float alpha = (ring == 0 ? 0.55F : 0.25F) * (0.7F + 0.3F * (float)Math.sin((double)(time * 3.0F + (float)ring)));
         int color = targetESP.blurShadowSettings.resolvePassColor(shaderRenderPass, baseColor);
         RenderUtil.setGlColorWithAlpha(color, alpha);
         GL11.glBegin(GL11.GL_LINE_LOOP);

         for (int i = 0; i < 48; i++) {
            double angle = Math.toRadians((double)i * 7.5) + (double)(time * 0.2F) * (ring == 0 ? 1.0 : -1.0);
            GL11.glVertex3d(
               (double)x + Math.cos(angle) * radius, (double)y + 0.03, (double)z + Math.sin(angle) * radius
            );
         }

         GL11.glEnd();
      }

      GL11.glLineWidth(2.4F);

      for (int s = 0; s < spirals; s++) {
         float phase = (float)(s * (Math.PI * 2.0) / (double)spirals);
         float direction = (s & 1) == 0 ? 1.0F : -1.0F;
         GL11.glBegin(GL11.GL_LINE_STRIP);
         int segments = 26;

         for (int i = 0; i <= segments; i++) {
            float t = (float)i / (float)segments;
            float angle = phase + direction * (time * speed * 0.9F + t * 4.2F);
            double radius = baseRadius
               * (0.85 + 0.25 * Math.sin((double)(t * 6.283F + time * speed * 2.2F + (float)s)))
               * (1.0 - 0.35 * (double)t);
            double vx = (double)x + Math.cos((double)angle) * radius;
            double vz = (double)z + Math.sin((double)angle) * radius;
            double vy = (double)y + 0.1 + (double)t * (double)height;
            float alpha = (1.0F - t) * (0.45F + 0.35F * (float)Math.sin((double)(time * speed * 4.0F + (float)s * 1.7F + t * 5.0F)));
            alpha = Math.max(0.0F, Math.min(0.85F, alpha));
            int color = targetESP.blurShadowSettings.resolvePassColor(shaderRenderPass, baseColor);
            RenderUtil.setGlColorWithAlpha(color, alpha);
            GL11.glVertex3d(vx, vy, vz);
         }

         GL11.glEnd();
      }

      GlStateManager.shadeModel(7424);
      GlStateManager.enableCull();
      GlStateManager.enableAlpha();
      GlStateManager.enableTexture2D();
      GlStateManager.disableBlend();
      GlStateManager.resetColor();
      GL11.glLineWidth(1.0F);
      GlStateManager.popMatrix();
   }
}

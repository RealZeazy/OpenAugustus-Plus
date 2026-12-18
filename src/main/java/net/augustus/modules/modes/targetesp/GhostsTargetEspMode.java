package net.augustus.modules.modes.targetesp;

import java.awt.Color;
import net.augustus.modules.render.TargetESP;
import net.augustus.render.RenderUtil;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.utils.render.BlurShadowManager;
import net.augustus.utils.render.ColorUtil;
import net.augustus.utils.render.ShaderRenderPass;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.EntityLivingBase;
import org.lwjgl.opengl.GL11;

public class GhostsTargetEspMode extends AbstractColoredTargetEspMode {
   private static final int CIRCLE_SEGMENTS = 20;
   private static final double[] CIRCLE_COS = new double[CIRCLE_SEGMENTS + 1];
   private static final double[] CIRCLE_SIN = new double[CIRCLE_SEGMENTS + 1];
   private final DoubleValue ghostSpeed;
   private final DoubleValue ghostRadius;
   private final DoubleValue ghostCount;
   private final DoubleValue ghostTrailLength;
   private final DoubleValue ghostSize;

   private double[] scratch = new double[3];
   private double[] head = new double[3];
   private double[] trailBuffer = new double[3 * 16];
   private double[] sideBuffer = new double[3 * 16];

   public GhostsTargetEspMode(TargetESP targetESP, SettingGroup group) {
      super(targetESP, group, "Ghosts", new Color(150, 220, 255, 210), new Color(255, 255, 255, 235));
      this.ghostSpeed = new DoubleValue(this.parentModule, "GhostsSpeed", 1.0, 0.2, 3.0, 2, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
      this.ghostRadius = new DoubleValue(this.parentModule, "GhostsRadius", 0.35, 0.0, 1.5, 2, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
      this.ghostCount = new DoubleValue(this.parentModule, "GhostsCount", 3.0, 1.0, 6.0, 0, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
      this.ghostTrailLength = new DoubleValue(this.parentModule, "GhostsTrailLength", 20.0, 4.0, 40.0, 0, this.modeSetting)
         .visibleWhen(() -> this.isSelected());
      this.ghostSize = new DoubleValue(this.parentModule, "GhostsSize", 0.11, 0.04, 0.30, 2, this.modeSetting)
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
      if (entity == null || mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      TargetESP targetESP = (TargetESP)this.parentModule;
      BlurShadowManager.enableOneShotPass(
         targetESP.blurShadowSettings, targetESP.blurShadowSettings.isBlurActive(), targetESP.blurShadowSettings.isShadowActive()
      );
      BlurShadowManager.submitRenderTask(false, shaderRenderPass -> this.renderGhosts(entity, shaderRenderPass));
   }

   private void renderGhosts(EntityLivingBase entity, ShaderRenderPass shaderRenderPass) {
      if (entity == null || mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      TargetESP targetESP = (TargetESP)this.parentModule;
      float x = this.getInterpolatedRenderX(entity);
      float y = this.getInterpolatedRenderY(entity);
      float z = this.getInterpolatedRenderZ(entity);
      float time = (float)(System.currentTimeMillis() % 3600000L) / 1000.0F;
      float speed = (float)this.ghostSpeed.getValue();
      double baseRadius = Math.max(0.3, (double)entity.width * 0.85 + this.ghostRadius.getValue());
      float size = (float)this.ghostSize.getValue();
      int count = Math.max(1, (int)Math.round(this.ghostCount.getValue()));
      int samples = Math.max(12, (int)Math.round(this.ghostTrailLength.getValue() * 1.6));
      int baseColor = this.getTargetColor(entity);
      int color = targetESP.blurShadowSettings
         .resolvePassColor(shaderRenderPass, ColorUtil.resolvePassColor(shaderRenderPass, baseColor));
      this.ensureCapacity(samples);
      GlStateManager.pushMatrix();
      GlStateManager.enableBlend();
      GlStateManager.blendFunc(770, 771);
      GlStateManager.disableTexture2D();
      GlStateManager.disableAlpha();
      GlStateManager.disableCull();
      GlStateManager.shadeModel(7425);

      for (int g = 0; g < count; g++) {
         double seed = count > 1 ? (double)g / (double)count : 0.0;
         double angleSeed = seed * Math.PI * 2.0;
         double radiusScale = 0.80 + 0.22 * Math.sin(angleSeed * 1.7 + 0.6) + 0.10 * seed;
         double centerY = (double)y + (double)entity.height * (0.50 + 0.20 * Math.sin(angleSeed + 1.3));
         double heightOffset = (double)entity.height * 0.12 * Math.sin(angleSeed * 2.1 + 0.4);
         double tiltX = 0.28 + 0.58 * Math.sin(angleSeed + 0.35);
         double tiltZ = 0.20 + 0.42 * Math.cos(angleSeed * 0.9 + 0.7);
         double direction = (g & 1) == 0 ? 1.0 : -1.0;
         double orbitSpeed = direction * speed * (0.85 + 0.25 * seed);
         double phase = angleSeed + 0.35 * Math.sin((double)time * 0.35 + angleSeed);
         double trailStep = 0.040 * (0.72 + 0.28 * (double)speed) * (0.9 + 0.2 * seed);

         for (int k = 0; k <= samples; k++) {
            double t = (double)time - trailStep * (double)k;
            this.computeGhost(
               this.scratch, t, phase, orbitSpeed, tiltX, tiltZ, radiusScale, centerY, heightOffset, x, z, baseRadius, angleSeed
            );
            int idx = k * 3;
            this.trailBuffer[idx] = this.scratch[0];
            this.trailBuffer[idx + 1] = this.scratch[1];
            this.trailBuffer[idx + 2] = this.scratch[2];
         }

         this.computeSideVectors(samples);
         this.head[0] = this.trailBuffer[0];
         this.head[1] = this.trailBuffer[1];
         this.head[2] = this.trailBuffer[2];
         this.drawRibbon(color, samples, size * 3.8F, 0.20F, 0.10F);
         this.drawRibbon(color, samples, size * 1.25F, 0.55F, 0.18F);
         GlStateManager.pushMatrix();
         GlStateManager.translate(this.head[0], this.head[1], this.head[2]);
         GlStateManager.rotate(-mc.getRenderManager().playerViewY, 0.0F, 1.0F, 0.0F);
         GlStateManager.rotate(
            mc.gameSettings.thirdPersonView == 2 ? -mc.getRenderManager().playerViewX : mc.getRenderManager().playerViewX,
            1.0F,
            0.0F,
            0.0F
         );
         float pulse = 1.0F + 0.08F * (float)Math.sin((double)time * 4.5 + phase * 1.7);
         float scale = size * pulse;
         GlStateManager.scale(scale, scale, scale);
         this.drawSoftCircle(color, 3.6F, 0.14F);
         this.drawSoftCircle(color, 1.7F, 0.55F);
         GlStateManager.popMatrix();
      }

      GlStateManager.shadeModel(7424);
      GlStateManager.enableCull();
      GlStateManager.enableAlpha();
      GlStateManager.enableTexture2D();
      GlStateManager.disableBlend();
      GlStateManager.resetColor();
      GlStateManager.popMatrix();
   }

   private void ensureCapacity(int samples) {
      int needed = (samples + 1) * 3;
      if (this.trailBuffer.length < needed) {
         this.trailBuffer = new double[needed];
      }

      if (this.sideBuffer.length < needed) {
         this.sideBuffer = new double[needed];
      }
   }

   private void computeSideVectors(int samples) {
      for (int k = 0; k <= samples; k++) {
         int idx = k * 3;
         double px = this.trailBuffer[idx];
         double py = this.trailBuffer[idx + 1];
         double pz = this.trailBuffer[idx + 2];
         int prevIdx = Math.max(0, k - 1) * 3;
         int nextIdx = Math.min(samples, k + 1) * 3;
         double tx = this.trailBuffer[nextIdx] - this.trailBuffer[prevIdx];
         double ty = this.trailBuffer[nextIdx + 1] - this.trailBuffer[prevIdx + 1];
         double tz = this.trailBuffer[nextIdx + 2] - this.trailBuffer[prevIdx + 2];
         double tLen = Math.sqrt(tx * tx + ty * ty + tz * tz);
         if (tLen < 1.0E-6) {
            this.sideBuffer[idx] = 1.0;
            this.sideBuffer[idx + 1] = 0.0;
            this.sideBuffer[idx + 2] = 0.0;
            continue;
         }

         tx /= tLen;
         ty /= tLen;
         tz /= tLen;
         double camLen = Math.sqrt(px * px + py * py + pz * pz);
         double cx = camLen > 1.0E-6 ? -px / camLen : 0.0;
         double cy = camLen > 1.0E-6 ? -py / camLen : 0.0;
         double cz = camLen > 1.0E-6 ? -pz / camLen : 1.0;
         double sx = ty * cz - tz * cy;
         double sy = tz * cx - tx * cz;
         double sz = tx * cy - ty * cx;
         double sLen = Math.sqrt(sx * sx + sy * sy + sz * sz);
         if (sLen < 1.0E-4) {
            sx = ty;
            sy = -tx;
            sz = 0.0;
            sLen = Math.sqrt(sx * sx + sy * sy);
            if (sLen < 1.0E-4) {
               sx = 1.0;
               sy = 0.0;
               sz = 0.0;
               sLen = 1.0;
            }
         }

         this.sideBuffer[idx] = sx / sLen;
         this.sideBuffer[idx + 1] = sy / sLen;
         this.sideBuffer[idx + 2] = sz / sLen;
      }
   }

   private void drawRibbon(int color, int samples, float halfWidthScale, float alphaScale, double headTaper) {
      GL11.glBegin(GL11.GL_TRIANGLE_STRIP);

      for (int k = 0; k <= samples; k++) {
         int idx = k * 3;
         double px = this.trailBuffer[idx];
         double py = this.trailBuffer[idx + 1];
         double pz = this.trailBuffer[idx + 2];
         double fade = 1.0 - (double)k / (double)samples;
         double width = (double)halfWidthScale * (headTaper + (1.0 - headTaper) * Math.pow(fade, 0.8));
         RenderUtil.setGlColorWithAlpha(color, 0.0F);
         GL11.glVertex3d(
            px - this.sideBuffer[idx] * width,
            py - this.sideBuffer[idx + 1] * width,
            pz - this.sideBuffer[idx + 2] * width
         );
         RenderUtil.setGlColorWithAlpha(color, (float)((double)alphaScale * Math.pow(fade, 1.35)));
         GL11.glVertex3d(px, py, pz);
      }

      GL11.glEnd();
      GL11.glBegin(GL11.GL_TRIANGLE_STRIP);

      for (int k = 0; k <= samples; k++) {
         int idx = k * 3;
         double px = this.trailBuffer[idx];
         double py = this.trailBuffer[idx + 1];
         double pz = this.trailBuffer[idx + 2];
         double fade = 1.0 - (double)k / (double)samples;
         double width = (double)halfWidthScale * (headTaper + (1.0 - headTaper) * Math.pow(fade, 0.8));
         RenderUtil.setGlColorWithAlpha(color, (float)((double)alphaScale * Math.pow(fade, 1.35)));
         GL11.glVertex3d(px, py, pz);
         RenderUtil.setGlColorWithAlpha(color, 0.0F);
         GL11.glVertex3d(
            px + this.sideBuffer[idx] * width,
            py + this.sideBuffer[idx + 1] * width,
            pz + this.sideBuffer[idx + 2] * width
         );
      }

      GL11.glEnd();
   }

   private void computeGhost(
      double[] out,
      double time,
      double phase,
      double orbitSpeed,
      double tiltX,
      double tiltZ,
      double radiusScale,
      double centerY,
      double heightOffset,
      float x,
      float z,
      double baseRadius,
      double angleSeed
   ) {
      double angle = phase + time * orbitSpeed;
      double radius = baseRadius * radiusScale;
      double wobble = 1.0 + 0.07 * Math.sin(angle * 2.0 + angleSeed);
      double px = Math.cos(angle) * radius * wobble;
      double pz = Math.sin(angle) * radius * wobble;
      double py = Math.sin(angle * 2.0 + phase) * radius * 0.14;
      double y1 = py * Math.cos(tiltX) - pz * Math.sin(tiltX);
      double z1 = py * Math.sin(tiltX) + pz * Math.cos(tiltX);
      double x2 = px * Math.cos(tiltZ) - y1 * Math.sin(tiltZ);
      double y2 = px * Math.sin(tiltZ) + y1 * Math.cos(tiltZ);
      out[0] = (double)x + x2;
      out[1] = centerY + heightOffset + y2;
      out[2] = (double)z + z1;
   }

   private void drawSoftCircle(int color, float radius, float alpha) {
      GL11.glBegin(GL11.GL_TRIANGLE_FAN);
      RenderUtil.setGlColorWithAlpha(color, alpha);
      GL11.glVertex3d(0.0, 0.0, 0.0);
      RenderUtil.setGlColorWithAlpha(color, 0.0F);

      for (int i = 0; i <= CIRCLE_SEGMENTS; i++) {
         GL11.glVertex3d(CIRCLE_COS[i] * (double)radius, CIRCLE_SIN[i] * (double)radius, 0.0);
      }

      GL11.glEnd();
   }

   static {
      for (int i = 0; i <= CIRCLE_SEGMENTS; i++) {
         double angle = (double)i * (Math.PI * 2.0) / (double)CIRCLE_SEGMENTS;
         CIRCLE_COS[i] = Math.cos(angle);
         CIRCLE_SIN[i] = Math.sin(angle);
      }
   }
}

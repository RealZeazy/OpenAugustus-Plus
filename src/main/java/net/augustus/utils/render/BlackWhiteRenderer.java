package net.augustus.utils.render;

import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import net.augustus.utils.shader.ResourceShaderProgram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

public final class BlackWhiteRenderer {
   public static final int STENCIL_PLAYERS = 1;
   public static final int STENCIL_MOB = 2;
   public static final int STENCIL_SELF = 4;
   public static final int STENCIL_HAND = 8;
   private static final IntBuffer VIEWPORT_BUFFER = BufferUtils.createIntBuffer(16);
   private static final IntBuffer SCISSOR_BUFFER = BufferUtils.createIntBuffer(16);
   private static final int[] SINGLE_STENCIL_REF = new int[1];
   private static ResourceShaderProgram shader;
   private static boolean shaderUnavailable;
   private static int uniformTexture = -1;
   private static int uniformSaturation = -1;
   private static int uniformContrast = -1;
   private static int uniformBrightness = -1;
   private static int uniformInvert = -1;
   private static int textureId = -1;
   private static int textureWidth = -1;
   private static int textureHeight = -1;

   private BlackWhiteRenderer() {
   }

   public static void beginStencilMask(int value) {
      GL11.glEnable(GL11.GL_STENCIL_TEST);
      GL11.glStencilMask(255);
      GL11.glStencilFunc(GL11.GL_ALWAYS, value, 255);
      GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
   }

   public static void endStencilMask() {
      GL11.glDisable(GL11.GL_STENCIL_TEST);
      GL11.glStencilMask(255);
      GL11.glStencilFunc(GL11.GL_ALWAYS, 0, 255);
      GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
   }

   public static void apply(float saturation, float contrast, float brightness, boolean invert) {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null) {
         return;
      }

      applyRegion(saturation, contrast, brightness, invert, 0, 0, mc.displayWidth, mc.displayHeight);
   }

   public static void applyRegion(float saturation, float contrast, float brightness, boolean invert, int x, int y, int width, int height) {
      applyRegionInternal(saturation, contrast, brightness, invert, x, y, width, height, false, GL11.GL_EQUAL, (int[])null, 0, 0);
   }

   public static void applyWithStencil(
      float saturation, float contrast, float brightness, boolean invert, int stencilRef, int stencilMask
   ) {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null) {
         return;
      }

      SINGLE_STENCIL_REF[0] = stencilRef;
      applyRegionInternal(
         saturation,
         contrast,
         brightness,
         invert,
         0,
         0,
         mc.displayWidth,
         mc.displayHeight,
         true,
         GL11.GL_EQUAL,
         SINGLE_STENCIL_REF,
         1,
         stencilMask
      );
   }

   public static void applyWithStencils(
      float saturation, float contrast, float brightness, boolean invert, int[] stencilRefs, int stencilRefCount, int stencilMask
   ) {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null || stencilRefs == null || stencilRefCount <= 0) {
         return;
      }

      applyRegionInternal(
         saturation,
         contrast,
         brightness,
         invert,
         0,
         0,
         mc.displayWidth,
         mc.displayHeight,
         true,
         GL11.GL_EQUAL,
         stencilRefs,
         stencilRefCount,
         stencilMask
      );
   }

   private static void applyRegionInternal(
      float saturation,
      float contrast,
      float brightness,
      boolean invert,
      int x,
      int y,
      int width,
      int height,
      boolean useStencil,
      int stencilFunc,
      int[] stencilRefs,
      int stencilRefCount,
      int stencilMask
   ) {
      Minecraft mc = Minecraft.getMinecraft();
      if (mc == null || !OpenGlHelper.shadersSupported || shaderUnavailable) {
         return;
      }

      int fbWidth = mc.displayWidth;
      int fbHeight = mc.displayHeight;
      if (fbWidth <= 0 || fbHeight <= 0 || width <= 0 || height <= 0) {
         return;
      }

      int clipX = Math.max(0, Math.min(fbWidth, x));
      int clipY = Math.max(0, Math.min(fbHeight, y));
      int clipW = Math.max(0, Math.min(fbWidth - clipX, width));
      int clipH = Math.max(0, Math.min(fbHeight - clipY, height));
      if (clipW <= 0 || clipH <= 0) {
         return;
      }

      if (shader == null) {
         try {
            shader = new ResourceShaderProgram("vertex.vert", "blackWhite.glsl");
            if (shader.getUniformLocation("texture") < 0 && shader.getUniformLocation("saturation") < 0) {
               shaderUnavailable = true;
               shader = null;
               return;
            }

            uniformTexture = shader.getUniformLocation("texture");
            uniformSaturation = shader.getUniformLocation("saturation");
            uniformContrast = shader.getUniformLocation("contrast");
            uniformBrightness = shader.getUniformLocation("brightness");
            uniformInvert = shader.getUniformLocation("invert");
         } catch (Throwable ignored) {
            shaderUnavailable = true;
            shader = null;
            return;
         }
      }

      int previousActiveTextureUnit = GlStateManager.getActiveTextureUnit();
      GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
      int previousBoundTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
      ensureTexture(fbWidth, fbHeight);
      if (textureId == -1) {
         GlStateManager.setActiveTexture(previousActiveTextureUnit);
         return;
      }
      boolean depthTest = GlStateManager.isDepthEnabled();
      boolean depthMask = GlStateManager.isDepthMaskEnabled();
      boolean blend = GlStateManager.isBlendEnabled();
      boolean alphaTest = GlStateManager.isAlphaEnabled();
      boolean texture2D = GlStateManager.isTexture2DEnabled();
      boolean lighting = GlStateManager.isLightingEnabled();
      boolean cull = GlStateManager.isCullEnabled();
      boolean scissorTest = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      boolean stencilTest = GL11.glIsEnabled(GL11.GL_STENCIL_TEST);
      int previousStencilFunc = GL11.glGetInteger(GL11.GL_STENCIL_FUNC);
      int previousStencilRef = GL11.glGetInteger(GL11.GL_STENCIL_REF);
      int previousStencilValueMask = GL11.glGetInteger(GL11.GL_STENCIL_VALUE_MASK);
      int previousStencilWriteMask = GL11.glGetInteger(GL11.GL_STENCIL_WRITEMASK);
      int previousStencilFail = GL11.glGetInteger(GL11.GL_STENCIL_FAIL);
      int previousStencilPassDepthFail = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_FAIL);
      int previousStencilPassDepthPass = GL11.glGetInteger(GL11.GL_STENCIL_PASS_DEPTH_PASS);
      VIEWPORT_BUFFER.clear();
      GL11.glGetIntegerv(GL11.GL_VIEWPORT, VIEWPORT_BUFFER);
      if (scissorTest) {
         SCISSOR_BUFFER.clear();
         GL11.glGetIntegerv(GL11.GL_SCISSOR_BOX, SCISSOR_BUFFER);
      }

      GlStateManager.matrixMode(GL11.GL_PROJECTION);
      GlStateManager.pushMatrix();
      GlStateManager.loadIdentity();
      GlStateManager.ortho(0.0, (double)fbWidth, (double)fbHeight, 0.0, -1.0, 1.0);
      GlStateManager.matrixMode(GL11.GL_MODELVIEW);
      GlStateManager.pushMatrix();
      GlStateManager.loadIdentity();

      try {
         GlStateManager.bindTexture(textureId);
         GlStateManager.disableDepth();
         GlStateManager.depthMask(false);
         GlStateManager.disableBlend();
         GlStateManager.disableAlpha();
         GlStateManager.disableLighting();
         GlStateManager.disableCull();
         GlStateManager.enableTexture2D();
         GlStateManager.viewport(0, 0, fbWidth, fbHeight);
         GL11.glCopyTexSubImage2D(GL11.GL_TEXTURE_2D, 0, 0, 0, 0, 0, fbWidth, fbHeight);

         GL11.glEnable(GL11.GL_SCISSOR_TEST);
         GL11.glScissor(clipX, clipY, clipW, clipH);
         shader.bind();
         GL20.glUniform1i(uniformTexture, 0);
         GL20.glUniform1f(uniformSaturation, clamp(saturation, 0.0F, 1.0F));
         GL20.glUniform1f(uniformContrast, Math.max(0.1F, contrast));
         GL20.glUniform1f(uniformBrightness, Math.max(0.0F, brightness));
         GL20.glUniform1f(uniformInvert, invert ? 1.0F : 0.0F);
         if (useStencil) {
            GL11.glEnable(GL11.GL_STENCIL_TEST);
            GL11.glStencilMask(0);
            GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
            int passes = stencilRefs != null ? Math.min(stencilRefCount, stencilRefs.length) : 0;
            for (int pass = 0; pass < passes; pass++) {
               GL11.glStencilFunc(stencilFunc, stencilRefs[pass], stencilMask);
               shader.drawFullscreenQuad((float)fbWidth, (float)fbHeight);
            }
         } else {
            GL11.glDisable(GL11.GL_STENCIL_TEST);
            shader.drawFullscreenQuad((float)fbWidth, (float)fbHeight);
         }
      } catch (Throwable ignored) {
      } finally {
         if (shader != null) {
            try {
               shader.unbind();
            } catch (Throwable ignored) {
            }
         }

         GL11.glStencilMask(previousStencilWriteMask);
         GL11.glStencilFunc(previousStencilFunc, previousStencilRef, previousStencilValueMask);
         GL11.glStencilOp(previousStencilFail, previousStencilPassDepthFail, previousStencilPassDepthPass);
         if (stencilTest) {
            GL11.glEnable(GL11.GL_STENCIL_TEST);
         } else {
            GL11.glDisable(GL11.GL_STENCIL_TEST);
         }

         GlStateManager.bindTexture(previousBoundTexture);
         if (texture2D) {
            GlStateManager.enableTexture2D();
         } else {
            GlStateManager.disableTexture2D();
         }

         if (depthTest) {
            GlStateManager.enableDepth();
         } else {
            GlStateManager.disableDepth();
         }

         GlStateManager.depthMask(depthMask);
         if (blend) {
            GlStateManager.enableBlend();
         } else {
            GlStateManager.disableBlend();
         }

         if (alphaTest) {
            GlStateManager.enableAlpha();
         } else {
            GlStateManager.disableAlpha();
         }

         if (lighting) {
            GlStateManager.enableLighting();
         } else {
            GlStateManager.disableLighting();
         }

         if (cull) {
            GlStateManager.enableCull();
         } else {
            GlStateManager.disableCull();
         }

         GlStateManager.setActiveTexture(previousActiveTextureUnit);
         GlStateManager.matrixMode(GL11.GL_PROJECTION);
         GlStateManager.popMatrix();
         GlStateManager.matrixMode(GL11.GL_MODELVIEW);
         GlStateManager.popMatrix();
         GlStateManager.viewport(
            VIEWPORT_BUFFER.get(0), VIEWPORT_BUFFER.get(1), VIEWPORT_BUFFER.get(2), VIEWPORT_BUFFER.get(3)
         );
         if (scissorTest) {
            GL11.glEnable(GL11.GL_SCISSOR_TEST);
            GL11.glScissor(
               SCISSOR_BUFFER.get(0), SCISSOR_BUFFER.get(1), SCISSOR_BUFFER.get(2), SCISSOR_BUFFER.get(3)
            );
         } else {
            GL11.glDisable(GL11.GL_SCISSOR_TEST);
         }
      }
   }

   private static float clamp(float value, float min, float max) {
      return value < min ? min : (value > max ? max : value);
   }

   private static void ensureTexture(int width, int height) {
      if (textureId == -1) {
         textureId = GL11.glGenTextures();
      }

      if (textureWidth == width && textureHeight == height) {
         return;
      }

      GlStateManager.bindTexture(textureId);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL11.GL_CLAMP);
      GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL11.GL_CLAMP);
      GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA, width, height, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer)null);
      textureWidth = width;
      textureHeight = height;
   }
}

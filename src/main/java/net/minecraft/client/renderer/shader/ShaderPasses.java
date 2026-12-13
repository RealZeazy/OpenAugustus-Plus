package net.minecraft.client.renderer.shader;

import java.nio.IntBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ItemRenderer;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.culling.ClippingHelper;
import net.minecraft.client.renderer.culling.ClippingHelperShadow;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.entity.Entity;
import net.minecraft.tileentity.TileEntityEndPortal;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.EXTFramebufferObject;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

public class ShaderPasses {
   private static final ResourceLocation END_PORTAL_TEXTURE = new ResourceLocation("textures/entity/end_portal.png");

   public static void beaconBeamBegin() {
      ShaderPipeline.useProgram(ShaderPipeline.ProgramBeaconBeam);
   }

   public static void beaconBeamDraw2() {
      GlStateManager.disableBlend();
   }

   public static void endBlockDamage() {
      if (ShaderPipeline.isRenderingWorld) {
         GlStateManager.depthMask(true);
         ShaderPipeline.useProgram(ShaderPipeline.ProgramTexturedLit);
      }
   }

   public static void setupArrayPointersVbo() {
      GL11.glVertexPointer(3, 5126, 56, 0L);
      GL11.glColorPointer(4, 5121, 56, 12L);
      GL11.glTexCoordPointer(2, 5126, 56, 16L);
      OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
      GL11.glTexCoordPointer(2, 5122, 56, 24L);
      OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
      GL11.glNormalPointer(5120, 56, 28L);
      GL20.glVertexAttribPointer(ShaderPipeline.midTexCoordAttrib, 2, 5126, false, 56, 32L);
      GL20.glVertexAttribPointer(ShaderPipeline.tangentAttrib, 4, 5122, false, 56, 40L);
      GL20.glVertexAttribPointer(ShaderPipeline.entityAttrib, 3, 5122, false, 56, 48L);
   }

   public static void beginBlockDamage() {
      if (ShaderPipeline.isRenderingWorld) {
         ShaderPipeline.useProgram(ShaderPipeline.ProgramDamagedBlock);
         if (ShaderPipeline.ProgramDamagedBlock.getId() == ShaderPipeline.ProgramTerrain.getId()) {
            ShaderPipeline.setDrawBuffers(ShaderPipeline.drawBuffersColorAtt0);
            GlStateManager.depthMask(false);
         }
      }
   }

   public static void renderEnchantedGlintEnd() {
      if (ShaderPipeline.isRenderingWorld) {
         if (ShaderPipeline.isRenderingFirstPersonHand() && ShaderPipeline.isRenderBothHands()) {
            ShaderPipeline.useProgram(ShaderPipeline.ProgramHand);
         } else {
            ShaderPipeline.useProgram(ShaderPipeline.ProgramEntities);
         }
      } else {
         ShaderPipeline.useProgram(ShaderPipeline.ProgramNone);
      }
   }

   public static void postRenderChunkLayer(EnumWorldBlockLayer enumWorldBlockLayer) {
      if (OpenGlHelper.useVbo()) {
         GL11.glDisableClientState(32885);
         GL20.glDisableVertexAttribArray(ShaderPipeline.midTexCoordAttrib);
         GL20.glDisableVertexAttribArray(ShaderPipeline.tangentAttrib);
         GL20.glDisableVertexAttribArray(ShaderPipeline.entityAttrib);
      }

      if (ShaderPipeline.isRenderBackFace(enumWorldBlockLayer)) {
         GlStateManager.enableCull();
      }
   }

   public static void renderFPOverlay(EntityRenderer entityRenderer, float f, int n) {
      if (!ShaderPipeline.isShadowPass) {
         ShaderPipeline.beginFPOverlay();
         entityRenderer.renderHand(f, n, false, true, false);
         ShaderPipeline.endFPOverlay();
      }
   }

   public static void renderShadowMap(EntityRenderer entityRenderer, int n, float f, long l) {
      if (ShaderPipeline.usedShadowDepthBuffers > 0 && --ShaderPipeline.shadowPassCounter <= 0) {
         Minecraft minecraft = Minecraft.getMinecraft();
         minecraft.mcProfiler.endStartSection("shadow pass");
         RenderGlobal renderGlobal = minecraft.renderGlobal;
         ShaderPipeline.isShadowPass = true;
         ShaderPipeline.shadowPassCounter = ShaderPipeline.shadowPassInterval;
         ShaderPipeline.preShadowPassThirdPersonView = minecraft.gameSettings.thirdPersonView;
         minecraft.gameSettings.thirdPersonView = 1;
         ShaderPipeline.checkGLError("pre shadow");
         GL11.glMatrixMode(5889);
         GL11.glPushMatrix();
         GL11.glMatrixMode(5888);
         GL11.glPushMatrix();
         minecraft.mcProfiler.endStartSection("shadow clear");
         EXTFramebufferObject.glBindFramebufferEXT(36160, ShaderPipeline.sfb);
         ShaderPipeline.checkGLError("shadow bind sfb");
         minecraft.mcProfiler.endStartSection("shadow camera");
         entityRenderer.setupCameraTransform(f, 2);
         ShaderPipeline.setCameraShadow(f);
         ShaderPipeline.checkGLError("shadow camera");
         ShaderPipeline.useProgram(ShaderPipeline.ProgramShadow);
         GL20.glDrawBuffers(ShaderPipeline.sfbDrawBuffers);
         ShaderPipeline.checkGLError("shadow drawbuffers");
         GL11.glReadBuffer(0);
         ShaderPipeline.checkGLError("shadow readbuffer");
         EXTFramebufferObject.glFramebufferTexture2DEXT(36160, 36096, 3553, ShaderPipeline.sfbDepthTextures.get(0), 0);
         if (ShaderPipeline.usedShadowColorBuffers != 0) {
            EXTFramebufferObject.glFramebufferTexture2DEXT(36160, 36064, 3553, ShaderPipeline.sfbColorTextures.get(0), 0);
         }

         ShaderPipeline.checkFramebufferStatus("shadow fb");
         GL11.glClearColor(1.0F, 1.0F, 1.0F, 1.0F);
         GL11.glClear(ShaderPipeline.usedShadowColorBuffers != 0 ? 16640 : 256);
         ShaderPipeline.checkGLError("shadow clear");
         minecraft.mcProfiler.endStartSection("shadow frustum");
         ClippingHelper instance = ClippingHelperShadow.getInstance();
         minecraft.mcProfiler.endStartSection("shadow culling");
         Frustum frustum = new Frustum(instance);
         Entity renderViewEntity = minecraft.getRenderViewEntity();
         frustum.setPosition(renderViewEntity.lastTickPosX + (renderViewEntity.posX - renderViewEntity.lastTickPosX) * (double)f, renderViewEntity.lastTickPosY + (renderViewEntity.posY - renderViewEntity.lastTickPosY) * (double)f, renderViewEntity.lastTickPosZ + (renderViewEntity.posZ - renderViewEntity.lastTickPosZ) * (double)f);
         GlStateManager.shadeModel(7425);
         GlStateManager.enableDepth();
         GlStateManager.depthFunc(515);
         GlStateManager.depthMask(true);
         GlStateManager.colorMask(true, true, true, true);
         GlStateManager.disableCull();
         minecraft.mcProfiler.endStartSection("shadow prepareterrain");
         minecraft.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
         minecraft.mcProfiler.endStartSection("shadow setupterrain");
         int n2 = 0;
         n2 = entityRenderer.frameCount++;
         renderGlobal.setupTerrain(renderViewEntity, (double)f, frustum, n2, minecraft.thePlayer.isSpectator());
         minecraft.mcProfiler.endStartSection("shadow updatechunks");
         minecraft.mcProfiler.endStartSection("shadow terrain");
         GlStateManager.matrixMode(5888);
         GlStateManager.pushMatrix();
         GlStateManager.disableAlpha();
         renderGlobal.renderBlockLayer(EnumWorldBlockLayer.SOLID, (double)f, 2, renderViewEntity);
         ShaderPipeline.checkGLError("shadow terrain solid");
         GlStateManager.enableAlpha();
         renderGlobal.renderBlockLayer(EnumWorldBlockLayer.CUTOUT_MIPPED, (double)f, 2, renderViewEntity);
         ShaderPipeline.checkGLError("shadow terrain cutoutmipped");
         minecraft.getTextureManager().getTexture(TextureMap.locationBlocksTexture).setBlurMipmap(false, false);
         renderGlobal.renderBlockLayer(EnumWorldBlockLayer.CUTOUT, (double)f, 2, renderViewEntity);
         ShaderPipeline.checkGLError("shadow terrain cutout");
         minecraft.getTextureManager().getTexture(TextureMap.locationBlocksTexture).restoreLastBlurMipmap();
         GlStateManager.shadeModel(7424);
         GlStateManager.alphaFunc(516, 0.1F);
         GlStateManager.matrixMode(5888);
         GlStateManager.popMatrix();
         GlStateManager.pushMatrix();
         minecraft.mcProfiler.endStartSection("shadow entities");
         renderGlobal.renderEntities(renderViewEntity, frustum, f);
         ShaderPipeline.checkGLError("shadow entities");
         GlStateManager.matrixMode(5888);
         GlStateManager.popMatrix();
         GlStateManager.depthMask(true);
         GlStateManager.disableBlend();
         GlStateManager.enableCull();
         GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
         GlStateManager.alphaFunc(516, 0.1F);
         if (ShaderPipeline.usedShadowDepthBuffers >= 2) {
            GlStateManager.setActiveTexture(33989);
            ShaderPipeline.checkGLError("pre copy shadow depth");
            GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, ShaderPipeline.shadowMapWidth, ShaderPipeline.shadowMapHeight);
            ShaderPipeline.checkGLError("copy shadow depth");
            GlStateManager.setActiveTexture(33984);
         }

         GlStateManager.disableBlend();
         GlStateManager.depthMask(true);
         minecraft.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
         GlStateManager.shadeModel(7425);
         ShaderPipeline.checkGLError("shadow pre-translucent");
         GL20.glDrawBuffers(ShaderPipeline.sfbDrawBuffers);
         ShaderPipeline.checkGLError("shadow drawbuffers pre-translucent");
         ShaderPipeline.checkFramebufferStatus("shadow pre-translucent");
         if (ShaderPipeline.isShadowTranslucent()) {
            minecraft.mcProfiler.endStartSection("shadow translucent");
            renderGlobal.renderBlockLayer(EnumWorldBlockLayer.TRANSLUCENT, (double)f, 2, renderViewEntity);
            ShaderPipeline.checkGLError("shadow translucent");
         }

         GlStateManager.shadeModel(7424);
         GlStateManager.depthMask(true);
         GlStateManager.enableCull();
         GlStateManager.disableBlend();
         GL11.glFlush();
         ShaderPipeline.checkGLError("shadow flush");
         ShaderPipeline.isShadowPass = false;
         minecraft.gameSettings.thirdPersonView = ShaderPipeline.preShadowPassThirdPersonView;
         minecraft.mcProfiler.endStartSection("shadow postprocess");
         if (ShaderPipeline.hasGlGenMipmap) {
            if (ShaderPipeline.usedShadowDepthBuffers >= 1) {
               if (ShaderPipeline.shadowMipmapEnabled[0]) {
                  GlStateManager.setActiveTexture(33988);
                  GlStateManager.bindTexture(ShaderPipeline.sfbDepthTextures.get(0));
                  GL30.glGenerateMipmap(3553);
                  GL11.glTexParameteri(3553, 10241, ShaderPipeline.shadowFilterNearest[0] ? 9984 : 9987);
               }

               if (ShaderPipeline.usedShadowDepthBuffers >= 2 && ShaderPipeline.shadowMipmapEnabled[1]) {
                  GlStateManager.setActiveTexture(33989);
                  GlStateManager.bindTexture(ShaderPipeline.sfbDepthTextures.get(1));
                  GL30.glGenerateMipmap(3553);
                  GL11.glTexParameteri(3553, 10241, ShaderPipeline.shadowFilterNearest[1] ? 9984 : 9987);
               }

               GlStateManager.setActiveTexture(33984);
            }

            if (ShaderPipeline.usedShadowColorBuffers >= 1) {
               if (ShaderPipeline.shadowColorMipmapEnabled[0]) {
                  GlStateManager.setActiveTexture(33997);
                  GlStateManager.bindTexture(ShaderPipeline.sfbColorTextures.get(0));
                  GL30.glGenerateMipmap(3553);
                  GL11.glTexParameteri(3553, 10241, ShaderPipeline.shadowColorFilterNearest[0] ? 9984 : 9987);
               }

               if (ShaderPipeline.usedShadowColorBuffers >= 2 && ShaderPipeline.shadowColorMipmapEnabled[1]) {
                  GlStateManager.setActiveTexture(33998);
                  GlStateManager.bindTexture(ShaderPipeline.sfbColorTextures.get(1));
                  GL30.glGenerateMipmap(3553);
                  GL11.glTexParameteri(3553, 10241, ShaderPipeline.shadowColorFilterNearest[1] ? 9984 : 9987);
               }

               GlStateManager.setActiveTexture(33984);
            }
         }

         ShaderPipeline.checkGLError("shadow postprocess");
         EXTFramebufferObject.glBindFramebufferEXT(36160, ShaderPipeline.dfb);
         GL11.glViewport(0, 0, ShaderPipeline.renderWidth, ShaderPipeline.renderHeight);
         ShaderPipeline.activeDrawBuffers = null;
         minecraft.getTextureManager().bindTexture(TextureMap.locationBlocksTexture);
         ShaderPipeline.useProgram(ShaderPipeline.ProgramTerrain);
         GL11.glMatrixMode(5888);
         GL11.glPopMatrix();
         GL11.glMatrixMode(5889);
         GL11.glPopMatrix();
         GL11.glMatrixMode(5888);
         ShaderPipeline.checkGLError("shadow end");
      }
   }

   public static void renderHand1(EntityRenderer entityRenderer, float f, int n) {
      if (!ShaderPipeline.isShadowPass && !ShaderPipeline.isBothHandsRendered()) {
         ShaderPipeline.readCenterDepth();
         GlStateManager.enableBlend();
         ShaderPipeline.beginHand(true);
         GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
         ShaderPipeline.setSkipRenderHand(ShaderPipeline.isHandRenderedMain(), ShaderPipeline.isHandRenderedOff());
         entityRenderer.renderHand(f, n, true, false, true);
         ShaderPipeline.endHand();
         ShaderPipeline.setHandRendered(true, true);
         ShaderPipeline.setSkipRenderHand(false, false);
      }
   }

   public static void beaconBeamStartQuad1() {
   }

   public static void preRenderChunkLayer(EnumWorldBlockLayer enumWorldBlockLayer) {
      if (ShaderPipeline.isRenderBackFace(enumWorldBlockLayer)) {
         GlStateManager.disableCull();
      }

      if (OpenGlHelper.useVbo()) {
         GL11.glEnableClientState(32885);
         GL20.glEnableVertexAttribArray(ShaderPipeline.midTexCoordAttrib);
         GL20.glEnableVertexAttribArray(ShaderPipeline.tangentAttrib);
         GL20.glEnableVertexAttribArray(ShaderPipeline.entityAttrib);
      }
   }

   public static void beaconBeamStartQuad2() {
   }

   public static void beginTranslucent() {
      if (ShaderPipeline.isRenderingWorld) {
         if (ShaderPipeline.usedDepthBuffers >= 2) {
            GlStateManager.setActiveTexture(33995);
            ShaderPipeline.checkGLError("pre copy depth");
            GL11.glCopyTexSubImage2D(3553, 0, 0, 0, 0, 0, ShaderPipeline.renderWidth, ShaderPipeline.renderHeight);
            ShaderPipeline.checkGLError("copy depth");
            GlStateManager.setActiveTexture(33984);
         }

         ShaderPipeline.useProgram(ShaderPipeline.ProgramWater);
      }
   }

   public static void renderItemFP(ItemRenderer itemRenderer, float f, boolean flag) {
      ShaderPipeline.setIsRenderingFirstPersonHand(true);
      GlStateManager.depthMask(true);
      if (flag) {
         GlStateManager.depthFunc(519);
         GL11.glPushMatrix();
         IntBuffer activeDrawBuffers = ShaderPipeline.activeDrawBuffers;
         ShaderPipeline.setDrawBuffers(ShaderPipeline.drawBuffersNone);
         ShaderPipeline.renderItemKeepDepthMask = true;
         itemRenderer.renderItemInFirstPerson(f);
         ShaderPipeline.renderItemKeepDepthMask = false;
         ShaderPipeline.setDrawBuffers(activeDrawBuffers);
         GL11.glPopMatrix();
      }

      GlStateManager.depthFunc(515);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      itemRenderer.renderItemInFirstPerson(f);
      ShaderPipeline.setIsRenderingFirstPersonHand(false);
   }

   public static void renderEnchantedGlintBegin() {
      ShaderPipeline.useProgram(ShaderPipeline.ProgramArmorGlint);
   }

   public static void renderHand0(EntityRenderer entityRenderer, float f, int n) {
      if (!ShaderPipeline.isShadowPass) {
         boolean flag = ShaderPipeline.isItemToRenderMainTranslucent();
         boolean flag2 = ShaderPipeline.isItemToRenderOffTranslucent();
         if (!flag || !flag2) {
            ShaderPipeline.readCenterDepth();
            ShaderPipeline.beginHand(false);
            GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
            ShaderPipeline.setSkipRenderHand(flag, flag2);
            entityRenderer.renderHand(f, n, true, false, false);
            ShaderPipeline.endHand();
            ShaderPipeline.setHandRendered(!flag, !flag2);
            ShaderPipeline.setSkipRenderHand(false, false);
         }
      }
   }

   public static boolean renderEndPortal(TileEntityEndPortal tileEntityEndPortal, double d, double d2, double d3, float f, int n, float f2) {
      if (!ShaderPipeline.isShadowPass && ShaderPipeline.activeProgram.getId() == 0) {
         return false;
      } else {
         GlStateManager.disableLighting();
         Minecraft.getMinecraft().getTextureManager().bindTexture(END_PORTAL_TEXTURE);
         Tessellator instance = Tessellator.getInstance();
         WorldRenderer worldRenderer = instance.getWorldRenderer();
         worldRenderer.begin(7, DefaultVertexFormats.BLOCK);
         float f3 = 0.5F;
         float f4 = f3 * 0.15F;
         float f5 = f3 * 0.3F;
         float f6 = f3 * 0.4F;
         float f7 = 0.0F;
         float f8 = 0.2F;
         float f9 = (float)(System.currentTimeMillis() % 100000L) / 100000.0F;
         short s = 240;
         worldRenderer.pos(d, d2 + (double)f2, d3 + 1.0)
            .color(f4, f5, f6, 1.0F)
            .tex((double)(f7 + f9), (double)(f7 + f9))
            .lightmap(s, s)
            .endVertex();
         worldRenderer.pos(d + 1.0, d2 + (double)f2, d3 + 1.0)
            .color(f4, f5, f6, 1.0F)
            .tex((double)(f7 + f9), (double)(f8 + f9))
            .lightmap(s, s)
            .endVertex();
         worldRenderer.pos(d + 1.0, d2 + (double)f2, d3)
            .color(f4, f5, f6, 1.0F)
            .tex((double)(f8 + f9), (double)(f8 + f9))
            .lightmap(s, s)
            .endVertex();
         worldRenderer.pos(d, d2 + (double)f2, d3)
            .color(f4, f5, f6, 1.0F)
            .tex((double)(f8 + f9), (double)(f7 + f9))
            .lightmap(s, s)
            .endVertex();
         instance.draw();
         GlStateManager.enableLighting();
         return true;
      }
   }

   public static void endTranslucent() {
      if (ShaderPipeline.isRenderingWorld) {
         ShaderPipeline.useProgram(ShaderPipeline.ProgramTexturedLit);
      }
   }

   public static void beaconBeamDraw1() {
   }
}

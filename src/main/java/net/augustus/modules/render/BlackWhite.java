package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.render.StencilUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.render.BlurShadowManager;
import net.augustus.utils.render.RenderSystemAssetLoader;
import net.augustus.utils.render.ResizableFramebuffer;
import net.augustus.utils.shader.ShaderProgram;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.optifine.config.Config;
import org.lwjgl.opengl.GL11;

public class BlackWhite extends Module {
   public final DoubleValue contrast;
   public final BooleanValue client;
   public final BooleanValue inventory;
   public final BooleanValue players;
   public final BooleanValue myself;
   public final BooleanValue hotbar;
   private ShaderProgram shader;
   private Framebuffer sceneBuffer;
   private Framebuffer clientHudBuffer;
   private Framebuffer guiBuffer;
   private boolean clientHudPrepared;
   private boolean clientHudCaptureActive;
   private boolean guiCaptureActive;

   public BlackWhite() {
      super("BlackWhite", "SchwarzWeiß", new Color(210, 210, 210), Categorys.RENDER);
      this.contrast = new DoubleValue(this, "Contrast", 1.25, 0.0, 3.0, 2);
      this.client = new BooleanValue(this, "Client", true);
      this.inventory = new BooleanValue(this, "Inventory", false);
      this.players = new BooleanValue(this, "Players", true);
      this.myself = new BooleanValue(this, "Myself", true);
      this.hotbar = new BooleanValue(this, "Hotbar", true);
      this.setDescription("Renders the game in black and white");
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
      if (mc != null) {
         if (mc.framebufferOverride == this.clientHudBuffer
            || mc.framebufferOverride == this.guiBuffer
            || mc.framebufferOverride == mc.blurFramebuffer) {
            mc.framebufferOverride = null;
         }
      }

      this.clientHudPrepared = false;
      this.clientHudCaptureActive = false;
      this.guiCaptureActive = false;
   }

   @Override
   public void updateEventSubscriptions() {
   }

   public boolean isSplitMode() {
      return this.isToggled()
         && mc != null
         && mc.theWorld != null
         && mc.thePlayer != null
         && BlurShadowManager.isShadersCompatible()
         && !Config.isShaderPackLoaded();
   }

   public boolean isClientHudPrepared() {
      return this.clientHudPrepared;
   }

   private boolean needsWorldStencil() {
      return !this.players.getValue() || !this.myself.getValue();
   }

   private ShaderProgram getShader() {
      if (this.shader == null) {
         this.shader = new ShaderProgram(
            RenderSystemAssetLoader.loadAssetString("legacy.vert"),
            RenderSystemAssetLoader.loadAssetString("impl/monochrome.frag")
         );
      }

      return this.shader;
   }

   private Framebuffer getSceneBuffer(int width, int height) {
      if (this.sceneBuffer == null) {
         this.sceneBuffer = new ResizableFramebuffer(width, height, false);
      } else if (this.sceneBuffer.needsResize(width, height)) {
         this.sceneBuffer.resizeFramebuffer(width, height);
      }

      return this.sceneBuffer;
   }

   private Framebuffer getClientHudBuffer(int width, int height) {
      if (this.clientHudBuffer == null) {
         this.clientHudBuffer = new ResizableFramebuffer(width, height, true);
         this.clientHudBuffer.setFramebufferColor(0.0F, 0.0F, 0.0F, 0.0F);
      } else if (this.clientHudBuffer.needsResize(width, height)) {
         this.clientHudBuffer.resizeFramebuffer(width, height);
      }

      return this.clientHudBuffer;
   }

   private Framebuffer getGuiBuffer(int width, int height) {
      if (this.guiBuffer == null) {
         this.guiBuffer = new ResizableFramebuffer(width, height, true);
         this.guiBuffer.setFramebufferColor(0.0F, 0.0F, 0.0F, 0.0F);
      } else if (this.guiBuffer.needsResize(width, height)) {
         this.guiBuffer.resizeFramebuffer(width, height);
      }

      return this.guiBuffer;
   }

   private void drawMono(Framebuffer source, Framebuffer target, float grayscale, boolean premultiplied) {
      int width = target.framebufferWidth;
      int height = target.framebufferHeight;
      ShaderProgram program = this.getShader();
      GlStateManager.matrixMode(5889);
      GlStateManager.pushMatrix();
      GlStateManager.loadIdentity();
      GlStateManager.ortho(0.0, (double)width, (double)height, 0.0, 1000.0, 3000.0);
      GlStateManager.matrixMode(5888);
      GlStateManager.pushMatrix();
      GlStateManager.loadIdentity();
      GlStateManager.translate(0.0F, 0.0F, -2000.0F);
      program.bind();
      program.bindTextureUniform("tex", source);
      program.setUniform2f("resolution", (float)width, (float)height);
      program.setUniform1f("contrast", (float)this.contrast.getValue());
      program.setUniform1f("grayscale", grayscale);
      program.setUniform1f("premultiplied", premultiplied ? 1.0F : 0.0F);
      program.drawQuad(0.0F, 0.0F, (float)width, (float)height);
      program.unbind();
      GlStateManager.matrixMode(5888);
      GlStateManager.popMatrix();
      GlStateManager.matrixMode(5889);
      GlStateManager.popMatrix();
      GlStateManager.matrixMode(5888);
   }

   private void beginMonoState(int width, int height) {
      GlStateManager.disableDepth();
      GlStateManager.depthMask(false);
      GlStateManager.disableBlend();
      GlStateManager.disableAlpha();
      GlStateManager.disableLighting();
      GlStateManager.disableCull();
      GlStateManager.enableTexture2D();
      GlStateManager.colorMask(true, true, true, true);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.viewport(0, 0, width, height);
   }

   private void endMonoState() {
      GlStateManager.depthMask(true);
      GlStateManager.enableDepth();
      GlStateManager.enableAlpha();
      GlStateManager.enableCull();
      GlStateManager.enableTexture2D();
      GlStateManager.colorMask(true, true, true, true);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.enableBlend();
   }

   public void applyFullScreen(ScaledResolution sr) {
      if (!this.isToggled() || mc.theWorld == null || mc.thePlayer == null) {
         return;
      }

      if (this.guiCaptureActive) {
         return;
      }

      Framebuffer source = mc.getFramebuffer();
      int width = source.framebufferWidth;
      int height = source.framebufferHeight;
      if (width <= 0 || height <= 0) {
         return;
      }

      boolean blend = GlStateManager.isBlendEnabled();
      boolean alpha = GlStateManager.isAlphaEnabled();
      boolean depth = GlStateManager.isDepthEnabled();
      boolean depthMask = GlStateManager.isDepthMaskEnabled();
      boolean lighting = GlStateManager.isLightingEnabled();
      boolean cull = GlStateManager.isCullEnabled();
      Framebuffer temp = this.getSceneBuffer(width, height);
      this.beginMonoState(width, height);
      temp.bindFramebuffer(true);
      temp.clearBoundFramebuffer();
      this.drawMono(source, temp, 1.0F, false);
      source.bindFramebuffer(false);
      GlStateManager.viewport(0, 0, width, height);
      this.drawMono(temp, source, 0.0F, false);
      this.endMonoState();
      if (!blend) {
         GlStateManager.disableBlend();
      }

      if (!alpha) {
         GlStateManager.disableAlpha();
      }

      if (!depth) {
         GlStateManager.disableDepth();
      }

      GlStateManager.depthMask(depthMask);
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

      GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
   }

   public void prepareWorldPass() {
      if (mc == null) {
         return;
      }

      if (mc.framebufferOverride == this.clientHudBuffer || mc.framebufferOverride == this.guiBuffer) {
         mc.framebufferOverride = null;
      }

      this.clientHudCaptureActive = false;
      this.guiCaptureActive = false;
      if (!this.isSplitMode() || !this.needsWorldStencil()) {
         return;
      }

      Framebuffer main = mc.getFramebuffer();
      main.bindFramebuffer(false);
      if (main.depthBuffer > -1) {
         StencilUtil.setupFBO(main);
         main.depthBuffer = -1;
      }

      GL11.glColorMask(true, true, true, true);
      GL11.glDepthMask(true);
      GL11.glStencilMask(255);
      GL11.glClearStencil(0);
      GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT);
      GL11.glDisable(GL11.GL_STENCIL_TEST);
   }

   public boolean shouldMaskEntity(Entity entity) {
      if (!this.isSplitMode() || !this.needsWorldStencil() || entity == null) {
         return false;
      }

      if (!(entity instanceof EntityPlayer)) {
         return false;
      }

      if (entity == mc.thePlayer) {
         return !this.myself.getValue();
      }

      return !this.players.getValue();
   }

   public void beginEntityStencil() {
      GL11.glEnable(GL11.GL_STENCIL_TEST);
      GL11.glStencilMask(255);
      GL11.glStencilFunc(GL11.GL_ALWAYS, 1, 255);
      GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_REPLACE);
   }

   public void endEntityStencil() {
      GL11.glDisable(GL11.GL_STENCIL_TEST);
   }

   public void applyWorldBeforeHand() {
      if (this.isSplitMode() && !this.myself.getValue()) {
         this.applyWorldGrayscale();
      }
   }

   public void applyWorldAfterHand() {
      if (this.isSplitMode() && this.myself.getValue()) {
         this.applyWorldGrayscale();
      }
   }

   private void applyWorldGrayscale() {
      if (mc.theWorld == null || mc.thePlayer == null) {
         return;
      }

      Framebuffer source = mc.getFramebuffer();
      int width = source.framebufferWidth;
      int height = source.framebufferHeight;
      if (width <= 0 || height <= 0) {
         return;
      }

      boolean blend = GlStateManager.isBlendEnabled();
      boolean alpha = GlStateManager.isAlphaEnabled();
      boolean depth = GlStateManager.isDepthEnabled();
      boolean depthMask = GlStateManager.isDepthMaskEnabled();
      boolean lighting = GlStateManager.isLightingEnabled();
      boolean cull = GlStateManager.isCullEnabled();
      boolean useStencil = this.needsWorldStencil();
      Framebuffer temp = this.getSceneBuffer(width, height);
      this.beginMonoState(width, height);
      GL11.glDisable(GL11.GL_STENCIL_TEST);
      temp.bindFramebuffer(true);
      temp.clearBoundFramebuffer();
      this.drawMono(source, temp, 1.0F, false);
      source.bindFramebuffer(false);
      GlStateManager.viewport(0, 0, width, height);
      if (useStencil) {
         GL11.glEnable(GL11.GL_STENCIL_TEST);
         GL11.glStencilMask(0);
         GL11.glStencilFunc(GL11.GL_NOTEQUAL, 1, 255);
         GL11.glStencilOp(GL11.GL_KEEP, GL11.GL_KEEP, GL11.GL_KEEP);
      }

      this.drawMono(temp, source, 0.0F, false);
      if (useStencil) {
         GL11.glDisable(GL11.GL_STENCIL_TEST);
         GL11.glStencilMask(255);
      }

      this.endMonoState();
      if (blend) {
         GlStateManager.enableBlend();
      } else {
         GlStateManager.disableBlend();
      }

      if (!alpha) {
         GlStateManager.disableAlpha();
      }

      if (!depth) {
         GlStateManager.disableDepth();
      }

      GlStateManager.depthMask(depthMask);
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

      GlStateManager.viewport(0, 0, mc.displayWidth, mc.displayHeight);
   }

   public void prepareHudFrame() {
      if (mc == null) {
         return;
      }

      if (mc.framebufferOverride == this.clientHudBuffer
         || mc.framebufferOverride == this.guiBuffer
         || mc.framebufferOverride == mc.blurFramebuffer) {
         mc.framebufferOverride = null;
      }

      this.clientHudCaptureActive = false;
      this.clientHudPrepared = false;
      if (!this.isSplitMode()) {
         return;
      }

      Framebuffer buffer = this.getClientHudBuffer(mc.displayWidth, mc.displayHeight);
      buffer.bindFramebuffer(true);
      buffer.clearBoundFramebuffer();
      mc.blurFramebuffer.bindFramebuffer(true);
      this.clientHudPrepared = true;
   }

   public boolean beginClientHudCapture() {
      if (!this.clientHudPrepared || !this.isSplitMode() || this.clientHudBuffer == null) {
         return false;
      }

      this.clientHudCaptureActive = true;
      mc.framebufferOverride = this.clientHudBuffer;
      this.clientHudBuffer.bindFramebuffer(false);
      return true;
   }

   public void endClientHudCapture(boolean active) {
      if (!active || mc == null) {
         return;
      }

      this.clientHudCaptureActive = false;
      if (mc.framebufferOverride == this.clientHudBuffer
         || mc.framebufferOverride == this.guiBuffer
         || mc.framebufferOverride == mc.blurFramebuffer) {
         mc.framebufferOverride = null;
      }

      mc.blurFramebuffer.bindFramebuffer(false);
   }

   public boolean beginHotbarRedirect() {
      if (!this.clientHudCaptureActive || this.clientHudBuffer == null || mc == null) {
         return false;
      }

      mc.framebufferOverride = mc.blurFramebuffer;
      mc.blurFramebuffer.bindFramebuffer(false);
      return true;
   }

   public void endHotbarRedirect(boolean redirected) {
      if (!redirected || mc == null || this.clientHudBuffer == null) {
         return;
      }

      mc.framebufferOverride = this.clientHudBuffer;
      this.clientHudBuffer.bindFramebuffer(false);
   }

   public void compositeHudLayers(ScaledResolution sr) {
      if (!this.isSplitMode() || this.clientHudBuffer == null) {
         return;
      }

      Framebuffer main = mc.getFramebuffer();
      int width = main.framebufferWidth;
      int height = main.framebufferHeight;
      main.bindFramebuffer(true);
      GlStateManager.viewport(0, 0, width, height);
      GlStateManager.enableBlend();
      GlStateManager.blendFunc(1, 771);
      GlStateManager.disableDepth();
      GlStateManager.depthMask(false);
      GlStateManager.disableAlpha();
      GlStateManager.disableLighting();
      GlStateManager.enableTexture2D();
      GlStateManager.colorMask(true, true, true, true);
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      this.drawMono(mc.blurFramebuffer, main, this.hotbar.getValue() ? 1.0F : 0.0F, true);
      this.drawMono(this.clientHudBuffer, main, this.client.getValue() ? 1.0F : 0.0F, true);
      GlStateManager.depthMask(true);
      GlStateManager.enableDepth();
      GlStateManager.enableAlpha();
      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      this.clientHudPrepared = false;
      this.clientHudCaptureActive = false;
      if (mc.framebufferOverride == this.clientHudBuffer) {
         mc.framebufferOverride = null;
      }
   }

   public boolean beginGuiCapture() {
      if (!this.isSplitMode() || !this.inventory.getValue() || mc.currentScreen == null || this.guiCaptureActive) {
         return false;
      }

      Framebuffer main = mc.getFramebuffer();
      int width = main.framebufferWidth;
      int height = main.framebufferHeight;
      if (width <= 0 || height <= 0) {
         return false;
      }

      Framebuffer buffer = this.getGuiBuffer(width, height);
      this.beginMonoState(width, height);
      buffer.bindFramebuffer(true);
      buffer.clearBoundFramebuffer();
      this.drawMono(main, buffer, 0.0F, false);
      this.endMonoState();
      this.guiCaptureActive = true;
      mc.framebufferOverride = buffer;
      buffer.bindFramebuffer(true);
      return true;
   }

   public void endGuiCapture(boolean active) {
      if (!active || mc == null) {
         return;
      }

      this.guiCaptureActive = false;
      if (mc.framebufferOverride == this.guiBuffer
         || mc.framebufferOverride == this.clientHudBuffer
         || mc.framebufferOverride == mc.blurFramebuffer) {
         mc.framebufferOverride = null;
      }

      Framebuffer main = mc.getFramebuffer();
      Framebuffer buffer = this.guiBuffer;
      if (buffer == null) {
         return;
      }

      int width = main.framebufferWidth;
      int height = main.framebufferHeight;
      main.bindFramebuffer(true);
      GlStateManager.viewport(0, 0, width, height);
      this.beginMonoState(width, height);
      this.drawMono(buffer, main, 1.0F, false);
      this.endMonoState();
   }
}

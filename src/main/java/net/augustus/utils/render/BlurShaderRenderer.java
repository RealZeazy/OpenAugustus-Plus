package net.augustus.utils.render;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.augustus.ClientManagers;
import net.augustus.render.FramebufferStack;
import net.augustus.utils.shader.ShaderProgram;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.shader.Framebuffer;
import net.optifine.config.Config;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL11;

public class BlurShaderRenderer {
   private static final String DEFAULT_KEY = "default";
   private final GlStateSaver glStateSaver;
   private final Minecraft mc;
   private final ShaderProgram cutoutShader;
   private final Map<String, Framebuffer> guiMasks = new HashMap<>();
   private final Map<String, Framebuffer> hudMasks = new HashMap<>();
   private final Set<String> dirtyGuiMasks = new HashSet<>();
   private final Set<String> dirtyHudMasks = new HashSet<>();

   public BlurShaderRenderer() {
      super();
      this.glStateSaver = GlStateSaver.create();
      this.mc = Minecraft.getMinecraft();
      this.cutoutShader = new ShaderProgram(
         RenderSystemAssetLoader.loadAssetString("legacy.vert"), RenderSystemAssetLoader.loadAssetString("cutout.frag")
      );
   }

   private Framebuffer getMask(boolean gui, String key) {
      Map<String, Framebuffer> masks = gui ? this.guiMasks : this.hudMasks;
      Framebuffer mask = masks.get(key);
      if (mask == null) {
         mask = new ResizableFramebuffer(this.mc.displayWidth, this.mc.displayHeight, true);
         masks.put(key, mask);
      }

      return mask;
   }

   public void endMaskCapture() {
      if (Config.isShaderPackLoaded()) {
         FramebufferStack.popFramebuffer();
      } else {
         this.mc.getFramebuffer().bindFramebuffer(Minecraft.isRunningOnMac);
      }
   }

   public void beginMaskCapture(boolean flag, boolean flag2) {
      this.beginMaskCapture(flag, flag2, DEFAULT_KEY);
   }

   public void beginMaskCapture(boolean flag, boolean flag2, String key) {
      if (Config.isShaderPackLoaded()) {
         FramebufferStack.pushFramebuffer();
      }

      Framebuffer mask = this.getMask(flag2, key);
      if (flag2) {
         this.dirtyGuiMasks.add(key);
      } else {
         this.dirtyHudMasks.add(key);
      }

      mask.bindFramebuffer(flag);
   }

   private boolean clearMask(boolean gui, String key) {
      Set<String> dirty = gui ? this.dirtyGuiMasks : this.dirtyHudMasks;
      if (!dirty.remove(key)) {
         return false;
      }

      Framebuffer mask = this.getMask(gui, key);
      mask.bindFramebuffer(true);
      mask.clearBoundFramebuffer();
      return true;
   }

   public void discardMask(boolean gui, String key) {
      if (this.clearMask(gui, key)) {
         this.mc.getFramebuffer().bindFramebuffer(Minecraft.isRunningOnMac);
      }
   }

   public void resetAllMasks() {
      boolean cleared = false;

      for (String key : new ArrayList<>(this.dirtyGuiMasks)) {
         if (this.clearMask(true, key)) {
            cleared = true;
         }
      }

      for (String key : new ArrayList<>(this.dirtyHudMasks)) {
         if (this.clearMask(false, key)) {
            cleared = true;
         }
      }

      if (cleared) {
         this.mc.getFramebuffer().bindFramebuffer(Minecraft.isRunningOnMac);
      }
   }

   public void renderBlurPass(boolean flag, int n) {
      String mode = ClientManagers.moduleManager.blur.modesNew.getSelectedValue();
      this.renderProfileBlurPass(flag, new BlurProfile(mode, n));
   }

   public void renderProfileBlurPass(boolean flag, BlurProfile profile) {
      if (Display.isActive()) {
         String key = profile.key;
         Framebuffer framebuffer = this.getMask(flag, key);
         boolean dirty = flag ? this.dirtyGuiMasks.contains(key) : this.dirtyHudMasks.contains(key);
         if (!dirty) {
            GlStateManager.setActiveTexture(33984);
            GlStateManager.viewport(0, 0, framebuffer.framebufferWidth, framebuffer.framebufferHeight);
            this.mc.getFramebuffer().bindFramebuffer(Minecraft.isRunningOnMac);
            return;
         }

         BlurMode blurMode = BlurMode.fromName(profile.mode);
         int n = profile.sigma;
         GL11.glPushMatrix();
         this.glStateSaver.setCull(false);
         this.glStateSaver.setTexture2D(true);
         this.glStateSaver.setBlend(false);
         if (blurMode == BlurMode.KAWASE) {
            Framebuffer framebuffer4 = blurMode.applyBlurToFramebuffer(this.mc.getFramebuffer(), n);
            this.mc.getFramebuffer().bindFramebuffer(Minecraft.isRunningOnMac);
            this.cutoutShader.bind();
            String str = "shapes";
            this.cutoutShader.bindTextureUniform(str, framebuffer);
            String str2 = "tex";
            this.cutoutShader.bindTextureUniform(str2, framebuffer4);
            float f = (float)framebuffer.framebufferTextureWidth;
            float f2 = (float)framebuffer.framebufferTextureHeight;
            String str3 = "resolution";
            this.cutoutShader.setUniform2f(str3, f, f2);
            float f4 = (float)framebuffer.framebufferTextureWidth;
            float f5 = (float)framebuffer.framebufferTextureHeight;
            float f7 = 0.0F;
            float f8 = 0.0F;
            this.cutoutShader.drawQuad(f8, f7, f4, f5);
            this.cutoutShader.unbind();
         } else {
            blurMode.applyMaskedBlur(this.mc.getFramebuffer(), framebuffer, n);
         }

         this.clearMask(flag, key);
         this.mc.getFramebuffer().bindFramebuffer(Minecraft.isRunningOnMac);
         this.glStateSaver.restoreCull();
         this.glStateSaver.restoreTexture2D();
         this.glStateSaver.restoreBlend();
         GL11.glPopMatrix();
      }
   }
}

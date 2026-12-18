package net.augustus.utils.render;

import java.util.HashMap;
import java.util.Map;
import net.augustus.ClientManagers;
import net.augustus.render.GlStateSnapshot;
import net.augustus.render.RenderPassTask;
import net.augustus.settings.BlurShadowSettings;
import net.augustus.utils.ChatUtil;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.shader.Framebuffer;
import net.optifine.config.Config;
import net.optifine.shaders.Shaders;

public final class BlurShadowManager {
   public static byte shadowState = 0;
   public static byte blurState = 0;
   public static byte guiLayerState = 0;
   public static byte normalPassState = 0;
   private static final GlStateSnapshot savedGlState = new GlStateSnapshot();
   public static boolean shouldWarnIncompatibleSettings = false;
   public static final byte STATE_ONE_SHOT = 2;
   public static final byte STATE_DISABLED = 0;
   public static boolean hudCompositionActive = false;
   public static byte renderingPassFlag = 0;
   public static final byte STATE_ENABLED = 1;
   private static final BlurShadowRenderQueue hudPostBlurQueue = new BlurShadowRenderQueue();
   private static final BlurShadowRenderQueue guiPostBlurQueue = new BlurShadowRenderQueue();
   private static final Map<String, BlurProfile> usedHudBlurProfiles = new HashMap<>();
   private static final Map<String, BlurProfile> usedGuiBlurProfiles = new HashMap<>();
   private static final Map<String, BlurQueueEntry> hudBlurQueues = new HashMap<>();
   private static final Map<String, BlurQueueEntry> guiBlurQueues = new HashMap<>();
   private static final Map<String, ShadowQueueEntry> shadowQueues = new HashMap<>();
   private static final Map<String, ShadowProfile> usedShadowProfiles = new HashMap<>();
   private static BlurProfile currentBlurProfile;
   private static ShadowProfile currentShadowProfile;
   private static final BlurShaderRenderer blurShaderRenderer;

   static {
      blurShaderRenderer = new BlurShaderRenderer();
   }

   private static final class BlurQueueEntry {
      final BlurProfile profile;
      final BlurShadowRenderQueue queue = new BlurShadowRenderQueue();

      BlurQueueEntry(BlurProfile profile) {
         this.profile = profile;
      }
   }

   private static final class ShadowQueueEntry {
      final ShadowProfile profile;
      final BlurShadowRenderQueue queue = new BlurShadowRenderQueue();

      ShadowQueueEntry(ShadowProfile profile) {
         this.profile = profile;
      }
   }

   public static void endHudComposition() {
      hudCompositionActive = false;
   }

   public static void enableBlur() {
      if (!isInRenderPass()) {
         blurState = 1;
      }
   }

   public static boolean isGuiLayerEnabled() {
      return guiLayerState >= 1;
   }

   public static void enableShadowOnce() {
      if (!isInRenderPass()) {
         shadowState = 2;
      }
   }

   public static void enableNormalPassOnce() {
      if (!isInRenderPass()) {
         normalPassState = 2;
      }
   }

   public static boolean isHudCompositionActive() {
      return hudCompositionActive;
   }

   public static boolean isShadersCompatible() {
      return !Config.isFastRender() && !Config.isAntialiasing() && !Config.isAnisotropicFiltering();
   }

   private static BlurProfile defaultBlurProfile() {
      if (ClientManagers.moduleManager == null || ClientManagers.moduleManager.blur == null) {
         return null;
      }

      String mode = ClientManagers.moduleManager.blur.modesNew.getSelectedValue();
      int sigma = (int)ClientManagers.moduleManager.blur.sigma.getValue();
      return new BlurProfile(mode, sigma);
   }

   private static ShadowProfile defaultShadowProfile() {
      if (ClientManagers.moduleManager == null || ClientManagers.moduleManager.shadow == null) {
         return null;
      }

      return ClientManagers.moduleManager.shadow.getGlobalShadowProfile();
   }

   public static void submitRenderTask(boolean flag, RenderPassTask renderPassTask) {
      if (!isInRenderPass()) {
         if (isShadersCompatible() && !Shaders.isShadowPass) {
            if (shadowState >= 1 && guiLayerState == 0) {
               ShadowProfile shadowProfile = currentShadowProfile != null ? currentShadowProfile : defaultShadowProfile();
               if (shadowProfile != null) {
                  usedShadowProfiles.put(shadowProfile.key, shadowProfile);
                  if (flag) {
                     Framebuffer mask = ClientManagers.moduleManager.shadow.getShadowMask(shadowProfile);
                     ClientManagers.moduleManager.shadow.bindShadowMaskFramebuffer(mask);
                     renderPassTask.execute(ShaderRenderPass.SHADOW);
                     ClientManagers.moduleManager.shadow.unbindShadowMaskFramebuffer();
                  } else {
                     ShadowQueueEntry entry = shadowQueues.get(shadowProfile.key);
                     if (entry == null) {
                        entry = new ShadowQueueEntry(shadowProfile);
                        shadowQueues.put(shadowProfile.key, entry);
                     }

                     entry.queue.enqueue(renderPassTask);
                  }
               }
            }

            if (blurState >= 1) {
               BlurProfile blurProfile = currentBlurProfile != null ? currentBlurProfile : defaultBlurProfile();
               if (blurProfile != null) {
                  boolean gui = guiLayerState >= 1;
                  if (gui) {
                     usedGuiBlurProfiles.put(blurProfile.key, blurProfile);
                  } else {
                     usedHudBlurProfiles.put(blurProfile.key, blurProfile);
                  }

                  if (flag) {
                     blurShaderRenderer.beginMaskCapture(true, gui, blurProfile.key);
                     renderPassTask.execute(ShaderRenderPass.BLUR);
                     blurShaderRenderer.endMaskCapture();
                  } else {
                     Map<String, BlurQueueEntry> queues = gui ? guiBlurQueues : hudBlurQueues;
                     BlurQueueEntry entry = queues.get(blurProfile.key);
                     if (entry == null) {
                        entry = new BlurQueueEntry(blurProfile);
                        queues.put(blurProfile.key, entry);
                     }

                     entry.queue.enqueue(renderPassTask);
                  }
               }
            }
         }

         if (normalPassState >= 1) {
            renderPassTask.execute(ShaderRenderPass.NONE);
         }

         if (blurState == 2) {
            blurState = 0;
            currentBlurProfile = null;
         }

         if (shadowState == 2) {
            shadowState = 0;
            currentShadowProfile = null;
         }

         if (normalPassState == 2) {
            normalPassState = 0;
         }

         if (guiLayerState == 2) {
            guiLayerState = 0;
         }
      }
   }

   public static boolean isBlurEnabled() {
      return blurState >= 1;
   }

   public static boolean isShadowEnabled() {
      return shadowState >= 1;
   }

   public static void disableShadow() {
      if (!isInRenderPass()) {
         shadowState = 0;
      }
   }

   private static void warnIncompatibleSettings() {
      if (shouldWarnIncompatibleSettings && Minecraft.getMinecraft().thePlayer != null) {
         ChatUtil.sendChat3(
            "Shadow/Blur error: Please make sure you have the minecraft options Fastrender, Antialiasing and Anisotropicfiltering disabled."
         );
         shouldWarnIncompatibleSettings = false;
      }
   }

   public static void enableBlurOnce() {
      if (!isInRenderPass()) {
         blurState = 2;
      }
   }

   public static void enableOneShotPass(boolean flag, boolean flag2) {
      if (!isInRenderPass()) {
         enableNormalPassOnce();
         currentBlurProfile = flag ? defaultBlurProfile() : null;
         currentShadowProfile = flag2 ? defaultShadowProfile() : null;
         if (flag) {
            enableBlurOnce();
         }

         if (flag2) {
            enableShadowOnce();
         }
      }
   }

   public static void enableOneShotPass(BlurProfile blurProfile, ShadowProfile shadowProfile) {
      if (!isInRenderPass()) {
         enableNormalPassOnce();
         currentBlurProfile = blurProfile;
         currentShadowProfile = shadowProfile;
         if (blurProfile != null) {
            enableBlurOnce();
         }

         if (shadowProfile != null) {
            enableShadowOnce();
         }
      }
   }

   public static void enableOneShotPass(BlurShadowSettings settings, boolean blurEnabled, boolean shadowEnabled) {
      BlurProfile blurProfile = blurEnabled ? settings.getBlurProfile() : null;
      ShadowProfile shadowProfile = shadowEnabled ? settings.getShadowProfile() : null;
      enableOneShotPass(blurProfile, shadowProfile);
   }

   public static void enableOneShotPass(BlurShadowSettings settings) {
      enableOneShotPass(settings, settings.isBlurActive(), settings.isShadowActive());
   }

   public static void enqueuePostBlurTask(RenderPassTask renderPassTask) {
      if (!isInRenderPass()) {
         if (guiLayerState >= 1) {
            guiPostBlurQueue.enqueue(renderPassTask);
         } else {
            hudPostBlurQueue.enqueue(renderPassTask);
         }
      }
   }

   public static void enableGuiLayer() {
      if (!isInRenderPass()) {
         guiLayerState = 1;
      }
   }

   private static void exitRenderPass() {
      renderingPassFlag = 0;
   }

   public static void disableBlur() {
      if (!isInRenderPass()) {
         blurState = 0;
      }
   }

   public static void disableNormalPass() {
      if (!isInRenderPass()) {
         normalPassState = 0;
      }
   }

   public static void enableNormalPass() {
      if (!isInRenderPass()) {
         normalPassState = 1;
      }
   }

   public static boolean isInRenderPass() {
      return renderingPassFlag >= 1;
   }

   public static void disableGuiLayer() {
      if (!isInRenderPass()) {
         guiLayerState = 0;
      }
   }

   public static void beginHudComposition() {
      hudCompositionActive = true;
   }

   public static boolean isNormalPassEnabled(short s, char ch, int n) {
      return normalPassState >= 1;
   }

   public static void enableGuiLayerOnce() {
      if (!isInRenderPass()) {
         guiLayerState = 2;
      }
   }

   private static void flushBlurQueues(Map<String, BlurQueueEntry> queues, boolean gui) {
      if (!queues.isEmpty()) {
         for (BlurQueueEntry entry : queues.values()) {
            if (!entry.queue.isEmpty()) {
               blurShaderRenderer.beginMaskCapture(true, gui, entry.profile.key);
               entry.queue.flush(ShaderRenderPass.BLUR);
               blurShaderRenderer.endMaskCapture();
               savedGlState.restore((ShaderRenderPass)null);
            }
         }

         queues.clear();
      }
   }

   private static void renderUsedBlurProfiles(Map<String, BlurProfile> used, boolean gui) {
      if (!used.isEmpty()) {
         for (BlurProfile profile : used.values()) {
            blurShaderRenderer.renderProfileBlurPass(gui, profile);
         }

         used.clear();
      }
   }

   private static void discardUsedBlurProfiles(Map<String, BlurProfile> used, boolean gui) {
      if (!used.isEmpty()) {
         for (BlurProfile profile : used.values()) {
            blurShaderRenderer.discardMask(gui, profile.key);
         }

         used.clear();
      }
   }

   private static void discardAllBlur() {
      discardUsedBlurProfiles(usedHudBlurProfiles, false);
      discardUsedBlurProfiles(usedGuiBlurProfiles, true);
      hudBlurQueues.clear();
      guiBlurQueues.clear();
      blurShaderRenderer.resetAllMasks();
   }

   public static void flushRenderQueues(ScaledResolution sr, boolean flag) {
      if (!isShadersCompatible()) {
         warnIncompatibleSettings();
         return;
      }

      savedGlState.capture((RenderPassTask)null);
      boolean blurAllowed = ClientManagers.moduleManager.blur.isToggled()
            && (ClientManagers.moduleManager.blur.inScreens.getValue() || !flag)
         || ClientManagers.moduleManager.blur.inScreens.getValue() && flag;
      if (blurAllowed) {
         enterRenderPass();
         flushBlurQueues(hudBlurQueues, false);
         flushBlurQueues(guiBlurQueues, true);
         exitRenderPass();
         if (flag) {
            renderUsedBlurProfiles(usedGuiBlurProfiles, true);
            discardUsedBlurProfiles(usedHudBlurProfiles, false);
         } else {
            renderUsedBlurProfiles(usedHudBlurProfiles, false);
            discardUsedBlurProfiles(usedGuiBlurProfiles, true);
         }
      } else {
         discardAllBlur();
      }

      BlurShadowRenderQueue postBlurQueue = flag ? guiPostBlurQueue : hudPostBlurQueue;
      if (!postBlurQueue.isEmpty()) {
         enterRenderPass();
         postBlurQueue.flush(ShaderRenderPass.POST_BLUR);
         exitRenderPass();
         savedGlState.restore((ShaderRenderPass)null);
      }

      if (!flag) {
         boolean shadowToggled = ClientManagers.moduleManager.shadow.isToggled();
         if (shadowToggled) {
            for (ShadowQueueEntry entry : shadowQueues.values()) {
               if (!entry.queue.isEmpty()) {
                  Framebuffer mask = ClientManagers.moduleManager.shadow.getShadowMask(entry.profile);
                  ClientManagers.moduleManager.shadow.bindShadowMaskFramebuffer(mask);
                  enterRenderPass();
                  entry.queue.flush(ShaderRenderPass.SHADOW);
                  exitRenderPass();
                  ClientManagers.moduleManager.shadow.unbindShadowMaskFramebuffer();
                  savedGlState.restore((ShaderRenderPass)null);
               }
            }
         }

         shadowQueues.clear();
         if (shadowToggled) {
            ShadowProfile globalProfile = ClientManagers.moduleManager.shadow.getGlobalShadowProfile();
            ClientManagers.moduleManager.shadow
               .renderShadowOverlay(sr, ClientManagers.moduleManager.shadow.getShadowMask(globalProfile), globalProfile);

            for (ShadowProfile profile : usedShadowProfiles.values()) {
               if (!profile.key.equals(globalProfile.key)) {
                  ClientManagers.moduleManager.shadow
                     .renderShadowOverlay(sr, ClientManagers.moduleManager.shadow.getShadowMask(profile), profile);
               }
            }
         } else {
            for (ShadowProfile profile : usedShadowProfiles.values()) {
               ClientManagers.moduleManager.shadow.clearShadowMask(ClientManagers.moduleManager.shadow.getShadowMask(profile));
            }
         }

         usedShadowProfiles.clear();
      }
   }

   private static void enterRenderPass() {
      renderingPassFlag = 1;
   }

   public static void enableShadow() {
      if (!isInRenderPass()) {
         shadowState = 1;
      }
   }
}

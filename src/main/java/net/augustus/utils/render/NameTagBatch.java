package net.augustus.utils.render;

import it.unimi.dsi.fastutil.objects.Object2ObjectLinkedOpenHashMap;
import net.augustus.ClientManagers;
import net.augustus.modules.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderCounters;
import net.minecraft.client.renderer.RenderDevice;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GLCapabilities;

public final class NameTagBatch {
   private static final NameTagView VIEW = new NameTagView();
   private static final Object2ObjectLinkedOpenHashMap<String, int[]> GLYPHS = new Object2ObjectLinkedOpenHashMap<>();
   private static NameTagStream stream;
   private static WorldRenderer scratch;
   private static GLCapabilities context;
   private static FontRenderer font;
   private static ResourceLocation atlas;
   private static Runnable barrier;
   private static int epoch;
   private static boolean customColors;
   private static boolean active;
   private static int count;

   private NameTagBatch() {
   }

   public static void begin() {
      begin(NameTagBatch::flush);
   }

   public static void begin(Runnable flushPass) {
      end();
      barrier = flushPass;
      if (!RenderDevice.isMinecraftThread() || !ActiveRenderInfo.takeNameTagView(VIEW.matrix)
         || ShaderPipeline.shaderPackLoaded || ShaderPipeline.isShadowPass || !OpenGlHelper.useVbo()) {
         return;
      }
      FontRenderer current = Minecraft.getMinecraft().fontRendererObj;
      GLCapabilities gl = GL.getCapabilities();
      if (!gl.OpenGL30 || current == null || current.nameTagAtlas() == null) {
         return;
      }
      if (context != gl || font != current) {
         release(font);
         context = gl;
         font = current;
         atlas = font.nameTagAtlas();
         stream = new NameTagStream();
         scratch = new WorldRenderer(4096);
      }
      if (epoch != TextListCache.colorEpoch() || customColors != VideoSettings.current().ofCustomColors) {
         GLYPHS.clear();
         epoch = TextListCache.colorEpoch();
         customColors = VideoSettings.current().ofCustomColors;
      }
      VIEW.reset();
      active = stream.ready();
   }

   private static boolean ordinary(Entity entity) {
      if (!(entity instanceof EntityOtherPlayerMP || entity instanceof EntityArmorStand || entity.getClass() == EntityVillager.class)
         || entity.isSneaking()) {
         return false;
      }
      ModuleManager modules = ClientManagers.moduleManager;
      return !modules.nameTags.isToggled() && !modules.freelook.isToggled() && !modules.model.isToggled()
         && !(modules.blur.isToggled() && modules.blur.blurEntities.getValue())
         && !(modules.shadow.isToggled() && modules.shadow.shadowEntities.getValue());
   }

   public static boolean record(Entity entity, FontRenderer renderer, String text, int half, int line,
      float x, float y, float z, float yaw, float pitch) {
      if (active && renderer == font && font.nameTagAtlas() == atlas && ordinary(entity)
         && !ShaderPipeline.shaderPackLoaded && OpenGlHelper.useVbo()) {
         int[] vertices = GLYPHS.getAndMoveToLast(text);
         if (vertices == null) {
            vertices = font.buildNameTag(text, -half, scratch);
            if (vertices != null) {
               if (GLYPHS.size() == 256) {
                  GLYPHS.removeFirst();
               }
               GLYPHS.put(text, vertices);
            }
         }
         if (vertices != null) {
            if (count == NameTagStream.TAGS) {
               barrier.run();
            }
            VIEW.transform(x, y, z, yaw, pitch);
            stream.append(VIEW, count, half, line, vertices);
            count++;
            return true;
         }
      }
      if (barrier != null) {
         barrier.run();
      }
      return false;
   }

   public static void flush() {
      int tags = count;
      count = 0;
      if (tags == 0 || context != GL.getCapabilities()) {
         return;
      }
      int unit = GlStateManager.getActiveTextureUnit();
      GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
      int texture = GlStateManager.getBoundTexture();
      try {
         stream.draw(tags, font);
         if (RenderCounters.ENABLED) {
            RenderCounters.labels += tags;
            RenderCounters.labelFlushes++;
         }
      } finally {
         GlStateManager.bindTexture(texture);
         GlStateManager.setActiveTexture(unit);
      }
   }

   public static void end() {
      count = 0;
      active = false;
      barrier = null;
   }

   public static void release(FontRenderer renderer) {
      if (renderer == font && stream != null) {
         count = 0;
         active = false;
         stream.release(Display.isCreated() && context == GL.getCapabilities());
         GLYPHS.clear();
         scratch = null;
         stream = null;
         font = null;
         atlas = null;
         context = null;
      }
   }
}

package net.minecraft.client.renderer;

import baritone.Baritone;
import java.util.ArrayList;
import java.util.List;
import net.augustus.Augustus;
import net.augustus.modules.Module;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.shader.ShaderPasses;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.vertex.VboRegion;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.util.EnumWorldBlockLayer;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;

public class VboRenderList extends ChunkRenderContainer {
   private double viewEntityX2;
   private double viewEntityY2;
   private double viewEntityZ2;

   private final List<VboRegion> solidRegions = new ArrayList<>();

   private void drawRegion(VboRegion region, RenderChunk animated) {
      GlStateManager.pushMatrix();
      try {
         this.preRenderRegion(region.x, 0, region.z);
         if (animated != null) Augustus.getInstance().getModuleManager().chunkAnimator.applyChunkAnimation(animated);
         region.finishDraw(this);
      } finally {
         GlStateManager.popMatrix();
      }
   }

   @Override
   public void renderChunkLayer(EnumWorldBlockLayer layer) {
      this.renderChunkLayer(layer, false);
   }

   @Override
   void renderChunkLayer(EnumWorldBlockLayer layer, boolean defaultArrayBound) {
      if (!this.initialized || this.renderChunks.isEmpty()) return;
      boolean animate = Augustus.getInstance().getModuleManager().chunkAnimator.isToggled();
      boolean cached = ((Module)Augustus.getInstance().getModuleManager().baritone).isToggled()
         && (Boolean)Baritone.settings().renderCachedChunks.value && !Minecraft.getMinecraft().isSingleplayer();
      boolean group = !animate && !cached && layer == EnumWorldBlockLayer.SOLID && !ShaderPipeline.shaderPackLoaded;
      boolean usingArrays = false;
      int restoreArray = 0;
      VboRegion previous = null;
      try {
         for (int i = 0; i < this.renderChunks.size(); ++i) {
            RenderChunk section = (RenderChunk)this.renderChunks.get(i);
            VertexBuffer buffer = section.getVertexBufferByLayer(layer.ordinal());
            VboRegion region = buffer.getVboRegion();
            if (i == 0 && region == null && !ShaderPipeline.shaderPackLoaded) {
               if (supportsVertexArrays()) {
                  if (!defaultArrayBound) restoreArray = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
                  usingArrays = true;
               }
            } else if (usingArrays && region != null) {
               // A shared region must not change a section's saved pointers.
               GL30.glBindVertexArray(restoreArray);
               usingArrays = false;
            }
            if (previous != null && previous != region) {
               this.drawRegion(previous, null);
               previous = null;
            }
            if (region == null) {
               GlStateManager.pushMatrix();
               try {
                  this.preRenderChunk(section);
                  section.multModelviewMatrix();
                  if (usingArrays) {
                     buffer.bindTerrainArray(this);
                  } else {
                     buffer.bindBuffer();
                     this.setupArrayPointers();
                  }
                  buffer.drawArrays(GL11.GL_QUADS);
               } finally {
                  GlStateManager.popMatrix();
               }
            } else if (group) {
               if (region.drawCount() == 0) this.solidRegions.add(region);
               buffer.drawArrays(GL11.GL_QUADS);
            } else {
               // Transparent, cutout and shader passes must preserve the submitted order.
               previous = region;
               buffer.drawArrays(GL11.GL_QUADS);
               if (animate || cached) {
                  this.drawRegion(region, animate ? section : null);
                  previous = null;
               }
            }
            if (cached) GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
         }
         if (previous != null) this.drawRegion(previous, null);
         for (int i = 0; i < this.solidRegions.size(); ++i) this.drawRegion(this.solidRegions.get(i), null);
      } catch (RuntimeException | Error failure) {
         if (previous != null) previous.clearDraws();
         for (int i = 0; i < this.solidRegions.size(); ++i) this.solidRegions.get(i).clearDraws();
         throw failure;
      } finally {
         if (usingArrays) GL30.glBindVertexArray(restoreArray);
         this.solidRegions.clear();
         OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
         GlStateManager.resetColor();
         this.renderChunks.clear();
      }
   }

   public void preRenderRegion(int n, int n2, int n3) {
      GlStateManager.translate((float)((double)n - this.viewEntityX2), (float)((double)n2 - this.viewEntityY2), (float)((double)n3 - this.viewEntityZ2));
   }

   @Override
   public void initialize(double d, double d2, double d3) {
      this.viewEntityX2 = d;
      this.viewEntityY2 = d2;
      this.viewEntityZ2 = d3;
      super.initialize(d, d2, d3);
   }

   private static boolean supportsVertexArrays() {
      GLCapabilities gl = GL.getCapabilities();
      return gl.OpenGL30 || gl.GL_ARB_vertex_array_object;
   }

   // Client array enables are VAO state too, before the first section is bound.
   static int bindDefaultArray() {
      if (!supportsVertexArrays()) return 0;
      int previous = GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING);
      if (previous != 0) GL30.glBindVertexArray(0);
      return previous;
   }

   public static void enableClientArrays() {
      GL11.glEnableClientState(GL11.GL_VERTEX_ARRAY);
      OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
      GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
      OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
      GL11.glEnableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
      OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
      GL11.glEnableClientState(GL11.GL_COLOR_ARRAY);
   }

   public void setupArrayPointers() {
      if (ShaderPipeline.shaderPackLoaded) {
         ShaderPasses.setupArrayPointersVbo();
      } else {
         GL11.glVertexPointer(3, 5126, 28, 0L);
         GL11.glColorPointer(4, 5121, 28, 12L);
         GL11.glTexCoordPointer(2, 5126, 28, 16L);
         OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
         GL11.glTexCoordPointer(2, 5122, 28, 24L);
         OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
      }
   }
}

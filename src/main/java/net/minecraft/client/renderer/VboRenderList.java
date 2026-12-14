package net.minecraft.client.renderer;

import java.util.ArrayList;
import java.util.List;
import net.augustus.Augustus;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.shader.ShaderPasses;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.vertex.VboRegion;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.util.EnumWorldBlockLayer;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GLCapabilities;

public class VboRenderList extends ChunkRenderContainer {
   private double viewEntityX2;
   private double viewEntityY2;
   private double viewEntityZ2;

   private final List<VboRegion> regions = new ArrayList<>();

   private void drawRegion(VboRegion region, RenderChunk section, boolean arrays, EnumWorldBlockLayer indirectLayer) {
      GlStateManager.pushMatrix();
      try {
         if (section == null) {
            this.preRenderRegion(region.x, region.y, region.z);
         } else {
            // Run animation and cached-chunk blending at the original section origin.
            this.preRenderChunk(section, region.x, region.y, region.z);
         }
         region.finishDraw(this, arrays, indirectLayer);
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
      boolean cached = renderCachedChunks();
      boolean separate = cached || Augustus.getInstance().getModuleManager().chunkAnimator.isToggled() || ShaderPipeline.shaderPackLoaded;
      // A module can disable depth or enable blending even for a nominally opaque pass.
      boolean group = !separate && layer != EnumWorldBlockLayer.TRANSLUCENT
         && GL11.glIsEnabled(GL11.GL_DEPTH_TEST) && GL11.glGetBoolean(GL11.GL_DEPTH_WRITEMASK) && !GL11.glIsEnabled(GL11.GL_BLEND);
      boolean arrays = !ShaderPipeline.shaderPackLoaded && supportsVertexArrays();
      int restoreArray = arrays && !defaultArrayBound ? GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING) : 0;
      int restoreBuffer = GL11.glGetInteger(GL15.GL_ARRAY_BUFFER_BINDING);
      VboRegion pending = null;
      try {
         for (int i = 0; i < this.renderChunks.size(); ++i) {
            RenderChunk section = (RenderChunk)this.renderChunks.get(i);
            VertexBuffer buffer = section.getVertexBufferByLayer(layer.ordinal());
            VboRegion region = buffer.getVboRegion();
            if (pending != null && pending != region) {
               this.drawRegion(pending, null, arrays, null);
               pending = null;
            }
            if (region == null) {
               GlStateManager.pushMatrix();
               try {
                  this.preRenderChunk(section);
                  section.multModelviewMatrix();
                  if (arrays) {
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
               if (region.drawCount() == 0) this.regions.add(region);
               buffer.drawArrays(GL11.GL_QUADS);
            } else {
               // Only consecutive translucent ranges may share a submission.
               pending = region;
               buffer.drawArrays(GL11.GL_QUADS);
               if (separate) {
                  this.drawRegion(region, section, arrays, null);
                  pending = null;
               }
            }
            if (cached) GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
         }
         if (pending != null) this.drawRegion(pending, null, arrays, null);
         if (!this.regions.isEmpty()) this.drawGroups(layer, arrays);
      } catch (RuntimeException | Error failure) {
         if (pending != null) pending.clearDraws();
         for (int i = 0; i < this.regions.size(); ++i) this.regions.get(i).clearDraws();
         if (cached) GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
         throw failure;
      } finally {
         if (arrays) GL30.glBindVertexArray(restoreArray);
         this.regions.clear();
         OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, restoreBuffer);
         GlStateManager.resetColor();
         this.renderChunks.clear();
      }
   }

   private void drawGroups(EnumWorldBlockLayer layer, boolean arrays) {
      GLCapabilities gl = GL.getCapabilities();
      boolean indirect = arrays && (gl.OpenGL43 || gl.GL_ARB_multi_draw_indirect && (gl.OpenGL40 || gl.GL_ARB_draw_indirect));
      int previous = indirect ? GL11.glGetInteger(GL40.GL_DRAW_INDIRECT_BUFFER_BINDING) : 0;
      try {
         for (int i = 0; i < this.regions.size(); ++i) {
            this.drawRegion(this.regions.get(i), null, arrays, indirect ? layer : null);
         }
      } finally {
         if (indirect) OpenGlHelper.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, previous);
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

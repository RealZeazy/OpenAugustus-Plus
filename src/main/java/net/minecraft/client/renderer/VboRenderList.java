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
import org.lwjgl.opengl.GL11;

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
      if (!this.initialized || this.renderChunks.isEmpty()) return;
      boolean animate = Augustus.getInstance().getModuleManager().chunkAnimator.isToggled();
      boolean cached = ((Module)Augustus.getInstance().getModuleManager().baritone).isToggled()
         && (Boolean)Baritone.settings().renderCachedChunks.value && !Minecraft.getMinecraft().isSingleplayer();
      boolean group = !animate && !cached && layer == EnumWorldBlockLayer.SOLID && !ShaderPipeline.shaderPackLoaded;
      VboRegion previous = null;
      try {
         for (int i = 0; i < this.renderChunks.size(); ++i) {
            RenderChunk section = (RenderChunk)this.renderChunks.get(i);
            VertexBuffer buffer = section.getVertexBufferByLayer(layer.ordinal());
            VboRegion region = buffer.getVboRegion();
            if (previous != null && previous != region) {
               this.drawRegion(previous, null);
               previous = null;
            }
            if (region == null) {
               GlStateManager.pushMatrix();
               try {
                  this.preRenderChunk(section);
                  section.multModelviewMatrix();
                  buffer.bindBuffer();
                  this.setupArrayPointers();
                  buffer.drawArrays(GL11.GL_QUADS);
               } finally {
                  GlStateManager.popMatrix();
               }
            } else if (group) {
               if (region.drawCount() == 0) this.solidRegions.add(region);
               buffer.drawArrays(GL11.GL_QUADS);
            } else {
               // Transparent, cutout and shader passes must preserve the submitted order.
               buffer.drawArrays(GL11.GL_QUADS);
               if (animate || cached) this.drawRegion(region, animate ? section : null);
               else previous = region;
            }
            if (cached) GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
         }
         if (previous != null) this.drawRegion(previous, null);
         for (int i = 0; i < this.solidRegions.size(); ++i) this.drawRegion(this.solidRegions.get(i), null);
      } finally {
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

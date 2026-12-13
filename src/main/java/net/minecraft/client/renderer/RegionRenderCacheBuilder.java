package net.minecraft.client.renderer;

import net.minecraft.util.EnumWorldBlockLayer;

public class RegionRenderCacheBuilder {
   private final WorldRenderer[] worldRenderers = new WorldRenderer[EnumWorldBlockLayer.values().length];

   public final net.minecraft.client.renderer.chunk.VisGraph visibility = new net.minecraft.client.renderer.chunk.VisGraph();

   public void clearResources() {
      for (WorldRenderer layer : this.worldRenderers) layer.clearSectionResources();
   }

   public void release() {
      for (WorldRenderer layer : this.worldRenderers) {
         if (layer.isDrawing()) layer.finishDrawing();
         layer.setTranslation(0.0, 0.0, 0.0);
         layer.setBlockLayer(null);
         layer.reset();
      }
   }

   public RegionRenderCacheBuilder() {
      this.worldRenderers[EnumWorldBlockLayer.SOLID.ordinal()] = new WorldRenderer(262144);
      this.worldRenderers[EnumWorldBlockLayer.CUTOUT.ordinal()] = new WorldRenderer(65536);
      this.worldRenderers[EnumWorldBlockLayer.CUTOUT_MIPPED.ordinal()] = new WorldRenderer(65536);
      this.worldRenderers[EnumWorldBlockLayer.TRANSLUCENT.ordinal()] = new WorldRenderer(131072);
   }

   public WorldRenderer getWorldRendererByLayer(EnumWorldBlockLayer enumWorldBlockLayer) {
      return this.worldRenderers[enumWorldBlockLayer.ordinal()];
   }

   public WorldRenderer getWorldRendererByLayerId(int n) {
      return this.worldRenderers[n];
   }
}

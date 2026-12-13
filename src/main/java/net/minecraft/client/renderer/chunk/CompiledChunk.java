package net.minecraft.client.renderer.chunk;

import net.minecraft.client.renderer.WorldRenderer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.BitSet;
import java.util.List;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;

public class CompiledChunk {
   public static final CompiledChunk DUMMY = new CompiledChunk.DefaultCompiledChunk();
   static final CompiledChunk EMPTY = new CompiledChunk();
   static {
      SetVisibility open = new SetVisibility();
      open.setAllVisible(true);
      EMPTY.setVisibility(open);
   }

   private int used;
   private int started;
   private List<TileEntity> tileEntities;
   private List<TileEntity> globalTiles;
   private SetVisibility setVisibility;
   private WorldRenderer.State state;
   private BitSet[] animatedSprites;

   public boolean isLayerEmpty(EnumWorldBlockLayer layer) {
      return (this.used & 1 << layer.ordinal()) == 0;
   }

   public BitSet getAnimatedSprites(EnumWorldBlockLayer layer) {
      return this.animatedSprites == null ? null : this.animatedSprites[layer.ordinal()];
   }

   public List<TileEntity> getTileEntities() {
      return this.tileEntities == null ? Collections.emptyList() : this.tileEntities;
   }

   public void addTileEntity(TileEntity tileEntity) {
      if (this.tileEntities == null) this.tileEntities = new ArrayList<>(4);
      this.tileEntities.add(tileEntity);
   }

   void addGlobalTile(TileEntity tileEntity) {
      if (this.globalTiles == null) this.globalTiles = new ArrayList<>(1);
      this.globalTiles.add(tileEntity);
   }

   List<TileEntity> globalTiles() {
      return this.globalTiles == null ? Collections.emptyList() : this.globalTiles;
   }

   public WorldRenderer.State getState() {
      return this.state;
   }

   public boolean isVisible(EnumFacing facing, EnumFacing facing2) {
      return this.setVisibility != null && this.setVisibility.isVisible(facing, facing2);
   }

   public int getVisibleExits(int entrances) {
      return this.setVisibility == null || entrances == 0 ? 63 : this.setVisibility.exits(entrances);
   }

   public void setLayerUsed(EnumWorldBlockLayer layer) {
      this.used |= 1 << layer.ordinal();
   }

   public void setVisibility(SetVisibility visibility) {
      this.setVisibility = visibility;
   }

   public void setAnimatedSprites(EnumWorldBlockLayer layer, BitSet sprites) {
      if (this.animatedSprites == null) {
         if (sprites == null) return;
         this.animatedSprites = new BitSet[RenderChunk.ENUM_WORLD_BLOCK_LAYERS.length];
      }
      this.animatedSprites[layer.ordinal()] = sprites;
   }

   public boolean isLayerStarted(EnumWorldBlockLayer layer) {
      return (this.started & 1 << layer.ordinal()) != 0;
   }

   public void setLayerStarted(EnumWorldBlockLayer layer) {
      this.started |= 1 << layer.ordinal();
   }

   public void setState(WorldRenderer.State state2) {
      this.state = state2;
   }

   public boolean isEmpty() {
      return this.used == 0;
   }


   public static final class DefaultCompiledChunk extends CompiledChunk {
      @Override
      public void setAnimatedSprites(EnumWorldBlockLayer enumWorldBlockLayer, BitSet bitSet) {
         throw new UnsupportedOperationException();
      }

      @Override
      public boolean isVisible(EnumFacing facing, EnumFacing facing2) {
         return false;
      }

      @Override
      public void setLayerUsed(EnumWorldBlockLayer enumWorldBlockLayer) {
         throw new UnsupportedOperationException();
      }

      @Override
      public void setLayerStarted(EnumWorldBlockLayer enumWorldBlockLayer) {
         throw new UnsupportedOperationException();
      }
   }
}

package net.minecraft.client.renderer;

import java.util.HashMap;
import java.util.Map;
import net.augustus.utils.MutableReference;
import net.minecraft.client.renderer.chunk.IRenderChunkFactory;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.vertex.VboRegion;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;

public class ViewFrustum {
   public final RenderGlobal renderGlobal;
   public final World world;
   public int countChunksY;
   public int countChunksX;
   public int countChunksZ;
   public RenderChunk[] renderChunks;
   private final Map<ChunkCoordIntPair, VboRegion[]> mapVboRegions = new HashMap<>();
   private final boolean regions;

   public void updateChunkPositions(double eyeX, double eyeZ) {
      int originX = MathHelper.floor_double(eyeX) - 8;
      int originZ = MathHelper.floor_double(eyeZ) - 8;
      MutableReference notify = new MutableReference(true);
      for (int z = 0; z < this.countChunksZ; ++z) {
         int baseZ = this.getBaseCoordinate(originZ, this.countChunksZ << 4, z);
         for (int x = 0; x < this.countChunksX; ++x) {
            int baseX = this.getBaseCoordinate(originX, this.countChunksX << 4, x);
            int column = z * this.countChunksY * this.countChunksX + x;
            BlockPos current = this.renderChunks[column].getPosition();
            if (current.getX() == baseX && current.getZ() == baseZ) continue;
            notify.setValue(true);
            VboRegion[] slices = this.regions ? this.regionsFor(baseX, baseZ) : null;
            for (int y = 0; y < this.countChunksY; ++y) {
               RenderChunk section = this.renderChunks[column + y * this.countChunksX];
               section.setPosition(new BlockPos(baseX, y << 4, baseZ), notify);
               if (slices != null) this.attach(section, slices);
            }
         }
      }
      if (this.regions) {
         java.util.Iterator<VboRegion[]> iterator = this.mapVboRegions.values().iterator();
         while (iterator.hasNext()) {
            VboRegion[] slices = iterator.next();
            if (slices[0].isUnused()) {
               for (VboRegion region : slices) region.deleteGlBuffers();
               iterator.remove();
            }
         }
      }
   }

   public ViewFrustum(World world2, int n, RenderGlobal renderGlobal2, IRenderChunkFactory renderChunkFactory) {
      this.renderGlobal = renderGlobal2;
      this.regions = renderGlobal2 != null && ChunkRenderContainer.useRenderRegions() && OpenGlHelper.useVbo();
      this.world = world2;
      this.setCountChunksXYZ(n);
      this.createRenderChunks(renderChunkFactory);
   }

   public void deleteVboRegions() {
      for (VboRegion[] slices : this.mapVboRegions.values()) {
         for (VboRegion region : slices) region.deleteGlBuffers();
      }
      this.mapVboRegions.clear();
   }

   public void createRenderChunks(IRenderChunkFactory renderChunkFactory) {
      this.renderChunks = new RenderChunk[this.countChunksX * this.countChunksY * this.countChunksZ];
      int n2 = 0;

      for (int i = 0; i < this.countChunksX; i++) {
         for (int j = 0; j < this.countChunksY; j++) {
            for (int k = 0; k < this.countChunksZ; k++) {
               int n3 = (k * this.countChunksY + j) * this.countChunksX + i;
               BlockPos pos = new BlockPos(i * 16, j * 16, k * 16);
               this.renderChunks[n3] = renderChunkFactory.makeRenderChunk(this.world, this.renderGlobal, pos, n2++);
               if (this.regions) {
                  this.attach(this.renderChunks[n3], this.regionsFor(pos.getX(), pos.getZ()));
               }
            }
         }
      }

      for (int m = 0; m < this.renderChunks.length; m++) {
         RenderChunk renderChunk = this.renderChunks[m];

         for (int idx = 0; idx < EnumFacing.VALUES.length; idx++) {
            EnumFacing facing = EnumFacing.VALUES[idx];
            BlockPos neighbor = renderChunk.getBlockPosOffset16(facing);
            renderChunk.setRenderChunkNeighbour(facing, this.slot(neighbor.getX() >> 4, neighbor.getY() >> 4, neighbor.getZ() >> 4));
         }
      }
   }

   public void markBlocksForUpdate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ) {
      this.markBlocksForUpdate(minX, minY, minZ, maxX, maxY, maxZ, true);
   }

   boolean markBlocksForUpdate(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, boolean geometryChanged) {
      boolean refreshLists = geometryChanged;
      int bottom = Math.max(0, minY >> 4);
      int top = Math.min(this.countChunksY - 1, maxY >> 4);
      for (int z = minZ >> 4; z <= maxZ >> 4; ++z) {
         for (int x = minX >> 4; x <= maxX >> 4; ++x) {
            for (int y = bottom; y <= top; ++y) {
               RenderChunk section = this.getRenderChunk(x << 4, y << 4, z << 4);
               if (section != null) {
                  if (geometryChanged) {
                     section.setNeedsUpdate(true);
                  } else {
                     section.markLightForUpdate();
                     // Empty meshes aren't in the visible rebuild list until marked dirty.
                     refreshLists |= section.compiledChunk.isEmpty();
                  }
               }
            }
         }
      }
      return refreshLists;
   }

   private int getBaseCoordinate(int n, int n2, int n3) {
      int n4 = n3 * 16;
      int n5 = n4 - n + n2 / 2;
      if (n5 < 0) {
         n5 -= n2 - 1;
      }

      return n4 - n5 / n2 * n2;
   }

   // Horizontal neighbors are linked in a ring; world lookups must not alias a recycled slot.
   private RenderChunk slot(int x, int y, int z) {
      if (y < 0 || y >= this.countChunksY) {
         return null;
      }
      int row = Math.floorMod(z, this.countChunksZ) * this.countChunksY + y;
      return this.renderChunks[row * this.countChunksX + Math.floorMod(x, this.countChunksX)];
   }

   public RenderChunk getRenderChunk(int x, int y, int z) {
      RenderChunk section = this.slot(x >> 4, y >> 4, z >> 4);
      if (section == null) {
         return null;
      }
      BlockPos pos = section.getPosition();
      return pos.getX() == (x & ~15) && pos.getZ() == (z & ~15) ? section : null;
   }

   private VboRegion[] regionsFor(int x, int z) {
      int regionX = x & -VboRegion.WIDTH;
      int regionZ = z & -VboRegion.WIDTH;
      ChunkCoordIntPair key = new ChunkCoordIntPair(regionX, regionZ);
      VboRegion[] slices = this.mapVboRegions.get(key);
      if (slices == null) {
         slices = new VboRegion[this.countChunksY * 16 / VboRegion.HEIGHT];
         for (int i = 0; i < slices.length; ++i) {
            slices[i] = new VboRegion(null, regionX, i * VboRegion.HEIGHT, regionZ);
         }
         this.mapVboRegions.put(key, slices);
      }
      return slices;
   }

   private void attach(RenderChunk section, VboRegion[] slices) {
      VboRegion region = slices[section.getPosition().getY() / VboRegion.HEIGHT];
      for (int i = 0; i < RenderChunk.ENUM_WORLD_BLOCK_LAYERS.length; ++i) {
         section.getVertexBufferByLayer(i).setVboRegion(region);
      }
   }

   public RenderChunk getRenderChunk(BlockPos pos) {
      return this.getRenderChunk(pos.getX(), pos.getY(), pos.getZ());
   }

   public void setCountChunksXYZ(int n) {
      int n2 = n * 2 + 1;
      this.countChunksX = n2;
      this.countChunksY = 16;
      this.countChunksZ = n2;
   }

   public void deleteGlResources() {
      for (RenderChunk renderChunk : this.renderChunks) {
         renderChunk.deleteGlResources();
      }

      this.deleteVboRegions();
   }
}

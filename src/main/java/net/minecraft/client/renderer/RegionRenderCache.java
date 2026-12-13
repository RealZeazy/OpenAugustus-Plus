package net.minecraft.client.renderer;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.MutableBlockPosition;
import net.minecraft.client.renderer.lighting.DynamicLights;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.init.Blocks;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;

public class RegionRenderCache extends ChunkCache {
   private static final int CACHE_LIMIT = 17;
   private static final ArrayDeque<int[]> LIGHTS = new ArrayDeque<>();
   private static final ArrayDeque<IBlockState[]> STATES = new ArrayDeque<>();
   private final int originX;
   private final int originY;
   private final int originZ;
   private final int width;
   private final int depth;
   private final int height;
   private final boolean dynamic;
   private final boolean noSky;
   private final WorldType type;
   private final BiomeGenBase[] biomes;
   private Map<BlockPos, TileEntity> tiles;
   private int[] light;
   private IBlockState[] states;

   public RegionRenderCache(World world, int x, int y, int z, int maxX, int maxY, int maxZ, int pad) {
      this(world, x, y, z, maxX, maxY, maxZ, pad, VideoSettings.isDynamicLights());
   }

   RegionRenderCache(World world, int x, int y, int z, int maxX, int maxY, int maxZ, int pad, boolean dynamic) {
      super(world, x, y, z, maxX, maxY, maxZ, pad);
      this.originX = x - pad;
      this.originY = y - pad;
      this.originZ = z - pad;
      this.width = maxX + pad + 1 - this.originX;
      this.height = maxY + pad + 1 - this.originY;
      this.depth = maxZ + pad + 1 - this.originZ;
      this.type = world.getWorldType();
      this.dynamic = dynamic;
      this.noSky = world.provider.getHasNoSky();
      this.biomes = new BiomeGenBase[this.width * this.depth];
      int size = this.width * this.height * this.depth;
      synchronized (STATES) {
         this.states = STATES.pollLast();
         this.light = LIGHTS.pollLast();
      }
      if (this.states == null || this.states.length < size) this.states = new IBlockState[size];
      if (this.light == null || this.light.length < size) this.light = new int[size];
      this.capture();
   }

   // Executed before worker admission. Keep X contiguous, including a two-block AO border.
   private void capture() {
      MutableBlockPosition pos = new MutableBlockPosition(0, 0, 0);
      int sampleY = MathHelper.clamp_int(this.originY + 2, 0, 255);
      int index = 0;
      for (int dy = 0; dy < this.height; ++dy) {
         int y = this.originY + dy;
         for (int dz = 0; dz < this.depth; ++dz) {
            int z = this.originZ + dz;
            for (int dx = 0; dx < this.width; ++dx, ++index) {
               int x = this.originX + dx;
               Chunk chunk = this.chunkArray[(x >> 4) - this.chunkX][(z >> 4) - this.chunkZ];
               if (dy == 0) {
                  pos.setXyz(x, sampleY, z);
                  this.biomes[dz * this.width + dx] = this.worldObj.getBiomeGenForCoords(pos);
               }
               if (y < 0 || y >= 256 || chunk == null) {
                  this.states[index] = Blocks.air.getDefaultState();
                  this.light[index] = 15 << 28;
                  continue;
               }
               IBlockState state;
               if (this.type == WorldType.DEBUG_WORLD) {
                  pos.setXyz(x, y, z);
                  state = chunk.getBlockState(pos);
               } else {
                  state = chunk.getBlockState(x, y, z);
               }
               this.states[index] = state;
               int sky = this.noSky ? 0 : chunk.getLightFor(EnumSkyBlock.SKY, x, y, z);
               int block = chunk.getLightFor(EnumSkyBlock.BLOCK, x, y, z);
               this.light[index] = sky << 28 | block << 24;
               if (state.getBlock().getUseNeighborBrightness()
                     && (dx == 0 || dy == 0 || dz == 0 || dx + 1 == this.width || dy + 1 == this.height || dz + 1 == this.depth)) {
                  this.light[index] |= this.exteriorLight(x, y, z);
               }
               if (state.getBlock().hasTileEntity()) {
                  BlockPos key = new BlockPos(x, y, z);
                  Chunk.EnumCreateEntityType lookup = dx >= 2 && dx < 18 && dy >= 2 && dy < 18 && dz >= 2 && dz < 18
                     ? Chunk.EnumCreateEntityType.QUEUED : Chunk.EnumCreateEntityType.CHECK;
                  TileEntity tile = chunk.getTileEntity(key, lookup);
                  if (tile != null) {
                     if (this.tiles == null) this.tiles = new HashMap<>();
                     this.tiles.put(key, tile);
                  }
               }
            }
         }
      }
   }

   // Border slabs can sample beyond the AO snapshot. Seed the unresolved lightmap with the
   // external maxima now, so a worker never has to sample a live chunk for an in-bounds cell.
   private int exteriorLight(int x, int y, int z) {
      int sky = 0;
      int block = 0;
      for (EnumFacing face : EnumFacing.VALUES) {
         int nx = x + face.getFrontOffsetX();
         int ny = y + face.getFrontOffsetY();
         int nz = z + face.getFrontOffsetZ();
         if (this.index(nx, ny, nz) >= 0) continue;
         if (!this.noSky) sky = Math.max(sky, this.getLightFor(EnumSkyBlock.SKY, nx, ny, nz));
         block = Math.max(block, this.getLightFor(EnumSkyBlock.BLOCK, nx, ny, nz));
      }
      return sky << 20 | block << 4;
   }

   private int index(int x, int y, int z) {
      int dx = x - this.originX;
      int dy = y - this.originY;
      int dz = z - this.originZ;
      if ((dx | dy | dz) < 0 || dx >= this.width || dy >= this.height || dz >= this.depth) return -1;
      return (dy * this.depth + dz) * this.width + dx;
   }

   @Override
   public IBlockState getBlockState2(int x, int y, int z) {
      int index = this.index(x, y, z);
      return index < 0 ? super.getBlockState2(x, y, z) : this.states[index];
   }

   @Override
   public IBlockState getBlockState(BlockPos pos) {
      return this.getBlockState2(pos.getX(), pos.getY(), pos.getZ());
   }

   @Override
   public IBlockState getBlockState(double x, double y, double z) {
      return this.getBlockState2(MathHelper.floor_double(x), MathHelper.floor_double(y), MathHelper.floor_double(z));
   }

   @Override
   public TileEntity getTileEntity(BlockPos pos) {
      return this.tiles == null ? null : this.tiles.get(pos);
   }

   @Override
   public WorldType getWorldType() {
      return this.type;
   }

   @Override
   public BiomeGenBase getBiomeGenForCoords(BlockPos pos) {
      int x = pos.getX() - this.originX;
      int z = pos.getZ() - this.originZ;
      if ((x | z) < 0 || x >= this.width || z >= this.depth) return super.getBiomeGenForCoords(pos);
      return this.biomes[z * this.width + x];
   }

   @Override
   public int getLightFor(EnumSkyBlock kind, int x, int y, int z) {
      int index = this.index(x, y, z);
      if (index >= 0) return this.light[index] >>> (kind == EnumSkyBlock.SKY ? 28 : 24) & 15;
      int col = (x >> 4) - this.chunkX;
      int row = (z >> 4) - this.chunkZ;
      if (y < 0 || y >= 256 || (col | row) < 0 || col >= this.chunkArray.length || row >= this.chunkArray[col].length) {
         return kind.defaultLightValue;
      }
      Chunk chunk = this.chunkArray[col][row];
      return chunk == null ? kind.defaultLightValue : chunk.getLightFor(kind, x, y, z);
   }

   @Override
   public int getCombinedLight(int x, int y, int z, int minimum) {
      int index = this.index(x, y, z);
      int cached = index < 0 ? 0 : this.light[index];
      // The high byte holds raw sky/block nibbles. Bit 8 marks a resolved lightmap value.
      if ((cached & 256) == 0) {
         int sky = cached >>> 20 & 15;
         int block = cached >>> 4 & 15;
         IBlockState state = index < 0 ? super.getBlockState2(x, y, z) : this.states[index];
         if (state.getBlock().getUseNeighborBrightness()) {
            for (EnumFacing face : EnumFacing.VALUES) {
               int nx = x + face.getFrontOffsetX();
               int ny = y + face.getFrontOffsetY();
               int nz = z + face.getFrontOffsetZ();
               int neighbor = this.index(nx, ny, nz);
               if (neighbor >= 0) {
                  int raw = this.light[neighbor];
                  if (!this.noSky) sky = Math.max(sky, raw >>> 28);
                  block = Math.max(block, raw >>> 24 & 15);
               } else if (index < 0) {
                  if (!this.noSky) sky = Math.max(sky, this.getLightFor(EnumSkyBlock.SKY, nx, ny, nz));
                  block = Math.max(block, this.getLightFor(EnumSkyBlock.BLOCK, nx, ny, nz));
               }
            }
         } else if (index >= 0) {
            if (!this.noSky) sky = cached >>> 28;
            block = cached >>> 24 & 15;
         } else {
            if (!this.noSky) sky = this.getLightFor(EnumSkyBlock.SKY, x, y, z);
            block = this.getLightFor(EnumSkyBlock.BLOCK, x, y, z);
         }
         int packed = sky << 20 | block << 4;
         if (this.dynamic && !state.getBlock().isOpaqueCube()) packed = DynamicLights.getCombinedLight(x, y, z, packed);
         cached = (cached & 0xff000000) | packed | 256;
         if (index >= 0) this.light[index] = cached;
      }
      return (cached & 0xf00000) | Math.max(cached & 255, minimum << 4);
   }

   public static void freeLights(int[] values) {
      synchronized (STATES) {
         if (values != null && LIGHTS.size() < CACHE_LIMIT) LIGHTS.add(values);
      }
   }

   public static void freeStates(IBlockState[] values) {
      synchronized (STATES) {
         if (values != null && STATES.size() < CACHE_LIMIT) STATES.add(values);
      }
   }

   public void freeBuffers() {
      freeLights(this.light);
      freeStates(this.states);
      this.light = null;
      this.states = null;
      this.tiles = null;
   }
}

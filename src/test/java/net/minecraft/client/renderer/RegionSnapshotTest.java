package net.minecraft.client.renderer;

import java.util.Random;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.profiler.Profiler;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.util.BlockPos;
import net.minecraft.world.ChunkCache;
import net.minecraft.world.World;
import net.minecraft.world.WorldProviderSurface;
import net.minecraft.world.WorldType;
import net.minecraft.world.biome.BiomeGenBase;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.IChunkProvider;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;
import net.minecraft.world.storage.WorldInfo;

public final class RegionSnapshotTest {
   static final class Scene extends World {
      private final Chunk[][] chunks = new Chunk[3][3];
      boolean changed;

      Scene(boolean noSky) {
         super(null, new WorldInfo(), new WorldProviderSurface(), new Profiler(), true);
         this.provider.hasNoSky = noSky;
         Random random = new Random(55);
         for (int cx = -2; cx <= 0; ++cx) {
            for (int cz = -1; cz <= 1; ++cz) {
               Chunk chunk = this.chunks[cx + 2][cz + 1] = new Chunk(this, cx, cz);
               for (int sy : new int[]{0, 1, 14, 15}) {
                  ExtendedBlockStorage data = new ExtendedBlockStorage(sy << 4, !noSky);
                  chunk.getBlockStorageArray()[sy] = data;
                  for (int cell = 0; cell < 4096; ++cell) {
                     IBlockState state = cell % 5 == 0 ? Blocks.stone_slab.getDefaultState() : Blocks.stone.getDefaultState();
                     data.set(cell & 15, cell >> 8, cell >> 4 & 15, state);
                     if (!noSky) data.getSkylightArray().setIndex(cell, random.nextInt(16));
                     data.getBlocklightArray().setIndex(cell, random.nextInt(16));
                  }
               }
            }
         }
      }

      @Override
      public Chunk getChunkFromChunkCoords(int x, int z) {
         return this.chunks[x + 2][z + 1];
      }

      @Override
      public WorldType getWorldType() {
         return WorldType.DEFAULT;
      }

      @Override
      public BiomeGenBase getBiomeGenForCoords(BlockPos pos) {
         return this.changed ? BiomeGenBase.desert : BiomeGenBase.plains;
      }

      @Override
      public int getRenderDistanceChunks() {
         return 1;
      }

      @Override
      public IChunkProvider createChunkProvider() {
         throw new UnsupportedOperationException();
      }
   }

   @org.junit.Test
   public void keepsSectionSamplesStable() {
      Bootstrap.register();
      for (boolean noSky : new boolean[]{true, false}) {
         Scene scene = new Scene(noSky);
         for (int floor : new int[]{0, 240}) {
            scene.changed = false;
            BlockPos marker = new BlockPos(-9, floor + 9, 4);
            Chunk center = scene.getChunkFromChunkCoords(-1, 0);
            TileEntityChest chest = new TileEntityChest();
            center.getTileEntityMap().put(marker, chest);
            ExtendedBlockStorage cells = center.getBlockStorageArray()[floor >> 4];
            cells.set(7, 9, 4, Blocks.chest.getDefaultState());
            ChunkCache reference = new ChunkCache(scene, -17, floor - 1, -1, 0, floor + 16, 16, 1);
            RegionRenderCache snapshot = new RegionRenderCache(scene, -17, floor - 1, -1, 0, floor + 16, 16, 1, false);
            for (int x = -18; x <= 1; ++x) {
               for (int z = -2; z <= 17; ++z) {
                  for (int y = floor - 2; y <= floor + 17; ++y) {
                     check(reference.getBlockState2(x, y, z) == snapshot.getBlockState(x + 0.5, y + 0.8, z + 0.001));
                     check(reference.getCombinedLight(x, y, z, 15) == snapshot.getCombinedLight(x, y, z, 15));
                     check(reference.getCombinedLight(x, y, z, 0) == snapshot.getCombinedLight(x, y, z, 0));
                  }
               }
            }
            int original = snapshot.getCombinedLight(-9, floor + 9, 4, 0);
            scene.changed = true;
            center.getTileEntityMap().clear();
            cells.set(7, 9, 4, Blocks.air.getDefaultState());
            cells.getBlocklightArray().set(7, 9, 4, 15);
            check(snapshot.getBlockState(marker).getBlock() == Blocks.chest);
            check(snapshot.getTileEntity(marker) == chest);
            check(snapshot.getBiomeGenForCoords(marker) == BiomeGenBase.plains);
            check(snapshot.getCombinedLight(-9, floor + 9, 4, 0) == original);
            check(snapshot.getBlockState2(-19, floor, -2) == reference.getBlockState2(-19, floor, -2));
            snapshot.freeBuffers();
            snapshot.freeBuffers();
         }
      }
      System.out.println("RegionSnapshotTest OK: 32000 samples, skylight, neighbor brightness, biomes, tile and mutation");
   }

   private static void check(boolean value) {
      if (!value) throw new AssertionError();
   }
}

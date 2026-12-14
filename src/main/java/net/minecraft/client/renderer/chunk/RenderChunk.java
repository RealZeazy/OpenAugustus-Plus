package net.minecraft.client.renderer.chunk;

import baritone.Baritone;
import baritone.api.BaritoneAPI;
import baritone.api.utils.IPlayerContext;
import baritone.utils.BlockStateInterface;
import java.nio.FloatBuffer;
import java.util.BitSet;
import java.util.concurrent.locks.ReentrantLock;
import net.augustus.Augustus;
import net.augustus.events.EventRenderBlock;
import net.augustus.events.listeners.ChunkUnloadListener;
import net.augustus.events.listeners.RenderBlockListener;
import net.augustus.modules.Module;
import net.augustus.utils.MutableReference;
import net.minecraft.block.Block;
import net.minecraft.block.BlockCactus;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.BlockRendererDispatcher;
import net.minecraft.client.renderer.ChunkRenderContainer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RegionRenderCache;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.ViewFrustum;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.block.BlockRenderContext;
import net.minecraft.client.renderer.block.MutableBlockPosition;
import net.minecraft.client.renderer.block.model.CustomBlockLayers;
import net.minecraft.client.renderer.culling.AabbFrame;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.shader.ShaderVertexWriter;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

public class RenderChunk {
   public static final EnumWorldBlockLayer[] ENUM_WORLD_BLOCK_LAYERS = EnumWorldBlockLayer.values();
   public static int renderChunksUpdated;
   private static final float SECTION_SCALE = 1.000001F;
   private static FloatBuffer modelviewMatrix;
   private final RenderGlobal renderGlobal;
   private final ReentrantLock lockCompileTask = new ReentrantLock();
   private final int index;
   private final VertexBuffer[] vertexBuffers = new VertexBuffer[ENUM_WORLD_BLOCK_LAYERS.length];
   private final boolean isMipmaps;
   public volatile CompiledChunk compiledChunk = CompiledChunk.DUMMY;
   public AxisAlignedBB boundingBox;
   public int regionX;
   public int regionZ;
   public AabbFrame boundingBoxParent;
   private final World world;
   private BlockPos position;
   private volatile ChunkCompileTaskGenerator compileTask;
   private int frameIndex = -1;
   private volatile boolean needsUpdate = true;
   private volatile boolean pendingGeometry = true;
   private float sortedX = Float.POSITIVE_INFINITY;
   private float sortedY;
   private float sortedZ;
   private final BlockPos[] positionOffsets16 = new BlockPos[EnumFacing.VALUES.length];
   private boolean playerUpdate = false;
   private Chunk chunk;
   private final RenderChunk[] renderChunkNeighbours = new RenderChunk[EnumFacing.VALUES.length];
   private final RenderChunk[] renderChunkNeighboursValid = new RenderChunk[EnumFacing.VALUES.length];
   private boolean renderChunkNeighboursUpdated = false;
   private final RenderGlobal.ContainerLocalRenderInformation renderInfo = new RenderGlobal.ContainerLocalRenderInformation(this, null, 0);

   public void deleteGlResources() {
      this.stopCompileTask();

      for (int i = 0; i < ENUM_WORLD_BLOCK_LAYERS.length; i++) {
         if (this.vertexBuffers[i] != null) {
            this.vertexBuffers[i].deleteGlBuffers();
         }
      }
   }

   public BlockPos getPosition() {
      return this.position;
   }

   public VertexBuffer getVertexBufferByLayer(int n) {
      return this.vertexBuffers[n];
   }

   private void updateRenderChunkNeighboursValid() {
      int x = this.getPosition().getX();
      int z = this.getPosition().getZ();
      int n = EnumFacing.NORTH.ordinal();
      int n2 = EnumFacing.SOUTH.ordinal();
      int n3 = EnumFacing.WEST.ordinal();
      int n4 = EnumFacing.EAST.ordinal();
      this.renderChunkNeighboursValid[n] = this.renderChunkNeighbours[n].getPosition().getZ() == z - 16 ? this.renderChunkNeighbours[n] : null;
      this.renderChunkNeighboursValid[n2] = this.renderChunkNeighbours[n2].getPosition().getZ() == z + 16 ? this.renderChunkNeighbours[n2] : null;
      this.renderChunkNeighboursValid[n3] = this.renderChunkNeighbours[n3].getPosition().getX() == x - 16 ? this.renderChunkNeighbours[n3] : null;
      this.renderChunkNeighboursValid[n4] = this.renderChunkNeighbours[n4].getPosition().getX() == x + 16 ? this.renderChunkNeighbours[n4] : null;
      this.renderChunkNeighboursUpdated = true;
   }

   @Override
   public String toString() {
      return "pos: " + this.getPosition() + ", frameIndex: " + this.frameIndex;
   }

   private BlockStateInterface cachedBlocks() {
      if (((Module)Augustus.getInstance().getModuleManager().baritone).isToggled() && (Boolean)Baritone.settings().renderCachedChunks.value && !Minecraft.getMinecraft().isSingleplayer()) {
         Baritone baritone = (Baritone)BaritoneAPI.getProvider().getPrimaryBaritone();
         IPlayerContext context = baritone.getPlayerContext();
         if (context.player() != null && context.world() != null) return baritone.bsi;
      }
      return null;
   }

   private boolean isChunkEmpty(BlockPos pos, BlockStateInterface cached) {
      if (this.world.getWorldType() == net.minecraft.world.WorldType.DEBUG_WORLD && (pos.getY() == 48 || pos.getY() == 64)) return false;
      if (cached != null) {
         for (int dx = -16; dx <= 16; dx += 16) {
            for (int dz = -16; dz <= 16; dz += 16) {
               if (cached.isLoaded(pos.getX() + dx, pos.getZ() + dz)) return false;
            }
         }
      }
      return this.getChunk(pos).getAreLevelsEmpty(pos.getY(), pos.getY() + 15);
   }

   void capture(ChunkCompileTaskGenerator task) {
      BlockPos pos = task.origin;
      BlockStateInterface cached = this.cachedBlocks();
      if (!this.isChunkEmpty(pos, cached)) {
         int x = pos.getX();
         int y = pos.getY();
         int z = pos.getZ();
         task.region = this.createRegionRenderCache(this.world, x - 1, y - 1, z - 1, x + 16, y + 16, z + 16, 1);
         if (cached != null) {
            task.cachedBlocks = new IBlockState[4096];
            MutableBlockPosition cursor = new MutableBlockPosition(x, y, z);
            for (int i = 0; i < 4096; ++i) {
               cursor.setXyz(x + (i & 15), y + (i >> 4 & 15), z + (i >> 8));
               task.cachedBlocks[i] = cached.get0(cursor);
            }
         }
      }
   }

   private void preRenderBlocks(WorldRenderer target, int x, int y, int z) {
      target.begin(7, DefaultVertexFormats.BLOCK);
      if (this instanceof ListedRenderChunk && ChunkRenderContainer.useRenderRegions()) {
         target.setTranslation(-(x & ~255), -(y & ~255), -(z & ~255));
      } else {
         target.setTranslation(-x, -y, -z);
      }
   }

   public void setNeedsUpdate(boolean dirty) {
      this.setNeedsUpdate(dirty, true);
   }

   public void markLightForUpdate() {
      this.setNeedsUpdate(true, false);
   }

   private void setNeedsUpdate(boolean dirty, boolean geometryChanged) {
      this.lockCompileTask.lock();
      try {
         if (dirty) {
            this.finishCompileTask();
            // A relight can supersede a rebuild, but never its pending topology change.
            this.pendingGeometry |= geometryChanged;
            this.playerUpdate |= this.isWorldPlayerUpdate();
         } else {
            if (this.compileTask == null) this.pendingGeometry = false;
            this.playerUpdate = false;
         }
         this.needsUpdate = dirty;
      } finally {
         this.lockCompileTask.unlock();
      }
   }

   public ChunkCompileTaskGenerator makeCompileTaskTransparency() {
      this.lockCompileTask.lock();
      try {
         if (this.compileTask != null || this.needsUpdate || this.compiledChunk.getState() == null) return null;
         this.compileTask = new ChunkCompileTaskGenerator(this, ChunkCompileTaskGenerator.Type.RESORT_TRANSPARENCY);
         this.compileTask.setCompiledChunk(this.compiledChunk);
         return this.compileTask;
      } finally {
         this.lockCompileTask.unlock();
      }
   }

   public ChunkCompileTaskGenerator makeCompileTaskChunk() {
      this.lockCompileTask.lock();
      try {
         this.finishCompileTask();
         if (!this.needsUpdate) this.pendingGeometry = true;
         this.compileTask = new ChunkCompileTaskGenerator(this, ChunkCompileTaskGenerator.Type.REBUILD_CHUNK);
         this.needsUpdate = false;
         this.playerUpdate = false;
         return this.compileTask;
      } finally {
         this.lockCompileTask.unlock();
      }
   }

   boolean accepts(ChunkCompileTaskGenerator task) {
      return task == this.compileTask && this.position == task.origin && !this.needsUpdate
         && (task.getType() == ChunkCompileTaskGenerator.Type.REBUILD_CHUNK || task.getCompiledChunk() == this.compiledChunk);
   }

   void cancel(ChunkCompileTaskGenerator task) {
      this.lockCompileTask.lock();
      try {
         if (task == this.compileTask) {
            this.compileTask = null;
            if (task.getType() == ChunkCompileTaskGenerator.Type.REBUILD_CHUNK) this.needsUpdate = true;
         }
      } finally {
         this.lockCompileTask.unlock();
      }
   }

   void publish(ChunkCompileTaskGenerator task) {
      this.compileTask = null;
      if (task.getType() == ChunkCompileTaskGenerator.Type.REBUILD_CHUNK) {
         this.setCompiledChunk(task.getCompiledChunk());
         this.pendingGeometry = false;
         if (task.region != null) ++renderChunksUpdated;
      }
      // Only an uploaded order counts. The camera can move again while the worker sorts.
      if (this.compiledChunk.getState() != null) {
         this.sortedX = (float)(task.eyeX - task.origin.getX());
         this.sortedY = (float)(task.eyeY - task.origin.getY());
         this.sortedZ = (float)(task.eyeZ - task.origin.getZ());
      }
   }

   public boolean needsTransparencySort(double x, double y, double z) {
      if (this.needsUpdate || this.compileTask != null || this.compiledChunk.getState() == null) return false;
      double dx = x - this.position.getX() - this.sortedX;
      double dy = y - this.position.getY() - this.sortedY;
      double dz = z - this.position.getZ() - this.sortedZ;
      return dx * dx + dy * dy + dz * dz > 1.0;
   }

   public RenderChunk getRenderChunkNeighbour(EnumFacing facing) {
      if (!this.renderChunkNeighboursUpdated) {
         this.updateRenderChunkNeighboursValid();
      }

      return this.renderChunkNeighboursValid[facing.ordinal()];
   }

   private boolean isWorldPlayerUpdate() {
      if (this.world instanceof WorldClient) {
         return ((WorldClient)this.world).isPlayerUpdate();
      } else {
         return false;
      }
   }

   public boolean isNeedsUpdate() {
      return this.needsUpdate;
   }

   private void initModelviewMatrix() {
      if (modelviewMatrix == null) {
         modelviewMatrix = GLAllocation.createDirectFloatBuffer(16);
         GlStateManager.pushMatrix();
         GlStateManager.loadIdentity();
         GlStateManager.translate(-8.0F, -8.0F, -8.0F);
         GlStateManager.scale(SECTION_SCALE, SECTION_SCALE, SECTION_SCALE);
         GlStateManager.translate(8.0F, 8.0F, 8.0F);
         GlStateManager.getFloat(2982, modelviewMatrix);
         GlStateManager.popMatrix();
      }
   }

   public void rebuildChunk(float eyeX, float eyeY, float eyeZ, ChunkCompileTaskGenerator task) {
      this.rebuildChunk((double)eyeX, eyeY, eyeZ, task);
   }

   void rebuildChunk(double eyeX, double eyeY, double eyeZ, ChunkCompileTaskGenerator task) {
      CompiledChunk mesh = new CompiledChunk();
      task.setCompiledChunk(mesh);
      RegionRenderCacheBuilder buffers = task.getRegionRenderCacheBuilder();
      VisGraph graph = buffers.visibility;
      graph.reset();
      if (task.region != null) {
         this.buildLayers(task, mesh, buffers, graph);
         if (task.isFinished()) return;
         for (EnumWorldBlockLayer layer : ENUM_WORLD_BLOCK_LAYERS) {
            WorldRenderer target = buffers.getWorldRendererByLayer(layer);
            if (!target.isDrawing()) continue;
            mesh.setLayerStarted(layer);
            if (target.getVertexCount() > 0) {
               mesh.setLayerUsed(layer);
               if (ShaderPipeline.shaderPackLoaded) ShaderVertexWriter.calcNormalChunkLayer(target);
               if (target.animatedSprites != null && !target.animatedSprites.isEmpty()) {
                  mesh.setAnimatedSprites(layer, (BitSet)target.animatedSprites.clone());
               }
            }
            if (layer == EnumWorldBlockLayer.TRANSLUCENT && !mesh.isLayerEmpty(layer)) {
                  target.sortVertexData(eyeX, eyeY, eyeZ);
                  mesh.setState(target.getVertexState());
               }
               finishVertices(target, task);
         }
      }
      mesh.setVisibility(graph.computeVisibility());
   }

   private void buildLayers(ChunkCompileTaskGenerator task, CompiledChunk mesh, RegionRenderCacheBuilder buffers, VisGraph graph) {
      int x = task.origin.getX();
      int y = task.origin.getY();
      int z = task.origin.getZ();
      RegionRenderCache region = task.region;
      BlockRendererDispatcher dispatcher = Minecraft.getMinecraft().getBlockRendererDispatcher();
      EventRenderBlock event = new EventRenderBlock(null, null);
      MutableBlockPosition pos = new MutableBlockPosition(x, y, z, 3);
      for (int dz = 0; dz < 16; ++dz) {
         if (task.isFinished()) return;
         for (int dy = 0; dy < 16; ++dy) {
            for (int dx = 0; dx < 16; ++dx) {
               pos.setXyz(x + dx, y + dy, z + dz);
               IBlockState state = task.cachedBlocks == null ? region.getBlockState(pos) : task.cachedBlocks[dz << 8 | dy << 4 | dx];
               Block block = state.getBlock();
               RenderBlockListener.onRenderBlock(pos, state, event);
               if (block.isOpaqueCube()) graph.setOpaqueCube(pos);
               if (block.hasTileEntity()) {
                  TileEntity tile = region.getTileEntity(pos);
                  if (tile != null) mesh.addTileEntity(tile);
               }
               if (block.getRenderType() == -1) continue;
               EnumWorldBlockLayer layer = this.fixBlockLayer(state, block.getBlockLayer());
               WorldRenderer target = buffers.getWorldRendererByLayer(layer);
               if (!target.isDrawing()) {
                  target.setBlockLayer(layer);
                  this.preRenderBlocks(target, x, y, z);
               }
               if (target.renderEnv != null) target.renderEnv.reset(state, null);
               BlockRenderContext env = target.getRenderEnv(state, pos);
               env.setRegionRenderCacheBuilder(buffers);
               dispatcher.renderBlock(state, pos, region, target);
               if (env.isOverlaysRendered()) env.setOverlaysRendered(false);
            }
         }
      }
   }

   public boolean isBoundingBoxInFrustum(ICamera camera, int n) {
      return this.getBoundingBoxParent().isBoundingBoxInFrustumFully(camera, n) || camera.isBoundingBoxInFrustum(this.boundingBox);
   }

   public BlockPos getBlockPosOffset16(EnumFacing facing) {
      return this.getPositionOffset16(facing);
   }

   public void setCompiledChunk(CompiledChunk mesh) {
      CompiledChunk old = this.compiledChunk;
      if (!old.globalTiles().isEmpty() || !mesh.globalTiles().isEmpty()) {
         this.renderGlobal.updateTileEntities(old.globalTiles(), mesh.globalTiles());
      }
      if (!old.isEmpty()) {
         for (EnumWorldBlockLayer layer : ENUM_WORLD_BLOCK_LAYERS) {
            VertexBuffer buffer = this.vertexBuffers[layer.ordinal()];
            if (buffer != null && !old.isLayerEmpty(layer) && mesh.isLayerEmpty(layer)) buffer.discard();
         }
      }
      this.sortedX = Float.POSITIVE_INFINITY;
      this.compiledChunk = mesh;
   }

   public CompiledChunk getCompiledChunk() {
      return this.compiledChunk;
   }

   public Chunk getChunk() {
      return this.getChunk(this.position);
   }

   public RenderChunk(World world2, RenderGlobal renderGlobal2, BlockPos pos, int n) {
      this.world = world2;
      this.isMipmaps = world2 != null && VideoSettings.isMipmaps();
      this.renderGlobal = renderGlobal2;
      this.index = n;
      if (!pos.equals(this.getPosition())) {
         this.setPosition(pos);
      }

      if (renderGlobal2 != null && OpenGlHelper.useVbo()) {
         for (int i = 0; i < ENUM_WORLD_BLOCK_LAYERS.length; i++) {
            this.vertexBuffers[i] = new VertexBuffer(DefaultVertexFormats.BLOCK);
         }
      }
   }

   public void setPosition(BlockPos pos) {
      this.setPosition(pos, null);
   }

   public RenderGlobal.ContainerLocalRenderInformation getRenderInfo() {
      return this.renderInfo;
   }

   public boolean isPlayerUpdate() {
      return this.playerUpdate;
   }

   private Chunk getChunk(BlockPos pos) {
      Chunk chunk2 = this.chunk;
      if (chunk2 != null && chunk2.isLoaded()) {
         return chunk2;
      } else {
         chunk2 = this.world.getChunkFromBlockCoords(pos);
         this.chunk = chunk2;
         return chunk2;
      }
   }

   public void finishCompileTask() {
      this.lockCompileTask.lock();
      try {
         if (this.compileTask != null) {
            this.compileTask.finish();
            this.compileTask = null;
         }
      } finally {
         this.lockCompileTask.unlock();
      }
   }

   public void stopCompileTask() {
      this.finishCompileTask();
      if (this.compiledChunk != CompiledChunk.DUMMY) this.setCompiledChunk(CompiledChunk.DUMMY);
      this.pendingGeometry = true;
      this.needsUpdate = true;
      this.playerUpdate = false;
   }

   public BlockPos getPositionOffset16(EnumFacing facing) {
      int index2 = facing.getIndex();
      BlockPos pos = this.positionOffsets16[index2];
      if (pos == null) {
         pos = this.getPosition().offset(facing, 16);
         this.positionOffsets16[index2] = pos;
      }

      return pos;
   }

   public void multModelviewMatrix() {
      if (modelviewMatrix == null) this.initModelviewMatrix();
      GlStateManager.multMatrix(modelviewMatrix);
   }

   public void setPosition(BlockPos pos, MutableReference mutableReference) {
      if (mutableReference != null && (Boolean)mutableReference.getValue() && this.position != null && this.chunk != null) {
         ChunkUnloadListener.onChunkUnload(ChunkCoordIntPair.chunkXZ2Int(this.chunk.xPosition, this.chunk.zPosition));
         Boolean bool = false;
         mutableReference.setValue(bool);
      }

      if (this.renderGlobal != null) Augustus.getInstance().getModuleManager().chunkAnimator.onChunkPositionSet(this, pos);
      this.stopCompileTask();
      this.position = pos;
      this.frameIndex = -1;
      byte b = 8;
      this.regionX = pos.getX() >> b << b;
      this.regionZ = pos.getZ() >> b << b;
      this.boundingBox = new AxisAlignedBB(pos, pos.add(16, 16, 16));

      for (int i = 0; i < this.positionOffsets16.length; i++) {
         this.positionOffsets16[i] = null;
      }

      this.renderChunkNeighboursUpdated = false;

      for (int j = 0; j < this.renderChunkNeighbours.length; j++) {
         RenderChunk renderChunk = this.renderChunkNeighbours[j];
         if (renderChunk != null) {
            renderChunk.renderChunkNeighboursUpdated = false;
         }
      }

      this.chunk = null;
      this.boundingBoxParent = null;
   }

   public RenderChunk getRenderChunkOffset16(ViewFrustum viewFrustum, EnumFacing facing) {
      return viewFrustum.getRenderChunk(this.getBlockPosOffset16(facing));
   }

   // Save and sort section-local quads first. Bake the legacy model-view adjustment
   // into the upload, never into the state used for the next transparency sort.
   static void finishVertices(WorldRenderer vertices, ChunkCompileTaskGenerator task) {
      if (task.arena != null) {
         float x = task.origin.getX() - task.arena.x;
         float y = task.origin.getY() - task.arena.y;
         float z = task.origin.getZ() - task.arena.z;
         float offset = (SECTION_SCALE - 1.0F) * 8.0F;
         FloatBuffer data = vertices.rawFloatBuffer;
         int stride = vertices.getVertexFormat().getIntegerSize();
         int end = stride * vertices.getVertexCount();
         for (int i = 0; i < end; i += stride) {
            data.put(i, x + (data.get(i) * SECTION_SCALE + offset));
            data.put(i + 1, y + (data.get(i + 1) * SECTION_SCALE + offset));
            data.put(i + 2, z + (data.get(i + 2) * SECTION_SCALE + offset));
         }
      }
      vertices.finishDrawing();
   }

   public ReentrantLock getLockCompileTask() {
      return this.lockCompileTask;
   }

   public boolean resolveEmpty() {
      this.lockCompileTask.lock();
      try {
         if (!this.needsUpdate || !this.isEmpty()) return false;
         this.finishCompileTask();
         this.setCompiledChunk(CompiledChunk.EMPTY);
         this.pendingGeometry = false;
         this.needsUpdate = false;
         this.playerUpdate = false;
         return true;
      } finally {
         this.lockCompileTask.unlock();
      }
   }

   public boolean hasPendingGeometry() {
      return this.pendingGeometry;
   }

   public boolean isEmpty() {
      return this.isChunkEmpty(this.position, this.cachedBlocks());
   }

   private EnumWorldBlockLayer fixBlockLayer(IBlockState state, EnumWorldBlockLayer enumWorldBlockLayer) {
      if (CustomBlockLayers.isActive()) {
         EnumWorldBlockLayer renderLayer = CustomBlockLayers.getRenderLayer(state);
         if (renderLayer != null) {
            return renderLayer;
         }
      }

      if (this.isMipmaps) {
         if (enumWorldBlockLayer == EnumWorldBlockLayer.CUTOUT) {
            Block block = state.getBlock();
            if (block instanceof BlockRedstoneWire) {
               return enumWorldBlockLayer;
            }

            if (block instanceof BlockCactus) {
               return enumWorldBlockLayer;
            }

            return EnumWorldBlockLayer.CUTOUT_MIPPED;
         }
      } else if (enumWorldBlockLayer == EnumWorldBlockLayer.CUTOUT_MIPPED) {
         return EnumWorldBlockLayer.CUTOUT;
      }

      return enumWorldBlockLayer;
   }

   public RegionRenderCache createRegionRenderCache(World world2, int n, int n2, int n3, int n4, int n5, int n6, int n7) {
      return new RegionRenderCache(world2, n, n2, n3, n4, n5, n6, n7);
   }

   public boolean setFrameIndex(int n) {
      if (this.frameIndex == n) {
         return false;
      } else {
         this.frameIndex = n;
         return true;
      }
   }

   public AabbFrame getBoundingBoxParent() {
      if (this.boundingBoxParent == null) {
         BlockPos position2 = this.getPosition();
         int x = position2.getX();
         int y = position2.getY();
         int z = position2.getZ();
         byte b = 5;
         int n = x >> b << b;
         int n2 = y >> b << b;
         int n3 = z >> b << b;
         if (this.renderGlobal != null && (n != x || n2 != y || n3 != z)) {
            RenderChunk parent = this.renderGlobal.getRenderChunk(new BlockPos(n, n2, n3));
            AabbFrame boundingBoxParent2 = parent != null ? parent.getBoundingBoxParent() : null;
            if (boundingBoxParent2 != null && boundingBoxParent2.minX == (double)n && boundingBoxParent2.minY == (double)n2 && boundingBoxParent2.minZ == (double)n3) {
               this.boundingBoxParent = boundingBoxParent2;
            }
         }

         if (this.boundingBoxParent == null) {
            int n4 = 1 << b;
            this.boundingBoxParent = new AabbFrame((double)n, (double)n2, (double)n3, (double)(n + n4), (double)(n2 + n4), (double)(n3 + n4));
         }
      }

      return this.boundingBoxParent;
   }

   public void setRenderChunkNeighbour(EnumFacing facing, RenderChunk renderChunk) {
      this.renderChunkNeighbours[facing.ordinal()] = renderChunk;
      this.renderChunkNeighboursValid[facing.ordinal()] = renderChunk;
   }

   public void resortTransparency(float x, float y, float z, ChunkCompileTaskGenerator task) {
      this.resortTransparency((double)x, y, z, task);
   }

   void resortTransparency(double x, double y, double z, ChunkCompileTaskGenerator task) {
      BlockPos origin = task.origin;
      WorldRenderer vertices = task.getRegionRenderCacheBuilder().getWorldRendererByLayer(EnumWorldBlockLayer.TRANSLUCENT);
      vertices.setBlockLayer(EnumWorldBlockLayer.TRANSLUCENT);
      this.preRenderBlocks(vertices, origin.getX(), origin.getY(), origin.getZ());
      vertices.setVertexState(task.getCompiledChunk().getState());
      vertices.sortVertexData(x, y, z);
      finishVertices(vertices, task);
   }
}

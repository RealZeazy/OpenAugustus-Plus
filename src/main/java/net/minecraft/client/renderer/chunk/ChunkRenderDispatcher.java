package net.minecraft.client.renderer.chunk;

import com.google.common.util.concurrent.Futures;
import com.google.common.util.concurrent.ListenableFuture;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Set;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.PriorityBlockingQueue;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import net.minecraft.client.renderer.VertexBufferUploader;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.WorldVertexBufferUploader;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator.Status;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator.Type;
import net.minecraft.entity.Entity;
import net.minecraft.util.EnumWorldBlockLayer;
import org.lwjgl.opengl.GL11;

public class ChunkRenderDispatcher {
   private final Thread owner = Thread.currentThread();
   private final BlockingQueue<ChunkCompileTaskGenerator> pending = new PriorityBlockingQueue<>();
   private final BlockingQueue<ChunkCompileTaskGenerator> ready;
   private final BlockingQueue<RegionRenderCacheBuilder> builders;
   private final Set<ChunkCompileTaskGenerator> active = Collections.newSetFromMap(new IdentityHashMap<>());
   private final WorldVertexBufferUploader worldVertexUploader = new WorldVertexBufferUploader();
   private final VertexBufferUploader vertexUploader = new VertexBufferUploader();
   private final ChunkRenderWorker immediate = new ChunkRenderWorker(this, new RegionRenderCacheBuilder());
   private final ChunkCompileTaskGenerator[] batch = new ChunkCompileTaskGenerator[4];
   private long sequence;
   private int pauses;

   public ChunkRenderDispatcher() {
      this(-1);
   }

   public ChunkRenderDispatcher(int count) {
      Runtime runtime = Runtime.getRuntime();
      int threads = Math.max(1, Math.min(8, runtime.availableProcessors() - 2));
      int allowance = (int)Math.max(1, Math.min(16, runtime.maxMemory() / (96L << 20)));
      int capacity = count < 0 ? Math.min(threads * 2, allowance) : Math.max(1, count);
      this.builders = new ArrayBlockingQueue<>(capacity);
      this.ready = new ArrayBlockingQueue<>(capacity);
      for (int i = 0; i < capacity; ++i) {
         this.builders.add(new RegionRenderCacheBuilder());
      }
      for (int i = 0; i < Math.min(threads, capacity); ++i) {
         Thread thread = new Thread(new ChunkRenderWorker(this), "Section builder " + i);
         thread.setDaemon(true);
         thread.start();
      }
   }

   private void checkOwner() {
      if (Thread.currentThread() != this.owner) throw new IllegalStateException("Terrain upload outside render thread");
   }

   public static BlockingQueue<ChunkCompileTaskGenerator> accessQueueChunkUpdates(ChunkRenderDispatcher dispatcher) {
      return dispatcher.pending;
   }

   public String getDebugInfo() {
      return String.format("pC: %03d, pU: %1d, aB: %1d", this.pending.size(), this.ready.size(), this.builders.size());
   }

   public RegionRenderCacheBuilder allocateRenderBuilder() throws InterruptedException {
      return this.builders.take();
   }

   public void freeRenderBuilder(RegionRenderCacheBuilder builder) {
      builder.release();
      this.builders.add(builder);
   }

   public ChunkCompileTaskGenerator getNextChunkUpdate() throws InterruptedException {
      return this.pending.take();
   }

   // Admission reserves one builder and one completion slot through publication or discard.
   void completed(ChunkCompileTaskGenerator task) {
      this.ready.add(task);
   }

   public boolean hasNoChunkUpdates() {
      return this.active.isEmpty();
   }

   public boolean updateChunkLater(RenderChunk chunk) {
      return this.submit(chunk, false, false);
   }

   public boolean updateTransparencyLater(RenderChunk chunk) {
      return this.submit(chunk, true, false);
   }

   public boolean updateChunkNow(RenderChunk chunk) {
      return this.submit(chunk, false, true);
   }

   private boolean submit(RenderChunk chunk, boolean sort, boolean now) {
      this.checkOwner();
      if (this.pauses != 0 || !now && this.builders.isEmpty()) return false;
      Entity eye = Minecraft.getMinecraft().getRenderViewEntity();
      if (eye == null) return false;
      ChunkCompileTaskGenerator task = sort ? chunk.makeCompileTaskTransparency() : chunk.makeCompileTaskChunk();
      if (task == null) return true;
      task.prioritize(eye.posX, eye.posY + eye.getEyeHeight(), eye.posZ, ++this.sequence);
      boolean submitted = false;
      try {
         if (!sort) chunk.capture(task);
         if (!now) {
            if (!this.enqueue(task)) return false;
            submitted = true;
            return true;
         }
         this.immediate.processTask(task);
         this.batch[0] = task;
         this.publish(1);
         return task.published;
      } catch (InterruptedException interrupted) {
         Thread.currentThread().interrupt();
         return false;
      } finally {
         if (now) this.batch[0] = null;
         if (!submitted) this.release(task, false);
      }
   }

   boolean enqueue(ChunkCompileTaskGenerator task) {
      this.checkOwner();
      if (this.pauses != 0 || task.isFinished()) return false;
      RegionRenderCacheBuilder builder = this.builders.poll();
      if (builder == null) return false;
      task.setRegionRenderCacheBuilder(builder);
      this.active.add(task);
      this.pending.add(task);
      return true;
   }

   private void release(ChunkCompileTaskGenerator task, boolean pooled) {
      this.active.remove(task);
      if (!task.isFinished()) task.finish();
      if (task.region != null) {
         task.region.freeBuffers();
         task.region = null;
      }
      task.cachedBlocks = null;
      RegionRenderCacheBuilder builder = task.getRegionRenderCacheBuilder();
      task.setRegionRenderCacheBuilder(null);
      if (builder != null) {
         if (pooled) this.freeRenderBuilder(builder);
         else builder.release();
      }
   }

   // Locks span validation, upload and publication. Dirtying takes only one section lock;
   // the only multi-lock consumer is this thread. Stale work never mutates a live range.
   private boolean publish(int count) {
      int locked = 0;
      boolean changed = false;
      try {
         for (int i = 0; i < count; ++i) {
            ChunkCompileTaskGenerator task = this.batch[i];
            RenderChunk section = task.getRenderChunk();
            section.getLockCompileTask().lock();
            ++locked;
            if (task.failure != null) throw new IllegalStateException("Building terrain at " + task.origin, task.failure);
            if (!section.accepts(task) || !task.advance(Status.UPLOADING, Status.DONE)) {
               changed |= section.isNeedsUpdate();
               continue;
            }
            task.accepted = true;
            if (task.getType() == Type.RESORT_TRANSPARENCY) {
               this.upload(task, EnumWorldBlockLayer.TRANSLUCENT);
            } else {
               task.getCompiledChunk().resolveTileEntities();
               for (EnumWorldBlockLayer layer : RenderChunk.ENUM_WORLD_BLOCK_LAYERS) {
                  if (!task.getCompiledChunk().isLayerEmpty(layer)) this.upload(task, layer);
               }
            }
         }
         this.vertexUploader.flush();
         for (int i = 0; i < count; ++i) {
            ChunkCompileTaskGenerator task = this.batch[i];
            if (task.accepted) {
               task.getRenderChunk().publish(task);
               task.published = true;
               changed |= task.getType() == Type.REBUILD_CHUNK;
            }
         }
         return changed;
      } finally {
         this.vertexUploader.clear();
         for (int i = locked - 1; i >= 0; --i) {
            ChunkCompileTaskGenerator task = this.batch[i];
            RenderChunk section = task.getRenderChunk();
            if (task.accepted && !task.published) section.cancel(task);
            section.getLockCompileTask().unlock();
         }
      }
   }

   private void upload(ChunkCompileTaskGenerator task, EnumWorldBlockLayer layer) {
      WorldRenderer vertices = task.getRegionRenderCacheBuilder().getWorldRendererByLayer(layer);
      RenderChunk section = task.getRenderChunk();
      if (section instanceof ListedRenderChunk) {
         this.uploadChunk(layer, vertices, section, task.getCompiledChunk());
      } else {
         this.vertexUploader.queue(section.getVertexBufferByLayer(layer.ordinal()), vertices);
      }
   }

   public ListenableFuture<Void> uploadChunk(EnumWorldBlockLayer layer, WorldRenderer vertices, RenderChunk section, CompiledChunk mesh) {
      this.checkOwner();
      if (section instanceof ListedRenderChunk) {
         GL11.glNewList(((ListedRenderChunk)section).getDisplayList(layer, mesh), GL11.GL_COMPILE);
         GlStateManager.pushMatrix();
         try {
            section.multModelviewMatrix();
            this.worldVertexUploader.draw(vertices);
         } finally {
            GlStateManager.popMatrix();
            GL11.glEndList();
         }
      } else {
         this.vertexUploader.setVertexBuffer(section.getVertexBufferByLayer(layer.ordinal()));
         this.vertexUploader.draw(vertices);
      }
      vertices.setTranslation(0.0, 0.0, 0.0);
      return Futures.immediateFuture(null);
   }

   public boolean runChunkUploads(long deadline) {
      this.checkOwner();
      boolean changed = false;
      do {
         int count = 0;
         do {
            ChunkCompileTaskGenerator task = this.ready.poll();
            if (task == null) break;
            this.batch[count++] = task;
         } while (count < this.batch.length && deadline != 0L && System.nanoTime() < deadline);
         if (count == 0) break;
         try {
            changed |= this.publish(count);
         } finally {
            for (int i = 0; i < count; ++i) {
               this.release(this.batch[i], true);
               this.batch[i] = null;
            }
         }
      } while (deadline != 0L && System.nanoTime() < deadline);
      return changed;
   }

   public void clearChunkUpdates() {
      this.checkOwner();
      ChunkCompileTaskGenerator task;
      while ((task = this.pending.poll()) != null) {
         this.release(task, true);
      }
   }

   private void drain(boolean cancel) {
      boolean interrupted = false;
      Throwable failure = null;
      if (cancel) {
         this.clearChunkUpdates();
         for (ChunkCompileTaskGenerator task : this.active) task.finish();
      }
      while (!this.active.isEmpty()) {
         ChunkCompileTaskGenerator task;
         try {
            task = this.ready.take();
         } catch (InterruptedException e) {
            interrupted = true;
            continue;
         }
         try {
            if (!cancel && failure == null) {
               this.batch[0] = task;
               this.publish(1);
            } else if (task.failure != null && failure == null) {
               failure = task.failure;
            }
         } catch (Throwable thrown) {
            failure = thrown;
         } finally {
            this.release(task, true);
            this.batch[0] = null;
         }
      }
      if (interrupted) Thread.currentThread().interrupt();
      if (failure != null) throw new IllegalStateException("Draining section builds", failure);
   }

   public void stopChunkUpdates() {
      this.checkOwner();
      try {
         this.drain(true);
      } finally {
         for (RegionRenderCacheBuilder builder : this.builders) builder.clearResources();
         this.immediate.clearResources();
         this.vertexUploader.clear();
      }
   }

   public void pauseChunkUpdates() {
      this.checkOwner();
      if (++this.pauses == 1) {
         try {
            this.drain(false);
         } catch (RuntimeException | Error failure) {
            --this.pauses;
            throw failure;
         }
      }
   }

   public void resumeChunkUpdates() {
      this.checkOwner();
      if (this.pauses > 0) --this.pauses;
   }
}

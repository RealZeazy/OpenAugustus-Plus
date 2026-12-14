package net.minecraft.client.renderer.chunk;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import org.junit.Test;

public final class SectionQueueTest {
   private static class Section extends RenderChunk {
      volatile CountDownLatch entered;
      volatile boolean fail;
      volatile int published;
      volatile Thread builder;
      final Thread owner = Thread.currentThread();

      Section(int x) {
         super(null, null, new BlockPos(x, 16, -32), 0);
      }

      @Override
      void rebuildChunk(double x, double y, double z, ChunkCompileTaskGenerator task) {
         this.builder = Thread.currentThread();
         if (this.fail) throw new IllegalArgumentException("test exception");
         if (this.entered != null) {
            this.entered.countDown();
            while (!task.isFinished()) Thread.yield();
            return;
         }
         super.rebuildChunk(x, y, z, task);
      }

      @Override
      public void setCompiledChunk(CompiledChunk mesh) {
         check(Thread.currentThread() == this.owner);
         if (mesh != CompiledChunk.DUMMY) ++this.published;
         super.setCompiledChunk(mesh);
      }
   }

   @Test
   public void preservesRelightCauseUntilPublication() throws Exception {
      ChunkRenderDispatcher queue = new ChunkRenderDispatcher(1);
      Section section = new Section(16);
      check(queue.enqueue(section.makeCompileTaskChunk()));
      queue.pauseChunkUpdates();
      queue.resumeChunkUpdates();
      check(section.published == 1 && !section.hasPendingGeometry());
      section.markLightForUpdate();
      ChunkCompileTaskGenerator first = section.makeCompileTaskChunk();
      first.finish();
      check(section.isNeedsUpdate() && !section.hasPendingGeometry());
      check(queue.enqueue(section.makeCompileTaskChunk()));
      check(!section.hasPendingGeometry());
      queue.pauseChunkUpdates();
      queue.resumeChunkUpdates();
      check(section.published == 2 && !section.isNeedsUpdate() && !section.hasPendingGeometry());

      section.entered = new CountDownLatch(1);
      section.markLightForUpdate();
      ChunkCompileTaskGenerator stale = section.makeCompileTaskChunk();
      check(queue.enqueue(stale) && section.entered.await(5, TimeUnit.SECONDS));
      section.setNeedsUpdate(true);
      section.markLightForUpdate();
      queue.pauseChunkUpdates();
      queue.resumeChunkUpdates();
      check(stale.isFinished() && section.published == 2 && section.isNeedsUpdate() && section.hasPendingGeometry());

      section.entered = null;
      check(queue.enqueue(section.makeCompileTaskChunk()) && section.hasPendingGeometry());
      queue.pauseChunkUpdates();
      queue.resumeChunkUpdates();
      check(section.published == 3 && !section.hasPendingGeometry() && !section.isNeedsUpdate());
   }

   @Test
   public void cancelsAndRetriesRebuilds() throws Exception {
      ChunkRenderDispatcher queue = new ChunkRenderDispatcher(1);
      tilePublication(queue);
      failedReload(queue);
      Section section = new Section(-16);
      Section far = new Section(512);
      ChunkCompileTaskGenerator first = section.makeCompileTaskChunk();
      ChunkCompileTaskGenerator other = far.makeCompileTaskChunk();
      first.prioritize(29999616.75, 8, -29999616.25, 1);
      check(first.eyeX == 29999616.75 && first.eyeZ == -29999616.25);
      first.prioritize(0, 8, -32, 1);
      other.prioritize(0, 8, -32, 0);
      check(first.compareTo(other) < 0);
      first.prioritize(0, 8, -32, 300);
      check(first.compareTo(other) > 0);
      first.finish();
      other.finish();
      check(far.isNeedsUpdate());

      for (int i = 0; i < 80; ++i) {
         section.entered = new CountDownLatch(1);
         ChunkCompileTaskGenerator stale = section.makeCompileTaskChunk();
         check(queue.enqueue(stale));
         check(section.entered.await(5, TimeUnit.SECONDS));
         check(section.builder != Thread.currentThread());
         check(!queue.hasNoChunkUpdates());
         check(!queue.enqueue(far.makeCompileTaskChunk()));
         if ((i & 1) == 0) section.setPosition(new BlockPos(i << 4, 0, -32));
         else section.setNeedsUpdate(true);
         queue.stopChunkUpdates();
         check(queue.hasNoChunkUpdates() && stale.isFinished() && section.isNeedsUpdate());
         check(section.published == i && stale.getRegionRenderCacheBuilder() == null);
         check(!queue.enqueue(stale));
         section.entered = null;
         check(queue.enqueue(section.makeCompileTaskChunk()));
         queue.pauseChunkUpdates();
         queue.pauseChunkUpdates();
         queue.resumeChunkUpdates();
         check(!queue.enqueue(far.makeCompileTaskChunk()));
         queue.resumeChunkUpdates();
         check(section.published == i + 1 && queue.hasNoChunkUpdates());
      }

      section.fail = true;
      check(queue.enqueue(section.makeCompileTaskChunk()));
      try {
         queue.pauseChunkUpdates();
         throw new AssertionError();
      } catch (IllegalStateException failure) {
         check(failure.getCause() != null && section.isNeedsUpdate());
      } finally {
         queue.resumeChunkUpdates();
      }
      section.fail = false;
      check(queue.enqueue(section.makeCompileTaskChunk()));
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
      while (!queue.runChunkUploads(0L)) check(System.nanoTime() < deadline);
      check(queue.hasNoChunkUpdates() && section.published == 81);
      AtomicBoolean rejected = new AtomicBoolean();
      Thread thread = new Thread(() -> {
         try {
            queue.runChunkUploads(0);
         } catch (IllegalStateException expected) {
            rejected.set(true);
         }
      });
      thread.start();
      thread.join();
      check(rejected.get());
      check(queue.enqueue(section.makeCompileTaskChunk()));
      Thread.currentThread().interrupt();
      queue.stopChunkUpdates();
      check(Thread.interrupted() && queue.hasNoChunkUpdates() && section.isNeedsUpdate());
      System.out.println("SectionQueueTest OK: reload after failure, tile publication, delayed sort, priority, 80 reuses, cancel, pause, failure, drain, owner");
   }

   private static void failedReload(ChunkRenderDispatcher queue) throws Exception {
      CountDownLatch resourcesSet = new CountDownLatch(1);
      IllegalArgumentException cause = new IllegalArgumentException("section build failed");
      Section broken = new Section(-80) {
         @Override
         void rebuildChunk(double x, double y, double z, ChunkCompileTaskGenerator task) {
            WorldRenderer layer = task.getRegionRenderCacheBuilder().getWorldRendererByLayer(EnumWorldBlockLayer.SOLID);
            layer.getRenderEnv(null, task.origin);
            layer.animatedSpritesCached.set(73);
            resourcesSet.countDown();
            throw cause;
         }
      };
      ChunkCompileTaskGenerator task = broken.makeCompileTaskChunk();
      check(queue.enqueue(task) && resourcesSet.await(5, TimeUnit.SECONDS));
      WorldRenderer layer = task.getRegionRenderCacheBuilder().getWorldRendererByLayer(EnumWorldBlockLayer.SOLID);
      check(layer.renderEnv != null && layer.animatedSpritesCached.get(73));
      try {
         queue.stopChunkUpdates();
         throw new AssertionError("lost worker failure");
      } catch (IllegalStateException failure) {
         check(failure.getCause() == cause);
      }
      check(queue.hasNoChunkUpdates() && broken.isNeedsUpdate() && broken.published == 0);
      check(task.getRegionRenderCacheBuilder() == null);
      if (layer.renderEnv != null || !layer.animatedSpritesCached.isEmpty()) {
         throw new AssertionError("stale section resources after failed reload");
      }
   }

   private static void tilePublication(ChunkRenderDispatcher queue) {
      AtomicBoolean resolved = new AtomicBoolean();
      Section section = new Section(-48) {
         @Override
         void rebuildChunk(double x, double y, double z, ChunkCompileTaskGenerator task) {
            check(Thread.currentThread() != this.owner);
            task.setCompiledChunk(new CompiledChunk() {
               @Override
               void resolveTileEntities() {
                  check(Thread.currentThread() == owner && published == 0);
                  check(resolved.compareAndSet(false, true));
               }
            });
         }
      };
      ChunkCompileTaskGenerator stale = section.makeCompileTaskChunk();
      check(queue.enqueue(stale));
      long deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
      while (stale.getStatus() != ChunkCompileTaskGenerator.Status.UPLOADING) {
         check(System.nanoTime() < deadline);
         Thread.yield();
      }
      section.setPosition(new BlockPos(32, 0, 48));
      queue.pauseChunkUpdates();
      queue.resumeChunkUpdates();
      check(!resolved.get() && section.published == 0 && section.isNeedsUpdate());
      check(queue.enqueue(section.makeCompileTaskChunk()));
      queue.pauseChunkUpdates();
      queue.resumeChunkUpdates();
      check(resolved.get() && section.published == 1 && queue.hasNoChunkUpdates());
   }

   @Test
   public void retriesDelayedTranslucencySorts() {
      Section section = new Section(-29999616);
      WorldRenderer vertices = new WorldRenderer(64);
      CompiledChunk mesh = new CompiledChunk();
      mesh.setLayerUsed(EnumWorldBlockLayer.TRANSLUCENT);
      mesh.setState(new WorldRenderer.State(vertices, new int[56], DefaultVertexFormats.BLOCK, null));
      double x = -29999615.25;
      ChunkCompileTaskGenerator build = section.makeCompileTaskChunk();
      build.prioritize(x, 18, -29, 1);
      build.setCompiledChunk(mesh);
      section.publish(build);
      check(!section.needsTransparencySort(x + 1, 18, -29));
      check(section.needsTransparencySort(x + 1.01, 18, -29));
      ChunkCompileTaskGenerator cancelled = section.makeCompileTaskTransparency();
      cancelled.prioritize(x + 2, 18, -29, 2);
      check(!section.needsTransparencySort(x + 2, 18, -29));
      cancelled.finish();
      check(section.needsTransparencySort(x + 2, 18, -29));
      ChunkCompileTaskGenerator delayed = section.makeCompileTaskTransparency();
      delayed.prioritize(x + 2, 18, -29, 3);
      check(!section.needsTransparencySort(x + 4, 18, -29));
      section.publish(delayed);
      check(section.needsTransparencySort(x + 4, 18, -29));
      check(!section.needsTransparencySort(x + 2, 18, -29));
      section.setNeedsUpdate(true);
      check(!section.needsTransparencySort(x + 4, 18, -29));
      check(section.makeCompileTaskTransparency() == null);
   }

   private static void check(boolean condition) {
      if (!condition) throw new AssertionError();
   }
}

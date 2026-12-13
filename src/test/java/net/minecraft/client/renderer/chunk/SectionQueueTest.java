package net.minecraft.client.renderer.chunk;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import net.minecraft.util.BlockPos;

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

   public static void main(String[] args) throws Exception {
      ChunkRenderDispatcher queue = new ChunkRenderDispatcher(1);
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
      System.out.println("SectionQueueTest OK: priority, 80 reuses, cancel, pause, failure, drain, owner");
   }

   private static void check(boolean condition) {
      if (!condition) throw new AssertionError();
   }
}

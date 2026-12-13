package net.minecraft.client.renderer.chunk;

import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator.Status;
import net.minecraft.client.renderer.chunk.ChunkCompileTaskGenerator.Type;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class ChunkRenderWorker implements Runnable {
   private static final Logger LOGGER = LogManager.getLogger();
   private final ChunkRenderDispatcher dispatcher;
   private final RegionRenderCacheBuilder dedicated;

   public ChunkRenderWorker(ChunkRenderDispatcher dispatcher, RegionRenderCacheBuilder dedicated) {
      this.dispatcher = dispatcher;
      this.dedicated = dedicated;
   }

   public ChunkRenderWorker(ChunkRenderDispatcher dispatcher) {
      this(dispatcher, null);
   }

   public void processTask(ChunkCompileTaskGenerator task) throws InterruptedException {
      if (this.dedicated != null) task.setRegionRenderCacheBuilder(this.dedicated);
      if (!task.advance(Status.PENDING, Status.COMPILING)) return;
      if (task.getType() == Type.REBUILD_CHUNK) {
         task.getRenderChunk().rebuildChunk(task.eyeX, task.eyeY, task.eyeZ, task);
      } else {
         task.getRenderChunk().resortTransparency(task.eyeX, task.eyeY, task.eyeZ, task);
      }
      task.advance(Status.COMPILING, Status.UPLOADING);
   }

   private void processNext() throws InterruptedException {
      ChunkCompileTaskGenerator task = this.dispatcher.getNextChunkUpdate();
      try {
         this.processTask(task);
      } catch (Throwable failure) {
         task.failure = failure;
      } finally {
         this.dispatcher.completed(task);
      }
   }

   void clearResources() {
      if (this.dedicated != null) this.dedicated.clearResources();
   }

   @Override
   public void run() {
      try {
         while (true) this.processNext();
      } catch (InterruptedException interrupted) {
         Thread.currentThread().interrupt();
      }
   }

   public static Logger accessLOGGER() {
      return LOGGER;
   }

   public static void invokeFreeRenderBuilder(ChunkRenderWorker worker, ChunkCompileTaskGenerator task) {
      if (worker.dedicated == null) {
         worker.dispatcher.freeRenderBuilder(task.getRegionRenderCacheBuilder());
      }
   }
}

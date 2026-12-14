package net.minecraft.client.renderer.chunk;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.RegionRenderCache;
import net.minecraft.client.renderer.RegionRenderCacheBuilder;
import net.minecraft.client.renderer.vertex.VboRegion;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.util.BlockPos;

public class ChunkCompileTaskGenerator implements Comparable<ChunkCompileTaskGenerator> {
   private final RenderChunk renderChunk;
   private final Type type;
   private final ReentrantLock lock = new ReentrantLock();
   private List<Runnable> onCancel;
   private volatile Status status = Status.PENDING;
   private RegionRenderCacheBuilder builder;
   private CompiledChunk compiledChunk;
   final BlockPos origin;
   final VboRegion arena;
   RegionRenderCache region;
   IBlockState[] cachedBlocks;
   double eyeX;
   double eyeY;
   double eyeZ;
   long priority;
   long sequence;
   boolean accepted;
   boolean published;
   Throwable failure;

   public ChunkCompileTaskGenerator(RenderChunk section, Type type) {
      this.renderChunk = section;
      this.origin = section.getPosition();
      VertexBuffer buffer = section.getVertexBufferByLayer(0);
      this.arena = buffer == null ? null : buffer.getVboRegion();
      this.type = type;
   }

   void prioritize(double x, double y, double z, long sequence) {
      this.eyeX = x;
      this.eyeY = y;
      this.eyeZ = z;
      this.sequence = sequence;
      double dx = this.origin.getX() + 8 - x;
      double dy = this.origin.getY() + 8 - y;
      double dz = this.origin.getZ() + 8 - z;
      long distance = (long)(dx * dx + dy * dy + dz * dz);
      // Age bounds overtaking, even with a continuous stream of closer rebuilds.
      this.priority = sequence * 256L + Math.min(distance, 65536L) + (this.type == Type.RESORT_TRANSPARENCY ? 768L : 0L);
   }

   @Override
   public int compareTo(ChunkCompileTaskGenerator other) {
      int order = Long.compare(this.priority, other.priority);
      return order != 0 ? order : Long.compare(this.sequence, other.sequence);
   }

   public void finish() {
      List<Runnable> callbacks;
      this.lock.lock();
      try {
         if (this.isFinished()) return;
         this.status = Status.DONE;
         callbacks = this.onCancel;
         this.onCancel = null;
      } finally {
         this.lock.unlock();
      }
      this.renderChunk.cancel(this);
      if (callbacks != null) {
         for (Runnable callback : callbacks) callback.run();
      }
   }

   public void addFinishRunnable(Runnable callback) {
      this.lock.lock();
      try {
         if (!this.isFinished()) {
            if (this.onCancel == null) this.onCancel = new ArrayList<>(1);
            this.onCancel.add(callback);
            return;
         }
      } finally {
         this.lock.unlock();
      }
      callback.run();
   }

   boolean advance(Status expected, Status next) {
      this.lock.lock();
      try {
         if (this.status != expected) return false;
         this.status = next;
         return true;
      } finally {
         this.lock.unlock();
      }
   }

   public void setStatus(Status status) {
      Status current = this.status;
      if (current != Status.DONE) this.advance(current, status);
   }

   public Status getStatus() {
      return this.status;
   }

   public boolean isFinished() {
      return this.status == Status.DONE;
   }

   public RenderChunk getRenderChunk() {
      return this.renderChunk;
   }

   public Type getType() {
      return this.type;
   }

   public ReentrantLock getLock() {
      return this.lock;
   }

   public void setCompiledChunk(CompiledChunk mesh) {
      this.compiledChunk = mesh;
   }

   public CompiledChunk getCompiledChunk() {
      return this.compiledChunk;
   }

   public RegionRenderCacheBuilder getRegionRenderCacheBuilder() {
      return this.builder;
   }

   public void setRegionRenderCacheBuilder(RegionRenderCacheBuilder builder) {
      this.builder = builder;
   }

   public enum Type {
      REBUILD_CHUNK, RESORT_TRANSPARENCY
   }

   public enum Status {
      PENDING, COMPILING, UPLOADING, DONE
   }
}

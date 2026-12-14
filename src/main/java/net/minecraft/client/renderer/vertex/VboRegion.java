package net.minecraft.client.renderer.vertex;

import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.nio.IntBuffer;
import java.util.Map;
import java.util.TreeMap;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.VboRenderList;
import net.minecraft.client.renderer.chunk.LinkedList;
import net.minecraft.util.EnumWorldBlockLayer;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL40;
import org.lwjgl.opengl.GL43;
import org.lwjgl.opengl.GLCapabilities;

public class VboRegion {
   public static final int WIDTH = 128;
   public static final int HEIGHT = 64;
   private int terrainArray;
   private DrawCommands[] batches;
   private final int vertexBytes = DefaultVertexFormats.BLOCK.getNextOffset();
   private final LinkedList live = new LinkedList();
   private final TreeMap<Long, VboRange> gaps = new TreeMap<>();
   private int highWater;
   private int capacity;
   private int glBufferId = -1;
   private GLCapabilities context;
   private int references;
   private int mode;
   private IntBuffer starts;
   private IntBuffer counts;
   public final int x;
   public final int y;
   public final int z;
   public final EnumWorldBlockLayer layer;

   public VboRegion(EnumWorldBlockLayer layer) {
      this(layer, 0, 0);
   }

   public VboRegion(EnumWorldBlockLayer layer, int x, int z) {
      this(layer, x, 0, z);
   }

   public VboRegion(EnumWorldBlockLayer layer, int x, int y, int z) {
      this.y = y;
      this.layer = layer;
      this.x = x;
      this.z = z;
   }

   public int getPositionTop() {
      return this.highWater;
   }

   public boolean isUnused() {
      return this.references == 0;
   }

   void retain() {
      ++this.references;
   }

   void release(VboRange range) {
      this.free(range);
      --this.references;
   }

   private static int startBefore(VboRange next) {
      VboRange previous = next.getPrev();
      return previous == null ? 0 : previous.getPositionNext();
   }

   // Every hole has a unique right neighbor. By size, then address, for a best fit.
   private void gap(VboRange next, boolean add) {
      if (next == null) return;
      int start = startBefore(next);
      int length = next.getPosition() - start;
      if (length <= 0) return;
      long key = (long)length << 32 | start;
      if (add) this.gaps.put(key, next);
      else this.gaps.remove(key);
   }

   void free(VboRange range) {
      if (range == null || range.getPosition() < 0) return;
      VboRange next = range.getNext();
      this.gap(range, false);
      this.gap(next, false);
      if (next == null) this.highWater = startBefore(range);
      this.live.remove(range.getNode());
      range.setPosition(-1);
      range.setSize(0);
      this.gap(next, true);
   }

   void resize(VboRange range, int count) {
      if (count < 0) throw new IllegalArgumentException("negative VBO range");
      if (count == range.getSize()) return;
      if (count == 0) {
         this.free(range);
         return;
      }
      if (range.getPosition() >= 0) {
         VboRange next = range.getNext();
         if (next == null || count <= next.getPosition() - range.getPosition()) {
            this.gap(next, false);
            range.setSize(count);
            if (next == null) this.highWater = Math.addExact(range.getPosition(), count);
            this.gap(next, true);
            return;
         }
         this.free(range);
      }
      Map.Entry<Long, VboRange> hole = this.gaps.ceilingEntry((long)count << 32);
      range.setSize(count);
      if (hole == null) {
         range.setPosition(this.highWater);
         this.highWater = Math.addExact(this.highWater, count);
         this.live.addLast(range.getNode());
      } else {
         VboRange next = hole.getValue();
         this.gaps.remove(hole.getKey());
         range.setPosition(startBefore(next));
         this.live.addAfter(next.getNode().getPrev(), range.getNode());
         this.gap(next, true);
      }
   }

   public void reserve(VboRange range, int bytes) {
      if (bytes % this.vertexBytes != 0) throw new IllegalArgumentException("Unaligned region upload: " + bytes);
      if (this.context != null && this.context != GL.getCapabilities()) this.deleteGlBuffers();
      this.resize(range, bytes / this.vertexBytes);
   }

   public void bufferData(ByteBuffer buffer, VboRange range) {
      this.reserve(range, buffer.remaining());
      if (range.getSize() == 0) return;
      try {
         this.beginUpload();
         this.write(range.getPosition(), buffer);
      } finally {
         this.unbindBuffer();
      }
   }

   public void beginUpload() {
      if (this.highWater <= this.capacity) {
         this.bindBuffer();
         return;
      }
      int capacity = Math.max(4096, Math.max(this.highWater, this.capacity + this.capacity / 2));
      Display.requireCurrent();
      this.context = GL.getCapabilities();
      int next = OpenGlHelper.glGenBuffers();
      try {
         OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, next);
         OpenGlHelper.glBufferData2(OpenGlHelper.GL_ARRAY_BUFFER, (long)capacity * this.vertexBytes, OpenGlHelper.GL_STATIC_DRAW);
         if (this.glBufferId >= 0) {
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_COPY_READ_BUFFER, this.glBufferId);
            try {
               OpenGlHelper.glCopyBufferSubData(OpenGlHelper.GL_COPY_READ_BUFFER, OpenGlHelper.GL_ARRAY_BUFFER, 0L, 0L, (long)this.capacity * this.vertexBytes);
            } finally {
               OpenGlHelper.glBindBuffer(OpenGlHelper.GL_COPY_READ_BUFFER, 0);
            }
         }
      } catch (RuntimeException | Error failure) {
         OpenGlHelper.glDeleteBuffers(next);
         throw failure;
      }
      if (this.terrainArray != 0) GL30.glDeleteVertexArrays(this.terrainArray);
      if (this.glBufferId >= 0) OpenGlHelper.glDeleteBuffers(this.glBufferId);
      this.terrainArray = 0;
      this.glBufferId = next;
      this.capacity = capacity;
   }

   public void write(int vertex, ByteBuffer data) {
      OpenGlHelper.glBufferSubData(OpenGlHelper.GL_ARRAY_BUFFER, (long)vertex * this.vertexBytes, data);
   }

   public void bindBuffer() {
      OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, this.glBufferId);
   }

   public void unbindBuffer() {
      OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
   }

   private static IntBuffer expand(IntBuffer buffer) {
      if (buffer == null) return GLAllocation.createDirectIntBuffer(64);
      IntBuffer larger = GLAllocation.createDirectIntBuffer(buffer.capacity() * 2);
      ((Buffer)buffer).flip();
      return larger.put(buffer);
   }

   public int drawCount() {
      return this.starts == null ? 0 : this.starts.position();
   }

   public void drawArrays(int mode, VboRange range) {
      if (range == null || range.getSize() == 0) return;
      int last = this.drawCount() - 1;
      if (last >= 0) {
         if (this.mode != mode) throw new IllegalArgumentException("Mixed terrain primitives");
         if (this.starts.get(last) + this.counts.get(last) == range.getPosition()) {
            this.counts.put(last, this.counts.get(last) + range.getSize());
            return;
         }
      }
      this.mode = mode;
      if (this.starts == null || !this.starts.hasRemaining()) {
         this.starts = expand(this.starts);
         this.counts = expand(this.counts);
      }
      this.starts.put(range.getPosition());
      this.counts.put(range.getSize());
   }

   public void finishDraw(VboRenderList list) {
      this.finishDraw(list, false);
   }

   public void finishDraw(VboRenderList list, boolean arrays) {
      this.finishDraw(list, arrays, null);
   }

   public void finishDraw(VboRenderList list, boolean arrays, EnumWorldBlockLayer indirectLayer) {
      int draws = this.drawCount();
      if (draws == 0) return;
      if (this.context != GL.getCapabilities()) {
         this.deleteGlBuffers();
         return;
      }
      ((Buffer)this.starts).flip();
      ((Buffer)this.counts).flip();
      try {
         if (!arrays) {
            this.bindBuffer();
            list.setupArrayPointers();
         } else if (this.terrainArray != 0) {
            GL30.glBindVertexArray(this.terrainArray);
         } else {
            this.bindBuffer();
            this.terrainArray = VertexBuffer.createTerrainArray(list);
         }
         if (draws == 1) {
            GlStateManager.glDrawArrays(this.mode, this.starts.get(0), this.counts.get(0));
         } else if (indirectLayer != null) {
            if (this.batches == null) this.batches = new DrawCommands[EnumWorldBlockLayer.values().length];
            int pass = indirectLayer.ordinal();
            if (this.batches[pass] == null) this.batches[pass] = new DrawCommands();
            this.batches[pass].draw(this.mode, this.starts, this.counts, draws);
         } else {
            GlStateManager.glMultiDrawArrays(this.mode, this.starts, this.counts);
         }
      } finally {
         this.clearDraws();
      }
   }

   private static final class DrawCommands {
      private final int buffer = OpenGlHelper.glGenBuffers();
      private IntBuffer commands;

      private boolean matches(IntBuffer starts, IntBuffer counts, int draws) {
         if (this.commands == null || this.commands.limit() != draws * 4) return false;
         for (int i = 0; i < draws; ++i) {
            if (this.commands.get(i * 4) != counts.get(i) || this.commands.get(i * 4 + 2) != starts.get(i)) return false;
         }
         return true;
      }

      void draw(int mode, IntBuffer starts, IntBuffer counts, int draws) {
         OpenGlHelper.glBindBuffer(GL40.GL_DRAW_INDIRECT_BUFFER, this.buffer);
         if (!this.matches(starts, counts, draws)) {
            IntBuffer data = this.commands;
            this.commands = null;
            if (data == null || data.capacity() < draws * 4) data = GLAllocation.createDirectIntBuffer(starts.capacity() * 4);
            ((Buffer)data).clear();
            // DrawArraysIndirectCommand: count, instances, first, base instance (zero on ARB).
            for (int i = 0; i < draws; ++i) data.put(counts.get(i)).put(1).put(starts.get(i)).put(0);
            ((Buffer)data).flip();
            GL15.glBufferData(GL40.GL_DRAW_INDIRECT_BUFFER, data, GL15.GL_DYNAMIC_DRAW);
            this.commands = data;
         }
         GL43.glMultiDrawArraysIndirect(mode, 0L, draws, 0);
      }
   }

   public void clearDraws() {
      if (this.starts != null) {
         ((Buffer)this.starts).clear();
         ((Buffer)this.counts).clear();
      }
   }

   public void deleteGlBuffers() {
      if (this.glBufferId >= 0 && Display.isCreated() && GL.getCapabilities() == this.context) {
         Display.requireCurrent();
         if (this.terrainArray != 0) GL30.glDeleteVertexArrays(this.terrainArray);
         if (this.batches != null) {
            for (DrawCommands batch : this.batches) if (batch != null) OpenGlHelper.glDeleteBuffers(batch.buffer);
         }
         OpenGlHelper.glDeleteBuffers(this.glBufferId);
      }
      this.batches = null;
      this.context = null;
      this.terrainArray = 0;
      this.glBufferId = -1;
      this.capacity = 0;
      this.starts = this.counts = null;
      while (!this.live.isEmpty()) this.free((VboRange)this.live.getFirst().getItem());
      this.gaps.clear();
   }
}

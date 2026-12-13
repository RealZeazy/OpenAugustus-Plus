package net.minecraft.client.renderer;

import net.minecraft.client.settings.VideoSettings;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.util.Arrays;
import net.minecraft.client.renderer.vertex.VboRange;
import net.minecraft.client.renderer.vertex.VboRegion;
import net.minecraft.client.renderer.vertex.VertexBuffer;

public class VertexBufferUploader extends WorldVertexBufferUploader {
   private static final int STAGING_BYTES = 512 * 1024;
   private VertexBuffer vertexBuffer;
   private VertexBuffer[] buffers = new VertexBuffer[16];
   private ByteBuffer[] payloads = new ByteBuffer[16];
   private ByteBuffer staging;
   private int size;

   private static void prepare(VertexBuffer buffer, WorldRenderer data) {
      if (data.getDrawMode() == 7 && VideoSettings.isQuadsToTriangles()) data.quadsToTriangles();
      buffer.setDrawMode(data.getDrawMode());
   }

   @Override
   public void draw(WorldRenderer data) {
      prepare(this.vertexBuffer, data);
      this.vertexBuffer.bufferData(data.getByteBuffer());
      data.reset();
   }

   public void setVertexBuffer(VertexBuffer buffer) {
      this.vertexBuffer = buffer;
   }

   public void queue(VertexBuffer buffer, WorldRenderer vertices) {
      prepare(buffer, vertices);
      this.queue(buffer, vertices.getByteBuffer());
   }

   // Payloads are owned by their builders until the whole batch has been flushed.
   void queue(VertexBuffer buffer, ByteBuffer bytes) {
      VboRegion region = buffer.getVboRegion();
      if (region == null) {
         buffer.bufferData(bytes);
         return;
      }
      VboRange range = buffer.getVboRange();
      region.reserve(range, bytes.remaining());
      if (range.getSize() == 0) return;
      if (this.size == this.buffers.length) {
         this.buffers = Arrays.copyOf(this.buffers, this.size * 2);
         this.payloads = Arrays.copyOf(this.payloads, this.size * 2);
      }
      int index = this.size++;
      // Keep the small number of writes for each region together and in address order.
      for (int i = index - 1; i >= 0; --i) {
         if (this.buffers[i].getVboRegion() == region) {
            index = i;
            if (this.buffers[i].getVboRange().getPosition() < range.getPosition()) {
               ++index;
               break;
            }
         } else if (index != this.size - 1) break;
      }
      int move = this.size - 1 - index;
      if (move > 0) {
         System.arraycopy(this.buffers, index, this.buffers, index + 1, move);
         System.arraycopy(this.payloads, index, this.payloads, index + 1, move);
      }
      this.buffers[index] = buffer;
      this.payloads[index] = bytes;
   }

   public void flush() {
      int start = 0;
      while (start < this.size) {
         VboRegion region = this.buffers[start].getVboRegion();
         region.beginUpload();
         try {
            do {
               VboRange range = this.buffers[start].getVboRange();
               int next = start + 1;
               int end = range.getPositionNext();
               int bytes = this.payloads[start].remaining();
               while (next < this.size && this.buffers[next].getVboRegion() == region
                  && this.buffers[next].getVboRange().getPosition() == end
                  && this.payloads[next].remaining() <= STAGING_BYTES - bytes) {
                  bytes += this.payloads[next].remaining();
                  end = this.buffers[next++].getVboRange().getPositionNext();
               }
               if (next == start + 1) {
                  region.write(range.getPosition(), this.payloads[start]);
               } else {
                  if (this.staging == null) this.staging = GLAllocation.createDirectByteBuffer(STAGING_BYTES);
                  ((Buffer)this.staging).clear();
                  for (int i = start; i < next; ++i) {
                     ByteBuffer payload = this.payloads[i];
                     int position = payload.position();
                     this.staging.put(payload);
                     ((Buffer)payload).position(position);
                  }
                  ((Buffer)this.staging).flip();
                  region.write(range.getPosition(), this.staging);
               }
               start = next;
            } while (start < this.size && this.buffers[start].getVboRegion() == region);
         } finally {
            region.unbindBuffer();
         }
      }
      this.clear();
   }

   public void clear() {
      Arrays.fill(this.buffers, 0, this.size, null);
      Arrays.fill(this.payloads, 0, this.size, null);
      this.size = 0;
      this.vertexBuffer = null;
   }
}

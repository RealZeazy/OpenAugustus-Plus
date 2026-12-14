package net.minecraft.client.renderer;

import java.nio.ByteBuffer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VboRegion;
import net.minecraft.client.renderer.vertex.VertexBuffer;
import net.minecraft.util.EnumWorldBlockLayer;
import org.junit.Test;

public final class TerrainUploadTest {
   private static final class RecordingRegion extends VboRegion {
      final byte[] result = new byte[1024 * 1024];
      int binds;
      int uploads;
      boolean bound;
      boolean fail;

      RecordingRegion() {
         super(EnumWorldBlockLayer.SOLID);
      }

      @Override
      public void beginUpload() {
         check(!this.bound);
         ++this.binds;
         this.bound = true;
      }

      @Override
      public void write(int vertex, ByteBuffer data) {
         check(this.bound);
         if (this.fail) throw new IllegalStateException("write failed");
         ++this.uploads;
         data.duplicate().get(this.result, vertex * 28, data.remaining());
      }

      @Override
      public void unbindBuffer() {
         check(this.bound);
         this.bound = false;
      }
   }

   @Test
   public void uploadsTerrainInDrawOrder() {
      VertexBufferUploader batch = new VertexBufferUploader();
      RecordingRegion[] regions = {new RecordingRegion(), new RecordingRegion()};
      VertexBuffer[] sections = new VertexBuffer[40];
      for (int i = 0; i < sections.length; ++i) {
         sections[i] = new VertexBuffer(DefaultVertexFormats.BLOCK);
         sections[i].setVboRegion(regions[i & 1]);
      }
      for (int pass = 0; pass < 3; ++pass) {
         int length = pass == 2 ? 28 * 1024 : 28 * 4;
         ByteBuffer[] inputs = new ByteBuffer[sections.length];
         for (int i = 0; i < sections.length; ++i) {
            int index = pass == 0 ? i : (i * 19) % sections.length;
            inputs[index] = ByteBuffer.allocateDirect(length + 3);
            for (int j = 3; j < length + 3; ++j) inputs[index].put(j, (byte)(pass * 41 + index));
            ((java.nio.Buffer)inputs[index]).position(3);
            batch.queue(sections[index], inputs[index]);
         }
         batch.flush();
         for (int i = 0; i < sections.length; ++i) {
            int start = sections[i].getVboRange().getPosition() * 28;
            check(inputs[i].position() == 3);
            for (int j = 0; j < length; ++j) check(regions[i & 1].result[start + j] == (byte)(pass * 41 + i));
         }
         for (RecordingRegion region : regions) {
            check(!region.bound && region.binds == pass + 1);
            if (pass < 2) check(region.uploads == pass + 1);
            else check(region.uploads >= 4);
         }
      }
      System.out.println("TerrainUploadTest OK: 40 sections, two regions, reversed and split staging, byte equality");
   }

   @Test
   public void failedBatchKeepsPublishedRangesUntilRetry() {
      VertexBufferUploader uploader = new VertexBufferUploader();
      RecordingRegion a = new RecordingRegion();
      RecordingRegion b = new RecordingRegion();
      VertexBuffer first = new VertexBuffer(DefaultVertexFormats.BLOCK);
      VertexBuffer second = new VertexBuffer(DefaultVertexFormats.BLOCK);
      first.setVboRegion(a);
      second.setVboRegion(b);
      ByteBuffer original = ByteBuffer.allocateDirect(112);
      original.put(0, (byte)11);
      uploader.queue(first, original);
      uploader.queue(second, original);
      uploader.flush();

      ByteBuffer replacement = ByteBuffer.allocateDirect(224);
      replacement.put(0, (byte)22);
      b.fail = true;
      uploader.queue(first, replacement);
      uploader.queue(second, replacement);
      try {
         uploader.flush();
         throw new AssertionError("failed upload was published");
      } catch (IllegalStateException expected) {
         check("write failed".equals(expected.getMessage()));
      }
      check(!a.bound && !b.bound && a.getPositionTop() == 4 && b.getPositionTop() == 4);
      check(first.getVboRange().getSize() == 4 && second.getVboRange().getSize() == 4);
      check(a.result[0] == 11 && b.result[0] == 11);
      uploader.queue(first, replacement);
      uploader.clear();
      check(a.getPositionTop() == 4 && first.getVboRange().getPosition() == 0);

      b.fail = false;
      uploader.queue(first, replacement);
      uploader.queue(second, replacement);
      uploader.flush();
      check(first.getVboRange().getSize() == 8 && second.getVboRange().getSize() == 8);
      check(a.result[first.getVboRange().getPosition() * 28] == 22);
      check(b.result[second.getVboRange().getPosition() * 28] == 22);
      first.deleteGlBuffers();
      second.deleteGlBuffers();
      check(a.isUnused() && b.isUnused() && a.getPositionTop() == 0 && b.getPositionTop() == 0);
   }

   private static void check(boolean value) {
      if (!value) throw new AssertionError();
   }
}

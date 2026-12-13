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

   private static void check(boolean value) {
      if (!value) throw new AssertionError();
   }
}

package net.minecraft.client.resources;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;
import static org.junit.Assert.*;

public class PackFilesTest {
   @Test
   public void normalizesShaderLinesWithoutLosingBlankLines() throws IOException {
      byte[] source = "one\r\n\rthree".getBytes(StandardCharsets.US_ASCII);
      assertEquals("one\n\nthree\n", PackFiles.readText(new ByteArrayInputStream(source)));
      assertArrayEquals(source, PackFiles.readAll(new ByteArrayInputStream(source)));
   }

   @Test
   public void closesFailedReads() {
      for (boolean text : new boolean[]{true, false}) {
         final IOException failure = new IOException("truncated pack");
         class BrokenStream extends InputStream {
            boolean closed;

            public int read() throws IOException {
               throw failure;
            }

            public void close() {
               closed = true;
            }
         }

         BrokenStream stream = new BrokenStream();
         try {
            if (text) PackFiles.readText(stream);
            else PackFiles.readAll(stream);
            fail("lost pack read error");
         } catch (IOException ex) {
            assertSame(failure, ex);
            assertTrue(stream.closed);
         }
      }
   }
}

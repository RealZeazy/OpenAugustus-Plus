package net.augustus.utils.render;

import java.nio.ByteBuffer;
import java.util.Collections;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class NameTagMeshTest {
   @Test
   public void onlyBufferedGlyphsAndStylesAreEligible() {
      assertTrue(NameTagMesh.accepts("§6[VIP] §lAlex_1§r §O+42~"));
      assertTrue(NameTagMesh.accepts("§L§A!"));
      for (String text : new String[]{"", "§a   ", "end§", "§x?", "AЖ", "語", "x\u0000", "abc§k42", "§Mabc", "§nABC"}) {
         assertFalse(text, NameTagMesh.accepts(text));
      }
   }

   @Test
   public void onlyThePageAwareStreamAcceptsMixedGlyphs() {
      assertTrue(NameTagMesh.accepts("§6Лобби §b№3 §r• §lReady", true));
      assertFalse(NameTagMesh.accepts("§6Лобби §b№3 §r• §lReady"));
      for (String text : new String[]{"§kП", "§mTest", "§nTest", "end§", "a\n", "x\u007F", "§c  ", "a\uD800"}) {
         assertFalse(text, NameTagMesh.accepts(text, true));
      }
      assertFalse(NameTagMesh.accepts(String.join("", Collections.nCopies(65, "Ж")), true));
   }

   @Test
   public void groupsWholeGlyphsByPageAndResetsOnTheNextBatch() {
      NameTagStream stream = new NameTagStream();
      NameTagView view = new NameTagView();
      stream.append(view, 0, 3, 0, quads(0, 5, 5));
      stream.append(view, 1, 3, 0, quads(256, 5, 0));
      assertGlyphOrder(stream.groupPages(), 1, 2, 1, 0, 0, 2);

      stream.append(view, 0, 3, 0, quads(0, 0));
      assertGlyphOrder(stream.groupPages(), 0, 1);
   }

   private static int[] quads(int... pages) {
      int[] vertices = new int[24 * pages.length];
      for (int i = 0; i < pages.length; ++i) {
         for (int j = 0; j < 4; ++j) {
            int offset = i * 24 + j * 6;
            vertices[offset + 2] = Float.floatToRawIntBits(pages[i]);
            vertices[offset + 3] = i * 4 + j;
         }
      }
      return vertices;
   }

   private static void assertGlyphOrder(ByteBuffer data, int... glyphs) {
      int offset = NameTagStream.TAGS * 4 * 32;
      for (int glyph : glyphs) {
         for (int i = 0; i < 4; ++i) {
            assertEquals(glyph * 4 + i, data.getInt(offset + 12));
            offset += 32;
         }
      }
      assertEquals(offset, data.limit());
   }

   @Test
   public void opaqueLayerOnlyChangesAlphaInVertexOrder() {
      WorldRenderer renderer = new WorldRenderer(64);
      VertexFormat format = DefaultVertexFormats.POSITION_TEX_COLOR;
      int stride = format.getIntegerSize();
      int[] layer = new int[8 * stride];
      for (int i = 0; i < layer.length; i++) {
         layer[i] = 0x20000000 | i * 0x101;
      }
      renderer.setVertexState(new WorldRenderer.State(renderer, layer, format, null));
      renderer.reset();
      NameTagMesh.reuseOpaqueLayer(renderer, 8);

      for (int i = format.getColorOffset() / 4; i < layer.length; i += stride) {
         layer[i] |= 0xFF000000;
      }
      assertEquals(8, renderer.getVertexCount());
      assertArrayEquals(layer, renderer.getVertexState().getRawBuffer());
   }

   @Test
   public void billboardsShareAxesButNotTranslation() {
      NameTagView view = new NameTagView();
      view.matrix[0] = view.matrix[5] = view.matrix[10] = view.matrix[15] = 1;
      view.matrix[13] = -1.62F;
      view.reset();
      view.transform(1, 2, -7, 90, 90);
      assertEquals(1.4F, view.x(30, 15), 1.0E-5F);
      assertEquals(0.38F, view.y(30, 15), 1.0E-5F);
      assertEquals(-7.8F, view.z(30, 15), 1.0E-5F);

      view.transform(4, 3, -10, 90, 90);
      assertEquals(4.4F, view.x(30, 15), 1.0E-5F);
      assertEquals(1.38F, view.y(30, 15), 1.0E-5F);
      assertEquals(-10.8F, view.z(30, 15), 1.0E-5F);
   }

   @Test
   public void aNewViewInvalidatesTheBillboardEvenAtTheSameAngles() {
      NameTagView view = new NameTagView();
      view.matrix[0] = view.matrix[5] = view.matrix[10] = view.matrix[15] = 1;
      view.reset();
      view.transform(0, 0, -10, 0, 0);
      assertEquals(-0.8F, view.x(30, -10), 1.0E-5F);
      assertEquals(0.2666667F, view.y(30, -10), 1.0E-5F);
      view.matrix[0] = view.matrix[10] = -1;
      view.reset();
      view.transform(0, 0, 10, 0, 0);
      assertEquals(0.8F, view.x(30, -10), 1.0E-5F);
      assertEquals(-10.0F, view.z(30, -10), 1.0E-5F);
   }

   @Test
   public void boundsIncludeStyleCodes() {
      String bold = "§l" + String.join("", Collections.nCopies(62, "A"));
      assertTrue(NameTagMesh.accepts(bold));
      assertFalse(NameTagMesh.accepts(bold + "A"));
   }
}

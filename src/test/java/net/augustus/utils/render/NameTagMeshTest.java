package net.augustus.utils.render;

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

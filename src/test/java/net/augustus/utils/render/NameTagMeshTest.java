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
   public void boundsIncludeStyleCodes() {
      String bold = "§l" + String.join("", Collections.nCopies(62, "A"));
      assertTrue(NameTagMesh.accepts(bold));
      assertFalse(NameTagMesh.accepts(bold + "A"));
   }
}

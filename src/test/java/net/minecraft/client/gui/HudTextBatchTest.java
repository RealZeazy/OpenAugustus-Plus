package net.minecraft.client.gui;

import java.util.Arrays;
import net.augustus.utils.render.TextListCache;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import org.junit.Test;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class HudTextBatchTest {
   @Test
   public void onlyStableAtlasGlyphsCanShareADraw() {
      assertTrue(FontRenderer.canBatchHudText("§6Arena §l1§r §O+42"));
      assertTrue(FontRenderer.canBatchHudText("§a  "));
      for (String line : new String[]{"§Krandom", "§mstrike", "§Nline", "trailing§", "Ж", "漢", "A\nB"}) {
         assertFalse(line, FontRenderer.canBatchHudText(line));
      }
   }

   @Test
   public void stockPagesAcceptMixedChatButNotImmediateEffects() {
      assertTrue(FontRenderer.canBatchHudText("§6Дуэль §l#1 §r♥ 漢", true));
      for (String line : new String[]{"§Krandom", "§mstrike", "§Nline", "trailing§", "A\nB", "\uD83D\uDE00"}) {
         assertFalse(line, FontRenderer.canBatchHudText(line, true));
      }
   }

   @Test
   public void mixedRowsKeepUnicodeBeforeTheDefaultLayerAndRestoreFlatZ() {
      int[] slots = new int[257];
      slots[0] = 1;
      slots[5] = 6;
      slots[39] = 3;
      int[] data = new int[24 * 4];
      int[] pages = {0, 5, 0, 39};
      for (int i = 0; i < data.length; i += 6) {
         data[i] = Float.floatToIntBits(i / 6);
         data[i + 2] = Float.floatToIntBits(pages[i / 24]);
         data[i + 3] = Float.floatToIntBits(0.5F);
         data[i + 4] = Float.floatToIntBits(0.25F);
         data[i + 5] = 0x60AACCEE;
      }
      int[] result = HudGlyphAtlas.remap(data, slots);
      int[] order = {1, 3, 0, 2};
      for (int i = 0; i < result.length; i += 6) {
         assertEquals(data[order[i / 24] * 24 + i % 24], result[i]);
         assertEquals(0, result[i + 2]);
         assertEquals(0x60AACCEE, result[i + 5]);
      }
      assertEquals(0.375F, Float.intBitsToFloat(result[3]), 0);
      assertEquals(0.3125F, Float.intBitsToFloat(result[4]), 0);
      assertEquals(0.0625F, Float.intBitsToFloat(result[51]), 0);
   }

   @Test
   public void onlyTheRepeatedRowIsRetained() {
      TextListCache cache = new TextListCache();
      TextListCache.Entry row = new TextListCache.Entry();
      WorldRenderer renderer = new WorldRenderer(128);
      VertexFormat format = DefaultVertexFormats.POSITION_TEX_COLOR;
      int[] data = new int[8 * format.getIntegerSize()];
      for (int i = 0; i < data.length; i++) {
         data[i] = i;
      }
      renderer.setVertexState(new WorldRenderer.State(renderer, data, format, null));
      row.requests = 1;
      cache.captureHudRow(row, renderer, 4);
      assertNull(row.hudVertices);
      row.requests++;
      cache.captureHudRow(row, renderer, 4);
      assertArrayEquals(Arrays.copyOfRange(data, data.length / 2, data.length), row.hudVertices);
   }
}

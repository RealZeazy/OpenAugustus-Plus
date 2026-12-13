package net.minecraft.client.gui;

import java.util.Collections;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class TextWidthCacheTest {
   @Test
   public void exactTextAndCurrentMetricsDecideWidth() {
      int[] calls = {0};
      double[] width = {6.5};
      TextWidthCache cache = new TextWidthCache(text -> {
         calls[0]++;
         return text.equals("FB") ? 2.0 : width[0];
      });

      assertEquals(6.5, cache.get("Ea"), 0);
      assertEquals(6.5, cache.get(new String("Ea")), 0);
      assertEquals(1, calls[0]);
      assertEquals("Ea".hashCode(), "FB".hashCode());
      assertEquals(2.0, cache.get("FB"), 0);
      assertEquals(6.5, cache.get("Ea"), 0);

      width[0] = 11.25;
      cache.clear();
      assertEquals(11.25, cache.get("Ea"), 0);
   }

   @Test
   public void skipsLongTransientText() {
      int[] calls = {0};
      TextWidthCache cache = new TextWidthCache(text -> ++calls[0]);
      String longLine = String.join("", Collections.nCopies(200, "界"));

      cache.get(longLine);
      cache.get(longLine);
      assertEquals(2, calls[0]);
   }
}

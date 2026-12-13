package net.minecraft.client.renderer.chunk;

import java.util.Random;
import net.minecraft.util.EnumFacing;
import org.junit.Test;

public final class SectionVisibilityTest {
   private static final int[] STEP = {-256, 256, -16, 16, -1, 1};

   @Test
   public void preservesVisibleFaces() {
      for (EnumFacing a : EnumFacing.VALUES) {
         for (EnumFacing b : EnumFacing.VALUES) {
            SetVisibility bits = new SetVisibility();
            bits.setVisible(a, b, true);
            for (EnumFacing i : EnumFacing.VALUES) {
               for (EnumFacing j : EnumFacing.VALUES) {
                  check(bits.isVisible(i, j) == (a == i && b == j || a == j && b == i));
               }
            }
            bits.setAllVisible(true);
            bits.setVisible(a, b, false);
            check(!bits.isVisible(a, b) && !bits.isVisible(b, a));
         }
      }

      VisGraph graph = new VisGraph();
      Random random = new Random(712093);
      boolean[] blocked = new boolean[4096];
      for (int sample = 0; sample < 512; ++sample) {
         graph.reset();
         int density = sample % 101;
         int count = 0;
         for (int i = 0; i < blocked.length; ++i) {
            int x = i & 15;
            int y = i >>> 8;
            int z = i >>> 4 & 15;
            boolean solid = sample < 16 ? x == sample : sample == 16 ? (x + y + z) % 2 == 0 : random.nextInt(100) < density;
            blocked[i] = solid;
            if (solid) {
               ++count;
               graph.mark(x - 32, y + 240, z - 16);
               graph.mark(x, y, z);
            }
         }
         int[] reference = slowFill(blocked);
         SetVisibility result = graph.computeVisibility();
         SetVisibility again = graph.computeVisibility();
         for (int mask = 1; mask < 64; ++mask) {
            int expected = count < 256 ? 63 : 0;
            for (int side = 0; side < 6; ++side) {
               if ((mask & 1 << side) != 0) expected |= reference[side];
            }
            check(result.exits(mask) == expected && again.exits(mask) == expected);
         }
      }
      System.out.println("SectionVisibilityTest OK: 36 pairs, 512 sections x 63 entrances");
   }

   private static int[] slowFill(boolean[] solid) {
      boolean[] seen = solid.clone();
      int[] queue = new int[4096];
      int[] exits = new int[6];
      for (int start = 0; start < seen.length; ++start) {
         if (seen[start]) continue;
         queue[0] = start;
         seen[start] = true;
         int faces = 0;
         int tail = 1;
         for (int head = 0; head < tail; ++head) {
            int cell = queue[head];
            for (int d = 0; d < 6; ++d) {
               int coordinate = cell / Math.abs(STEP[d]) & 15;
               if (coordinate == ((d & 1) == 0 ? 0 : 15)) {
                  faces |= 1 << d;
               } else if (!seen[cell + STEP[d]]) {
                  seen[cell + STEP[d]] = true;
                  queue[tail++] = cell + STEP[d];
               }
            }
         }
         for (int d = 0; d < 6; ++d) {
            if ((faces & 1 << d) != 0) exits[d] |= faces;
         }
      }
      return exits;
   }

   private static void check(boolean ok) {
      if (!ok) throw new AssertionError();
   }
}

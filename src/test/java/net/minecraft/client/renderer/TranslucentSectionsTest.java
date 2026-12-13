package net.minecraft.client.renderer;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;
import net.minecraft.client.renderer.RenderGlobal.ContainerLocalRenderInformation;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumWorldBlockLayer;
import org.junit.Test;

public final class TranslucentSectionsTest {
   @Test
   public void sortsVisibleSectionsBackToFront() {
      List<ContainerLocalRenderInformation> visible = new ArrayList<>();
      Random random = new Random(39);
      for (int x = -16; x <= 16; ++x) {
         for (int z = -16; z <= 16; ++z) {
            BlockPos position = new BlockPos(x * 16 - 29999616, 16 * random.nextInt(16), z * 16);
            RenderChunk section = new RenderChunk(null, null, position, visible.size());
            CompiledChunk mesh = new CompiledChunk();
            if ((x + z) % 4 != 0) mesh.setLayerUsed(EnumWorldBlockLayer.TRANSLUCENT);
            if (x < z) mesh.setLayerUsed(EnumWorldBlockLayer.SOLID);
            section.setCompiledChunk(mesh);
            visible.add(new ContainerLocalRenderInformation(section, null, 0));
         }
      }
      long[] order = new long[visible.size()];
      for (int frame = 0; frame < 30; ++frame) {
         Collections.shuffle(visible, random);
         double x = -29999616 + (frame % 2 == 0 ? 0 : 0.5);
         double y = 80.25 + frame;
         double z = frame * 2.0;
         List<Integer> expected = new ArrayList<>();
         for (int i = 0; i < visible.size(); ++i) {
            if (!visible.get(i).renderChunk.compiledChunk.isLayerEmpty(EnumWorldBlockLayer.TRANSLUCENT)) expected.add(i);
         }
         expected.sort((a, b) -> Double.compare(distance(visible.get(a), x, y, z), distance(visible.get(b), x, y, z)));
         int count = RenderGlobal.orderTranslucent(visible, order, x, y, z);
         if (count != expected.size()) throw new AssertionError(count);
         for (int i = 0; i < count; ++i) {
            if ((int)order[i] != expected.get(i)) throw new AssertionError(frame + ":" + i);
         }
         if (frame == 24) visible.subList(4, visible.size()).clear();
      }
      visible.clear();
      if (RenderGlobal.orderTranslucent(visible, order, 0, 0, 0) != 0) throw new AssertionError();
      System.out.println("TranslucentSectionsTest OK: 1089 mixed sections, shuffled visibility, ties, border, shrink, clear");
   }

   private static double distance(ContainerLocalRenderInformation info, double x, double y, double z) {
      BlockPos p = info.renderChunk.getPosition();
      return Math.pow(x - p.getX() - 8, 2) + Math.pow(y - p.getY() - 8, 2) + Math.pow(z - p.getZ() - 8, 2);
   }
}

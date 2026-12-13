package net.minecraft.client.renderer;

import java.util.Arrays;
import java.util.Random;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.renderer.vertex.VertexFormat;
import net.minecraft.client.renderer.vertex.VertexFormatElement;
import org.junit.Test;

public final class QuadOrderTest {
   @Test
   public void keepsTranslucentQuadsInOrder() throws Exception {
      // The public constructor consults display settings. Single sprites do not need a game instance.
      java.lang.reflect.Constructor<TextureAtlasSprite> sprite = TextureAtlasSprite.class.getDeclaredConstructor(String.class, boolean.class);
      sprite.setAccessible(true);
      WorldRenderer target = new WorldRenderer(1);
      Random random = new Random(78);
      for (int stride : new int[]{7, 14, 7}) {
         VertexFormat format = new VertexFormat(DefaultVertexFormats.BLOCK);
         if (stride > 7) {
            format.addElement(new VertexFormatElement(0, VertexFormatElement.EnumType.INT, VertexFormatElement.EnumUsage.PADDING, 7));
         }
         if (format.getIntegerSize() != stride) throw new AssertionError(format);
         for (int count : new int[]{0, 1, 2, 9, 1000, 4096, 83}) {
            int width = stride * 4;
            int[] input = new int[width * count];
            TextureAtlasSprite[] sprites = new TextureAtlasSprite[count];
            Integer[] order = new Integer[count];
            float[] distances = new float[count];
            for (int i = 0; i < count; ++i) {
               int x = random.nextInt(17) - 8;
               int z = random.nextInt(17) - 8;
               for (int v = 0; v < 4; ++v) {
                  int p = i * width + v * stride;
                  input[p] = Float.floatToIntBits(x);
                  input[p + 1] = Float.floatToIntBits(v);
                  input[p + 2] = Float.floatToIntBits(z);
                  for (int w = 3; w < stride; ++w) input[p + w] = random.nextInt();
               }
               sprites[i] = sprite.newInstance("quad-" + i, true);
               order[i] = i;
               distances[i] = (x + 1) * (x + 1) + 0.25F + (z - 2) * (z - 2);
            }
            Arrays.sort(order, (a, b) -> Float.compare(distances[b], distances[a]));
            target.setVertexState(new WorldRenderer.State(target, input, format, sprites));
            target.setTranslation(256, 0, -1024);
            target.sortVertexData(-257, 1, 1026);
            WorldRenderer.State sorted = target.getVertexState();
            for (int i = 0; i < count; ++i) {
               int source = order[i];
               if (WorldRenderer.State.getStateQuadSprites(sorted)[i] != sprites[source]) throw new AssertionError("sprite");
               for (int j = 0; j < width; ++j) {
                  if (sorted.getRawBuffer()[i * width + j] != input[source * width + j]) throw new AssertionError("vertex");
               }
            }
            target.sortVertexData(-257, 1, 1026);
            if (!Arrays.equals(sorted.getRawBuffer(), target.getVertexState().getRawBuffer())) throw new AssertionError("ties");
         }
      }
      System.out.println("QuadOrderTest OK: growth, stable ties, 28/56-byte vertices and sprite permutation");
   }
}

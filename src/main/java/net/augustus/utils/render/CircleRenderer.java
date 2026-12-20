package net.augustus.utils.render;

import net.augustus.render.RenderUtil;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import org.lwjgl.opengl.GL11;

/**
 * Draws horizontal circles on the XZ plane. Trig values are cached per segment count
 * and every circle is one line loop plus an optional single triangle fan fill.
 */
public final class CircleRenderer {
   private static final int MAX_SEGMENTS = 128;
   private static final double[][] TRIG_CACHE = new double[MAX_SEGMENTS + 1][];

   private CircleRenderer() {
   }

   private static double[] getTrig(int segments) {
      double[] trig = TRIG_CACHE[segments];
      if (trig == null) {
         trig = new double[(segments + 1) * 2];
         double step = Math.PI * 2.0 / (double)segments;
         for (int i = 0; i <= segments; i++) {
            trig[i * 2] = Math.cos(step * (double)i);
            trig[i * 2 + 1] = Math.sin(step * (double)i);
         }
         TRIG_CACHE[segments] = trig;
      }
      return trig;
   }

   public static void drawCircle(double x, double y, double z, double radius, int segments, float lineWidth, int color, boolean fill) {
      drawCircle(x, y, z, radius, segments, lineWidth, color, fill, color);
   }

   public static void drawCircle(double x, double y, double z, double radius, int segments, float lineWidth, int lineColor, boolean fill, int fillColor) {
      if (radius <= 0.0) {
         return;
      }

      segments = Math.max(8, Math.min(MAX_SEGMENTS, segments));
      double[] trig = getTrig(segments);
      Tessellator tessellator = Tessellator.getInstance();
      WorldRenderer worldRenderer = tessellator.getWorldRenderer();

      if (fill) {
         RenderUtil.setGlColor(fillColor);
         worldRenderer.begin(6, DefaultVertexFormats.POSITION);
         worldRenderer.pos(x, y, z).endVertex();
         for (int i = 0; i <= segments; i++) {
            worldRenderer.pos(x + trig[i * 2] * radius, y, z + trig[i * 2 + 1] * radius).endVertex();
         }
         tessellator.draw();
      }

      if (lineWidth > 0.0F) {
         RenderUtil.setGlColor(lineColor);
         GL11.glLineWidth(lineWidth);
         worldRenderer.begin(2, DefaultVertexFormats.POSITION);
         for (int i = 0; i <= segments; i++) {
            worldRenderer.pos(x + trig[i * 2] * radius, y, z + trig[i * 2 + 1] * radius).endVertex();
         }
         tessellator.draw();
      }
   }
}

package net.minecraft.client.renderer;

import java.util.Arrays;
import java.util.Iterator;
import net.minecraft.client.renderer.culling.IteratorRenderChunks;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

final class ShadowSections {
   private int radius = -1;
   private BlockPos start;
   private BlockPos end;

   void invalidate() {
      this.radius = -1;
   }

   boolean update(int x, int y, int z, int distance, float shadowDistance, float angle, float rotation) {
      if (!(shadowDistance > 0 && shadowDistance < (distance - 1) * 16)) {
         boolean changed = this.radius != 0;
         this.radius = 0;
         return changed;
      }

      // The iterator depends on the two section coordinates, not every fractional change of sunlight.
      int radius = MathHelper.ceiling_float_int(shadowDistance / 16) + 1;
      if (angle > (float)(Math.PI / 2) && angle < (float)(Math.PI * 1.5)) angle += (float)Math.PI;
      float tilt = rotation * (float)(Math.PI / 180);
      float cos = MathHelper.cos(angle);
      float dx = -MathHelper.sin(angle);
      float dy = cos * MathHelper.cos(tilt);
      float dz = -cos * MathHelper.sin(tilt);
      int x0 = MathHelper.floor_double((double)x - dx * radius);
      int y0 = MathHelper.floor_double((double)y - dy * radius);
      int z0 = MathHelper.floor_double((double)z - dz * radius);
      int x1 = MathHelper.floor_double((double)x + dx * distance);
      int y1 = MathHelper.floor_double((double)y + dy * distance);
      int z1 = MathHelper.floor_double((double)z + dz * distance);
      if (this.radius == radius && matches(this.start, x0, y0, z0) && matches(this.end, x1, y1, z1)) return false;
      this.radius = radius;
      this.start = new BlockPos(x0, y0, z0);
      this.end = new BlockPos(x1, y1, z1);
      return true;
   }

   private static boolean matches(BlockPos pos, int x, int y, int z) {
      return pos.getX() == x && pos.getY() == y && pos.getZ() == z;
   }

   Iterator<?> iterator(ViewFrustum grid) {
      return this.radius == 0 ? Arrays.asList(grid.renderChunks).iterator()
         : new IteratorRenderChunks(grid, this.start, this.end, this.radius, this.radius);
   }
}

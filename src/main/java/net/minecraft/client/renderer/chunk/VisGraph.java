package net.minecraft.client.renderer.chunk;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Set;
import net.augustus.modules.render.XRay;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;

public class VisGraph {
   private static final int WEST = 1 << EnumFacing.WEST.ordinal();
   private static final int EAST = 1 << EnumFacing.EAST.ordinal();
   private static final int NORTH = 1 << EnumFacing.NORTH.ordinal();
   private static final int SOUTH = 1 << EnumFacing.SOUTH.ordinal();
   private static final int DOWN = 1 << EnumFacing.DOWN.ordinal();
   private static final int UP = 1 << EnumFacing.UP.ordinal();
   private final int[] opaque = new int[256];
   private final int[] open = new int[256];
   private int[] queue;
   private int tail;
   private int count;

   void reset() {
      Arrays.fill(this.opaque, 0);
      this.count = 0;
   }

   public void setOpaqueCube(BlockPos pos) {
      if (!XRay.enabled) {
         this.mark(pos.getX(), pos.getY(), pos.getZ());
      }
   }

   void mark(int x, int y, int z) {
      int row = (y & 15) << 4 | (z & 15);
      int bit = 1 << (x & 15);
      if ((this.opaque[row] & bit) == 0) {
         this.opaque[row] |= bit;
         ++this.count;
      }
   }

   public Set<EnumFacing> getVisibleFacings(BlockPos pos) {
      this.prepare();
      int row = (pos.getY() & 15) << 4 | (pos.getZ() & 15);
      int start = 1 << (pos.getX() & 15);
      this.open[row] |= start;
      int faces = this.flood(row, start);
      Set<EnumFacing> result = EnumSet.noneOf(EnumFacing.class);
      for (EnumFacing face : EnumFacing.VALUES) {
         if ((faces & 1 << face.ordinal()) != 0) {
            result.add(face);
         }
      }
      return result;
   }

   public SetVisibility computeVisibility() {
      SetVisibility result = new SetVisibility();
      if (this.count < 256) {
         result.setAllVisible(true);
      } else if (this.count < 4096) {
         this.prepare();
         for (int row = 0; row < 256; ++row) {
            int boundary = row < 16 || row >= 240 || (row & 15) == 0 || (row & 15) == 15 ? 0xffff : 0x8001;
            int seeds;
            while ((seeds = this.open[row] & boundary) != 0) {
               int faces = this.flood(row, Integer.lowestOneBit(seeds));
               result.connect(faces);
               if (faces == 63) {
                  return result;
               }
            }
         }
      }
      return result;
   }

   private void prepare() {
      if (this.queue == null) {
         this.queue = new int[4096];
      }
      for (int row = 0; row < 256; ++row) {
         this.open[row] = this.opaque[row] ^ 0xffff;
      }
   }

   // A queue entry owns at least one previously unvisited voxel in a 16-wide X row.
   private void visit(int row, int incoming) {
      int available = this.open[row];
      int run = incoming & available;
      if (run == 0) {
         return;
      }
      int old;
      do {
         old = run;
         run |= ((run << 1) | (run >>> 1)) & available;
      } while (run != old);
      this.open[row] = available ^ run;
      this.queue[this.tail++] = row << 16 | run;
   }

   private int flood(int startRow, int seed) {
      this.tail = 0;
      this.visit(startRow, seed);
      int faces = 0;
      for (int head = 0; head < this.tail; ++head) {
         int entry = this.queue[head];
         int row = entry >>> 16;
         int run = entry & 0xffff;
         if ((run & 1) != 0) {
            faces |= WEST;
         }
         if ((run & 0x8000) != 0) {
            faces |= EAST;
         }
         if ((row & 15) == 0) {
            faces |= NORTH;
         } else {
            this.visit(row - 1, run);
         }
         if ((row & 15) == 15) {
            faces |= SOUTH;
         } else {
            this.visit(row + 1, run);
         }
         if (row < 16) {
            faces |= DOWN;
         } else {
            this.visit(row - 16, run);
         }
         if (row >= 240) {
            faces |= UP;
         } else {
            this.visit(row + 16, run);
         }
      }
      return faces;
   }
}

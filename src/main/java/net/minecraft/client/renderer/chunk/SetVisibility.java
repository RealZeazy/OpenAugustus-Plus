package net.minecraft.client.renderer.chunk;

import java.util.Set;
import net.minecraft.util.EnumFacing;

public class SetVisibility {
   private static final int COUNT_FACES = EnumFacing.getValues().length;
   private long bits;

   @Override
   public String toString() {
      StringBuilder sb = new StringBuilder();
      sb.append(' ');

      for (EnumFacing facing : EnumFacing.getValues()) {
         sb.append(' ').append(facing.toString().toUpperCase().charAt(0));
      }

      sb.append('\n');

      for (EnumFacing facing2 : EnumFacing.getValues()) {
         sb.append(facing2.toString().toUpperCase().charAt(0));

         for (EnumFacing facing3 : EnumFacing.getValues()) {
            if (facing2 == facing3) {
               sb.append("  ");
            } else {
               boolean isVisible = this.isVisible(facing2, facing3);
               sb.append(' ').append((char)(isVisible ? 'Y' : 'n'));
            }
         }

         sb.append('\n');
      }

      return sb.toString();
   }

   long mask() {
      return this.bits;
   }

   public boolean isVisible(EnumFacing a, EnumFacing b) {
      return (this.bits & bit(a, b)) != 0L;
   }

   private static long bit(EnumFacing a, EnumFacing b) {
      return 1L << (a.ordinal() * COUNT_FACES + b.ordinal());
   }

   public void setVisible(EnumFacing a, EnumFacing b, boolean visible) {
      long pair = bit(a, b) | bit(b, a);
      this.bits = visible ? this.bits | pair : this.bits & ~pair;
   }

   public void setAllVisible(boolean visible) {
      this.bits = visible ? -1L : 0L;
   }

   public void setManyVisible(Set<EnumFacing> faces) {
      int mask = 0;
      for (EnumFacing face : faces) {
         mask |= 1 << face.ordinal();
      }
      this.connect(mask);
   }

   void connect(int faces) {
      for (int rows = faces; rows != 0; rows &= rows - 1) {
         this.bits |= (long)faces << (Integer.numberOfTrailingZeros(rows) * COUNT_FACES);
      }
   }

   int exits(int entrances) {
      return exits(this.bits, entrances);
   }

   public static int exits(long mask, int entrances) {
      int exits = 0;
      for (int rows = entrances; rows != 0; rows &= rows - 1) {
         exits |= (int)(mask >>> (Integer.numberOfTrailingZeros(rows) * COUNT_FACES));
      }
      return exits & 63;
   }
}

package net.minecraft.client.renderer.vertex;

import java.util.Random;
import net.minecraft.util.EnumWorldBlockLayer;
import org.junit.Test;

public final class RegionStorageTest {
   @Test
   public void reusesReleasedBufferRanges() {
      VboRegion region = new VboRegion(EnumWorldBlockLayer.SOLID, -512, 256);
      VboRange[] slots = new VboRange[128];
      int[] lengths = new int[slots.length];
      for (int i = 0; i < slots.length; ++i) slots[i] = new VboRange();
      Random random = new Random(1117);
      for (int iteration = 0; iteration < 50000; ++iteration) {
         int index = random.nextInt(slots.length);
         int size = random.nextInt(5) == 0 ? 0 : (random.nextInt(1000) + 1) * 4;
         region.resize(slots[index], size);
         lengths[index] = size;
         VboRange first = null;
         int expected = 0;
         for (int i = 0; i < slots.length; ++i) {
            VboRange slot = slots[i];
            check(slot.getSize() == lengths[i]);
            check((slot.getPosition() == -1) == (slot.getSize() == 0));
            if (slot.getSize() > 0) {
               ++expected;
               if (slot.getPrev() == null) {
                  check(first == null);
                  first = slot;
               }
            }
         }
         int top = 0;
         int count = 0;
         for (VboRange slot = first; slot != null; slot = slot.getNext()) {
            check(slot.getPosition() >= top);
            top = slot.getPositionNext();
            check(++count <= expected);
         }
         check(count == expected && top == region.getPositionTop());
      }
      for (VboRange slot : slots) region.free(slot);
      check(region.getPositionTop() == 0);
      for (VboRange slot : slots) region.resize(slot, 4);
      for (int i = slots.length - 1; i >= 0; --i) region.drawArrays(7, slots[i]);
      check(region.drawCount() == slots.length);
      region.deleteGlBuffers();
      check(region.drawCount() == 0 && region.getPositionTop() == 0);
      for (VboRange slot : slots) {
         region.resize(slot, 4);
         region.drawArrays(7, slot);
      }
      check(region.drawCount() == 1);
      region.deleteGlBuffers();
      VertexBuffer buffer = new VertexBuffer(DefaultVertexFormats.BLOCK);
      VboRegion second = new VboRegion(EnumWorldBlockLayer.SOLID);
      buffer.setVboRegion(region);
      region.reserve(buffer.getVboRange(), 28 * 8);
      check(!region.isUnused() && region.getPositionTop() == 8);
      buffer.setVboRegion(second);
      check(region.isUnused() && region.getPositionTop() == 0 && !second.isUnused());
      buffer.deleteGlBuffers();
      check(second.isUnused());
      System.out.println("RegionStorageTest OK: 50000 range edits, reassignment, multi-draw order");
   }

   private static void check(boolean value) {
      if (!value) throw new AssertionError();
   }
}

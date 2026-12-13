package net.minecraft.client.renderer.lighting;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.Random;
import net.minecraft.client.renderer.lighting.LightSectionIndex.Light;
import org.junit.Test;

public final class LightSectionIndexTest {
   @Test
   public void matchesBlockLightAtSectionBoundariesAndRandomPositions() {
      verifySections();
      Random random = new Random(189);
      for (int count : new int[]{0, 1, 8, 64, 256}) {
         Light[] lights = new Light[count];
         for (int i = 0; i < count; i++) {
            lights[i] = new Light(random.nextDouble() * 48 - 24, random.nextDouble() * 24 - 12,
               random.nextDouble() * 48 - 24, 1 + random.nextInt(15), random.nextBoolean());
         }
         LightSectionIndex index = new LightSectionIndex(lights);
         for (int i = 0; i < 50000; i++) {
            int x = random.nextInt(64) - 32;
            int y = random.nextInt(40) - 20;
            int z = random.nextInt(64) - 32;
            int packed = random.nextInt();
            verify(index, lights, x, y, z, packed, true);
            verify(index, lights, x, y, z, packed, false);
         }
      }
   }

   private static void verifySections() {
      for (int base : new int[]{-29999984, -32, -16, 0, 16, 29999984}) {
         for (double offset : new double[]{-0.1, 0.0, 0.5, 7.49, 7.5, 7.99, 8.0, 15.75, 16.0}) {
            Light light = new Light(base + offset, 16 - offset, -base - offset, 15, true);
            Light[] lights = {light};
            LightSectionIndex index = new LightSectionIndex(lights);
            LongOpenHashSet sections = new LongOpenHashSet();
            light.markSections(sections);
            if (sections.size() != 8) {
               throw new AssertionError("missing section");
            }
            LongIterator keys = sections.iterator();
            while (keys.hasNext()) {
               long key = keys.nextLong();
               checkSection(LightSectionIndex.sectionX(key), light.x);
               checkSection(LightSectionIndex.sectionY(key), light.y);
               checkSection(LightSectionIndex.sectionZ(key), light.z);
            }
            for (int dx = -8; dx <= 8; dx++) {
               for (int dy = -8; dy <= 8; dy++) {
                  for (int dz = -8; dz <= 8; dz++) {
                     int x = (int)Math.floor(light.x) + dx;
                     int y = (int)Math.floor(light.y) + dy;
                     int z = (int)Math.floor(light.z) + dz;
                     verify(index, lights, x, y, z, 0xE00000, true);
                     verify(index, lights, x, y, z, 0xF00000, false);
                  }
               }
            }
         }
      }
   }

   private static void checkSection(int section, double position) {
      if (Math.abs(position - (section * 16 + 7.5)) > 16.5) {
         throw new AssertionError("invalid dirty section " + section + " at " + position);
      }
   }

   private static void verify(LightSectionIndex index, Light[] lights, int x, int y, int z, int packed, boolean clearWater) {
      double maximum = 0;
      for (Light light : lights) {
         double dx = x - light.x;
         double dy = y - light.y;
         double dz = z - light.z;
         double squared = dx * dx + dy * dy + dz * dz;
         int level = light.level;
         if (light.underwater && !clearWater) {
            squared *= 2.0;
            level = Math.max(0, level - 2);
         }
         if (squared <= 56.25) {
            maximum = Math.max(maximum, (1.0 - Math.sqrt(squared) / 7.5) * level);
         }
      }
      int expected = packed & ~255 | Math.max(packed & 255, (int)(maximum * 16));
      int actual = index.combine(x, y, z, packed, clearWater);
      if (actual != expected) {
         throw new AssertionError(x + "," + y + "," + z + ": " + expected + " != " + actual);
      }
   }
}

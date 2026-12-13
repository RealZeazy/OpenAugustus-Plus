package net.minecraft.client.renderer.lighting;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongSet;

final class LightSectionIndex {
   private static final double RADIUS = 7.5;
   static final LightSectionIndex EMPTY = new LightSectionIndex(new Light[0]);
   private final Long2ObjectOpenHashMap<Entry> sections;
   final int size;

   LightSectionIndex(Light[] lights) {
      this.size = lights.length;
      this.sections = new Long2ObjectOpenHashMap<>(lights.length * 8);
      for (Light light : lights) {
         for (int corner = 0; corner < 8; corner++) {
            long key = light.section(corner);
            this.sections.put(key, new Entry(light, this.sections.get(key)));
         }
      }
   }

   int combine(int x, int y, int z, int packed, boolean clearWater) {
      if (this.size == 0 || (packed & 255) >= 240) {
         return packed;
      }

      int brightest = packed & 255;
      long section = key(x >> 4, y >> 4, z >> 4);
      for (Entry entry = this.sections.get(section); entry != null; entry = entry.next) {
         Light light = entry.light;
         boolean dim = light.underwater && !clearWater;
         int level = dim ? light.level - 2 : light.level;
         if (level * 16 <= brightest) {
            continue;
         }

         double dx = x - light.x;
         double dy = y - light.y;
         double dz = z - light.z;
         double distanceSq = dx * dx + dy * dy + dz * dz;
         if (dim) {
            distanceSq *= 2.0;
         }
         if (distanceSq < RADIUS * RADIUS) {
            int blockLight = (int)((1.0 - Math.sqrt(distanceSq) / RADIUS) * level * 16.0);
            brightest = Math.max(brightest, blockLight);
         }
      }
      return packed & ~255 | brightest;
   }

   // Signed section coordinates: 22 bits per horizontal axis, 20 for height.
   private static long key(int x, int y, int z) {
      return (long)x << 42 | (z & 0x3FFFFFL) << 20 | y & 0xFFFFFL;
   }

   static int sectionX(long key) {
      return (int)(key >> 42);
   }

   static int sectionY(long key) {
      return (int)(key << 44 >> 44);
   }

   static int sectionZ(long key) {
      return (int)(key << 22 >> 42);
   }

   private static final class Entry {
      final Light light;
      final Entry next;

      Entry(Light light, Entry next) {
         this.light = light;
         this.next = next;
      }
   }

   static final class Light {
      final double x;
      final double y;
      final double z;
      final int level;
      final boolean underwater;
      private final int minX;
      private final int minY;
      private final int minZ;

      Light(double x, double y, double z, int level, boolean underwater) {
         this.x = x;
         this.y = y;
         this.z = z;
         this.level = level;
         this.underwater = underwater;
         // A radius below eight blocks touches at most two sections per axis.
         this.minX = ((int)Math.floor(x) - 8) >> 4;
         this.minY = ((int)Math.floor(y) - 8) >> 4;
         this.minZ = ((int)Math.floor(z) - 8) >> 4;
      }

      private long section(int corner) {
         return key(this.minX + (corner & 1), this.minY + (corner >> 1 & 1), this.minZ + (corner >> 2));
      }

      void markSections(LongSet dirty) {
         for (int corner = 0; corner < 8; corner++) {
            dirty.add(this.section(corner));
         }
      }
   }
}

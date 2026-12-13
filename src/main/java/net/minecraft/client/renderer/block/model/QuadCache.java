package net.minecraft.client.renderer.block.model;

import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;

/** Bounded to one atlas. A race or collision can cause extra baking, never a partial quad. */
final class QuadCache {
   private final AtomicReferenceArray<Entry> table;
   private final int mask;

   QuadCache(int capacity) {
      int size = Integer.highestOneBit(Math.max(2, capacity));
      this.table = new AtomicReferenceArray<>(size);
      this.mask = size - 1;
   }

   private int slot(Object source, TextureAtlasSprite target, int variant) {
      int key = 31 * System.identityHashCode(source) + System.identityHashCode(target);
      key = (31 * key + variant) * 0x9e3779b9;
      return (key ^ (key >>> 16)) & this.mask;
   }

   BakedQuad find(Object source, TextureAtlasSprite target, int variant) {
      int bucket = slot(source, target, variant);
      Entry first = table.get(bucket);
      if (first == null) {
         return null;
      }
      if (first.matches(source, target, variant)) {
         return first.result;
      }
      Entry second = table.get(bucket ^ 1);
      return second != null && second.matches(source, target, variant) ? second.result : null;
   }

   BakedQuad store(Object source, TextureAtlasSprite target, int variant, BakedQuad result) {
      int bucket = slot(source, target, variant);
      Entry prior = table.get(bucket);
      if (prior != null) {
         if (prior.matches(source, target, variant)) {
            return prior.result;
         }
         bucket ^= 1;
      }
      table.set(bucket, new Entry(source, target, variant, result));
      return result;
   }

   private static final class Entry {
      final Object source;
      final TextureAtlasSprite target;
      final int variant;
      final BakedQuad result;

      Entry(Object source, TextureAtlasSprite target, int variant, BakedQuad result) {
         this.source = source;
         this.target = target;
         this.variant = variant;
         this.result = result;
      }

      boolean matches(Object source, TextureAtlasSprite target, int variant) {
         return this.source == source && this.target == target && this.variant == variant;
      }
   }
}

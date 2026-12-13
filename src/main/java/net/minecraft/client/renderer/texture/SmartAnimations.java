package net.minecraft.client.renderer.texture;

import java.util.BitSet;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.settings.VideoSettings;

public class SmartAnimations {
   private static boolean active;
   private static BitSet spritesRendered = new BitSet();
   // GL names need not be dense; do not grow a BitSet to a driver-assigned name.
   private static int[] texturesRendered = new int[256];
   private static int textureCount;

   private static int slot(int texture) {
      int mask = texturesRendered.length - 1;
      int slot = (texture * 0x9e3779b9 >>> 8) & mask;
      while (texturesRendered[slot] != 0 && texturesRendered[slot] != texture) {
         slot = (slot + 1) & mask;
      }
      return slot;
   }

   public static void spriteRendered(int n) {
      if (n >= 0) {
         spritesRendered.set(n);
      }
   }

   public static boolean isActive() {
      return active && !ShaderPipeline.isShadowPass;
   }

   public static void update() {
      boolean enabled = VideoSettings.current().ofSmartAnimations;
      if (enabled != active) {
         resetSpritesRendered();
         resetTexturesRendered();
         active = enabled;
      }
   }

   public static void resetSpritesRendered() {
      spritesRendered.clear();
   }

   public static void resetTexturesRendered() {
      if (textureCount > 0) {
         java.util.Arrays.fill(texturesRendered, 0);
         textureCount = 0;
      }
   }

   public static boolean isTextureRendered(int n) {
      return n > 0 && texturesRendered[slot(n)] == n;
   }

   public static void textureRendered(int n) {
      if (n <= 0) {
         return;
      }
      int slot = slot(n);
      if (texturesRendered[slot] == 0) {
         texturesRendered[slot] = n;
         if (++textureCount * 2 >= texturesRendered.length) {
            int[] previous = texturesRendered;
            texturesRendered = new int[previous.length * 2];
            for (int name : previous) {
               if (name != 0) {
                  texturesRendered[slot(name)] = name;
               }
            }
         }
      }
   }

   public static boolean isSpriteRendered(int n) {
      return n >= 0 && spritesRendered.get(n);
   }

   public static void spritesRendered(BitSet bitSet) {
      if (bitSet != null) {
         spritesRendered.or(bitSet);
      }
   }
}

package net.minecraft.client.renderer.color;

import net.minecraft.world.World;

public class LightMapPack {
   private LightMap lightMap;
   private LightMap lightMapRain;
   private LightMap lightMapThunder;
   private final int[][] buffers = {null, new int[256], new int[256]};
   private final float[] weights = new float[3];

   public LightMapPack(LightMap lightMap2, LightMap lightMap3, LightMap lightMap4) {
      if (lightMap3 != null || lightMap4 != null) {
         if (lightMap3 == null) {
            lightMap3 = lightMap2;
         }

         if (lightMap4 == null) {
            lightMap4 = lightMap3;
         }
      }

      this.lightMap = lightMap2;
      this.lightMapRain = lightMap3;
      this.lightMapThunder = lightMap4;
   }

   private boolean blend(int[] ints, float f, int[] ints2, float f2, int[] ints3, float f3) {
      if (ints2.length == ints.length && ints3.length == ints.length) {
         for (int i = 0; i < ints.length; i++) {
            int n = ints[i];
            int n2 = n >> 16 & 0xFF;
            int n3 = n >> 8 & 0xFF;
            int n4 = n & 0xFF;
            int n5 = ints2[i];
            int n6 = n5 >> 16 & 0xFF;
            int n7 = n5 >> 8 & 0xFF;
            int n8 = n5 & 0xFF;
            int n9 = ints3[i];
            int n10 = n9 >> 16 & 0xFF;
            int n11 = n9 >> 8 & 0xFF;
            int n12 = n9 & 0xFF;
            ints[i] = 0xFF000000 | ((int)((float)n2 * f + (float)n6 * f2 + (float)n10 * f3)) << 16 | ((int)((float)n3 * f + (float)n7 * f2 + (float)n11 * f3)) << 8 | ((int)((float)n4 * f + (float)n8 * f2 + (float)n12 * f3));
         }

         return true;
      } else {
         return false;
      }
   }

   public boolean updateLightmap(World world, float f, int[] ints, boolean flag, float f2) {
      if (this.lightMapRain == null && this.lightMapThunder == null) {
         return this.lightMap.updateLightmap(world, f, ints, flag);
      } else {
         int dimensionId = world.provider.getDimensionId();
         if (dimensionId != 1 && dimensionId != -1) {
            float rainStrength = world.getRainStrength(f2);
            float thunderStrength = world.getThunderStrength(f2);
            float f3 = 1.0E-4F;
            boolean flag2 = rainStrength > f3;
            boolean flag3 = thunderStrength > f3;
            if (!flag2 && !flag3) {
               return this.lightMap.updateLightmap(world, f, ints, flag);
            } else {
               if (rainStrength > 0.0F) {
                  thunderStrength /= rainStrength;
               }

               float f4 = 1.0F - rainStrength;
               float f5 = rainStrength - thunderStrength;
               if (this.buffers[1].length != ints.length) {
                  this.buffers[1] = new int[ints.length];
                  this.buffers[2] = new int[ints.length];
               }
               this.buffers[0] = ints;
               try {
                  int used = 0;
                  if (f4 > f3 && this.lightMap.updateLightmap(world, f, ints, flag)) {
                     this.weights[used++] = f4;
                  }
                  if (f5 > f3 && this.lightMapRain.updateLightmap(world, f, this.buffers[used], flag)) {
                     this.weights[used++] = f5;
                  }
                  if (thunderStrength > f3 && this.lightMapThunder.updateLightmap(world, f, this.buffers[used], flag)) {
                     this.weights[used++] = thunderStrength;
                  }
                  if (used == 3) {
                     return this.blend(ints, this.weights[0], this.buffers[1], this.weights[1], this.buffers[2], this.weights[2]);
                  }
                  return used == 2 ? this.blend(ints, this.weights[0], this.buffers[1], this.weights[1]) : used == 1;
               } finally {
                  this.buffers[0] = null;
               }
            }
         } else {
            return this.lightMap.updateLightmap(world, f, ints, flag);
         }
      }
   }

   private boolean blend(int[] ints, float f, int[] ints2, float f2) {
      if (ints2.length != ints.length) {
         return false;
      } else {
         for (int i = 0; i < ints.length; i++) {
            int n = ints[i];
            int n2 = n >> 16 & 0xFF;
            int n3 = n >> 8 & 0xFF;
            int n4 = n & 0xFF;
            int n5 = ints2[i];
            int n6 = n5 >> 16 & 0xFF;
            int n7 = n5 >> 8 & 0xFF;
            int n8 = n5 & 0xFF;
            ints[i] = 0xFF000000 | ((int)((float)n2 * f + (float)n6 * f2)) << 16 | ((int)((float)n3 * f + (float)n7 * f2)) << 8 | ((int)((float)n4 * f + (float)n8 * f2));
         }

         return true;
      }
   }
}

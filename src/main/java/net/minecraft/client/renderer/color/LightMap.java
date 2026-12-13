package net.minecraft.client.renderer.color;

import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.world.World;

public class LightMap {
   private CustomColormap lightMapRgb = null;
   private float[][] sunRgbs = new float[16][3];
   private float[][] torchRgbs = new float[16][3];

   private static void warn(String str) {
      RenderLog.warn("CustomColors: " + str);
   }

   public LightMap(CustomColormap customColormap) {
      this.lightMapRgb = customColormap;
   }

   public boolean updateLightmap(World world, float f, int[] ints, boolean flag) {
      if (this.lightMapRgb == null) {
         return false;
      } else {
         int height = this.lightMapRgb.getHeight();
         if (height < (flag ? 64 : 32) || ints.length < 256) {
            return false;
         } else {
            int width = this.lightMapRgb.getWidth();
            if (width < 16) {
               warn("Invalid lightmap width: " + width);
               this.lightMapRgb = null;
               return false;
            } else {
               int n = 0;
               if (flag) {
                  n = width * 16 * 2;
               }

               float f2 = 1.1666666F * (world.getSunBrightness(1.0F) - 0.2F);
               if (world.getLastLightningBolt() > 0) {
                  f2 = 1.0F;
               }

               f2 = PackValues.limitTo1(f2);
               float f3 = f2 * (float)(width - 1);
               float f4 = PackValues.limitTo1(f + 0.5F) * (float)(width - 1);
               float f5 = PackValues.limitTo1(VideoSettings.current().gammaSetting);
               float[][] colorsRgb = this.lightMapRgb.getColorsRgb();
               this.getLightMapColumn(colorsRgb, f3, n, width, this.sunRgbs);
               this.getLightMapColumn(colorsRgb, f4, n + 16 * width, width, this.torchRgbs);
               for (int sky = 0; sky < 16; sky++) {
                  for (int block = 0; block < 16; block++) {
                     ints[sky * 16 + block] = pixel(this.sunRgbs[sky], this.torchRgbs[block], f5);
                  }
               }
               return true;
            }
         }
      }
   }

   static int pixel(float[] sky, float[] torch, float gamma) {
      int color = 0xff;
      for (int channel = 0; channel < 3; channel++) {
         float value = PackValues.limitTo1(sky[channel] + torch[channel]);
         if (gamma > 1.0E-4F) {
            float inverse = 1.0F - value;
            float corrected = 1.0F - inverse * inverse * inverse * inverse;
            value = gamma * corrected + (1.0F - gamma) * value;
         }
         color = color << 8 | (int)(value * 255.0F);
      }
      return color;
   }

   private static void dbg(String str) {
      RenderLog.debug("CustomColors: " + str);
   }

   private void getLightMapColumn(float[][] floatsArr, float f, int n, int n2, float[][] floatsArr2) {
      int n3 = (int)Math.floor((double)f);
      int n4 = (int)Math.ceil((double)f);
      if (n3 == n4) {
         for (int i = 0; i < 16; i++) {
            float[] floats = floatsArr[n + i * n2 + n3];
            float[] floats2 = floatsArr2[i];

            for (int j = 0; j < 3; j++) {
               floats2[j] = floats[j];
            }
         }
      } else {
         float f2 = 1.0F - (f - (float)n3);
         float f3 = 1.0F - ((float)n4 - f);

         for (int k = 0; k < 16; k++) {
            float[] floats3 = floatsArr[n + k * n2 + n3];
            float[] floats4 = floatsArr[n + k * n2 + n4];
            float[] floats5 = floatsArr2[k];

            for (int m = 0; m < 3; m++) {
               floats5[m] = floats3[m] * f2 + floats4[m] * f3;
            }
         }
      }
   }

   public CustomColormap getLightMapRgb() {
      return this.lightMapRgb;
   }
}

package net.minecraft.client.renderer.block.model;

import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.MathHelper;

public class NaturalProperties {
   public int rotation = 1;
   public boolean flip = false;
   private final QuadCache quads = new QuadCache(256);

   public NaturalProperties(String str) {
      if (str.equals("4")) {
         this.rotation = 4;
      } else if (str.equals("2")) {
         this.rotation = 2;
      } else if (str.equals("F")) {
         this.flip = true;
      } else if (str.equals("4F")) {
         this.rotation = 4;
         this.flip = true;
      } else if (str.equals("2F")) {
         this.rotation = 2;
         this.flip = true;
      } else {
         RenderLog.warn("NaturalTextures: Unknown type: " + str);
      }
   }

   private boolean isFullSprite(BakedQuad bakedQuad) {
      TextureAtlasSprite sprite = bakedQuad.getSprite();
      float minU = sprite.getMinU();
      float maxU = sprite.getMaxU();
      float f2 = (maxU - minU) / 256.0F;
      float minV = sprite.getMinV();
      float maxV = sprite.getMaxV();
      float f4 = (maxV - minV) / 256.0F;
      int[] vertexData = bakedQuad.getVertexData();
      int n = vertexData.length / 4;

      for (int i = 0; i < 4; i++) {
         int n2 = i * n;
         float f5 = Float.intBitsToFloat(vertexData[n2 + 4]);
         float f6 = Float.intBitsToFloat(vertexData[n2 + 4 + 1]);
         if (!this.equalsDelta(f5, minU, f2) && !this.equalsDelta(f5, maxU, f2)) {
            return false;
         }

         if (!this.equalsDelta(f6, minV, f4) && !this.equalsDelta(f6, maxV, f4)) {
            return false;
         }
      }

      return true;
   }

   public BakedQuad getQuad(BakedQuad source, int turns, boolean mirrored) {
      int variant = mirrored ? turns | 4 : turns;
      if (variant <= 0 || variant >= 8) {
         return source;
      }
      TextureAtlasSprite sprite = source.getSprite();
      BakedQuad cached = this.quads.find(source, sprite, variant);
      return cached != null ? cached : this.quads.store(source, sprite, variant, this.makeQuad(source, turns, mirrored));
   }

   private int[] fixVertexData(int[] ints, int n, boolean flag) {
      int[] ints2 = (int[])ints.clone();
      int n2 = 4 - n;
      if (flag) {
         n2 += 3;
      }

      n2 %= 4;
      int n3 = ints2.length / 4;

      for (int i = 0; i < 4; i++) {
         int n4 = i * n3;
         int n5 = n2 * n3;
         ints2[n5 + 4] = ints[n4 + 4];
         ints2[n5 + 4 + 1] = ints[n4 + 4 + 1];
         if (flag) {
            if (--n2 < 0) {
               n2 = 3;
            }
         } else if (++n2 > 3) {
            n2 = 0;
         }
      }

      return ints2;
   }

   private boolean equalsDelta(float f, float f2, float f3) {
      return MathHelper.abs(f - f2) < f3;
   }

   private BakedQuad makeQuad(BakedQuad bakedQuad, int n, boolean flag) {
      int[] vertexData = bakedQuad.getVertexData();
      int tintIndex = bakedQuad.getTintIndex();
      EnumFacing face = bakedQuad.getFace();
      TextureAtlasSprite sprite = bakedQuad.getSprite();
      if (!this.isFullSprite(bakedQuad)) {
         if (!flag) {
            return bakedQuad;
         }
         n = 0;
      }

      vertexData = this.fixVertexData(vertexData, n, flag);
      return new BakedQuad(vertexData, tintIndex, face, sprite);
   }

   public boolean isValid() {
      return this.rotation != 2 && this.rotation != 4 ? this.flip : true;
   }
}

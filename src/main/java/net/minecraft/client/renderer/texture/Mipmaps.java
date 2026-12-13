package net.minecraft.client.renderer.texture;

final class Mipmaps {
   private Mipmaps() {
   }

   static int[][] generate(int levels, int width, int[][] source) {
      if (source.length == 0 || source[0] == null || width < 1 || source[0].length == 0 || source[0].length % width != 0) {
         throw new IllegalArgumentException("Invalid base mipmap");
      }
      int height = source[0].length / width;
      int[][] result = new int[levels + 1][];
      result[0] = source[0];
      for (int level = 1; level <= levels; level++) {
         int cols = Math.max(1, width >> 1);
         int rows = Math.max(1, height >> 1);
         int[] provided = level < source.length ? source[level] : null;
         if (provided != null) {
            if (provided.length != cols * rows) {
               throw new IllegalArgumentException("Invalid mipmap size at level " + level);
            }
            result[level] = provided;
         } else {
            int[] parent = result[level - 1];
            int[] next = new int[cols * rows];
            int dx = width > 1 ? 1 : 0;
            int dy = height > 1 ? width : 0;
            int dst = 0;
            for (int y = 0; y < rows; y++) {
               int src = y * 2 * width;
               for (int x = 0; x < cols; x++, src += 2) {
                  int top = blend(parent[src], parent[src + dx]);
                  int bottom = blend(parent[src + dy], parent[src + dy + dx]);
                  next[dst++] = blend(top, bottom);
               }
            }
            result[level] = next;
         }
         width = cols;
         height = rows;
      }
      return result;
   }

   // Retain the two-stage alpha attenuation at cutout edges, including transparent RGB.
   private static int blend(int a, int b) {
      int wa = a >>> 24;
      int wb = b >>> 24;
      if (wa == wb) {
         return (a & b) + (((a ^ b) & 0xfefefefe) >>> 1);
      }
      if (wa == 0 || wb == 0) {
         return ((wa + wb) >> 2) << 24 | (wa == 0 ? b : a) & 0xffffff;
      }
      int sum = wa + wb;
      int r = ((a >> 16 & 255) * wa + (b >> 16 & 255) * wb) / sum;
      int g = ((a >> 8 & 255) * wa + (b >> 8 & 255) * wb) / sum;
      int blue = ((a & 255) * wa + (b & 255) * wb) / sum;
      return (sum >> 1) << 24 | r << 16 | g << 8 | blue;
   }
}

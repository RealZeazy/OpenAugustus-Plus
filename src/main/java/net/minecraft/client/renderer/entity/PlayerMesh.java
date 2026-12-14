package net.minecraft.client.renderer.entity;

import java.nio.FloatBuffer;
import java.util.BitSet;
import java.util.List;
import net.augustus.utils.render.ItemModelListCache;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.Vec3i;
import org.lwjgl.opengl.GL15;

final class PlayerMesh {
   static final int STRIDE = 12;
   final IBakedModel model;
   final long tintKey;
   final BitSet sprites;
   final FloatBuffer vertices;
   int buffer;

   private PlayerMesh(int size, IBakedModel model, long tintKey, BitSet sprites) {
      this.vertices = GLAllocation.createDirectFloatBuffer(size * STRIDE);
      this.model = model;
      this.tintKey = tintKey;
      this.sprites = sprites;
   }

   static PlayerMesh cube() {
      PlayerMesh cube = new PlayerMesh(24, null, 0, null);
      // Corners in ModelBox winding, then coefficients of width/depth and height/depth in UV space.
      int[][] corners = {{5,1,2,6}, {0,4,7,3}, {5,4,0,1}, {2,3,7,6}, {1,0,3,2}, {4,5,6,7}};
      int[][] uv = {{1,1,1,2,0,1,1,1}, {0,0,0,1,0,1,1,1}, {0,1,1,1,0,0,0,1},
                    {1,1,2,1,0,1,0,0}, {0,1,1,1,0,1,1,1}, {1,2,2,2,0,1,1,1}};
      for (int f = 0; f < 6; f++) {
         for (int v = 0; v < 4; v++) {
            int c = corners[f][v];
            int x = (c ^ (c >> 1)) & 1;
            int u = v == 0 || v == 3 ? 2 : 0;
            int t = v < 2 ? 4 : 6;
            cube.vertices.put(x).put((c >> 1) & 1).put(c >> 2);
            cube.vertices.put(f == 0 ? 1 : f == 1 ? -1 : 0).put(f == 2 ? -1 : f == 3 ? 1 : 0).put(f == 4 ? -1 : f == 5 ? 1 : 0);
            cube.vertices.put(uv[f][u]).put(uv[f][u + 1]).put(uv[f][t]).put(uv[f][t + 1]).put(0).put(0);
         }
      }
      cube.vertices.flip();
      return cube;
   }

   static PlayerMesh bake(IBakedModel model, ItemStack stack, ItemModelListCache.Entry entry, long key) {
      int quads = model.getGeneralQuads().size();
      for (EnumFacing face : EnumFacing.VALUES) {
         quads += model.getFaceQuads(face).size();
      }
      if (quads == 0 || quads > 1024) {
         return null;
      }
      PlayerMesh mesh = new PlayerMesh(quads * 4, model, key, entry.animatedSprites);
      for (EnumFacing face : EnumFacing.VALUES) {
         if (!mesh.append(model.getFaceQuads(face), stack)) {
            return null;
         }
      }
      if (!mesh.append(model.getGeneralQuads(), stack)) {
         return null;
      }
      mesh.vertices.flip();
      return mesh;
   }

   private boolean append(List<BakedQuad> quads, ItemStack stack) {
      for (BakedQuad quad : quads) {
         int[] data = quad.getVertexData();
         if (data.length != 28 || quad.getFace() == null) {
            return false;
         }
         Vec3i n = quad.getFace().getDirectionVec();
         int color = quad.hasTintIndex() ? RenderItem.tintColor(stack, quad.getTintIndex()) : -1;
         for (int i = 0; i < data.length; i += 7) {
            this.vertices.put(Float.intBitsToFloat(data[i])).put(Float.intBitsToFloat(data[i + 1])).put(Float.intBitsToFloat(data[i + 2]));
            this.vertices.put(n.getX()).put(n.getY()).put(n.getZ());
            this.vertices.put((color >> 16 & 255) / 255.0F).put((color >> 8 & 255) / 255.0F).put((color & 255) / 255.0F).put(1);
            this.vertices.put(Float.intBitsToFloat(data[i + 4])).put(Float.intBitsToFloat(data[i + 5]));
         }
      }
      return true;
   }

   void bind() {
      if (this.buffer == 0) {
         this.buffer = GL15.glGenBuffers();
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
         GL15.glBufferData(GL15.GL_ARRAY_BUFFER, this.vertices, GL15.GL_STATIC_DRAW);
      } else {
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
      }
   }

   void release(boolean current) {
      if (current && this.buffer != 0) {
         GL15.glDeleteBuffers(this.buffer);
      }
      this.buffer = 0;
   }
}

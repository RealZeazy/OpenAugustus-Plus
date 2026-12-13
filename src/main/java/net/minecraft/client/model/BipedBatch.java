package net.minecraft.client.model;

import java.nio.FloatBuffer;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.model.CustomEntityModels;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;

final class BipedBatch {
   static final float SCALE = 1.0F / 16.0F;
   static final int STRIDE = 8;
   private static final int BOX = 6 * 4 * STRIDE;
   private static final int MAX_BOXES = 12;
   private static final FloatBuffer CLIENT_VERTICES = GLAllocation.createDirectFloatBuffer(MAX_BOXES * BOX);
   private final float[] vertices = new float[MAX_BOXES * BOX];
   private final FloatBuffer stream = FloatBuffer.wrap(this.vertices);
   private final Pose[] poses = new Pose[MAX_BOXES];

   BipedBatch() {
      for (int i = 0; i < this.poses.length; ++i) {
         this.poses[i] = new Pose();
      }
   }

   static boolean supports(ModelBiped model, float scale) {
      return scale == SCALE && !model.isChild && (model.getClass() == ModelPlayer.class || model.getClass() == ModelBiped.class)
         && !ShaderPipeline.shaderPackLoaded && !ShaderPipeline.isShadowPass && !CustomEntityModels.isActive();
   }

   // Fixed-function GL_BYTE normals in the display lists use (2 * byte + 1) / 255.
   private static float unpackNormal(double value) {
      return (2 * (byte)((float)value * 127.0F) + 1) / 255.0F;
   }

   static float[] bake(TexturedQuad[] faces) {
      float[] data = new float[6 * (3 + 4 * 5)];
      int n = 0;
      for (TexturedQuad face : faces) {
         if (face == null) {
            return null;
         }

         Vec3 normal = face.normal();
         data[n++] = unpackNormal(normal.xCoord);
         data[n++] = unpackNormal(normal.yCoord);
         data[n++] = unpackNormal(normal.zCoord);
         for (PositionTextureVertex v : face.vertexPositions) {
            data[n++] = v.texturePositionX;
            data[n++] = v.texturePositionY;
            data[n++] = (float)v.vector3D.xCoord * SCALE;
            data[n++] = (float)v.vector3D.yCoord * SCALE;
            data[n++] = (float)v.vector3D.zCoord * SCALE;
         }
      }
      return data;
   }

   // No GL work until the entire pass is known to be compatible.
   FloatBuffer prepare(ModelBiped model, boolean wear, boolean sneaking) {
      float y = sneaking ? 0.2F : 0.0F;
      int n = this.append(0, model.bipedHead, y);
      n = this.append(n, model.bipedBody, y);
      n = this.append(n, model.bipedRightArm, y);
      n = this.append(n, model.bipedLeftArm, y);
      n = this.append(n, model.bipedRightLeg, y);
      n = this.append(n, model.bipedLeftLeg, y);
      if (wear) {
         n = this.append(n, model.bipedHeadwear, y);
         if (model instanceof ModelPlayer) {
            ModelPlayer player = (ModelPlayer)model;
            n = this.append(n, player.bipedLeftLegwear, y);
            n = this.append(n, player.bipedRightLegwear, y);
            n = this.append(n, player.bipedLeftArmwear, y);
            n = this.append(n, player.bipedRightArmwear, y);
            n = this.append(n, player.bipedBodyWear, y);
         }
      }
      if (n <= BOX) {
         return null;
      }
      this.stream.clear();
      this.stream.limit(n);
      return this.stream;
   }

   private static double angle(float radians) {
      // Preserve the float degree rounding of ModelRenderer's glRotatef calls.
      return Math.toRadians(radians * (180.0F / (float)Math.PI));
   }

   private int append(int n, ModelRenderer part, float yOffset) {
      if (n < 0 || part.getClass() != ModelRenderer.class) {
         return -1;
      }
      if (part.isHidden || !part.showModel) {
         return n;
      }
      float[] mesh = part.batchGeometry();
      if (mesh == null) {
         return -1;
      }

      float tx = part.rotationPointX * SCALE;
      float ty = part.rotationPointY * SCALE + yOffset;
      float tz = part.rotationPointZ * SCALE;
      // Index by output slot, not limb: hidden parts and armor change the packing.
      Pose pose = this.poses[n / BOX];
      if (pose.matches(mesh, part, tx, ty, tz)) {
         return n + BOX;
      }

      double rx = angle(part.rotateAngleX), ry = angle(part.rotateAngleY), rz = angle(part.rotateAngleZ);
      float sx = (float)Math.sin(rx), cx = (float)Math.cos(rx);
      float sy = (float)Math.sin(ry), cy = (float)Math.cos(ry);
      float sz = (float)Math.sin(rz), cz = (float)Math.cos(rz);
      // ModelRenderer applies translation, then Z, Y, X. Only rigid parts reach here.
      float xx = cz * cy, xy = cz * sy * sx - sz * cx, xz = cz * sy * cx + sz * sx;
      float yx = sz * cy, yy = sz * sy * sx + cz * cx, yz = sz * sy * cx - cz * sx;
      float zx = -sy, zy = cy * sx, zz = cy * cx;
      float[] dst = this.vertices;
      for (int i = 0; i < mesh.length;) {
         float a = mesh[i++], b = mesh[i++], c = mesh[i++];
         float nx = xx * a + xy * b + xz * c;
         float ny = yx * a + yy * b + yz * c;
         float nz = zx * a + zy * b + zz * c;
         for (int v = 0; v < 4; ++v) {
            dst[n++] = mesh[i++];
            dst[n++] = mesh[i++];
            dst[n++] = nx;
            dst[n++] = ny;
            dst[n++] = nz;
            float x = mesh[i++], y = mesh[i++], z = mesh[i++];
            dst[n++] = xx * x + xy * y + xz * z + tx;
            dst[n++] = yx * x + yy * y + yz * z + ty;
            dst[n++] = zx * x + zy * y + zz * z + tz;
         }
      }
      pose.set(mesh, part, tx, ty, tz);
      return n;
   }

   private static final class Pose {
      private float[] mesh;
      private float x, y, z, rx, ry, rz;

      private static boolean same(float a, float b) {
         return Float.floatToRawIntBits(a) == Float.floatToRawIntBits(b);
      }

      boolean matches(float[] mesh, ModelRenderer part, float x, float y, float z) {
         return this.mesh == mesh && same(this.x, x) && same(this.y, y) && same(this.z, z)
            && same(this.rx, part.rotateAngleX) && same(this.ry, part.rotateAngleY) && same(this.rz, part.rotateAngleZ);
      }

      void set(float[] mesh, ModelRenderer part, float x, float y, float z) {
         this.mesh = mesh;
         this.x = x;
         this.y = y;
         this.z = z;
         this.rx = part.rotateAngleX;
         this.ry = part.rotateAngleY;
         this.rz = part.rotateAngleZ;
      }
   }

   // Flush before the caller can change this instance's tint, lightmap, texture or depth state.
   static void draw(FloatBuffer vertices) {
      Display.requireCurrent();
      if (BipedStream.submit(vertices)) {
         return;
      }

      // Client pointers are invalid on a named VAO even after unbinding the VBO.
      GLCapabilities gl = GL.getCapabilities();
      int previous = gl.OpenGL30 || gl.GL_ARB_vertex_array_object ? GL11.glGetInteger(GL30.GL_VERTEX_ARRAY_BINDING) : 0;
      if (previous != 0) {
         GL30.glBindVertexArray(0);
      }
      try {
         drawClient(vertices);
      } finally {
         if (previous != 0) {
            GL30.glBindVertexArray(previous);
         }
      }
   }

   private static void drawClient(FloatBuffer vertices) {
      // Only the synchronous client-array fallback needs native scratch space.
      CLIENT_VERTICES.clear();
      CLIENT_VERTICES.put(vertices);
      CLIENT_VERTICES.flip();
      GL11.glPushClientAttrib(GL11.GL_CLIENT_VERTEX_ARRAY_BIT);
      try {
         if (OpenGlHelper.vboSupported) {
            OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
         }
         OpenGlHelper.setClientActiveTexture(OpenGlHelper.lightmapTexUnit);
         GL11.glDisableClientState(GL11.GL_TEXTURE_COORD_ARRAY);
         OpenGlHelper.setClientActiveTexture(OpenGlHelper.defaultTexUnit);
         GL11.glInterleavedArrays(GL11.GL_T2F_N3F_V3F, 0, CLIENT_VERTICES);
         GlStateManager.glDrawArrays(GL11.GL_QUADS, 0, CLIENT_VERTICES.remaining() / STRIDE);
      } finally {
         GL11.glPopClientAttrib();
      }
   }
}

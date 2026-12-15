package net.minecraft.client.renderer.entity;

import java.io.IOException;
import java.nio.FloatBuffer;
import java.nio.IntBuffer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.lwjgl.opengl.ARBBaseInstance;
import org.lwjgl.opengl.ARBDrawInstanced;
import org.lwjgl.opengl.ARBInstancedArrays;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL13;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;
import org.lwjgl.opengl.GL33;
import org.lwjgl.opengl.GLCapabilities;

final class PlayerBatch {
   static final int SKIN = 0, ITEM = 13;
   private static final int STRIDE = 36;
   private final PlayerSkins skins = new PlayerSkins();
   private final List<Group> groups = new ArrayList<>();
   private final PlayerMesh cube = PlayerMesh.cube();
   private FloatBuffer upload = GLAllocation.createDirectFloatBuffer(STRIDE * 256);
   private final IntBuffer state = GLAllocation.createDirectIntBuffer(16);
   private GLCapabilities context;
   private PlayerProgram program;
   private boolean disabled;
   private boolean layoutReady;
   private int array, buffer, used;

   private int binding(int key) {
      GL11.glGetIntegerv(key, this.state);
      return this.state.get(0);
   }

   boolean begin() {
      Display.requireCurrent();
      GLCapabilities gl = GL.getCapabilities();
      if (this.context != gl) {
         this.release();
         this.context = gl;
      }
      if (this.disabled || !gl.OpenGL30 || !(gl.OpenGL33 || gl.GL_ARB_instanced_arrays && (gl.OpenGL31 || gl.GL_ARB_draw_instanced))
         || this.binding(GL20.GL_CURRENT_PROGRAM) != 0) {
         return false;
      }
      if (this.program == null) {
         try {
            this.program = new PlayerProgram();
            this.array = GL30.glGenVertexArrays();
            this.buffer = GL15.glGenBuffers();
            if (this.array == 0 || this.buffer == 0) {
               throw new IOException("No player instance buffers");
            }
         } catch (IOException | RuntimeException failure) {
            LogManager.getLogger().warn("Using the ordinary player stream", failure);
            this.release();
            this.context = gl;
            this.disabled = true;
            return false;
         }
      }
      return true;
   }

   Group group(int pass, ResourceLocation texture, PlayerMesh mesh, boolean glint) {
      if (mesh == null) mesh = this.cube;
      for (int i = 0; i < this.used; i++) {
         Group group = this.groups.get(i);
         if (group.pass == pass && group.mesh == mesh && group.texture.equals(texture)) {
            return group;
         }
      }
      if (this.used == this.groups.size()) this.groups.add(new Group());
      Group group = this.groups.get(this.used++);
      group.pass = pass;
      group.mesh = mesh;
      group.texture = texture;
      group.glint = glint;
      return group;
   }

   static final class Group {
      private float[] data = new float[STRIDE * 16];
      private int floats, pass, first;
      private boolean glint;
      private ResourceLocation texture;
      private PlayerMesh mesh;

      void add(PlayerTransform pose, float[] shape, int light, int color, float[] overlay, float first, float second) {
         int n = this.floats;
         if (n == this.data.length) this.data = Arrays.copyOf(this.data, n * 2);
         float[] v = this.data;
         System.arraycopy(pose.rows, 0, v, n, 12);
         v[n + 12] = light & 65535;
         v[n + 13] = light >>> 16;
         v[n + 14] = first;
         v[n + 15] = second;
         v[n + 16] = (color >> 16 & 255) / 255.0F;
         v[n + 17] = (color >> 8 & 255) / 255.0F;
         v[n + 18] = (color & 255) / 255.0F;
         v[n + 19] = (color >>> 24) / 255.0F;
         System.arraycopy(overlay, 0, v, n + 20, 4);
         if (shape != null) System.arraycopy(shape, 0, v, n + 24, 12);
         this.floats = n + STRIDE;
      }
   }

   int flush(TextureManager textures) {
      if (this.used == 0) return 0;
      int vao = this.binding(GL30.GL_VERTEX_ARRAY_BINDING);
      int vbo = this.binding(GL15.GL_ARRAY_BUFFER_BINDING);
      int unit = GlStateManager.getActiveTextureUnit();
      int texture = GlStateManager.getBoundTexture(0);
      int draws = 0;
      GL11.glPushAttrib(GL11.GL_COLOR_BUFFER_BIT | GL11.GL_DEPTH_BUFFER_BIT | GL11.GL_ENABLE_BIT | GL11.GL_CURRENT_BIT);
      try {
         GlStateManager.setActiveTexture(OpenGlHelper.defaultTexUnit);
         GL11.glDisable(GL11.GL_CULL_FACE);
         GL11.glDisable(GL11.GL_ALPHA_TEST);
         GL30.glBindVertexArray(this.array);
         if (!this.layoutReady) {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
            for (int i = 0; i < 13; ++i) {
               GL20.glEnableVertexAttribArray(i);
               if (i >= 4) {
                  GL20.glVertexAttribPointer(i, 4, GL11.GL_FLOAT, false, STRIDE * 4, (i - 4) * 16L);
                  if (this.context.OpenGL33) GL33.glVertexAttribDivisor(i, 1);
                  else ARBInstancedArrays.glVertexAttribDivisorARB(i, 1);
               }
            }
            this.layoutReady = true;
         }
         this.program.bind();
         int floats = 0;
         for (int i = 0; i < this.used; i++) floats += this.groups.get(i).floats;
         if (this.upload.capacity() < floats) this.upload = GLAllocation.createDirectFloatBuffer(floats * 2);
         this.upload.clear();
         for (int i = 0; i < this.used; ++i) {
            Group group = this.groups.get(i);
            if (group.pass != SKIN) continue;
            int layer = this.skins.layer(textures, group.texture);
            if (layer >= 0) {
               for (int j = 14; j < group.floats; j += STRIDE) group.data[j] = layer;
               this.upload.put(group.data, 0, group.floats);
               group.floats = 0;
            }
         }
         int skins = this.upload.position() / STRIDE;
         for (int i = 0; i < this.used; ++i) {
            Group group = this.groups.get(i);
            group.first = this.upload.position() / STRIDE;
            this.upload.put(group.data, 0, group.floats);
         }
         this.upload.flip();
         if (this.baseInstance()) {
            GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
            GL15.glBufferData(GL15.GL_ARRAY_BUFFER, this.upload, GL15.GL_STREAM_DRAW);
         }
         if (skins > 0) {
            GL13.glActiveTexture(GL13.GL_TEXTURE2);
            int old = this.binding(GL30.GL_TEXTURE_BINDING_2D_ARRAY);
            try {
               GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, this.skins.texture());
               GL13.glActiveTexture(GL13.GL_TEXTURE0);
               draws += this.draw(this.cube, true, false, 0, skins);
            } finally {
               GL13.glActiveTexture(GL13.GL_TEXTURE2);
               GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, old);
               GL13.glActiveTexture(GL13.GL_TEXTURE0);
            }
         }
         for (int pass = SKIN; pass <= ITEM + 1; pass++) {
            for (int i = 0; i < this.used; ++i) {
               Group group = this.groups.get(i);
               if (group.pass != pass || group.floats == 0) continue;
               textures.bindTexture(group.texture);
               ITextureObject atlas = pass == ITEM ? textures.getTexture(TextureMap.locationBlocksTexture) : null;
               if (atlas != null) atlas.setBlurMipmap(false, false);
               try {
                  draws += this.draw(group.mesh, false, group.glint, group.first, group.floats / STRIDE);
               } finally {
                  if (atlas != null) atlas.restoreLastBlurMipmap();
               }
            }
         }
         return draws;
      } finally {
         GL20.glUseProgram(0);
         GL30.glBindVertexArray(vao);
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
         GlStateManager.bindTexture(texture);
         GlStateManager.setActiveTexture(unit);
         GL11.glPopAttrib();
         this.discard();
      }
   }

   private boolean baseInstance() {
      return this.context.OpenGL42 || this.context.GL_ARB_base_instance;
   }

   private int draw(PlayerMesh mesh, boolean layers, boolean glint, int first, int instances) {
      boolean item = mesh != this.cube;
      mesh.bind();
      GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, PlayerMesh.STRIDE * 4, 0L);
      GL20.glVertexAttribPointer(1, 3, GL11.GL_FLOAT, false, PlayerMesh.STRIDE * 4, 12L);
      GL20.glVertexAttribPointer(2, 4, GL11.GL_FLOAT, false, PlayerMesh.STRIDE * 4, 24L);
      GL20.glVertexAttribPointer(3, 2, GL11.GL_FLOAT, false, PlayerMesh.STRIDE * 4, 40L);
      if (!this.baseInstance()) {
         GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, this.buffer);
         this.upload.limit((first + instances) * STRIDE);
         this.upload.position(first * STRIDE);
         GL15.glBufferData(GL15.GL_ARRAY_BUFFER, this.upload, GL15.GL_STREAM_DRAW);
      }
      GL11.glDepthMask(!glint);
      GL11.glDepthFunc(glint ? GL11.GL_EQUAL : GL11.GL_LEQUAL);
      if (glint) {
         GL11.glEnable(GL11.GL_BLEND);
         GL11.glBlendFunc(GL11.GL_SRC_COLOR, GL11.GL_ONE);
      } else if (item) {
         GL11.glEnable(GL11.GL_BLEND);
         org.lwjgl.opengl.GL14.glBlendFuncSeparate(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA, GL11.GL_ONE, GL11.GL_ZERO);
      } else {
         GL11.glDisable(GL11.GL_BLEND);
      }
      int count = mesh.vertices.limit() / PlayerMesh.STRIDE;
      int passes = glint ? 2 : 1;
      for (int pass = 0; pass < passes; pass++) {
         this.program.select(item, layers, glint ? pass + 1 : 0);
         if (this.baseInstance()) {
            ARBBaseInstance.glDrawArraysInstancedBaseInstance(GL11.GL_QUADS, 0, count, instances, first);
         } else if (this.context.OpenGL31) {
            GL31.glDrawArraysInstanced(GL11.GL_QUADS, 0, count, instances);
         } else {
            ARBDrawInstanced.glDrawArraysInstancedARB(GL11.GL_QUADS, 0, count, instances);
         }
      }
      return passes;
   }

   void discard() {
      for (int i = 0; i < this.used; i++) {
         Group group = this.groups.get(i);
         group.mesh = null;
         group.texture = null;
         group.floats = 0;
      }
      this.used = 0;
   }

   boolean current() {
      return this.context != null && Display.isCreated() && this.context == GL.getCapabilities();
   }

   void release() {
      this.discard();
      boolean current = this.current();
      this.skins.release(current);
      this.cube.release(current);
      if (current) {
         if (this.program != null) this.program.delete();
         if (this.array != 0) GL30.glDeleteVertexArrays(this.array);
         if (this.buffer != 0) GL15.glDeleteBuffers(this.buffer);
      }
      this.program = null;
      this.buffer = this.array = 0;
      this.layoutReady = false;
      this.context = null;
      this.disabled = false;
   }
}

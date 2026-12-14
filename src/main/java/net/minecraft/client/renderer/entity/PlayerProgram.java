package net.minecraft.client.renderer.entity;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.renderer.GlStateManager;
import org.apache.commons.io.IOUtils;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL20;

final class PlayerProgram {
   private final int program;
   private final int item, glint, alpha, layered, lit, lightmapped, radial, fogMode;

   PlayerProgram() throws IOException {
      int handle = GL20.glCreateProgram();
      try {
         attach(handle, GL20.GL_VERTEX_SHADER, "player.vert");
         attach(handle, GL20.GL_FRAGMENT_SHADER, "player.frag");
         String[] names = {"corner", "face", "coefficients", "itemUV", "rowX", "rowY", "rowZ",
            "lightLayerTime", "tint", "overlay", "originU", "spanV", "dimensions"};
         for (int i = 0; i < names.length; i++) {
            GL20.glBindAttribLocation(handle, i, names[i]);
         }
         GL20.glLinkProgram(handle);
         if (GL20.glGetProgrami(handle, GL20.GL_LINK_STATUS) == 0) {
            throw new IOException(GL20.glGetProgramInfoLog(handle));
         }
         this.program = handle;
         this.item = uniform("item");
         this.glint = uniform("glint");
         this.alpha = uniform("alphaRef");
         this.layered = uniform("layered");
         this.lit = uniform("lit");
         this.lightmapped = uniform("lightmapped");
         this.radial = uniform("radial");
         this.fogMode = uniform("fogMode");
         GL20.glUseProgram(handle);
         try {
            GL20.glUniform1i(uniform("image"), 0);
            GL20.glUniform1i(uniform("lightMap"), 1);
            GL20.glUniform1i(uniform("skins"), 2);
         } finally {
            GL20.glUseProgram(0);
         }
      } catch (IOException | RuntimeException e) {
         GL20.glDeleteProgram(handle);
         throw e;
      }
   }

   private int uniform(String name) {
      return GL20.glGetUniformLocation(this.program, name);
   }

   private static void attach(int program, int type, String file) throws IOException {
      try (InputStream in = PlayerProgram.class.getResourceAsStream(file)) {
         if (in == null) {
            throw new IOException("Missing " + file);
         }
         int shader = GL20.glCreateShader(type);
         try {
            GL20.glShaderSource(shader, IOUtils.toString(in, StandardCharsets.UTF_8));
            GL20.glCompileShader(shader);
            if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
               throw new IOException(file + ": " + GL20.glGetShaderInfoLog(shader));
            }
            GL20.glAttachShader(program, shader);
         } finally {
            GL20.glDeleteShader(shader);
         }
      }
   }

   void bind() {
      GL20.glUseProgram(this.program);
      GL20.glUniform1i(this.lit, GlStateManager.isLightingEnabled() ? 1 : 0);
      GL20.glUniform1i(this.lightmapped, GlStateManager.isTexture2DEnabled(1) ? 1 : 0);
      GL20.glUniform1i(this.fogMode, GlStateManager.isFogEnabled() ? GlStateManager.getFogMode() : 0);
      boolean distance = GlStateManager.isFogEnabled() && GL.getCapabilities().GL_NV_fog_distance && GL11.glGetInteger(34138) == 34139;
      GL20.glUniform1i(this.radial, distance ? 1 : 0);
   }

   void select(boolean item, boolean layers, int glint) {
      GL20.glUniform1i(this.item, item ? 1 : 0);
      GL20.glUniform1i(this.layered, layers ? 1 : 0);
      GL20.glUniform1i(this.glint, glint);
      GL20.glUniform1f(this.alpha, item && glint != 0 ? -1.0F : 0.1F);
   }

   void delete() {
      GL20.glDeleteProgram(this.program);
   }
}

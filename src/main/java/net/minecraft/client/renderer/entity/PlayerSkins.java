package net.minecraft.client.renderer.entity;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.ThreadDownloadImageData;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL30;

/** Only ordinary, immutable 64x64 skins share the array. Other samplers keep their original binding. */
final class PlayerSkins {
   private static final int CAPACITY = 128;
   private final Map<ResourceLocation, Layer> layers = new HashMap<>();
   private int texture;
   private int framebuffer;

   int texture() {
      return this.texture;
   }

   int layer(TextureManager textures, ResourceLocation location) {
      ITextureObject source = textures.getTexture(location);
      if (source == null) {
         textures.bindTexture(location);
         source = textures.getTexture(location);
      }
      if (source instanceof ThreadDownloadImageData) {
         if (!Boolean.TRUE.equals(((ThreadDownloadImageData)source).imageFound)) {
            return -1;
         }
      } else if (source == null || source.getClass() != SimpleTexture.class) {
         return -1;
      }
      int id = source.getGlTextureId();
      Layer old = this.layers.get(location);
      if (old != null && old.source == source && old.id == id) {
         return old.index;
      }
      if (old == null && this.layers.size() == CAPACITY) {
         return -1;
      }
      int layer = old == null ? this.layers.size() : old.index;
      GlStateManager.bindTexture(id);
      if (GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_WIDTH) != 64
         || GL11.glGetTexLevelParameteri(GL11.GL_TEXTURE_2D, 0, GL11.GL_TEXTURE_HEIGHT) != 64
         || GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER) != GL11.GL_NEAREST
         || GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER) != GL11.GL_NEAREST
         || GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S) != GL11.GL_REPEAT
         || GL11.glGetTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T) != GL11.GL_REPEAT) {
         return -1;
      }

      int before = GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING);
      int array = GL11.glGetInteger(GL30.GL_TEXTURE_BINDING_2D_ARRAY);
      try {
         if (this.texture == 0) {
            this.texture = GL11.glGenTextures();
            this.framebuffer = GL30.glGenFramebuffers();
            GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, this.texture);
            GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
            GL11.glTexParameteri(GL30.GL_TEXTURE_2D_ARRAY, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);
            GL12.glTexImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, GL11.GL_RGBA8, 64, 64, CAPACITY, 0, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);
         }
         GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, this.texture);
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, this.framebuffer);
         GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, id, 0);
         if (GL30.glCheckFramebufferStatus(GL30.GL_READ_FRAMEBUFFER) != GL30.GL_FRAMEBUFFER_COMPLETE) {
            return -1;
         }
         GL12.glCopyTexSubImage3D(GL30.GL_TEXTURE_2D_ARRAY, 0, 0, 0, layer, 0, 0, 64, 64);
         this.layers.put(location, new Layer(source, id, layer));
         return layer;
      } finally {
         GL30.glFramebufferTexture2D(GL30.GL_READ_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0, GL11.GL_TEXTURE_2D, 0, 0);
         GL30.glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, before);
         GL11.glBindTexture(GL30.GL_TEXTURE_2D_ARRAY, array);
      }
   }

   void release(boolean current) {
      if (current && this.texture != 0) {
         GL30.glDeleteFramebuffers(this.framebuffer);
         GL11.glDeleteTextures(this.texture);
      }
      this.texture = this.framebuffer = 0;
      this.layers.clear();
   }

   private static final class Layer {
      final ITextureObject source;
      final int id, index;

      Layer(ITextureObject source, int id, int index) {
         this.source = source;
         this.id = id;
         this.index = index;
      }
   }
}

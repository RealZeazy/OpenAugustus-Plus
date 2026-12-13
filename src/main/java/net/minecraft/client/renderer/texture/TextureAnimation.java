package net.minecraft.client.renderer.texture;

import net.minecraft.client.resources.PackValues;
import net.minecraft.client.Minecraft;
import java.nio.Buffer;
import java.nio.ByteBuffer;
import java.util.Properties;
import net.minecraft.client.renderer.GLAllocation;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.opengl.GL11;

public class TextureAnimation {
   private String srcTex = null;
   private String dstTex = null;
   public ResourceLocation dstTexLoc = null;
   private int dstTextId = -1;
   private int dstX = 0;
   private int dstY = 0;
   private int frameWidth = 0;
   private int frameHeight = 0;
   private TextureAnimationFrame[] frames = null;
   private int currentFrameIndex = 0;
   private boolean interpolate = false;
   private int interpolateSkip = 0;
   private ByteBuffer interpolateData = null;
   public byte[] srcData = null;
   private ByteBuffer imageData = null;
   private boolean active = true;
   private boolean valid = true;

   public int getFrames() {
      return this.frames.length;
   }

   public String getSrcTex() {
      return this.srcTex;
   }

   public ResourceLocation getDstTexLoc() {
      return this.dstTexLoc;
   }

   public TextureAnimation(String str, byte[] bytes, String str2, ResourceLocation location, int n, int n2, int n3, int n4, Properties properties) {
      this.srcTex = str;
      this.dstTex = str2;
      this.dstTexLoc = location;
      this.dstX = n;
      this.dstY = n2;
      this.frameWidth = n3;
      this.frameHeight = n4;
      if (n3 <= 0 || n4 <= 0 || (long)n3 * n4 > Integer.MAX_VALUE / 4 || bytes.length == 0 || bytes.length % (n3 * n4 * 4) != 0) {
         throw new IllegalArgumentException("Invalid animation dimensions for " + str);
      }
      int n5 = n3 * n4 * 4;
      this.srcData = bytes;
      int n6 = bytes.length / n5;
      if (properties.get("tile.0") != null) {
         for (int i = 0; properties.get("tile." + i) != null; i++) {
            n6 = i + 1;
         }
      }

      int n7 = Math.max(PackValues.parseInt((String)properties.get("duration"), 1), 1);
      this.frames = new TextureAnimationFrame[n6];

      for (int j = 0; j < this.frames.length; j++) {
         int n8 = PackValues.parseInt((String)properties.get("tile." + j), j);
         if (n8 < 0 || n8 >= bytes.length / n5) {
            throw new IllegalArgumentException("Invalid tile " + n8 + " in " + str);
         }
         int n9 = Math.max(PackValues.parseInt((String)properties.get("duration." + j), n7), 1);
         TextureAnimationFrame textureAnimationFrame = new TextureAnimationFrame(n8, n9);
         this.frames[j] = textureAnimationFrame;
      }

      this.interpolate = PackValues.parseOptionalBoolean(properties.getProperty("interpolate"), false);
      this.interpolateSkip = PackValues.parseInt(properties.getProperty("skip"), 0);
   }

   private void updateTextureInterpolate(TextureAnimationFrame textureAnimationFrame, TextureAnimationFrame textureAnimationFrame2, double d) {
      int n = this.frameWidth * this.frameHeight * 4;
      int n2 = n * textureAnimationFrame.index;
      if (n2 + n <= this.imageData.limit()) {
         int n3 = n * textureAnimationFrame2.index;
         if (n3 + n <= this.imageData.limit()) {
            if (this.interpolateData == null) {
               this.interpolateData = GLAllocation.createDirectByteBuffer(n);
            }
            ((Buffer)this.interpolateData).clear();

            for (int i = 0; i < n; i++) {
               byte b = (byte)this.mix(this.imageData.get(n2 + i) & 255, this.imageData.get(n3 + i) & 255, d);
               this.interpolateData.put(b);
            }

            ((Buffer)this.interpolateData).flip();
            GlStateManager.bindTexture(this.dstTextId);
            GL11.glTexSubImage2D(3553, 0, this.dstX, this.dstY, this.frameWidth, this.frameHeight, 6408, 5121, this.interpolateData);
         }
      }
   }

   public TextureAnimationFrame getCurrentFrame() {
      return this.getFrame(this.currentFrameIndex);
   }

   public TextureAnimationFrame getFrame(int n) {
      if (this.frames.length <= 0) {
         return null;
      } else {
         if (n < 0 || n >= this.frames.length) {
            n = 0;
         }

         return this.frames[n];
      }
   }

   public boolean nextFrame() {
      TextureAnimationFrame currentFrame = this.getCurrentFrame();
      if (currentFrame == null) {
         return false;
      } else {
         currentFrame.counter++;
         if (currentFrame.counter < currentFrame.duration) {
            return this.interpolate;
         } else {
            currentFrame.counter = 0;
            this.currentFrameIndex++;
            if (this.currentFrameIndex >= this.frames.length) {
               this.currentFrameIndex = 0;
            }

            return true;
         }
      }
   }

   public boolean isActive() {
      return this.active;
   }

   private int mix(int n, int n2, double d) {
      return (int)((double)n * (1.0 - d) + (double)n2 * d);
   }

   void invalidate() {
      this.dstTextId = -1;
      this.valid = true;
      this.active = false;
   }

   public void updateTexture() {
      this.updateTexture(Minecraft.getMinecraft().getTextureManager());
   }

   void updateTexture(TextureManager textures) {
      if (!this.valid) {
         return;
      }
      if (this.dstTextId < 0) {
         ITextureObject texture = textures.getOrLoadTexture(this.dstTexLoc);
         if (texture == null || TextureUtil.isMissingTexture(texture)) {
            this.valid = false;
            this.active = false;
            return;
         }
         this.dstTextId = texture.getGlTextureId();
      }
      boolean visible = !SmartAnimations.isActive() || SmartAnimations.isTextureRendered(this.dstTextId);
      boolean resumed = !this.active && visible;
      this.active = visible;
      if ((!this.nextFrame() && !resumed) || !visible) {
         return;
      }
      if (this.imageData == null) {
         this.imageData = GLAllocation.createDirectByteBuffer(this.srcData.length);
         this.imageData.put(this.srcData);
         ((Buffer)this.imageData).flip();
         this.srcData = null;
      }

      TextureAnimationFrame frame = this.getCurrentFrame();
      int frameBytes = this.frameWidth * this.frameHeight * 4;
      if (frame.index < 0 || frame.index >= this.imageData.limit() / frameBytes) {
         return;
      }
      if (this.interpolate && frame.counter > 0) {
         if (resumed || this.interpolateSkip <= 1 || frame.counter % this.interpolateSkip == 0) {
            this.updateTextureInterpolate(frame, this.getFrame(this.currentFrameIndex + 1), (double)frame.counter / frame.duration);
         }
      } else {
         int offset = frame.index * frameBytes;
         ((Buffer)this.imageData).position(offset);
         GlStateManager.bindTexture(this.dstTextId);
         GL11.glTexSubImage2D(GL11.GL_TEXTURE_2D, 0, this.dstX, this.dstY, this.frameWidth, this.frameHeight,
               GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, this.imageData);
      }
   }

   public String getDstTex() {
      return this.dstTex;
   }
}

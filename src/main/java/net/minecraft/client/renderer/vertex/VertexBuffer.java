package net.minecraft.client.renderer.vertex;

import java.nio.ByteBuffer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.VboRenderList;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GLCapabilities;

public class VertexBuffer {
   private int glBufferId = -1;
   private int terrainArray;
   private GLCapabilities context;
   private final VertexFormat vertexFormat;
   private int count;
   private VboRegion vboRegion;
   private VboRange vboRange;
   private VboRange uploadRange;
   private int drawMode;

   private void checkContext() {
      GLCapabilities current = GL.getCapabilities();
      if (this.context == current) return;
      Display.requireCurrent();
      // The new context may already have unrelated objects with the same numeric names.
      this.context = current;
      this.glBufferId = -1;
      this.terrainArray = 0;
      this.count = 0;
   }

   public void bindBuffer() {
      this.checkContext();
      if (this.glBufferId < 0) this.glBufferId = OpenGlHelper.glGenBuffers();
      OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, this.glBufferId);
   }

   public VertexBuffer(VertexFormat vertexFormat2) {
      this.vertexFormat = vertexFormat2;
   }

   public void bindTerrainArray(VboRenderList list) {
      this.checkContext();
      if (this.terrainArray != 0) {
         GL30.glBindVertexArray(this.terrainArray);
         return;
      }
      this.bindBuffer();
      this.terrainArray = createTerrainArray(list);
   }

   static int createTerrainArray(VboRenderList list) {
      int array = GL30.glGenVertexArrays();
      try {
         GL30.glBindVertexArray(array);
         VboRenderList.enableClientArrays();
         list.setupArrayPointers();
         return array;
      } catch (RuntimeException | Error failure) {
         GL30.glDeleteVertexArrays(array);
         throw failure;
      }
   }

   public void discard() {
      if (this.context != null && Display.isCreated() && GL.getCapabilities() == this.context) {
         Display.requireCurrent();
         if (this.terrainArray != 0) GL30.glDeleteVertexArrays(this.terrainArray);
         if (this.glBufferId >= 0) OpenGlHelper.glDeleteBuffers(this.glBufferId);
      }
      if (this.vboRegion != null) this.vboRegion.free(this.vboRange);
      this.context = null;
      this.terrainArray = 0;
      this.glBufferId = -1;
      this.count = 0;
   }

   public void deleteGlBuffers() {
      if (this.vboRegion != null) {
         this.vboRegion.release(this.vboRange);
         this.vboRegion = null;
         this.vboRange = null;
      }
      this.discard();
   }

   public VboRange getVboRange() {
      if (this.vboRange == null && this.vboRegion != null) this.vboRange = new VboRange();
      return this.vboRange;
   }

   public VboRange getUploadRange() {
      if (this.uploadRange == null) this.uploadRange = new VboRange();
      return this.uploadRange;
   }

   public void finishUpload(boolean commit) {
      if (commit) {
         VboRange retired = this.vboRange;
         this.vboRange = this.uploadRange;
         this.uploadRange = retired;
      }
      this.vboRegion.free(this.uploadRange);
   }

   public void unbindBuffer() {
      OpenGlHelper.glBindBuffer(OpenGlHelper.GL_ARRAY_BUFFER, 0);
   }

   public void setVboRegion(VboRegion region) {
      if (this.vboRegion == region) return;
      this.deleteGlBuffers();
      this.vboRegion = region;
      if (region != null) region.retain();
   }

   public void bufferData(ByteBuffer data) {
      if (this.vboRegion != null) {
         boolean uploaded = false;
         try {
            this.vboRegion.bufferData(data, this.getUploadRange());
            uploaded = true;
         } finally {
            this.finishUpload(uploaded);
         }
      } else {
         this.bindBuffer();
         try {
            OpenGlHelper.glBufferData(OpenGlHelper.GL_ARRAY_BUFFER, data, OpenGlHelper.GL_STATIC_DRAW);
            this.count = data.remaining() / this.vertexFormat.getNextOffset();
         } finally {
            this.unbindBuffer();
         }
      }
   }

   public void drawArrays(int mode) {
      if (this.drawMode > 0) mode = this.drawMode;
      if (this.vboRegion != null) this.vboRegion.drawArrays(mode, this.vboRange);
      else if (this.count != 0) GlStateManager.glDrawArrays(mode, 0, this.count);
   }

   public int getDrawMode() {
      return this.drawMode;
   }

   public VboRegion getVboRegion() {
      return this.vboRegion;
   }

   public void setDrawMode(int n) {
      this.drawMode = n;
   }
}

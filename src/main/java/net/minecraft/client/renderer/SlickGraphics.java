package net.minecraft.client.renderer;

import java.nio.FloatBuffer;
import java.util.IdentityHashMap;
import java.util.Map;
import org.lwjgl.opengl.GL11;
import org.newdawn.slick.Graphics;
import org.newdawn.slick.Image;
import org.newdawn.slick.SlickException;
import org.newdawn.slick.opengl.pbuffer.FBOGraphics;

/** Binary entry points for the image classes backing Slick glyph pages. */
public final class SlickGraphics {
   private static final Map<Image, Graphics> targets = new IdentityHashMap<>();

   private SlickGraphics() {
   }

   public static Graphics getGraphicsForImage(Image image) throws SlickException {
      Graphics target = targets.get(image);
      if (target == null) {
         target = new FBOGraphics(image);
         targets.put(image, target);
      }
      return target;
   }

   public static void releaseGraphicsForImage(Image image) {
      Graphics target = targets.remove(image);
      if (target != null) target.destroy();
   }

   public static void glVertexPointer(int size, int stride, FloatBuffer data) {
      GL11.glVertexPointer(size, GL11.GL_FLOAT, stride, data);
   }

   public static void glColorPointer(int size, int stride, FloatBuffer data) {
      GL11.glColorPointer(size, GL11.GL_FLOAT, stride, data);
   }

   public static void glTexCoordPointer(int size, int stride, FloatBuffer data) {
      GL11.glTexCoordPointer(size, GL11.GL_FLOAT, stride, data);
   }
}

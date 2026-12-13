package net.minecraft.client.renderer.texture;

import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.awt.image.ImageObserver;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import javax.imageio.ImageIO;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.resources.PackValues;
import net.minecraft.client.resources.RenderResources;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.util.PropertiesOrdered;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.util.ResourceLocation;

public class TextureAnimations {
   private static TextureAnimation[] textureAnimations = null;
   private static int countAnimationsActive = 0;
   private static int frameCountAnimations = 0;

   private static byte[] getCustomTextureData(IResourceManager manager, String str, int n) {
      GameSettings gameSettings = VideoSettings.current();

      try {
         InputStream resourceStream = manager.getResource(new ResourceLocation(str)).getInputStream();
         if (resourceStream == null) {
            return null;
         } else {
            BufferedImage image = readTextureImage(resourceStream);
            if (image == null) {
               return null;
            } else {
               if (n > 0 && image.getWidth() != n) {
                  image = scaleBufferedImage(image, n, Math.max(1, (int)((long)n * image.getHeight() / image.getWidth())));
               }

               int width = image.getWidth();
               int height = image.getHeight();
               int[] ints = new int[width * height];
               byte[] bytes = new byte[width * height * 4];
               image.getRGB(0, 0, width, height, ints, 0, width);

               for (int i = 0; i < ints.length; i++) {
                  int n3 = ints[i] >> 24 & 0xFF;
                  int n4 = ints[i] >> 16 & 0xFF;
                  int n5 = ints[i] >> 8 & 0xFF;
                  int n6 = ints[i] & 0xFF;
                  if (gameSettings != null && gameSettings.anaglyph) {
                     int n7 = (n4 * 30 + n5 * 59 + n6 * 11) / 100;
                     int n8 = (n4 * 30 + n5 * 70) / 100;
                     int n9 = (n4 * 30 + n6 * 70) / 100;
                     n4 = n7;
                     n5 = n8;
                     n6 = n9;
                  }

                  bytes[i * 4 + 0] = (byte)n4;
                  bytes[i * 4 + 1] = (byte)n5;
                  bytes[i * 4 + 2] = (byte)n6;
                  bytes[i * 4 + 3] = (byte)n3;
               }

               return bytes;
            }
         }
      } catch (FileNotFoundException e) {
         return null;
      } catch (Exception e2) {
         e2.printStackTrace();
         return null;
      }
   }

   static TextureAnimation[] load(IResourceManager manager) {
      PackIndex index = manager instanceof SimpleReloadableResourceManager
         ? ((SimpleReloadableResourceManager)manager).getPackIndex() : PackIndex.current();
      String[] roots = {"mcpatcher/anim/", "optifine/anim/"};
      ArrayList<TextureAnimation> animations = new ArrayList<>();
      Map<ResourceLocation, Dimension> dimensions = new HashMap<>();
      for (IResourcePack pack : index.getPacks()) {
         String[] paths = index.find(pack, roots, new String[]{".properties"}, null);
         Arrays.sort(paths);
         for (String path : paths) {
            ResourceLocation file = new ResourceLocation(path);
            try (InputStream input = pack.getInputStream(file)) {
               Properties options = new PropertiesOrdered();
               options.load(input);
               TextureAnimation rule = makeTextureAnimation(manager, options, file, pack, dimensions);
               if (rule != null) {
                  animations.add(rule);
               }
            } catch (IOException | RuntimeException e) {
               RenderLog.warn("Invalid animation " + file + ": " + e);
            }
         }
      }
      return animations.toArray(new TextureAnimation[animations.size()]);
   }

   static void invalidate(ResourceLocation location) {
      if (textureAnimations != null) {
         for (TextureAnimation animation : textureAnimations) {
            if (location.equals(animation.dstTexLoc)) {
               animation.invalidate();
            }
         }
      }
   }

   static int tick(TextureManager textures) {
      if (textureAnimations == null) {
         return 0;
      }
      int active = 0;
      for (TextureAnimation animation : textureAnimations) {
         animation.updateTexture(textures);
         if (animation.isActive()) {
            ++active;
         }
      }
      return active;
   }

   public static void updateAnimations() {
      if (textureAnimations != null && VideoSettings.current().ofAnimatedTextures) {
         int n = tick(Minecraft.getMinecraft().getTextureManager());
         int frameCount = Minecraft.getMinecraft().entityRenderer.frameCount;
         if (frameCount != frameCountAnimations) {
            countAnimationsActive = n;
            frameCountAnimations = frameCount;
         }

         if (SmartAnimations.isActive()) {
            SmartAnimations.resetTexturesRendered();
         }
      } else {
         countAnimationsActive = 0;
      }
   }

   private static TextureAnimation makeTextureAnimation(IResourceManager manager, Properties options, ResourceLocation file,
      IResourcePack pack, Map<ResourceLocation, Dimension> dimensions) throws IOException {
      int x = PackValues.parseInt(options.getProperty("x"), -1);
      int y = PackValues.parseInt(options.getProperty("y"), -1);
      int width = PackValues.parseInt(options.getProperty("w"), -1);
      int height = PackValues.parseInt(options.getProperty("h"), -1);
      if (x < 0 || y < 0 || width <= 0 || height <= 0 || (long)width * height > Integer.MAX_VALUE / 4) {
         throw new IOException("Invalid coordinates or size");
      }
      String base = TextureUtils.getBasePath(file.getResourcePath());
      String from = TextureUtils.fixResourcePath(options.getProperty("from", "").trim(), base);
      String to = TextureUtils.fixResourcePath(options.getProperty("to", "").trim(), base);
      if (from.isEmpty() || to.isEmpty()) {
         throw new IOException("Missing source or destination");
      }
      ResourceLocation target = new ResourceLocation(to);
      IResourcePack winner = manager instanceof SimpleReloadableResourceManager
         ? ((SimpleReloadableResourceManager)manager).getDefiningPack(target) : RenderResources.getDefiningResourcePack(target);
      if (winner != pack) {
         return null;
      }
      Dimension size = dimensions.get(target);
      if (size == null) {
         try (InputStream in = manager.getResource(target).getInputStream()) {
            size = TextureUtils.getImageSize(in, null);
         }
         if (size == null) {
            throw new IOException("Invalid target " + target);
         }
         dimensions.put(target, size);
      }
      if (x > size.width - width || y > size.height - height) {
         throw new IOException("Out of bounds: " + target);
      }
      byte[] pixels = getCustomTextureData(manager, from, width);
      if (pixels == null) {
         pixels = getCustomTextureData(manager, "/anim" + from, width);
      }
      if (pixels == null || pixels.length == 0 || pixels.length % (width * height * 4) != 0) {
         throw new IOException("Invalid frame count for " + from);
      }
      return new TextureAnimation(from, pixels, to, target, x, y, width, height, options);
   }

   public static void reset() {
      textureAnimations = null;
      countAnimationsActive = 0;
      frameCountAnimations = -1;
   }

   public static int getCountAnimationsActive() {
      return countAnimationsActive;
   }

   private static BufferedImage readTextureImage(InputStream in) throws IOException {
      try (InputStream input = in) {
         return ImageIO.read(input);
      }
   }

   private static BufferedImage scaleBufferedImage(BufferedImage image, int n, int n2) {
      BufferedImage image2 = new BufferedImage(n, n2, 2);
      Graphics2D g2d = image2.createGraphics();
      try {
         g2d.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
         g2d.drawImage(image, 0, 0, n, n2, (ImageObserver)null);
      } finally {
         g2d.dispose();
      }
      return image2;
   }

   public static int getCountAnimations() {
      return textureAnimations == null ? 0 : textureAnimations.length;
   }

   public static void update() {
      reload(Minecraft.getMinecraft().getResourceManager());
      updateAnimations();
   }

   public static void reload(IResourceManager manager) {
      reset();
      textureAnimations = load(manager);
   }
}

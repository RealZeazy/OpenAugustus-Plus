package net.minecraft.client.renderer.texture;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.Map;
import net.minecraft.client.resources.data.AnimationFrame;
import net.minecraft.client.resources.data.AnimationMetadataSection;
import org.junit.Test;

public final class AtlasTest {
   private static void check(boolean ok, String message) {
      if (!ok) {
         throw new AssertionError(message);
      }
   }

   private static final class TrackedSprite extends TextureAtlasSprite {
      int releases;

      TrackedSprite() {
         super("tracked");
      }

      @Override
      public void deleteSpriteTexture() {
         this.releases++;
         this.glSpriteTextureId = -1;
      }
   }

   @Test
   public void preservesAtlasPixels() throws Exception {
      int[] pixels = new int[32];
      Arrays.fill(pixels, 0xff010203);
      int[][] chain = Mipmaps.generate(3, 4, new int[][]{pixels});
      check(chain[0] == pixels && chain[1].length == 8 && chain[2].length == 2 && chain[3][0] == pixels[0], "rectangular mip chain");
      int[] supplied = {0xff112233, 0xff112233};
      chain = Mipmaps.generate(3, 8, new int[][]{pixels, null, supplied});
      check(chain[2] == supplied && chain[3][0] == supplied[0], "custom levels");
      int[][] cutout = {{0xff123456, 0x00aaffff, 0xff123456, 0x0011ffff}};
      check(Mipmaps.generate(1, 2, cutout)[1][0] == 0x3f123456, "cutout color");
      BufferedImage sheet = new BufferedImage(4, 16, BufferedImage.TYPE_INT_ARGB);
      for (int y = 0; y < 16; y++) {
         for (int x = 0; x < 4; x++) {
            sheet.setRGB(x, y, 0xff000000 | y / 4);
         }
      }
      TextureAtlasSprite sprite = new TextureAtlasSprite("atlas-test");
      AnimationMetadataSection meta = new AnimationMetadataSection(
         Arrays.asList(new AnimationFrame(3, 2), new AnimationFrame(1, 3), new AnimationFrame(1, 1)), 4, 4, 2, false);
      sprite.loadSprite(new BufferedImage[]{sheet, null, null}, meta);
      sprite.generateMipmaps(2);
      check(sprite.getFrameCount() == 4 && sprite.getFrameTextureData(2) == null, "sparse frame slots");
      check(sprite.getInitialFrameData()[2][0] == 0xff000003 && sprite.getFrameTextureData(1)[2][0] == 0xff000001, "first frame and pixels");
      check(sprite.advanceFrame(true) == -1 && sprite.advanceFrame(false) == -1, "hidden uploads");
      check(sprite.advanceFrame(true) == 1, "resume while middle of frame");
      check(sprite.advanceFrame(true) == -1 && sprite.advanceFrame(true) == -1, "duplicate frame");
      check(sprite.advanceFrame(true) == 3, "loop");
      // When the next two entries repeat a tile there is no blend to upload on resume.
      sprite.loadSprite(new BufferedImage[]{sheet, null, null}, new AnimationMetadataSection(
         Arrays.asList(new AnimationFrame(3, 1), new AnimationFrame(1, 3), new AnimationFrame(1, 1)), 4, 4, 1, true));
      check(sprite.advanceFrame(false) == -1 && !sprite.isAnimationActive(), "hidden transition");
      check(sprite.advanceFrame(true) == 1, "resume interpolated hold");
      check(sprite.advanceFrame(true) == -1 && sprite.advanceFrame(true) == -1, "hold uploaded twice");
      check(sprite.advanceFrame(true) == 3, "hold loop");
      sprite.setAnimationIndex(99);
      sprite.interpolatedFrameData = new int[3][];
      sprite.loadSprite(new BufferedImage[]{sheet.getSubimage(0, 0, 4, 4)}, null);
      check(sprite.getAnimationIndex() == -1 && !sprite.hasAnimationMetadata() && sprite.interpolatedFrameData == null, "stale animation");
      TextureMap atlas = new TextureMap("textures");
      Field size = TextureMap.class.getDeclaredField("iconGridSize");
      size.setAccessible(true);
      size.setInt(atlas, 4);
      Field uploaded = TextureMap.class.getDeclaredField("mapUploadedSprites");
      uploaded.setAccessible(true);
      ((Map)uploaded.get(atlas)).put("atlas-test", sprite);
      Method rebuild = TextureMap.class.getDeclaredMethod("updateIconGrid", int.class, int.class);
      rebuild.setAccessible(true);
      for (int width : new int[]{4, 16}) {
         int height = 64 / width;
         sprite.initSprite(width, height, width - 4, height - 4, false);
         rebuild.invoke(atlas, width, height);
         check(atlas.getIconByUV(1.0 - 2.0 / width, 1.0 - 2.0 / height) == sprite, "non-square atlas");
         check(atlas.getIconByUV(0, 0) == null && atlas.getIconByUV(1, 0) == null && atlas.getIconByUV(0, 1) == null, "grid bounds");
         check(atlas.getIconByUV(-0.01, 0) == null && atlas.getIconByUV(Double.NaN, 0) == null, "invalid u");
      }
      try {
         sprite.loadSprite(new BufferedImage[]{sheet.getSubimage(0, 0, 4, 11)}, meta);
         throw new AssertionError("partial frame");
      } catch (IOException expected) {
         check(!sprite.hasAnimationMetadata(), "stale metadata");
      }
      // A manager eviction is not necessarily followed by another stitch.
      TrackedSprite owned = new TrackedSprite();
      owned.glSpriteTextureId = 37;
      ((Map)uploaded.get(atlas)).put(owned.getIconName(), owned);
      atlas.deleteGlTexture();
      atlas.deleteGlTexture();
      check(owned.releases == 1 && owned.glSpriteTextureId == -1, "release individual sprite exactly once");
      check(atlas.getAtlasSprite(owned.getIconName()) == atlas.getMissingSprite(), "stale upload");
      check(atlas.getIconByUV(0.875, 0.5) == null, "stale UV grid");
      System.out.println("AtlasTest OK");
   }
}

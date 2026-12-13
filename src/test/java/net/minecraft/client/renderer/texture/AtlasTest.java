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

   private static void shaderFrames(TextureAtlasSprite base, BufferedImage sheet) throws IOException {
      TextureAtlasSprite normal = base.makeShaderSprite("test_n", sheet, null, 2);
      check(normal.isShadersSprite && normal.spriteSingle == null, "shader target owns no single texture");
      check(normal.getInitialFrameData()[2][0] == 0xff000003 && normal.getFrameTextureData(2) == null, "inherited sparse order");
      check(normal.advanceFrame(false) == -1 && normal.advanceFrame(true) == 1, "shader resume");

      AnimationMetadataSection own = new AnimationMetadataSection(
         Arrays.asList(new AnimationFrame(2, 1), new AnimationFrame(0, 1)), 4, 4, 1, false);
      TextureAtlasSprite specular = base.makeShaderSprite("test_s", sheet, own, 2);
      check(specular.getInitialFrameData()[2][0] == 0xff000002 && specular.advanceFrame(true) == 0, "shader sidecar timing");

      BufferedImage single = new BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB);
      single.setRGB(0, 0, 0xff123456);
      single.setRGB(1, 0, 0x00aaffff);
      TextureAtlasSprite fixed = base.makeShaderSprite("static_n", single, null, 2);
      check(!fixed.hasAnimationMetadata() && fixed.getInitialFrameData()[1][0] == 0x402f4d55, "shader data mip filter");

      TextureClock clock = new TextureClock("clock");
      clock.loadSprite(new BufferedImage[]{sheet}, base.getAnimationMetadata());
      TextureAtlasSprite dial = clock.makeShaderSprite("clock_n", sheet, null, 2);
      check(dial.getFrameTextureData(2)[2][0] == 0xff000002, "directional frame missing");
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
      shaderFrames(sprite, sheet);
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
      atlas.setMipmapLevels(2);
      int[][] flat = atlas.getShaderFrame(sprite, true);
      check(flat.length == 3 && flat[0].length == 16 && flat[1].length == 4 && flat[2].length == 1, "shader fallback dimensions");
      check(flat[2][0] == 0xff7f7fff && atlas.getShaderFrame(sprite, false)[2][0] == 0, "neutral shader channels");
      check(flat[0] == atlas.getShaderFrame(sprite, true)[0], "fallback allocation per tile");
      atlas.deleteGlTexture();
      check(flat[0] != atlas.getShaderFrame(sprite, true)[0], "fallback retained after release");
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

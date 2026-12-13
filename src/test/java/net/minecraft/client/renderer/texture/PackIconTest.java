package net.minecraft.client.renderer.texture;

import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.client.resources.FolderResourcePack;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class PackIconTest {
   @Rule
   public TemporaryFolder temp = new TemporaryFolder();

   @Test
   public void decodesPackIconWithoutCreatingGlTextures() throws IOException {
      BufferedImage icon = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB);
      icon.setRGB(0, 0, 0x80345678);
      File png = new File(temp.getRoot(), "pack.png");
      assertTrue(ImageIO.write(icon, "png", png));
      FolderResourcePack pack = new FolderResourcePack(temp.getRoot());
      assertEquals(icon.getRGB(0, 0), pack.getPackImage().getRGB(0, 0));
      assertTrue(png.delete());
      assertFalse(TextureUtil.isMissingTexture(null));
      for (int i = 0; i < 256; i++) {
         assertEquals((i % 16 < 8) == (i / 16 < 8) ? -524040 : -16777216, TextureUtil.missingTextureData[i]);
      }
   }
}

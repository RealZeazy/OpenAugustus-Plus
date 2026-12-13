package net.minecraft.client.renderer.texture;

import java.awt.image.BufferedImage;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.BitSet;
import java.util.Collections;
import java.util.Comparator;
import java.util.stream.Stream;
import javax.imageio.ImageIO;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.IMetadataSerializer;
import org.junit.Test;

public final class AnimationPackTest {
   private static void check(boolean ok, String message) {
      if (!ok) {
         throw new AssertionError(message);
      }
   }

   @Test
   public void loadsAnimationFramesAndDurations() throws Exception {
      int[] ids = {1, Integer.MAX_VALUE, 50, 128, 0x55555555};
      try {
         for (int id : ids) {
            SmartAnimations.textureRendered(id);
         }
         for (int i = 1; i <= 4000; i++) {
            SmartAnimations.textureRendered(i * 4);
         }
         for (int id : ids) {
            check(SmartAnimations.isTextureRendered(id), "lost GL name");
         }
         check(!SmartAnimations.isTextureRendered(1001), "hash collision");
         BitSet visible = new BitSet();
         visible.set(33);
         SmartAnimations.spritesRendered(visible);
         visible.clear();
         check(SmartAnimations.isSpriteRendered(33) && !SmartAnimations.isSpriteRendered(-1), "sprite visibility");
      } finally {
         SmartAnimations.resetSpritesRendered();
         SmartAnimations.resetTexturesRendered();
      }
      check(!SmartAnimations.isTextureRendered(1) && !SmartAnimations.isSpriteRendered(33), "frame reset");
      Path dir = Files.createTempDirectory("animated");
      try {
         Path low = dir.resolve("pack/assets/minecraft");
         Path high = dir.resolve("top/assets/minecraft");
         Path folder = Files.createDirectories(low.resolve("optifine/anim"));
         Files.createDirectories(high);
         ImageIO.write(new BufferedImage(4, 8, 2), "png", folder.resolve("frames.png").toFile());
         ImageIO.write(new BufferedImage(8, 8, 2), "png", low.resolve("dest.png").toFile());
         Files.copy(low.resolve("dest.png"), high.resolve("dest.png"));
         Files.write(low.resolve("optifine/emissive.properties"), "suffix.emissive= _e ".getBytes(StandardCharsets.US_ASCII));
         String data = "from=./frames.png\nto=dest.png\nx=4\ny=4\nw=4\nh=4\ntile.0=1\ntile.1=0\nduration=2\nduration.1=1\n";
         Files.write(folder.resolve("a.properties"), data.getBytes(StandardCharsets.US_ASCII));
         Files.write(folder.resolve("b.properties"), (data + "tile.0=-1").getBytes(StandardCharsets.US_ASCII));
         Files.write(folder.resolve("c.properties"), (data + "x=2147483647").getBytes(StandardCharsets.US_ASCII));
         Files.write(folder.resolve("d.properties"), (data + "w=0").getBytes(StandardCharsets.US_ASCII));
         SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
         FolderResourcePack pack = new FolderResourcePack(dir.resolve("pack").toFile());
         manager.reloadResources(Collections.singletonList(pack));
         TextureAnimation[] animations = TextureAnimations.load(manager);
         check(animations.length == 1, "bad rules leaked into table or valid rule lost");
         TextureAnimation animation = animations[0];
         check(animation.getCurrentFrame().index == 1 && !animation.nextFrame(), "first tile");
         check(animation.nextFrame() && animation.getCurrentFrame().index == 0, "duration");
         check(animation.nextFrame() && animation.getCurrentFrame().index == 1, "animation wraps");
         check("_e".equals(EmissiveTextures.readSuffix(manager)), "emissive suffix");
         manager.reloadResources(Arrays.asList(pack, new FolderResourcePack(dir.resolve("top").toFile())));
         check(TextureAnimations.load(manager).length == 0, "lower pack animated higher destination");
         manager.reloadResources(Collections.emptyList());
         check(EmissiveTextures.readSuffix(manager) == null, "sticky emissive suffix");
      } finally {
         Path[] files;
         try (Stream<Path> paths = Files.walk(dir)) {
            files = paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
         }
         for (Path path : files) {
            Files.delete(path);
         }
      }
      System.out.println("AnimationPackTest OK");
   }
}

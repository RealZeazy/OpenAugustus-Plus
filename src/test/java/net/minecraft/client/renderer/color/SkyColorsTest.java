package net.minecraft.client.renderer.color;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.init.Bootstrap;

public final class SkyColorsTest {
   private static void check(boolean ok, String message) {
      if (!ok) {
         throw new AssertionError(message);
      }
   }

   @org.junit.Test
   public void reloadsSkyColorsAndLightmaps() throws Exception {
      Bootstrap.register();
      float[] sun = {0.5F, 0.25F, 1.0F};
      float[] torch = {0.0F, 0.25F, 0.5F};
      check(LightMap.pixel(sun, torch, 0.0F) == 0xff7f7fff, "light clamp");
      check(LightMap.pixel(sun, torch, 1.0F) == 0xffefefff, "light gamma");
      Path dir = Files.createTempDirectory("sky");
      try {
         String path = "assets/minecraft/mcpatcher/sky/world0";
         Path sky = Files.createDirectories(dir.resolve("a").resolve(path));
         String times = "startFadeIn=05:00\nendFadeIn=07:00\nstartFadeOut=17:00\nendFadeOut=19:00\n";
         Files.write(sky.resolve("sky10.properties"), times.getBytes(StandardCharsets.US_ASCII));
         Files.write(sky.resolve("sky2.properties"), times.getBytes(StandardCharsets.US_ASCII));
         Path high = Files.createDirectories(dir.resolve("b/assets/minecraft/mcpatcher/sky/world0"));
         Files.write(high.resolve("sky2.properties"), (times + "source=./high.png\n").getBytes(StandardCharsets.US_ASCII));
         Path other = Files.createDirectories(dir.resolve("a/assets/minecraft/optifine/sky/world-1"));
         Files.write(other.resolve("sky1.properties"), times.getBytes(StandardCharsets.US_ASCII));
         SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
         manager.reloadResources(Arrays.asList(new FolderResourcePack(dir.resolve("a").toFile()), new FolderResourcePack(dir.resolve("b").toFile())));
         Map<Integer, CustomSkyLayer[]> worlds = CustomSky.readLayers(manager.getPackIndex(), manager);
         check(worlds.size() == 2 && worlds.get(-1).length == 1, "negative dimension");
         CustomSkyLayer[] layers = worlds.get(0);
         check(layers.length == 2 && layers[0].source.endsWith("/high.png") && layers[1].source.endsWith("/sky10.png"), "priority and numeric order");
         check(layers[0].getFadeBrightness(0) == 0.5F && layers[0].getFadeBrightness(12000) == 0.5F, "midnight interpolation");
         check(layers[0].getFadeBrightness(6000) == 1.0F && layers[0].getFadeBrightness(18000) == 0.0F, "fade plateau");
         manager.reloadResources(Collections.emptyList());
         check(CustomSky.readLayers(manager.getPackIndex(), manager).isEmpty(), "old layers");
      } finally {
         Path[] paths;
         try (Stream<Path> files = Files.walk(dir)) {
            paths = files.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
         }
         for (Path file : paths) {
            Files.delete(file);
         }
      }
      Bootstrap.printToSYSOUT("SkyColorsTest OK");
   }
}

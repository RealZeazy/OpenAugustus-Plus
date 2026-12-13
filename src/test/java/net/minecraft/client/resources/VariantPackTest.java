package net.minecraft.client.resources;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.Comparator;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;
import net.minecraft.client.renderer.texture.RandomEntities;
import net.minecraft.client.renderer.texture.RandomEntityProperties;
import net.minecraft.client.renderer.texture.RandomEntityRule;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.ResourceLocation;

public final class VariantPackTest {
   private static void put(Path root, String path, String data) throws Exception {
      Path file = root.resolve("assets/minecraft/" + path);
      Files.createDirectories(file.getParent());
      Files.write(file, data.getBytes(StandardCharsets.US_ASCII));
   }

   private static void check(boolean ok, String message) {
      if (!ok) {
         throw new AssertionError(message);
      }
   }

   @org.junit.Test
   public void resolvesPackVariants() throws Exception {
      Bootstrap.register();
      Path dir = Files.createTempDirectory("pack-variants");
      try {
         String path = "textures/entity/a.png";
         ResourceLocation base = new ResourceLocation(path);
         put(dir, path, "");
         put(dir, "optifine/random/entity/a2.png", "");
         put(dir, "optifine/random/entity/a500.png", "");
         put(dir, "optifine/random/entity/a.properties", "textures.100=1 2 500\nweights.100=1 0 2\n");
         put(dir, "textures/entity/b.png", "");
         put(dir, "mcpatcher/mob/b99.png", "");
         put(dir, "mcpatcher/mob/b4.png", "");
         put(dir, "optifine/gui/loading/background-1.png", "");
         put(dir, "optifine/gui/loading/background2147483647.png", "");
         put(dir, "optifine/gui/background300/panorama_0.png", "");
         put(dir, "optifine/gui/background4/panorama_0.png", "");
         SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
         manager.reloadResources(Collections.singletonList(new FolderResourcePack(dir.toFile())));
         PackIndex index = manager.getPackIndex();
         Map<String, RandomEntityProperties> props = RandomEntities.load(index, manager);
         RandomEntityRule rule = props.get(path).rules[0];
         check(rule.getTextureLocation(base, 0).equals(base) && rule.getTextureLocation(base, 1).getResourcePath().endsWith("a500.png"), "weights");
         check(rule.getTextureLocation(base, -1).equals(rule.getTextureLocation(base, 2)), "negative id");
         ResourceLocation[] legacy = props.get("textures/entity/b.png").resourceLocations;
         check(legacy.length == 3 && legacy[1].getResourcePath().endsWith("b4.png") && legacy[2].getResourcePath().endsWith("b99.png"), "numeric order");
         check(CustomLoadingScreens.parseScreens(index, new Properties()).size() == 2, "sparse backgrounds");
         String[] folders = CustomPanorama.getPanoramaFolders(index);
         check(folders.length == 3 && folders[1].endsWith("background4") && folders[2].endsWith("background300"), "panoramas");
         manager.reloadResources(Collections.emptyList());
         check(RandomEntities.load(manager.getPackIndex(), manager).isEmpty(), "stale variants");
      } finally {
         Path[] paths;
         try (Stream<Path> files = Files.walk(dir)) {
            paths = files.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
         }
         for (Path file : paths) {
            Files.delete(file);
         }
      }
      Bootstrap.printToSYSOUT("VariantPackTest OK");
   }
}

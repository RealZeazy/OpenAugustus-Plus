package net.minecraft.client.resources;

import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.client.resources.data.TextureMetadataSection;
import net.minecraft.client.resources.data.TextureMetadataSectionSerializer;
import net.minecraft.util.ResourceLocation;
import org.junit.Test;

public final class PackIndexTest {
   private static final String CTM = "mcpatcher/ctm/sub/z.properties";
   private static final String CIT = "mcpatcher/cit/Potion/splash/speed.png";
   private static final String ROOT = "assets/minecraft/";
   private static final ResourceLocation IMAGE = new ResourceLocation("textures/blocks/test.png");

   private static void check(boolean condition, String message) {
      if (!condition) {
         throw new AssertionError(message);
      }
   }

   private static final class CountingPack extends FolderResourcePack {
      int opened;
      int closed;
      boolean fail;

      CountingPack(Path path) {
         super(path.toFile());
      }

      @Override
      public InputStream getInputStream(ResourceLocation path) throws IOException {
         if (fail) {
            throw new IOException("read failed");
         }
         InputStream input = super.getInputStream(path);
         opened++;
         return new FilterInputStream(input) {
            @Override
            public void close() throws IOException {
               closed++;
               super.close();
            }
         };
      }
   }

   private static void put(Path pack, String name, String data) throws IOException {
      Path path = pack.resolve(ROOT + name);
      Files.createDirectories(path.getParent());
      Files.write(path, data.getBytes(StandardCharsets.UTF_8));
   }

   private static int read(IResource resource) throws IOException {
      try (InputStream stream = resource.getInputStream()) {
         return stream.read();
      }
   }

   @Test
   public void indexesResourcePacksInLoadOrder() throws Exception {
      Path dir = Files.createTempDirectory("pack-stack");
      try {
         verify(dir);
      } finally {
         Path[] files;
         try (Stream<Path> paths = Files.walk(dir)) {
            files = paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
         }
         for (Path file : files) {
            Files.delete(file);
         }
      }
      System.out.println("PackIndexTest OK");
   }

   private static void verify(Path dir) throws Exception {
      Path archive = dir.resolve("selected.zip");
      try (ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(archive))) {
         for (String name : new String[]{ROOT + CTM, ROOT + CIT, ROOT + IMAGE.getResourcePath(),
               "assets/other/mcpatcher/ctm/wrong.properties", ROOT + "optifine/random/entity/cow2.png"}) {
            out.putNextEntry(new ZipEntry(name));
            out.write('z');
            out.closeEntry();
         }
      }
      Path folder = dir.resolve("high");
      put(folder, CTM, "h");
      put(folder, IMAGE.getResourcePath() + ".mcmeta", "{\"texture\":{\"blur\":true}}");
      CountingPack high = new CountingPack(folder);
      IMetadataSerializer serializer = new IMetadataSerializer();
      serializer.registerMetadataSectionType(new TextureMetadataSectionSerializer(), TextureMetadataSection.class);
      SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(serializer);
      PackIndex[] seen = new PackIndex[1];
      manager.registerReloadListener(r -> seen[0] = manager.getPackIndex());
      try (FileResourcePack zip = new FileResourcePack(archive.toFile())) {
         manager.reloadResources(Arrays.asList(zip, high));
         PackIndex index = seen[0];
         check(index == manager.getPackIndex(), "published before listeners");
         check(Arrays.equals(index.getPacks(), new IResourcePack[]{zip, high}), "stack order");
         check(Arrays.equals(index.find("mcpatcher/ctm/", ".properties"), new String[]{CTM}), "merged names and domain");
         check(index.find(zip, "mcpatcher/cit/Potion/", ".png", null)[0].equals(CIT), "case-sensitive CIT");
         check(index.find("optifine/random/", ".png").length == 1, "random textures");
         ResourceLocation property = new ResourceLocation(CTM);
         check(manager.getDefiningPack(property) == high && read(manager.getResource(property)) == 'h', "folder wins");
         List<IResource> all = manager.getAllResources(property);
         check(all.size() == 2 && read(all.get(0)) == 'z' && read(all.get(1)) == 'h', "all low to high");
         int count = high.opened;
         IResource input = manager.getResource(IMAGE);
         check(read(input) == 'z' && input.hasMetadata() && high.opened == count, "sidecar opened too early");
         TextureMetadataSection section = (TextureMetadataSection)input.getMetadata("texture");
         check(section.getTextureBlur() && input.getMetadata("texture") == section && high.opened == count + 1, "overlay/cache");
         check(high.opened == high.closed, "metadata stream leak");
         manager.reloadResources(Arrays.asList(high, zip));
         check(read(manager.getResource(property)) == 'z' && manager.getDefiningPack(property) == zip, "ZIP wins");
         IResource reversed = manager.getResource(IMAGE);
         check(read(reversed) == 'z' && !reversed.hasMetadata(), "lower sidecar ignored");
         String added = "optifine/gui/container/new.properties";
         put(folder, added, "new");
         check(seen[0].find("optifine/gui/", ".properties").length == 0, "snapshot isolation");
         manager.reloadResources(Collections.singletonList(high));
         check(seen[0].find("optifine/gui/", ".properties")[0].equals(added), "rescan on reload");
         check(seen[0].find("mcpatcher/cit/", ".png").length == 0, "old pack retained");
         check(manager.getDefiningPack(IMAGE) == null, "metadata alone is not an image");
         CountingPack broken = new CountingPack(folder);
         broken.fail = true;
         manager.reloadResources(Arrays.asList(high, broken));
         try {
            manager.getAllResources(property);
            throw new AssertionError("expected failing second stream");
         } catch (IOException expected) {
            check(high.opened == high.closed, "partial resource list leak");
         }
         manager.reloadResources(Collections.emptyList());
         check(seen[0].getPacks().length == 0 && manager.getResourceDomains().isEmpty(), "unload");
      }
   }
}

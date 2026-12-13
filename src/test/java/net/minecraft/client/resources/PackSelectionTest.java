package net.minecraft.client.resources;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Set;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.util.ResourceLocation;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class PackSelectionTest {
   private static final ResourceLocation COMMON = new ResourceLocation("textures/common.png");
   private static final ResourceLocation DEFAULT = new ResourceLocation("textures/default.png");

   @Rule
   public TemporaryFolder temp = new TemporaryFolder();

   private FolderResourcePack folder(String name) throws IOException {
      File dir = temp.newFolder(name);
      Path file = dir.toPath().resolve("assets/minecraft/" + COMMON.getResourcePath());
      Files.createDirectories(file.getParent());
      Files.write(file, new byte[]{1});
      return new FolderResourcePack(dir);
   }

   private ResourcePackRepository.Entry entry(ResourcePackRepository repository, IResourcePack pack) {
      return new ResourcePackRepository.Entry(repository, temp.getRoot(), null) {
         @Override
         public IResourcePack getResourcePack() {
            return pack;
         }
      };
   }

   @Test
   public void usesSelectionOnlyUntilFirstReload() throws IOException {
      IResourcePack vanilla = new DefaultResourcePack(Collections.emptyMap()) {
         @Override
         public boolean resourceExists(ResourceLocation location) {
            return DEFAULT.equals(location);
         }
      };
      IResourcePack low = folder("low");
      IResourcePack high = folder("high");
      IResourcePack server = folder("server");
      IMetadataSerializer metadata = new IMetadataSerializer();
      ResourcePackRepository repository = new ResourcePackRepository(temp.newFolder(), temp.newFolder(), vanilla, metadata, new GameSettings()) {
         @Override
         public void updateRepositoryEntriesAll() {
         }

         @Override
         public IResourcePack getResourcePackInstance() {
            return server;
         }
      };
      repository.setRepositories(Arrays.asList(entry(repository, low), entry(repository, high)));
      SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(metadata);
      assertArrayEquals(new IResourcePack[]{low, high, server}, PackIndex.activePacks(manager, repository));
      assertSame(server, PackIndex.definingPack(manager, repository, COMMON));
      assertSame(vanilla, PackIndex.definingPack(manager, repository, DEFAULT));
      manager.reloadResources(Arrays.asList(vanilla, low, high, server));
      assertSame(server, PackIndex.definingPack(manager, repository, COMMON));
      assertSame(vanilla, PackIndex.definingPack(manager, repository, DEFAULT));
      manager.reloadResources(Arrays.asList(vanilla, high, low));
      assertArrayEquals(new IResourcePack[]{high, low}, PackIndex.activePacks(manager, repository));
      assertSame(low, PackIndex.definingPack(manager, repository, COMMON));
      manager.reloadResources(Collections.singletonList(vanilla));
      assertNull(PackIndex.definingPack(manager, repository, COMMON));
      manager.reloadResources(Collections.emptyList());
      assertNull(PackIndex.definingPack(manager, repository, DEFAULT));
      assertNull(PackIndex.definingPack(manager, repository, COMMON));
      assertEquals(0, PackIndex.activePacks(manager, repository).length);
      manager.reloadResourcePack(high);
      assertSame(high, PackIndex.definingPack(manager, repository, COMMON));
   }

   @Test
   public void closesProbeForOtherManagers() {
      boolean[] closed = new boolean[1];
      IResourceManager manager = new IResourceManager() {
         public IResource getResource(ResourceLocation location) throws IOException {
            if (!COMMON.equals(location)) {
               throw new FileNotFoundException();
            }
            return new SimpleResource("test", location, new ByteArrayInputStream(new byte[0]) {
               public void close() {
                  closed[0] = true;
               }
            }, null, new IMetadataSerializer());
         }

         public List<IResource> getAllResources(ResourceLocation location) throws IOException {
            return Collections.singletonList(getResource(location));
         }

         public Set<String> getResourceDomains() {
            return Collections.singleton("minecraft");
         }
      };
      assertTrue(PackIndex.contains(manager, COMMON));
      assertTrue(closed[0]);
      assertFalse(PackIndex.contains(manager, DEFAULT));
   }
}

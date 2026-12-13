package net.minecraft.client.resources;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.util.ResourceLocation;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class PackPublicationTest {
   private static final ResourceLocation COLOR = new ResourceLocation("sky", "color.txt");

   @Rule
   public TemporaryFolder temp = new TemporaryFolder();

   private static class Archive extends FileResourcePack {
      int closes;
      boolean reject;

      Archive(File file) {
         super(file);
      }

      @Override
      public Set<String> getResourceDomains() {
         Set<String> domains = super.getResourceDomains();
         if (this.reject) {
            throw new IllegalStateException("bad domains");
         }
         return domains;
      }

      @Override
      public void close() throws IOException {
         this.closes++;
         super.close();
      }
   }

   private Archive archive(String domain, int color) throws IOException {
      File file = this.temp.newFile();
      try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
         zip.putNextEntry(new ZipEntry("assets/" + domain + "/color.txt"));
         zip.write(color);
         zip.closeEntry();
      }
      return new Archive(file);
   }

   @Test
   public void failedEnumerationDoesNotPublishPartialStack() throws IOException {
      SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
      int[] notified = {0};
      manager.registerReloadListener(r -> notified[0]++);
      try (Archive active = this.archive("sky", 7); Archive candidate = this.archive("clouds", 8); Archive broken = this.archive("sky", 9)) {
         manager.reloadResources(Collections.singletonList(active));
         PackIndex index = manager.getPackIndex();
         broken.reject = true;
         try {
            manager.reloadResources(Arrays.asList(candidate, broken));
            fail("failed pack accepted");
         } catch (IllegalStateException expected) {
            assertEquals("bad domains", expected.getMessage());
         }
         assertEquals(2, notified[0]);
         assertSame(index, manager.getPackIndex());
         assertEquals(Collections.singleton("sky"), manager.getResourceDomains());
         assertSame(active, manager.getDefiningPack(COLOR));
         try (InputStream input = manager.getResource(COLOR).getInputStream()) {
            assertEquals(7, input.read());
         }
         assertEquals(0, active.closes);
         assertEquals(1, candidate.closes);
         assertEquals(1, broken.closes);
         broken.reject = false;
         manager.reloadResources(Arrays.asList(active, broken));
         assertSame(broken, manager.getDefiningPack(COLOR));
         assertEquals(3, notified[0]);
         manager.reloadResources(Collections.emptyList());
         assertEquals(1, active.closes);
         assertEquals(2, broken.closes);
      }
   }

   @Test
   public void incrementalFailureKeepsUnloadedStateAndActiveArchives() throws IOException {
      SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
      try (Archive active = this.archive("sky", 7); Archive top = this.archive("sky", 8)) {
         active.reject = true;
         try {
            manager.reloadResourcePack(active);
            fail("bad first pack");
         } catch (IllegalStateException expected) {
            assertEquals("bad domains", expected.getMessage());
         }
         assertNull(SimpleReloadableResourceManager.loaded(manager));
         assertEquals(1, active.closes);
         active.reject = false;
         manager.reloadResourcePack(active);
         PackIndex index = manager.getPackIndex();
         active.reject = true;
         try {
            manager.reloadResourcePack(active);
            fail("bad incremental pack");
         } catch (IllegalStateException expected) {
            assertEquals("bad domains", expected.getMessage());
         }
         assertSame(index, manager.getPackIndex());
         assertEquals(1, active.closes);
         assertSame(active, manager.getDefiningPack(COLOR));
         manager.reloadResourcePack(top);
         assertArrayEquals(new IResourcePack[]{active}, index.getPacks());
         assertArrayEquals(new IResourcePack[]{active, top}, manager.getPackIndex().getPacks());
         assertSame(top, manager.getDefiningPack(COLOR));
         manager.reloadResources(Collections.emptyList());
         assertEquals(2, active.closes);
         assertEquals(1, top.closes);
      }
   }

   @Test
   public void listenerReloadSeesPublishedStackAndClosesEachArchiveOnce() throws IOException {
      SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
      try (Archive first = this.archive("sky", 7); Archive middle = this.archive("sky", 8); Archive last = this.archive("sky", 9)) {
         manager.reloadResources(Collections.singletonList(first));
         manager.registerReloadListener(r -> {
            if (manager.getDefiningPack(COLOR) == middle) {
               assertArrayEquals(new IResourcePack[]{middle}, manager.getPackIndex().getPacks());
               manager.reloadResources(Collections.singletonList(last));
            }
         });
         manager.reloadResources(Collections.singletonList(middle));
         assertSame(last, manager.getDefiningPack(COLOR));
         assertEquals(1, first.closes);
         assertEquals(1, middle.closes);
         assertEquals(0, last.closes);
         manager.reloadResources(Collections.emptyList());
         assertEquals(1, last.closes);
      }
   }
}

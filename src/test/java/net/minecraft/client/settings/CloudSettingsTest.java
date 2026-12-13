package net.minecraft.client.settings;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.IMetadataSerializer;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;
import static org.junit.Assert.assertEquals;

public class CloudSettingsTest {
   @Rule
   public TemporaryFolder temp = new TemporaryFolder();

   private FolderResourcePack pack(String directory, String value) throws IOException {
      File root = temp.newFolder();
      Path file = root.toPath().resolve("assets/minecraft/" + directory + "/color.properties");
      Files.createDirectories(file.getParent());
      Files.write(file, ("clouds=" + value).getBytes(StandardCharsets.US_ASCII));
      return new FolderResourcePack(root);
   }

   @Test
   public void cloudModeFollowsPackOrderAndUnload() throws IOException {
      SimpleReloadableResourceManager resources = new SimpleReloadableResourceManager(new IMetadataSerializer());
      FolderResourcePack legacy = pack("mcpatcher", "off");
      FolderResourcePack modern = pack("optifine", "Fancy ");
      resources.reloadResources(Arrays.asList(modern, legacy));
      assertEquals(3, VideoSettings.readCloudMode(resources));
      resources.reloadResources(Arrays.asList(legacy, modern));
      assertEquals(2, VideoSettings.readCloudMode(resources));
      resources.reloadResources(Collections.singletonList(pack("mcpatcher", "fast")));
      assertEquals(1, VideoSettings.readCloudMode(resources));
      resources.reloadResources(Collections.emptyList());
      assertEquals(0, VideoSettings.readCloudMode(resources));
   }
}

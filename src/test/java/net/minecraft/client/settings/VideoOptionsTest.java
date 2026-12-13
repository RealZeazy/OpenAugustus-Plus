package net.minecraft.client.settings;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import org.junit.Test;

public final class VideoOptionsTest {
   @Test
   public void preservesLegacyOptionsOnSave() throws Exception {
      Path folder = Files.createTempDirectory("video-options");
      Path file = folder.resolve("optionsofEL.txt");
      try {
         Files.write(file, Arrays.asList(
            "ofRenderDistanceChunks:9999", "ofFogStart:0.81", "ofTrees:4", "ofFogType:bad", "ofClouds:3",
            "ofDynamicLights:-99", "ofAaLevel:64", "ofAfLevel:0", "ofChunkUpdates:2", "ofChunkUpdates:8",
            "ofFullscreenMode:1920x1080:144", "ofAoLevel:0.375", "key_of.key.zoom:41", "unrelated:41", "broken"
         ), StandardCharsets.UTF_8);
         GameSettings first = settings();
         int fog = first.ofFogType;
         VideoOptions.load(first, file);
         if (first.renderDistanceChunks != 1024 || first.ofFogStart != 0.81F || first.ofTrees != 4 || first.ofFogType != fog
            || first.clouds != 0 || first.ofDynamicLights != 3 || first.ofAaLevel != 16 || first.ofAfLevel != 1
            || first.ofChunkUpdates != 5 || first.ofAoLevel != 0.375F || first.ofKeyBindZoom.getKeyCode() != 41
            || !"1920x1080:144".equals(first.ofFullscreenMode)) {
            throw new AssertionError("incorrect legacy video settings");
         }
         VideoOptions.save(first, file);
         List<String> original = Files.readAllLines(file, StandardCharsets.UTF_8);
         GameSettings second = settings();
         VideoOptions.load(second, file);
         VideoOptions.save(second, file);
         if (original.size() != 72 || !original.equals(Files.readAllLines(file, StandardCharsets.UTF_8))) {
            throw new AssertionError("video options did not survive a round trip");
         }
      } finally {
         Files.deleteIfExists(file);
         Files.deleteIfExists(folder);
      }
   }

   private static GameSettings settings() {
      GameSettings settings = new GameSettings();
      settings.ofKeyBindZoom = new KeyBinding("of.key.zoom", 46, "key.categories.misc");
      return settings;
   }
}

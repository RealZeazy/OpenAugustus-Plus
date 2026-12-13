package net.minecraft.client.renderer.shader;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

final class ShaderPackFolder implements IShaderPack {
   private final Path folder;

   ShaderPackFolder(File file) {
      this.folder = file.toPath();
   }

   @Override
   public String getName() {
      return this.folder.getFileName().toString();
   }

   @Override
   public InputStream getResourceAsStream(String path) {
      String key = ShaderPath.normalize(path);
      if (key == null || key.isEmpty()) {
         return null;
      }
      try {
         Path file = this.folder.resolve(key);
         if (!Files.isRegularFile(file)) {
            return null;
         }
         Path resolved = file.toRealPath();
         if (resolved.startsWith(this.folder.toRealPath())) {
            return new BufferedInputStream(Files.newInputStream(resolved));
         }
      } catch (IOException | InvalidPathException e) {
         return null;
      }
      return null;
   }

   @Override
   public boolean hasDirectory(String path) {
      String key = ShaderPath.normalize(path);
      if (key == null) {
         return false;
      }
      try {
         Path dir = this.folder.resolve(key);
         return Files.isDirectory(dir) && dir.toRealPath().startsWith(this.folder.toRealPath());
      } catch (IOException | InvalidPathException e) {
         return false;
      }
   }

   @Override
   public void close() {
   }
}

package net.minecraft.client.renderer.shader;

import java.io.File;
import java.io.InputStream;
import java.util.Locale;

public interface IShaderPack extends AutoCloseable {
   static IShaderPack open(File folder, String name) {
      if (name == null) {
         return null;
      }
      name = name.trim();
      if (name.isEmpty() || name.equals("OFF")) {
         return null;
      }
      if (name.equals("(internal)")) {
         return BuiltinShaderPack.INTERNAL;
      }
      File file = new File(folder, name);
      if (file.isDirectory()) {
         return new ShaderPackFolder(file);
      }
      return name.toLowerCase(Locale.ROOT).endsWith(".zip") && file.isFile() ? new ShaderPackZip(file) : null;
   }

   String getName();

   InputStream getResourceAsStream(String path);

   boolean hasDirectory(String path);

   @Override
   void close();
}

package net.minecraft.client.renderer.shader;

import java.io.InputStream;

public enum BuiltinShaderPack implements IShaderPack {
   INTERNAL("(internal)"),
   OFF("OFF");

   private final String name;

   BuiltinShaderPack(String name) {
      this.name = name;
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public InputStream getResourceAsStream(String path) {
      if (this == OFF) {
         return null;
      }
      String name = ShaderPath.normalize(path);
      return name == null || name.isEmpty() ? null : BuiltinShaderPack.class.getResourceAsStream("/" + name);
   }

   @Override
   public boolean hasDirectory(String path) {
      return false;
   }

   @Override
   public void close() {
   }
}

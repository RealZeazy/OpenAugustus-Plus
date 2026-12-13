package net.minecraft.client.renderer.shader;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

final class ShaderPackZip implements IShaderPack {
   private final File file;
   private final Set<String> folders = new HashSet<>();
   private ZipFile archive;
   private String prefix;

   ShaderPackZip(File file) {
      this.file = file;
   }

   @Override
   public String getName() {
      return this.file.getName();
   }

   private void open() throws IOException {
      if (this.archive != null) {
         return;
      }
      ZipFile zip = new ZipFile(this.file);
      try {
         String wrapper = null;
         Enumeration<? extends ZipEntry> entries = zip.entries();
         while (entries.hasMoreElements()) {
            String name = entries.nextElement().getName();
            int slash = name.indexOf('/');
            if (wrapper == null && slash > 0 && name.startsWith("shaders/", slash + 1)) {
               wrapper = name.substring(0, slash + 1);
            }
            int end = name.lastIndexOf('/');
            while (end > 0 && this.folders.add(name.substring(0, end))) {
               end = name.lastIndexOf('/', end - 1);
            }
         }
         this.prefix = this.folders.contains("shaders") || wrapper == null ? "" : wrapper;
         this.archive = zip;
      } finally {
         if (this.archive == null) {
            this.folders.clear();
            zip.close();
         }
      }
   }

   @Override
   public synchronized boolean hasDirectory(String path) {
      String key = ShaderPath.normalize(path);
      if (key == null) {
         return false;
      }
      try {
         this.open();
         return key.isEmpty() || this.folders.contains(this.prefix + key);
      } catch (IOException e) {
         return false;
      }
   }

   @Override
   public synchronized InputStream getResourceAsStream(String path) {
      String key = ShaderPath.normalize(path);
      if (key == null || key.isEmpty()) {
         return null;
      }
      try {
         this.open();
         ZipEntry entry = this.archive.getEntry(this.prefix + key);
         return entry == null || entry.isDirectory() ? null : this.archive.getInputStream(entry);
      } catch (IOException e) {
         return null;
      }
   }

   @Override
   public synchronized void close() {
      ZipFile zip = this.archive;
      this.archive = null;
      this.prefix = null;
      this.folders.clear();
      if (zip != null) {
         try {
            zip.close();
         } catch (IOException e) {
            org.apache.logging.log4j.LogManager.getLogger().warn("Could not close shader pack " + this.file, e);
         }
      }
   }
}

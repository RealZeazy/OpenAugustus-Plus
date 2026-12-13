package net.minecraft.client.resources;

import com.google.common.io.ByteStreams;
import java.io.BufferedReader;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;

public final class PackFiles {
   private PackFiles() {
   }

   public static String readText(InputStream in) throws IOException {
      StringBuilder text = new StringBuilder();
      try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII))) {
         String line;
         while ((line = reader.readLine()) != null) {
            text.append(line).append('\n');
         }
      }
      return text.toString();
   }

   public static void writeFile(File file, String text) throws IOException {
      Files.write(file.toPath(), text.getBytes(StandardCharsets.US_ASCII));
   }

   public static byte[] readAll(InputStream in) throws IOException {
      try (InputStream stream = in) {
         return ByteStreams.toByteArray(stream);
      }
   }
}

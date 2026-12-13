package net.minecraft.client.renderer.shader;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import net.minecraft.client.renderer.shader.config.ShaderPackParser;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import static org.junit.Assert.*;

public class ShaderPackTest {
   @Rule
   public TemporaryFolder temp = new TemporaryFolder();

   private static void add(ZipOutputStream zip, String path, String value) throws IOException {
      zip.putNextEntry(new ZipEntry(path));
      zip.write(value.getBytes(StandardCharsets.US_ASCII));
      zip.closeEntry();
   }

   private static void checkWorld(IShaderPack pack, String folder, int value) throws IOException {
      assertTrue(pack.hasDirectory("/shaders"));
      assertTrue(pack.hasDirectory("shaders/" + folder + "/"));
      assertFalse(pack.hasDirectory("/shaders/" + folder + "/terrain.vsh"));
      assertNull(pack.getResourceAsStream("/shaders/" + folder));
      assertNull(pack.getResourceAsStream("/shaders/not-found.vsh"));
      try (InputStream stream = pack.getResourceAsStream("/shaders/./lib/../" + folder + "/terrain.vsh")) {
         assertNotNull(stream);
         assertEquals(value, stream.read());
      }
   }

   @Test
   public void handlesImplicitDirectoriesAndReopenedPack() throws IOException {
      File file = temp.newFile("sky.zip");
      try (ZipOutputStream zip = new ZipOutputStream(new FileOutputStream(file))) {
         add(zip, "sky/shaders/world-1/terrain.vsh", "a");
      }
      ShaderPackZip zip = new ShaderPackZip(file);
      try {
         checkWorld(zip, "world-1", 'a');
      } finally {
         zip.close();
         zip.close();
      }
      assertTrue(file.delete());
      try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
         add(out, "other/shaders/world1/terrain.vsh", "x");
         add(out, "shaders/world1/terrain.vsh", "b");
         add(out, "shaders/world0/", "");
      }
      try {
         assertFalse(zip.hasDirectory("shaders/world-1"));
         assertTrue(zip.hasDirectory("shaders/world0"));
         checkWorld(zip, "world1", 'b');
      } finally {
         zip.close();
      }
      assertTrue(file.delete());
   }

   @Test
   public void keepsFolderOrderAndIncludeSourceLines() throws IOException {
      File folder = temp.newFolder();
      Path shaders = folder.toPath().resolve("shaders");
      Files.createDirectories(shaders.resolve("world-1"));
      Files.write(shaders.resolve("world-1/terrain.vsh"), new byte[]{'a'});
      Files.write(shaders.resolve("shared-part.glsl"), "color\n".getBytes(StandardCharsets.US_ASCII));
      Files.write(shaders.resolve("nested.glsl"), "#include \"/shared-part.glsl\"\n".getBytes(StandardCharsets.US_ASCII));
      IShaderPack pack = new ShaderPackFolder(folder);
      checkWorld(pack, "world-1", 'a');
      List<String> names = new ArrayList<>();
      BufferedReader root = new BufferedReader(new StringReader("start\n#include \"../nested.glsl\"\n#include \"../shared-part.glsl\"\nend"));
      try (BufferedReader reader = ShaderPackParser.resolveIncludes(root, "/shaders/world-1/main.fsh", pack, 0, names, 0)) {
         assertEquals(Arrays.asList("/shaders/nested.glsl", "/shaders/shared-part.glsl"), names);
         List<String> lines = new ArrayList<>();
         String line;
         while ((line = reader.readLine()) != null) {
            lines.add(line);
         }
         assertEquals(Arrays.asList("start", "#line 1 1", "#line 1 2", "color", "#line 2 1", "#line 3 0", "#line 1 2", "color", "#line 4 0", "end"), lines);
      }
      assertTrue(Files.deleteIfExists(shaders.resolve("shared-part.glsl")));
      pack.close();
   }

   @Test
   public void closesReadersOnIncludeErrors() throws IOException {
      int[] streamCounts = new int[3];
      IShaderPack pack = new IShaderPack() {
         public String getName() {
            return "cycle";
         }

         public boolean hasDirectory(String name) {
            return false;
         }

         public void close() {
         }

         public InputStream getResourceAsStream(String path) {
            streamCounts[0]++;
            return new ByteArrayInputStream("#include \"again.glsl\"".getBytes(StandardCharsets.US_ASCII)) {
               @Override
               public void close() {
                  streamCounts[1]++;
               }
            };
         }
      };
      BufferedReader input = new BufferedReader(new StringReader("#include \"again.glsl\"")) {
         @Override
         public void close() throws IOException {
            streamCounts[2]++;
            super.close();
         }
      };
      try {
         ShaderPackParser.resolveIncludes(input, "/shaders/main.fsh", pack, 0, new ArrayList<>(), 0);
         fail("Expected include depth limit");
      } catch (IOException ex) {
         assertTrue(ex.getMessage().contains("depth"));
      }
      assertArrayEquals(new int[]{10, 10, 1}, streamCounts);
   }

   @Test
   public void selectsPackAndReleasesArchiveAfterProbe() throws IOException {
      File folder = temp.getRoot();
      assertNull(IShaderPack.open(folder, " OFF "));
      assertNull(IShaderPack.open(folder, "missing.zip"));
      assertSame(BuiltinShaderPack.INTERNAL, IShaderPack.open(folder, "(internal)"));
      assertNull(BuiltinShaderPack.OFF.getResourceAsStream("/shaders/shaders.properties"));
      File file = temp.newFile("Sky.ZIP");
      try (ZipOutputStream out = new ZipOutputStream(new FileOutputStream(file))) {
         add(out, "shaders/lib one.glsl", "light");
      }
      try (IShaderPack pack = IShaderPack.open(folder, file.getName())) {
         assertNotNull(pack);
         assertEquals(file.getName(), pack.getName());
         List<String> names = new ArrayList<>();
         BufferedReader root = new BufferedReader(new StringReader("#include \"/lib one.glsl\"\n#include \"./lib one.glsl\""));
         try (BufferedReader reader = ShaderPackParser.resolveIncludes(root, "/shaders/main.fsh", pack, 0, names, 0)) {
            assertEquals(Arrays.asList("/shaders/lib one.glsl"), names);
            assertArrayEquals(new String[]{"#line 1 1", "light", "#line 2 0", "#line 1 1", "light", "#line 3 0"}, reader.lines().toArray(String[]::new));
         }
      }
      assertTrue(file.delete());
   }

   @Test
   public void reportsMissingIncludeAtItsSourceLine() throws IOException {
      File folder = temp.newFolder("night");
      try (IShaderPack pack = IShaderPack.open(temp.getRoot(), folder.getName())) {
         assertEquals("night", pack.getName());
         BufferedReader root = new BufferedReader(new StringReader("light\n#include \"../missing.glsl\""));
         try {
            ShaderPackParser.resolveIncludes(root, "/shaders/world1/light.fsh", pack, 0, new ArrayList<>(), 0);
            fail("missing include");
         } catch (IOException expected) {
            assertTrue(expected.getMessage().contains("/shaders/missing.glsl"));
            assertTrue(expected.getMessage().contains("/shaders/world1/light.fsh:2"));
         }
      }
   }
}

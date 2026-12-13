package net.minecraft.client.renderer.block.model;

import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.stream.Stream;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.IResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.init.Bootstrap;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;
import org.junit.Test;

public final class ConnectedTexturesTest {
   private static void check(boolean ok, String text) {
      if (!ok) {
         throw new AssertionError(text);
      }
   }

   private static final class Atlas extends TextureMap {
      final Map<String, TextureAtlasSprite> sprites = new HashMap<>();

      Atlas() {
         super("textures");
      }

      @Override
      public TextureAtlasSprite registerSprite(ResourceLocation name) {
         return sprites.computeIfAbsent(name.getResourcePath(), path -> {
            TextureAtlasSprite sprite = new TextureAtlasSprite(path);
            sprite.setIndexInMap(sprites.size());
            sprite.setIconWidth(16);
            sprite.setIconHeight(16);
            sprite.initSprite(256, 256, sprites.size() * 16, 0, false);
            return sprite;
         });
      }
   }

   @Test
   public void resolvesConnectedTextureRules() throws Exception {
      Bootstrap.register();
      Path dir = Files.createTempDirectory("ctm");
      try {
         IResourcePack[] packs = new IResourcePack[2];
         for (int i = 0; i < packs.length; i++) {
            Path root = dir.resolve("pack" + i);
            Path source = Files.createDirectories(root.resolve("assets/minecraft/mcpatcher/ctm"));
            Files.write(source.resolve("stone.properties"), ("matchTiles=stone\nmethod=fixed\ntiles=tile" + i).getBytes(StandardCharsets.US_ASCII));
            packs[i] = new FolderResourcePack(root.toFile());
         }
         SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
         manager.reloadResources(Arrays.asList(packs));
         Atlas atlas = new Atlas();
         ConnectedTextures.load(atlas, manager.getPackIndex(), packs, null);
         TextureAtlasSprite source = atlas.sprites.get("blocks/stone");
         TextureAtlasSprite target = atlas.sprites.get("mcpatcher/ctm/tile1");
         check(source != null && target != null && !atlas.sprites.containsKey("mcpatcher/ctm/tile0"), "priority " + atlas.sprites.keySet());
         Field table = ConnectedTextures.class.getDeclaredField("tileProperties");
         table.setAccessible(true);
         ConnectedProperties[][] rules = (ConnectedProperties[][])table.get(null);
         check(rules[source.getIndexInMap()][0].tileIcons[0] == target, "rule not indexed");
         int[] vertices = new int[28];
         for (int i = 0; i < 4; i++) {
            vertices[i * 7 + 4] = Float.floatToIntBits(i >= 2 ? source.getMaxU() : source.getMinU());
            vertices[i * 7 + 5] = Float.floatToIntBits(i == 1 || i == 2 ? source.getMaxV() : source.getMinV());
         }
         BakedQuad base = new BakedQuad(vertices, 3, EnumFacing.UP, source);
         BakedQuad mapped = ConnectedTextures.getQuad(target, base);
         check(mapped.getSprite() == target && mapped.getTintIndex() == 3 && mapped != base, "retarget");
         check(mapped.getVertexData()[4] == Float.floatToIntBits(target.getMinU()) && base.getSprite() == source, "wrong UV");
         NaturalProperties natural = new NaturalProperties("4F");
         BakedQuad turn = natural.getQuad(base, 1, false);
         check(turn != base && !Arrays.equals(vertices, turn.getVertexData()), "rotation");
         ListQuadsOverlay overlay = new ListQuadsOverlay();
         check(overlay.getListQuadsSingle(mapped).get(0) == mapped, "overlay slot");
         overlay.clear();
         check(overlay.getListQuadsSingle(base).get(0) == base, "reset overlay");
         QuadCache small = new QuadCache(4);
         ExecutorService threads = Executors.newFixedThreadPool(4);
         try {
            Future<?>[] runs = new Future<?>[4];
            for (int thread = 0; thread < 4; thread++) {
               final int offset = thread;
               runs[thread] = threads.submit(() -> {
                  for (int i = 0; i < 50000; i++) {
                     check(ConnectedTextures.getQuad(target, base) == mapped, "cache hit");
                     check(natural.getQuad(base, 1, false) == turn, "natural cache hit");
                     int tint = (i + offset) & 15;
                     BakedQuad result = (tint & 1) == 0 ? base : turn;
                     small.store(EnumFacing.UP, target, tint, result);
                     BakedQuad value = small.find(EnumFacing.UP, target, tint);
                     check(value == null || value == result, "collision returned wrong tint");
                  }
               });
            }
            for (Future<?> run : runs) {
               run.get();
            }
         } finally {
            threads.shutdownNow();
         }
         ConnectedTextures.reset();
         check(ConnectedTextures.getQuad(target, base) == base && table.get(null) == null, "retained atlas");
      } finally {
         ConnectedTextures.reset();
         Path[] files;
         try (Stream<Path> paths = Files.walk(dir)) {
            files = paths.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
         }
         for (Path file : files) {
            Files.delete(file);
         }
      }
      Bootstrap.printToSYSOUT("ConnectedTexturesTest OK");
   }
}

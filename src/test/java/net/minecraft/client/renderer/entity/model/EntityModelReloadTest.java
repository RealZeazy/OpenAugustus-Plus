package net.minecraft.client.renderer.entity.model;

import java.io.File;
import java.io.FilterInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.tileentity.TileEntityChestRenderer;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySkullRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.init.Bootstrap;
import net.minecraft.tileentity.TileEntityChest;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.ResourceLocation;

public class EntityModelReloadTest {
    private static final class Pack extends FolderResourcePack {
        int opened;
        int closed;
        int parts;

        Pack(Path dir) {
            super(dir.toFile());
        }

        @Override
        public InputStream getInputStream(ResourceLocation location) throws IOException {
            InputStream stream = super.getInputStream(location);
            opened++;
            if (location.getResourcePath().endsWith(".jpm")) {
                parts++;
            }
            return new FilterInputStream(stream) {
                private boolean done;

                @Override
                public void close() throws IOException {
                    if (!done) {
                        done = true;
                        closed++;
                    }
                    super.close();
                }
            };
        }
    }

    private static void check(boolean ok, String what) {
        if (!ok) {
            throw new AssertionError(what);
        }
    }

    private static void adapters() {
        for (String name : CustomModelRegistry.getModelNames()) {
            ModelAdapter adapter = CustomModelRegistry.getModelAdapter(name);
            ModelBase model = adapter.makeModel();
            for (String part : adapter.getModelRendererNames()) {
                check(adapter.getModelRenderer(model, part) != null, name + ": " + part);
            }
        }
    }

    private static void ownership() {
        RendererOverrides<Object> overrides = new RendererOverrides<>();
        Map<Class<?>, Object> map = new HashMap<>();
        Object base = new Object();
        Object layer = new Object();
        Object changed = new Object();
        map.put(Number.class, base);
        map.put(Float.class, base);
        map.put(Integer.class, changed);
        map.put(String.class, null);
        overrides.put(map, Number.class, layer);
        check(!map.containsKey(Float.class), "inherited hit before load");
        check(map.get(Integer.class) == changed, "explicit subclass registration");
        map.put(Double.class, layer);
        overrides.put(map, Number.class, layer);
        overrides.put(map, String.class, layer);
        overrides.put(map, File.class, layer);
        overrides.restore();
        check(map.get(Number.class) == base && !map.containsKey(Double.class), "composed renderer and cached subclass");
        check(map.containsKey(String.class) && map.get(String.class) == null && !map.containsKey(File.class), "null vs absent");
        overrides.put(map, Number.class, layer);
        map.put(Number.class, changed);
        map.put(Boolean.class, base);
        overrides.restore();
        overrides.restore();
        check(map.get(Number.class) == changed && map.get(Boolean.class) == base, "new registrations survive");
    }

    private static void write(Path root, String name, String text) throws IOException {
        Path dir = Files.createDirectories(root.resolve("assets/minecraft/optifine/cem"));
        Files.write(dir.resolve(name), text.getBytes(StandardCharsets.UTF_8));
    }

    private static String model(String part, String id) {
        return "{\"textureSize\":[64,32],\"models\":[{\"part\":\"" + part + "\",\"id\":\"" + id + "\",\"model\":\"./common\"}]}";
    }

    private static void checkPart(ModelRenderer parent, String id) {
        check(parent.childModels != null && parent.childModels.size() == 1, "expected one child: " + id);
        ModelRenderer child = (ModelRenderer)parent.childModels.get(0);
        check(id.equals(child.getId()) && child.cubeList.size() == 1, "part or template: " + id);
    }

    private static void reload(Path dir) throws Exception {
        Path a = dir.resolve("base");
        Path b = dir.resolve("overlay");
        write(a, "common.jpm", "{\"boxes\":[{\"textureOffset\":[0,0],\"coordinates\":[0,0,0,1,1,1]}]}");
        write(a, "chest.jem", model("lid", "first"));
        write(a, "chest_large.jem", model("lid", "large"));
        write(a, "head_skeleton.jem", model("head", "one"));
        write(a, "head_humanoid.jem", model("head", "two"));
        write(b, "chest.jem", model("lid", "крышка"));
        write(b, "sign.jem", "{\"models\":[");
        Pack low = new Pack(a);
        Pack high = new Pack(b);
        SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
        Map<Class<?>, Render> entities = new HashMap<>();
        Map<Class<?>, TileEntitySpecialRenderer> tiles = TileEntityRendererDispatcher.instance.mapSpecialRenderers;
        TileEntitySpecialRenderer originalChest = tiles.get(TileEntityChest.class);
        TileEntitySkullRenderer originalSkull = TileEntitySkullRenderer.instance;
        try {
            manager.reloadResources(Arrays.asList(low, high));
            CustomEntityModels.reload(entities, tiles, manager);
            check(CustomEntityModels.isActive(), "valid files next to malformed sign");
            TileEntityChestRenderer chest = (TileEntityChestRenderer)tiles.get(TileEntityChest.class);
            check(chest != originalChest, "chest renderer not replaced");
            checkPart(chest.simpleChest.chestLid, "крышка");
            checkPart(chest.largeChest.chestLid, "large");
            TileEntitySkullRenderer skull = TileEntitySkullRenderer.instance;
            check(skull != originalSkull && tiles.get(TileEntitySkull.class) == skull, "skull pointer");
            checkPart(skull.skeletonHead.skeletonHead, "one");
            checkPart(skull.humanoidHead.skeletonHead, "two");
            check(low.parts == 1 && high.opened >= 2, "shared part loaded once, upper pack hit");
            check(low.opened == low.closed && high.opened == high.closed, "close on success and malformed JSON");

            manager.reloadResources(Collections.singletonList(low));
            CustomEntityModels.reload(entities, tiles, manager);
            TileEntityChestRenderer next = (TileEntityChestRenderer)tiles.get(TileEntityChest.class);
            check(next != chest && low.parts == 2, "new generation");
            checkPart(next.simpleChest.chestLid, "first");
            manager.reloadResources(Collections.emptyList());
            CustomEntityModels.reload(entities, tiles, manager);
            check(!CustomEntityModels.isActive() && tiles.get(TileEntityChest.class) == originalChest, "pack removed");
            check(TileEntitySkullRenderer.instance == originalSkull && tiles.get(TileEntitySkull.class) == originalSkull, "skull restored");

            write(a, "common.jpm", "[]");
            manager.reloadResources(Collections.singletonList(low));
            CustomEntityModels.reload(entities, tiles, manager);
            check(!CustomEntityModels.isActive() && tiles.get(TileEntityChest.class) == originalChest, "invalid shared part");
            check(low.opened == low.closed && high.opened == high.closed, "no leaked part streams");
        } finally {
            CustomEntityModels.reload(entities, tiles, null);
        }
    }

    @org.junit.Test
    public void restoresModelRenderersOnReload() throws Exception {
        ownership();
        Bootstrap.register();
        adapters();
        Path dir = Files.createTempDirectory("entity-packs");
        try {
            reload(dir);
        } finally {
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path path : files.sorted(Comparator.reverseOrder()).toArray(Path[]::new)) {
                    Files.delete(path);
                }
            }
        }
        Bootstrap.printToSYSOUT("EntityModelReloadTest OK");
    }
}

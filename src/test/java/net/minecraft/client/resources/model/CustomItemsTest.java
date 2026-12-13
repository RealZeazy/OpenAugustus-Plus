package net.minecraft.client.resources.model;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.stream.Stream;
import net.minecraft.client.resources.FolderResourcePack;
import net.minecraft.client.resources.SimpleReloadableResourceManager;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import org.junit.Test;

public final class CustomItemsTest {
   private static void put(Path root, String file, String text) throws IOException {
      Path path = root.resolve("assets/minecraft/" + file);
      Files.createDirectories(path.getParent());
      Files.write(path, text.getBytes(StandardCharsets.ISO_8859_1));
   }

   private static void check(boolean ok, String message) {
      if (!ok) {
         throw new AssertionError(message);
      }
   }

   @Test
   public void resolvesItemPropertiesByPack() throws Exception {
      Bootstrap.register();
      Path root = Files.createTempDirectory("cit");
      try {
         Path high = root.resolve("high");
         Path low = root.resolve("low");
         int id = Item.getIdFromItem(Items.apple);
         String base = "type=item\nitems=" + id + " " + Item.getIdFromItem(Items.carrot) + "\n";
         String path = "mcpatcher/cit/fruit.properties";
         put(low, path, base + "texture=low\nweight=800");
         put(high, path, base + "texture=high\nstackSize=2-8\nweight=5");
         put(low, "optifine/cit/fallback.properties", base + "texture=default\nweight=1");
         put(high, "optifine/cit/ench.properties", base + "enchantmentIDs=16\nenchantmentLevels=3\nweight=9\ntexture=ench");
         put(high, "mcpatcher/cit/only.properties", base + "weight=10\nnbt.display.Name=Test\ntexture=only");
         put(high, "mcpatcher/cit/armor.properties", "type=armor\nitems=" + id + "\ntexture=armor\n");
         put(high, "mcpatcher/cit/potion/normal/water.png", "");
         put(high, "mcpatcher/cit/potion/normal/water.properties", base + "weight=99\nstackSize=32\ntexture=explicit");
         put(high, "mcpatcher/cit/Potion/splash/heal.png", "");
         SimpleReloadableResourceManager manager = new SimpleReloadableResourceManager(new IMetadataSerializer());
         FolderResourcePack upper = new FolderResourcePack(high.toFile());
         FolderResourcePack lower = new FolderResourcePack(low.toFile());
         manager.reloadResources(Arrays.asList(lower, upper));
         CustomItems table = CustomItems.load(manager);
         ItemStack apple = new ItemStack(Items.apple, 2);
         CustomItemProperties selected = table.select(apple, 1);
         check(selected != null && selected.texture.equals("mcpatcher/cit/high"), "overridden rule");
         check(table.select(new ItemStack(Items.carrot, 3), 1) == selected, "multi-item rule baked more than once");
         check(table.select(apple, 3).name.equals("armor"), "armor bucket");
         apple.stackSize = 1;
         check(table.select(apple, 1).texture.equals("optifine/cit/default"), "stack not re-evaluated");
         apple.stackSize = 32;
         check(table.select(apple, 1).texture.endsWith("/explicit"), "inferred rule displaced explicit file");
         ItemStack potion = new ItemStack(Items.potionitem, 1, 16384 + 5);
         check(table.select(potion, 1).name.equals("heal"), "splash mask");
         apple.stackSize = 1;
         NBTTagCompound compound = new NBTTagCompound();
         NBTTagCompound tag = new NBTTagCompound();
         tag.setShort("id", (short)16);
         tag.setShort("lvl", (short)3);
         NBTTagList ench = new NBTTagList();
         ench.appendTag(tag);
         compound.setTag("ench", ench);
         apple.setTagCompound(compound);
         check(table.select(apple, 1).name.equals("ench"), "enchantment level");
         tag.setShort("lvl", (short)1);
         check(table.select(apple, 1).name.equals("fallback"), "stale enchantment");
         apple.setStackDisplayName("Test");
         check(table.select(apple, 1).name.equals("only"), "mutable NBT");
         manager.reloadResources(Arrays.asList(upper, lower));
         check(CustomItems.load(manager).select(apple, 1).texture.endsWith("/low"), "reverse pack order");
         manager.reloadResources(Collections.emptyList());
         check(CustomItems.load(manager).select(apple, 1) == null, "empty reload");
      } finally {
         Path[] paths;
         try (Stream<Path> all = Files.walk(root)) {
            paths = all.sorted(Comparator.reverseOrder()).toArray(Path[]::new);
         }
         for (Path path : paths) {
            Files.delete(path);
         }
      }
      Bootstrap.printToSYSOUT("CustomItemsTest OK");
   }
}

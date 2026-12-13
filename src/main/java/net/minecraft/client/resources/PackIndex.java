package net.minecraft.client.resources;

import java.io.File;
import java.io.IOException;
import java.nio.file.FileVisitOption;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;

/** File discovery for one resource manager generation, in fallback order (low to high). */
public final class PackIndex {
   private static final String ROOT = "assets/minecraft/";
   private static final String[] EMPTY = new String[0];
   private final List<IResourcePack> packs = new ArrayList<>();
   private final Map<IResourcePack, String[]> paths = new IdentityHashMap<>();

   PackIndex() {
   }

   PackIndex(PackIndex previous) {
      packs.addAll(previous.packs);
      paths.putAll(previous.paths);
   }

   public static IResourcePack[] activePacks(IResourceManager manager, ResourcePackRepository repository) {
      SimpleReloadableResourceManager loaded = SimpleReloadableResourceManager.loaded(manager);
      if (loaded != null) {
         return loaded.getPackIndex().getPacks();
      }
      return repository != null ? repository.getSelectedPacks() : new IResourcePack[0];
   }

   public static IResourcePack definingPack(IResourceManager manager, ResourcePackRepository repository, ResourceLocation location) {
      SimpleReloadableResourceManager loaded = SimpleReloadableResourceManager.loaded(manager);
      if (loaded != null) {
         return loaded.getDefiningPack(location);
      }
      if (repository == null) {
         return null;
      }
      IResourcePack[] selected = repository.getSelectedPacks();
      for (int i = selected.length - 1; i >= 0; i--) {
         if (selected[i].resourceExists(location)) {
            return selected[i];
         }
      }
      IResourcePack vanilla = repository.rprDefaultResourcePack;
      return vanilla != null && vanilla.resourceExists(location) ? vanilla : null;
   }

   public static boolean contains(IResourceManager manager, ResourceLocation location) {
      if (manager == null || location == null) {
         return false;
      }
      if (manager instanceof SimpleReloadableResourceManager) {
         return ((SimpleReloadableResourceManager)manager).getDefiningPack(location) != null;
      }
      try {
         IResource resource = manager.getResource(location);
         if (resource == null) {
            return false;
         }
         try (java.io.InputStream input = resource.getInputStream()) {
            return input != null;
         }
      } catch (IOException e) {
         return false;
      }
   }

   public static PackIndex current() {
      IResourceManager manager = Minecraft.getMinecraft().getResourceManager();
      return manager instanceof SimpleReloadableResourceManager
         ? ((SimpleReloadableResourceManager)manager).getPackIndex() : new PackIndex();
   }

   Set<String> add(IResourcePack pack) {
      if (pack instanceof DefaultResourcePack) {
         return pack.getResourceDomains();
      }

      List<String> names = new ArrayList<>();
      if (pack instanceof FileResourcePack) {
         paths.put(pack, EMPTY);
      }
      Set<String> domains;
      if (pack.getClass() == FileResourcePack.class) {
         domains = ((FileResourcePack)pack).getResourceDomains(name -> addName(names, name, true));
      } else {
         domains = pack.getResourceDomains();
         scan(pack, names, true);
      }
      packs.add(pack);
      paths.put(pack, names.toArray(EMPTY));
      return domains;
   }

   void closeRemovedArchives(PackIndex next) {
      for (IResourcePack pack : paths.keySet()) {
         if (pack instanceof FileResourcePack && !next.paths.containsKey(pack)) {
            try {
               ((FileResourcePack)pack).close();
            } catch (IOException e) {
               LogManager.getLogger().warn("Cannot close pack " + pack.getPackName(), e);
            }
         }
      }
   }

   public IResourcePack[] getPacks() {
      return packs.toArray(new IResourcePack[packs.size()]);
   }

   public String[] find(String prefix, String suffix) {
      return find(new String[]{prefix}, new String[]{suffix});
   }

   public String[] find(String[] prefixes, String[] suffixes) {
      Set<String> result = new LinkedHashSet<>();
      for (IResourcePack pack : packs) {
         Collections.addAll(result, find(pack, prefixes, suffixes, null));
      }
      return result.toArray(EMPTY);
   }

   public String[] find(IResourcePack pack, String prefix, String suffix, String[] defaults) {
      return find(pack, new String[]{prefix}, new String[]{suffix}, defaults);
   }

   public String[] find(IResourcePack pack, String[] prefixes, String[] suffixes, String[] defaults) {
      List<String> result = new ArrayList<>();
      if (pack instanceof DefaultResourcePack) {
         if (defaults != null) {
            for (String path : defaults) {
               if (pack.resourceExists(new ResourceLocation(path))) {
                  result.add(path);
               }
            }
         }
      } else {
         String[] names = paths.get(pack);
         for (String prefix : prefixes) {
            if (!isExtension(prefix)) {
               names = null;
               break;
            }
         }
         if (names == null) {
            List<String> other = new ArrayList<>();
            scan(pack, other, false);
            names = other.toArray(EMPTY);
         }
         for (String name : names) {
            if (matches(name, prefixes, suffixes)) {
               result.add(name);
            }
         }
      }
      return result.toArray(EMPTY);
   }

   private static boolean matches(String path, String[] prefixes, String[] suffixes) {
      for (String prefix : prefixes) {
         if (path.startsWith(prefix)) {
            for (String suffix : suffixes) {
               if (path.endsWith(suffix)) {
                  return true;
               }
            }
            return false;
         }
      }
      return false;
   }

   private static boolean isExtension(String path) {
      return path.startsWith("mcpatcher/") || path.startsWith("optifine/");
   }

   private static void addName(List<String> names, String entry, boolean extensionsOnly) {
      if (entry.startsWith(ROOT) && !entry.endsWith("/") && (!extensionsOnly
         || entry.startsWith("mcpatcher/", ROOT.length()) || entry.startsWith("optifine/", ROOT.length()))) {
         names.add(entry.substring(ROOT.length()));
      }
   }

   private static void scan(IResourcePack pack, List<String> names, boolean extensionsOnly) {
      if (!(pack instanceof AbstractResourcePack)) {
         return;
      }
      File file = ((AbstractResourcePack)pack).resourcePackFile;
      if (file == null) {
         return;
      }
      try {
         if (file.isDirectory()) {
            Path root = file.toPath().resolve(ROOT);
            if (!Files.isDirectory(root)) {
               return;
            }
            Files.walkFileTree(root, EnumSet.of(FileVisitOption.FOLLOW_LINKS), Integer.MAX_VALUE, new SimpleFileVisitor<Path>() {
               @Override
               public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes attrs) {
                  if (extensionsOnly && root.equals(dir.getParent()) && !isExtension(dir.getFileName() + "/")) {
                     return FileVisitResult.SKIP_SUBTREE;
                  }
                  return FileVisitResult.CONTINUE;
               }

               @Override
               public FileVisitResult visitFile(Path path, BasicFileAttributes attrs) {
                  if (attrs.isRegularFile()) {
                     names.add(root.relativize(path).toString().replace(File.separatorChar, '/'));
                  }
                  return FileVisitResult.CONTINUE;
               }

               @Override
               public FileVisitResult visitFileFailed(Path path, IOException error) {
                  return FileVisitResult.CONTINUE;
               }
            });
         } else if (file.isFile()) {
            try (ZipFile zip = new ZipFile(file)) {
               Enumeration<? extends ZipEntry> entries = zip.entries();
               while (entries.hasMoreElements()) {
                  addName(names, entries.nextElement().getName(), extensionsOnly);
               }
            }
         }
      } catch (IOException e) {
         LogManager.getLogger().warn("Cannot enumerate pack " + file, e);
      }
   }
}

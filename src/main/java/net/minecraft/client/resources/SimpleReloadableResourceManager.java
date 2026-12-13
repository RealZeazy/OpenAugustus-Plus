package net.minecraft.client.resources;

import com.google.common.base.Function;
import com.google.common.base.Joiner;
import com.google.common.collect.Iterables;
import com.google.common.collect.Lists;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class SimpleReloadableResourceManager implements IReloadableResourceManager {
   private static final Logger LOGGER = LogManager.getLogger();
   private static final Joiner joinerResourcePacks = Joiner.on(", ");
   private static final PackStack BEFORE_RELOAD = new PackStack();
   private final List<IResourceManagerReloadListener> reloadListeners = Lists.newArrayList();
   private final IMetadataSerializer rmMetadataSerializer;
   private volatile PackStack resources = BEFORE_RELOAD;

   private static final class PackStack {
      final PackIndex index;
      final Map<String, FallbackResourceManager> domains = new LinkedHashMap<>();
      final Set<String> names = Collections.unmodifiableSet(this.domains.keySet());

      PackStack() {
         this.index = new PackIndex();
      }

      PackStack(PackStack previous, IMetadataSerializer serializer) {
         this.index = new PackIndex(previous.index);
         previous.domains.forEach((name, manager) -> {
            FallbackResourceManager copy = new FallbackResourceManager(serializer);
            copy.resourcePacks.addAll(manager.resourcePacks);
            this.domains.put(name, copy);
         });
      }

      void add(IResourcePack pack, IMetadataSerializer serializer) {
         for (String domain : this.index.add(pack)) {
            this.domains.computeIfAbsent(domain, key -> new FallbackResourceManager(serializer)).addResourcePack(pack);
         }
      }
   }

   static SimpleReloadableResourceManager loaded(IResourceManager manager) {
      if (manager instanceof SimpleReloadableResourceManager) {
         SimpleReloadableResourceManager simple = (SimpleReloadableResourceManager)manager;
         if (simple.resources != BEFORE_RELOAD) {
            return simple;
         }
      }
      return null;
   }

   public PackIndex getPackIndex() {
      return this.resources.index;
   }

   public IResourcePack getDefiningPack(ResourceLocation location) {
      FallbackResourceManager manager = this.resources.domains.get(location.getResourceDomain());
      return manager == null ? null : manager.getDefiningPack(location);
   }

   public void reloadResourcePack(IResourcePack resourcePack) {
      PackStack next = new PackStack(this.resources, this.rmMetadataSerializer);
      try {
         next.add(resourcePack, this.rmMetadataSerializer);
      } catch (RuntimeException | Error e) {
         next.index.closeRemovedArchives(this.resources.index);
         throw e;
      }
      this.resources = next;
   }

   private void notifyReloadListeners() {
      for (IResourceManagerReloadListener listener : this.reloadListeners) {
         listener.onResourceManagerReload(this);
      }
   }

   @Override
   public List getAllResources(ResourceLocation location) throws IOException {
      IResourceManager resourceManager = this.resources.domains.get(location.getResourceDomain());
      if (resourceManager != null) {
         return resourceManager.getAllResources(location);
      } else {
         throw new FileNotFoundException(location.toString());
      }
   }

   @Override
   public IResource getResource(ResourceLocation location) throws IOException {
      IResourceManager resourceManager = this.resources.domains.get(location.getResourceDomain());
      if (resourceManager != null) {
         return resourceManager.getResource(location);
      } else {
         throw new FileNotFoundException(location.toString());
      }
   }

   @Override
   public Set getResourceDomains() {
      return this.resources.names;
   }

   @Override
   public void registerReloadListener(IResourceManagerReloadListener listener) {
      this.reloadListeners.add(listener);
      listener.onResourceManagerReload(this);
   }

   @Override
   public void reloadResources(List list) {
      PackStack previous = this.resources;
      PackStack next = new PackStack();
      LOGGER.info("Reloading ResourceManager: " + joinerResourcePacks.join(Iterables.transform(list, new SimpleReloadableResourceManager.TransformFunction(this))));
      try {
         for (IResourcePack pack : (Iterable<IResourcePack>)list) {
            next.add(pack, this.rmMetadataSerializer);
         }
      } catch (RuntimeException | Error e) {
         next.index.closeRemovedArchives(previous.index);
         throw e;
      }
      this.resources = next;
      try {
         this.notifyReloadListeners();
      } finally {
         previous.index.closeRemovedArchives(this.resources.index);
      }
   }

   public SimpleReloadableResourceManager(IMetadataSerializer metadataSerializer) {
      this.rmMetadataSerializer = metadataSerializer;
   }


   public static class TransformFunction implements Function {
      public final SimpleReloadableResourceManager resourceManager;

      public Object apply(Object obj) {
         return this.apply((IResourcePack)obj);
      }

      public String apply(IResourcePack resourcePack) {
         return resourcePack.getPackName();
      }

      public TransformFunction(SimpleReloadableResourceManager manager) {
         this.resourceManager = manager;
      }
   }
}

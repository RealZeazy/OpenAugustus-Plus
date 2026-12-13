package net.minecraft.client.resources;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import com.google.common.collect.Lists;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class FallbackResourceManager implements IResourceManager {
   private static final Logger logger = LogManager.getLogger();
   public final List resourcePacks = Lists.newArrayList();
   private final IMetadataSerializer frmMetadataSerializer;

   public InputStream getInputStream(ResourceLocation location, IResourcePack resourcePack) throws IOException {
      InputStream inputStream = resourcePack.getInputStream(location);
      return (InputStream)(logger.isDebugEnabled() ? new FallbackResourceManager.InputStreamLeakedResourceLogger(inputStream, location, resourcePack.getPackName()) : inputStream);
   }

   public void addResourcePack(IResourcePack resourcePack) {
      this.resourcePacks.add(resourcePack);
   }

   public static ResourceLocation getLocationMcmeta(ResourceLocation location) {
      return new ResourceLocation(location.getResourceDomain(), location.getResourcePath() + ".mcmeta");
   }

   public FallbackResourceManager(IMetadataSerializer metadataSerializer) {
      this.frmMetadataSerializer = metadataSerializer;
   }

   @Override
   public Set getResourceDomains() {
      return null;
   }

   public static Logger accessLogger() {
      return logger;
   }

   @Override
   public List getAllResources(ResourceLocation location) throws IOException {
      List<IResource> result = new ArrayList<>();
      ResourceLocation metadata = getLocationMcmeta(location);
      try {
         for (IResourcePack pack : (Iterable<IResourcePack>)this.resourcePacks) {
            if (pack.resourceExists(location)) {
               result.add(this.open(location, pack, pack.resourceExists(metadata) ? pack : null));
            }
         }
      } catch (IOException | RuntimeException e) {
         for (IResource resource : result) {
            try {
               resource.getInputStream().close();
            } catch (IOException closeError) {
               e.addSuppressed(closeError);
            }
         }
         throw e;
      }
      if (result.isEmpty()) {
         throw new FileNotFoundException(location.toString());
      }
      return result;
   }

   private IResource open(ResourceLocation location, IResourcePack pack, IResourcePack metadata) throws IOException {
      return new SimpleResource(pack.getPackName(), location, this.getInputStream(location, pack), null, this.frmMetadataSerializer, metadata);
   }

   IResourcePack getDefiningPack(ResourceLocation location) {
      for (int i = this.resourcePacks.size() - 1; i >= 0; i--) {
         IResourcePack pack = (IResourcePack)this.resourcePacks.get(i);
         if (pack.resourceExists(location)) {
            return pack;
         }
      }
      return null;
   }

   @Override
   public IResource getResource(ResourceLocation location) throws IOException {
      ResourceLocation metadata = getLocationMcmeta(location);
      IResourcePack overlay = null;
      for (int i = this.resourcePacks.size() - 1; i >= 0; i--) {
         IResourcePack pack = (IResourcePack)this.resourcePacks.get(i);
         if (overlay == null && pack.resourceExists(metadata)) {
            overlay = pack;
         }
         if (pack.resourceExists(location)) {
            return this.open(location, pack, overlay);
         }
      }
      throw new FileNotFoundException(location.toString());
   }

   public static class InputStreamLeakedResourceLogger extends InputStream {
      private final InputStream inputStream;
      private final String message;
      private boolean isClosed = false;

      public InputStreamLeakedResourceLogger(InputStream in, ResourceLocation location, String str) {
         this.inputStream = in;
         ByteArrayOutputStream byteArrayOutputStream = new ByteArrayOutputStream();
         new Exception().printStackTrace(new PrintStream(byteArrayOutputStream));
         this.message = "Leaked resource: '" + location + "' loaded from pack: '" + str + "'\n" + byteArrayOutputStream;
      }

      @Override
      public void finalize() throws Throwable {
         if (!this.isClosed) {
            FallbackResourceManager.accessLogger().warn(this.message);
         }

         super.finalize();
      }

      @Override
      public int read() throws IOException {
         return this.inputStream.read();
      }

      @Override
      public int read(byte[] bytes, int offset, int length) throws IOException {
         return this.inputStream.read(bytes, offset, length);
      }

      @Override
      public void close() throws IOException {
         this.inputStream.close();
         this.isClosed = true;
      }
   }
}

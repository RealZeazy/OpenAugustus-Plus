package net.minecraft.client.resources;

import com.google.common.collect.Maps;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import net.minecraft.client.resources.data.IMetadataSection;
import net.minecraft.client.resources.data.IMetadataSerializer;
import net.minecraft.util.ResourceLocation;

public class SimpleResource implements IResource {
   private Map<String, IMetadataSection> mapMetadataSections;
   private final IResourcePack metadataPack;
   private final String resourcePackName;
   private final ResourceLocation srResourceLocation;
   private final InputStream resourceInputStream;
   private final InputStream mcmetaInputStream;
   private final IMetadataSerializer srMetadataSerializer;
   private boolean mcmetaJsonChecked;
   private JsonObject mcmetaJson;

   @Override
   public synchronized IMetadataSection getMetadata(String str) {
      if (!this.hasMetadata()) {
         return null;
      }
      if (!this.mcmetaJsonChecked) {
         // PNG readers may already have closed the image stream. Only open its sidecar on demand.
         try (InputStream input = this.metadataPack == null ? this.mcmetaInputStream
                 : this.metadataPack.getInputStream(FallbackResourceManager.getLocationMcmeta(this.srResourceLocation))) {
            BufferedReader reader = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
            this.mcmetaJson = new JsonParser().parse(reader).getAsJsonObject();
         } catch (IOException e) {
            throw new UncheckedIOException(e);
         }
         this.mcmetaJsonChecked = true;
         this.mapMetadataSections = Maps.newHashMap();
      }
      if (!this.mapMetadataSections.containsKey(str)) {
         this.mapMetadataSections.put(str, this.srMetadataSerializer.parseMetadataSection(str, this.mcmetaJson));
      }
      return this.mapMetadataSections.get(str);
   }

   @Override
   public ResourceLocation getResourceLocation() {
      return this.srResourceLocation;
   }

   @Override
   public int hashCode() {
      return 31 * (this.resourcePackName != null ? this.resourcePackName.hashCode() : 0) + (this.srResourceLocation != null ? this.srResourceLocation.hashCode() : 0);
   }

   public SimpleResource(String str, ResourceLocation location, InputStream in, InputStream in2, IMetadataSerializer metadataSerializer) {
      this(str, location, in, in2, metadataSerializer, null);
   }

   SimpleResource(String str, ResourceLocation location, InputStream in, InputStream in2, IMetadataSerializer metadataSerializer, IResourcePack metadataPack) {
      this.metadataPack = metadataPack;
      this.resourcePackName = str;
      this.srResourceLocation = location;
      this.resourceInputStream = in;
      this.mcmetaInputStream = in2;
      this.srMetadataSerializer = metadataSerializer;
   }

   @Override
   public boolean hasMetadata() {
      return this.metadataPack != null || this.mcmetaInputStream != null;
   }

   @Override
   public boolean equals(Object obj) {
      if (this == obj) {
         return true;
      } else if (!(obj instanceof SimpleResource)) {
         return false;
      } else {
         SimpleResource simpleResource = (SimpleResource)obj;
         if (this.srResourceLocation != null) {
            if (!this.srResourceLocation.equals(simpleResource.srResourceLocation)) {
               return false;
            }
         } else if (simpleResource.srResourceLocation != null) {
            return false;
         }

         if (this.resourcePackName != null) {
            if (!this.resourcePackName.equals(simpleResource.resourcePackName)) {
               return false;
            }
         } else if (simpleResource.resourcePackName != null) {
            return false;
         }

         return true;
      }
   }

   @Override
   public String getResourcePackName() {
      return this.resourcePackName;
   }

   @Override
   public InputStream getInputStream() {
      return this.resourceInputStream;
   }
}

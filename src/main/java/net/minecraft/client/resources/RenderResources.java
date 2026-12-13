package net.minecraft.client.resources;

import java.io.IOException;
import java.io.InputStream;
import java.util.StringJoiner;
import net.minecraft.client.Minecraft;
import net.minecraft.util.ResourceLocation;

public final class RenderResources {

   private RenderResources() {
   }

   public static IResourcePack getDefiningResourcePack(ResourceLocation location) {
      Minecraft client = Minecraft.getMinecraft();
      return PackIndex.definingPack(client.getResourceManager(), client.getResourcePackRepository(), location);
   }

   public static InputStream getResourceStream(ResourceLocation location) throws IOException {
      return getResourceStream(Minecraft.getMinecraft().getResourceManager(), location);
   }

   public static InputStream getResourceStream(IResourceManager resourceManager, ResourceLocation location) throws IOException {
      IResource resource = resourceManager.getResource(location);
      return resource == null ? null : resource.getInputStream();
   }

   public static boolean isFromDefaultResourcePack(ResourceLocation location) {
      IResourcePack source = getDefiningResourcePack(location);
      return source != null && source == getDefaultResourcePack();
   }

   public static boolean hasResource(ResourceLocation location) {
      return location != null && getDefiningResourcePack(location) != null;
   }

   public static boolean hasResource(IResourceManager resourceManager, ResourceLocation location) {
      return PackIndex.contains(resourceManager, location);
   }

   public static IResourcePack getDefaultResourcePack() {
      Minecraft client = Minecraft.getMinecraft();
      if (client.mcDefaultResourcePack != null) {
         return client.mcDefaultResourcePack;
      }
      ResourcePackRepository repository = client.getResourcePackRepository();
      return repository == null ? null : repository.rprDefaultResourcePack;
   }

   public static IResourcePack[] getResourcePacks() {
      Minecraft client = Minecraft.getMinecraft();
      return PackIndex.activePacks(client.getResourceManager(), client.getResourcePackRepository());
   }

   public static String getResourcePackNames() {
      IResourcePack[] packs = getResourcePacks();
      if (packs.length == 0) {
         IResourcePack defaults = getDefaultResourcePack();
         return defaults == null ? "" : defaults.getPackName();
      }
      StringJoiner names = new StringJoiner(", ");
      for (IResourcePack pack : packs) {
         names.add(pack.getPackName());
      }
      return names.toString();
   }
}

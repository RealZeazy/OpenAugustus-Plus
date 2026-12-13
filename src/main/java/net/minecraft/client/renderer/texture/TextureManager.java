package net.minecraft.client.renderer.texture;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import java.io.IOException;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map.Entry;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Callable;
import net.augustus.cosmetics.MoreCosmeticsBootstrap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.shader.ShaderTextures;
import net.minecraft.client.resources.CustomGuis;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.IResourceManagerReloadListener;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.resources.RenderResources;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.crash.CrashReport;
import net.minecraft.crash.CrashReportCategory;
import net.minecraft.util.ReportedException;
import net.minecraft.util.ResourceLocation;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class TextureManager implements IResourceManagerReloadListener, ITickable {
   private static final Logger LOGGER = LogManager.getLogger();
   private final Map mapTextureObjects = Maps.newHashMap();
   private final List listTickables = Lists.newArrayList();
   private final Map mapTextureCounters = Maps.newHashMap();
   private IResourceManager theResourceManager;
   private ITextureObject boundTexture;
   private ResourceLocation boundTextureLocation;

   public void deleteTexture(ResourceLocation location) {
      ITextureObject removed = (ITextureObject)this.mapTextureObjects.remove(location);
      if (removed != null) {
         this.invalidate(location);
         if (!this.mapTextureObjects.containsValue(removed)) {
            this.release(removed);
         }
      }
   }

   private void invalidate(ResourceLocation location) {
      if (location.equals(this.boundTextureLocation)) {
         this.boundTexture = null;
         this.boundTextureLocation = null;
      }
      TextureAnimations.invalidate(location);
   }

   private void release(ITextureObject texture) {
      if (texture == this.boundTexture) {
         this.boundTexture = null;
         this.boundTextureLocation = null;
      }
      this.listTickables.remove(texture);
      if (texture instanceof AbstractTexture && !TextureUtil.isMissingTexture(texture)) {
         ((AbstractTexture)texture).deleteGlTexture();
      } else if (!(texture instanceof AbstractTexture)) {
         TextureUtil.deleteTexture(texture.getGlTextureId());
      }
   }

   public void bindTexture(ResourceLocation location) {
      this.bindTexture(location, true);
   }

   public ITextureObject getBoundTexture() {
      return this.boundTexture;
   }

   public boolean loadTickableTexture(ResourceLocation location, ITickableTextureObject tickableTextureObject) {
      if (this.loadTexture(location, tickableTextureObject)) {
         if (!this.listTickables.contains(tickableTextureObject)) {
            this.listTickables.add(tickableTextureObject);
         }
         return true;
      } else {
         return false;
      }
   }

   @Override
   public void tick() {
      MoreCosmeticsBootstrap.tick();

      for (Object obj : this.listTickables) {
         ((ITickable)obj).tick();
      }
      TextureAnimations.updateAnimations();
   }

   public void bindTexture(ResourceLocation location, boolean flag) {
      if (VideoSettings.current().ofRandomEntities) {
         location = RandomEntities.getTextureLocation(location);
      }

      if (VideoSettings.current().ofCustomGuis) {
         location = CustomGuis.getTextureLocation(location);
      }

      Object obj = (ITextureObject)this.mapTextureObjects.get(location);
      if (obj == null) {
         obj = new SimpleTexture(location, flag);
         if (!this.loadTexture(location, (ITextureObject)obj)) {
            obj = TextureUtil.getMissingTexture();
         }
      }
      if (EmissiveTextures.isActive()) {
         obj = EmissiveTextures.getEmissiveTexture((ITextureObject)obj, this.mapTextureObjects);
      }

      if (ShaderPipeline.shaderPackLoaded) {
         ShaderTextures.bindTexture((ITextureObject)obj);
      } else {
         TextureUtil.bindTexture(((ITextureObject)obj).getGlTextureId());
      }

      this.boundTexture = (ITextureObject)obj;
      this.boundTextureLocation = location;
   }

   public ResourceLocation getDynamicTextureLocation(String str, DynamicTexture dynamicTexture) {
      Integer num = (Integer)this.mapTextureCounters.get(str);
      if (num == null) {
         num = 1;
      } else {
         num = num + 1;
      }

      this.mapTextureCounters.put(str, num);
      ResourceLocation location = new ResourceLocation(String.format("dynamic/%s_%d", str, num));
      this.loadTexture(location, dynamicTexture);
      return location;
   }

   public TextureManager(IResourceManager resourceManager) {
      this.theResourceManager = resourceManager;
   }

   ITextureObject getOrLoadTexture(ResourceLocation location) {
      ITextureObject texture = this.getTexture(location);
      if (texture != null) {
         return texture;
      }
      if (!PackIndex.contains(this.theResourceManager, location)) {
         return null;
      }
      SimpleTexture simple = new SimpleTexture(location, true);
      return this.loadTexture(location, simple) ? simple : null;
   }

   public ITextureObject getTexture(ResourceLocation location) {
      return (ITextureObject)this.mapTextureObjects.get(location);
   }

   public ResourceLocation getBoundTextureLocation() {
      return this.boundTextureLocation;
   }

   public boolean loadTexture(ResourceLocation location, ITextureObject textureObject) {
      boolean flag = true;
      Object obj = textureObject;

      try {
         textureObject.loadTexture(this.theResourceManager);
      } catch (IOException e) {
         LOGGER.warn("Failed to load texture: " + location, e);
         obj = TextureUtil.getMissingTexture();
         flag = false;
      } catch (Throwable e2) {
         CrashReport crashReport = CrashReport.makeCrashReport(e2, "Registering texture");
         CrashReportCategory crashReportCategory = crashReport.makeCategory("Resource location being registered");
         crashReportCategory.addCrashSection("Resource location", location);
         crashReportCategory.addCrashSectionCallable("Texture object class", new TextureManager.ValueCallable(this, textureObject));
         throw new ReportedException(crashReport);
      }

      ITextureObject old = (ITextureObject)this.mapTextureObjects.put(location, obj);
      if (old != null) {
         this.invalidate(location);
      }
      if (old != null && old != obj && !this.mapTextureObjects.containsValue(old)) {
         this.release(old);
      }
      return flag;
   }

   public void reloadBannerTextures() {
      for (Object obj : new HashSet(this.mapTextureObjects.entrySet())) {
         Entry entry = (Entry)obj;
         ResourceLocation key = (ResourceLocation)entry.getKey();
         ITextureObject value = (ITextureObject)entry.getValue();
         if (value instanceof LayeredColorMaskTexture) {
            this.loadTexture(key, value);
         }
      }
   }

   @Override
   public void onResourceManagerReload(IResourceManager resourceManager) {
      RenderLog.debug("*** Reloading textures ***");
      if (Minecraft.getMinecraft() != null) {
         RenderLog.log("Resource packs: " + RenderResources.getResourcePackNames());
      }
      this.theResourceManager = resourceManager;
      TextureAnimations.reset();
      SmartAnimations.resetTexturesRendered();
      this.boundTexture = null;
      this.boundTextureLocation = null;
      Set<ITextureObject> removed = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());
      Iterator<Entry<ResourceLocation, ITextureObject>> it = this.mapTextureObjects.entrySet().iterator();
      while (it.hasNext()) {
         Entry<ResourceLocation, ITextureObject> entry = it.next();
         ResourceLocation location = entry.getKey();
         String path = location.getResourcePath();
         if (TextureUtil.isMissingTexture((ITextureObject)entry.getValue()) || path.startsWith("mcpatcher/") || path.startsWith("optifine/")
            || EmissiveTextures.isEmissive(location)) {
            removed.add(entry.getValue());
            it.remove();
         }
      }
      for (Object retained : this.mapTextureObjects.values()) {
         removed.remove(retained);
      }
      for (ITextureObject texture : removed) {
         this.release(texture);
      }
      EmissiveTextures.update(resourceManager);
      for (Object obj : Lists.newArrayList(this.mapTextureObjects.entrySet())) {
         Entry entry = (Entry)obj;
         this.loadTexture((ResourceLocation)entry.getKey(), (ITextureObject)entry.getValue());
      }
   }

   public static class ValueCallable implements Callable {
      public final ITextureObject textureObject;
      public final TextureManager textureManager;

      public String getTextureObjectClassName() throws Exception {
         return this.textureObject.getClass().getName();
      }

      public ValueCallable(TextureManager textureManager2, ITextureObject textureObject2) {
         this.textureManager = textureManager2;
         this.textureObject = textureObject2;
      }

      @Override
      public Object call() throws Exception {
         return this.getTextureObjectClassName();
      }
   }
}

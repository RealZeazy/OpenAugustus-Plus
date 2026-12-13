package net.minecraft.client.renderer.entity.model;

import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.entity.Render;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.entity.model.anim.ModelResolver;
import net.minecraft.client.renderer.entity.model.anim.ModelUpdater;
import net.minecraft.client.renderer.tileentity.TileEntityRendererDispatcher;
import net.minecraft.client.renderer.tileentity.TileEntitySkullRenderer;
import net.minecraft.client.renderer.tileentity.TileEntitySpecialRenderer;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.client.resources.PackIndex;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.tileentity.TileEntitySkull;
import net.minecraft.util.ResourceLocation;

public class CustomEntityModels {
   private static final RendererOverrides<Render> entities = new RendererOverrides<>();
   private static final RendererOverrides<TileEntitySpecialRenderer> tiles = new RendererOverrides<>();
   private static final List<ModelRenderer> parts = new ArrayList<>();
   private static volatile Thread loadingThread;
   private static boolean active;

   public static boolean isActive() {
      return active;
   }

   static boolean isCurrent(IEntityRenderer renderer) {
      Class<?> type = renderer.getEntityClass();
      return entities.owns(type, renderer) || tiles.owns(type, renderer);
   }

   public static void trackPart(ModelRenderer part) {
      if (loadingThread == Thread.currentThread()) {
         parts.add(part);
      }
   }

   public static void update() {
      RenderManager manager = Minecraft.getMinecraft().getRenderManager();
      TileEntityRendererDispatcher dispatcher = TileEntityRendererDispatcher.instance;
      reload(manager == null ? null : manager.getEntityRenderMap(), dispatcher == null ? null : dispatcher.mapSpecialRenderers,
            VideoSettings.current().ofCustomEntityModels ? Minecraft.getMinecraft().getResourceManager() : null);
   }

   static void reload(Map<Class<?>, Render> entityMap, Map<Class<?>, TileEntitySpecialRenderer> tileMap, IResourceManager resources) {
      active = false;
      boolean restoreSkull = tiles.owns(TileEntitySkull.class, TileEntitySkullRenderer.instance);
      entities.restore();
      tiles.restore();
      if (restoreSkull) {
         Object skull = tileMap == null ? null : tileMap.get(TileEntitySkull.class);
         TileEntitySkullRenderer.instance = skull instanceof TileEntitySkullRenderer ? (TileEntitySkullRenderer)skull : null;
      }
      for (ModelRenderer part : parts) {
         part.releaseDisplayList();
      }
      parts.clear();
      if (resources == null || entityMap == null || tileMap == null) {
         return;
      }

      CustomEntityModelParser.Parts templates = new CustomEntityModelParser.Parts(resources);
      // Registry order matters: a wool layer extends the sheep and both chest sizes share a renderer.
      for (String name : CustomModelRegistry.getModelNames()) {
         ResourceLocation location = new ResourceLocation("optifine/cem/" + name + ".jem");
         if (!PackIndex.contains(resources, location)) {
            continue;
         }
         int firstPart = parts.size();
         boolean installed = false;
         try {
            loadingThread = Thread.currentThread();
            JsonObject json = CustomEntityModelParser.loadJson(resources, location);
            if (json == null) {
               continue;
            }
            CustomEntityRenderer model = CustomEntityModelParser.parseEntityRender(json, location.getResourcePath(), templates);
            ModelAdapter adapter = CustomModelRegistry.getModelAdapter(model.getName());
            if (adapter == null || adapter.getEntityClass() == null) {
               throw new JsonParseException("Unknown model: " + model.getName());
            }
            IEntityRenderer renderer = makeRenderer(adapter, model);
            if (renderer == null) {
               continue;
            }
            Class<?> type = adapter.getEntityClass();
            renderer.setEntityClass(type);
            if (renderer instanceof Render) {
               entities.put(entityMap, type, (Render)renderer);
            } else if (renderer instanceof TileEntitySpecialRenderer) {
               tiles.put(tileMap, type, (TileEntitySpecialRenderer)renderer);
            } else {
               throw new JsonParseException("Unknown renderer: " + renderer.getClass().getName());
            }
            installed = true;
            active = true;
         } catch (Exception e) {
            RenderLog.warn("Custom model " + location + ": " + e);
         } finally {
            loadingThread = null;
            if (!installed) {
               parts.subList(firstPart, parts.size()).clear();
            }
         }
      }
   }

   private static IEntityRenderer makeRenderer(ModelAdapter adapter, CustomEntityRenderer definition) {
      ModelBase model = adapter.makeModel();
      if (model == null) {
         return null;
      }
      CustomModelRenderer[] changes = definition.getCustomModelRenderers();
      ModelResolver resolver = new ModelResolver(adapter, model, changes);
      Set<ModelRenderer> originalParts = null;
      for (CustomModelRenderer change : changes) {
         ModelRenderer parent = adapter.getModelRenderer(model, change.getModelPart());
         if (parent == null) {
            throw new JsonParseException("Model part not found: " + change.getModelPart());
         }
         if (!change.isAttach()) {
            if (parent.cubeList != null) {
               parent.cubeList.clear();
            }
            if (parent.spriteList != null) {
               parent.spriteList.clear();
            }
            if (parent.childModels != null && !parent.childModels.isEmpty()) {
               if (originalParts == null) {
                  originalParts = Collections.newSetFromMap(new IdentityHashMap<>());
                  Collections.addAll(originalParts, adapter.getModelRenderers(model));
               }
               parent.childModels.retainAll(originalParts);
            }
         }
         ModelRenderer child = change.getModelRenderer();
         parent.addChild(child);
         ModelUpdater updater = change.getModelUpdater();
         if (updater != null) {
            resolver.setThisModelRenderer(child);
            resolver.setPartModelRenderer(parent);
            if (!updater.initialize(resolver)) {
               return null;
            }
            child.setModelUpdater(updater);
         }
      }

      float shadow = definition.getShadowSize();
      IEntityRenderer renderer = adapter.makeEntityRender(model, shadow < 0.0F ? adapter.getShadowSize() : shadow);
      if (renderer == null) {
         throw new JsonParseException("Missing renderer: " + adapter.getName());
      }
      if (definition.getTextureLocation() != null) {
         renderer.setLocationTextureCustom(definition.getTextureLocation());
      }
      return renderer;
   }
}

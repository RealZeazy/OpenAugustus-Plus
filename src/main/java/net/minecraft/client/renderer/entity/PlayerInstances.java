package net.minecraft.client.renderer.entity;

import net.augustus.ClientManagers;
import net.augustus.cosmetics.render.CosmeticLayerRenderer;
import net.augustus.events.EventEntityColor;
import net.augustus.events.EventItemGlint;
import net.augustus.events.EventManager;
import net.augustus.events.EventRenderEntity;
import net.augustus.events.listeners.EntityColorListener;
import net.augustus.events.listeners.RenderEntityListener;
import net.augustus.modules.misc.helper.EventWarmupDummyModule;
import net.augustus.modules.render.EntityColor;
import net.augustus.settings.options.BlurItemOption;
import net.augustus.settings.options.ShadowItemOption;
import net.augustus.utils.render.BlurShadowManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.model.ModelArmorStand;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelVillager;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderCounters;
import net.minecraft.client.renderer.entity.cosmetic.PlayerConfiguration;
import net.minecraft.client.renderer.entity.cosmetic.PlayerConfigurations;
import net.minecraft.client.renderer.entity.cosmetic.PlayerItemsLayer;
import net.minecraft.client.renderer.entity.layers.LayerArrow;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerCape;
import net.minecraft.client.renderer.entity.layers.LayerCustomHead;
import net.minecraft.client.renderer.entity.layers.LayerDeadmau5Head;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.model.CustomEntityModels;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.texture.EmissiveTextures;
import net.minecraft.client.resources.ResourcePackRepository;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EnumPlayerModelParts;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.ResourceLocation;

final class PlayerInstances {
   private static final Class<?>[] LAYERS = {
      LayerBipedArmor.class, LayerHeldItem.class, LayerArrow.class, LayerDeadmau5Head.class,
      LayerCape.class, LayerCustomHead.class, PlayerItemsLayer.class
   };
   // PlayerCosmeticRenderer replaces LayerCape and prepends its own wrapper at startup.
   private static final Class<?>[] COSMETIC_LAYERS = {
      CosmeticLayerRenderer.class, LayerBipedArmor.class, LayerHeldItem.class, LayerArrow.class,
      LayerDeadmau5Head.class, LayerCustomHead.class, PlayerItemsLayer.class
   };
   private final PlayerBatch batch = new PlayerBatch();
   private final HeldItemMeshes items = new HeldItemMeshes();
   private final PlayerPose pose = new PlayerPose();
   private RenderManager manager;
   private Entity recordingName;
   private boolean pending;

   // The world warmup installs empty callbacks for all three events, even in an unmodified scene.
   static boolean requiresBarrier(Class<?> type, int event) {
      return type != EventWarmupDummyModule.class && !(event == EventEntityColor.ID && type == EntityColor.class);
   }

   static boolean requiresBarrier(Object listener, int event, EntityLivingBase entity) {
      return requiresBarrier(listener.getClass(), event) && (event != EventRenderEntity.ID
         || !(listener instanceof RenderEntityListener) || ((RenderEntityListener)listener).needsImmediateRender(entity));
   }

   private static boolean immediate(int event) {
      return immediate(event, null);
   }

   private static boolean immediate(int event, EntityLivingBase entity) {
      Object[] listeners = EventManager.getEventBus().getSubscribers(event);
      if (listeners != null) {
         for (Object listener : listeners) {
            if (requiresBarrier(listener, event, entity)) return true;
         }
      }
      return false;
   }

   void begin(RenderManager manager) {
      if (this.manager != null || ShaderPipeline.shaderPackLoaded || ShaderPipeline.isShadowPass
         || !OpenGlHelper.vboSupported || !VideoSettings.current().useVbo || VideoSettings.isMultiTexture()
         || CustomEntityModels.isActive() || EmissiveTextures.isActive() || RendererLivingEntity.ANIMATE_MODEL_LIVING
         || manager.isDebugBoundingBox() || manager.renderEngine == null || manager.options == null
         || ClientManagers.moduleManager.chams.isToggled() || ClientManagers.moduleManager.brightPlayers.isToggled()
         || ClientManagers.moduleManager.nameTags.isToggled() || ClientManagers.moduleManager.freelook.isToggled()
         || ClientManagers.moduleManager.child.isToggled() || ClientManagers.moduleManager.customGlint.isToggled()
         || ClientManagers.moduleManager.noArmorOverlay.isToggled() || BlurShadowManager.isInRenderPass()
         || immediate(EventEntityColor.ID)) {
         return;
      }
      ResourcePackRepository packs = Minecraft.getMinecraft().getResourcePackRepository();
      if (packs.getResourcePackInstance() != null || !packs.getRepositoryEntries().isEmpty()) return;
      if (!this.batch.current()) this.items.release(false);
      if (this.batch.begin()) this.manager = manager;
   }

   boolean active(RenderManager manager) {
      return this.manager == manager;
   }

   enum Submission { QUEUED, OPAQUE, BARRIER }

   Submission record(Entity entity, double x, double y, double z, float partial, int light) {
      Class<?> type = entity.getClass();
      if (type != EntityOtherPlayerMP.class && type != EntityArmorStand.class && type != EntityVillager.class) return Submission.BARRIER;
      if (entity.isBurning() || entity.canRenderOnFire() || entity.isRiding() || entity.isSneaking() || entity == this.manager.livingPlayer
         || immediate(EventRenderEntity.ID, (EntityLivingBase)entity) || immediate(EventEntityColor.ID)) return Submission.BARRIER;
      if (entity instanceof EntityArmorStand) {
         return this.recordLabel((EntityArmorStand)entity, x, y, z, partial, light);
      }
      if (entity.isInvisible() || this.manager.options.entityShadows && this.manager.isRenderShadow()
         && this.manager.getDistanceToCamera(entity.posX, entity.posY, entity.posZ) < 256) return Submission.BARRIER;
      if (type == EntityVillager.class) {
         return this.ordinaryVillager((EntityVillager)entity) ? opaqueFallback() : Submission.BARRIER;
      }
      AbstractClientPlayer player = (AbstractClientPlayer)entity;
      if (player.isChild() || player.deathTime != 0 || player.isSpectator() || player.isPlayerSleeping()
         || player.getArrowCountInEntity() != 0 || player.fishEntity != null || player.getItemInUse() != null
         || ClientManagers.moduleManager.modelRenderer.shouldRenderCustomModel(player)) return Submission.BARRIER;
      Render render = this.manager.getEntityRenderObject(player);
      if (render == null || render.getClass() != RenderPlayer.class || render.getLocationTextureCustom() != null) return Submission.BARRIER;
      RenderPlayer renderer = (RenderPlayer)render;
      if (!standard(renderer, player)) return Submission.BARRIER;
      ResourceLocation skin = renderer.getEntityTexture(player);
      if (skin == null) return Submission.BARRIER;
      ItemStack stack = player.getHeldItem();
      PlayerMesh held = null;
      if (stack != null) {
         if (ClientManagers.moduleManager.blur.isToggled() && BlurItemOption.ITEMS_IN_HAND.isSelected()
            || ClientManagers.moduleManager.shadow.isToggled() && ShadowItemOption.ITEMS_IN_HAND.isSelected()
            || stack.hasEffect() && immediate(EventItemGlint.ID)) return Submission.BARRIER;
         IBakedModel model = HeldItemMeshes.ordinaryModel(Minecraft.getMinecraft().getRenderItem(), stack);
         if (model == null) {
            if (RenderCounters.ENABLED) RenderCounters.specialItems++;
            return Submission.BARRIER;
         }
         held = this.items.get(model, stack);
         if (held == null) {
            if (RenderCounters.ENABLED) RenderCounters.meshMisses++;
            return opaqueFallback();
         }
      }
      // Nothing above this boundary dispatches a colour or render event. Failure can still fall through once.
      this.prepareLight(light);
      this.pose.record(this.batch, renderer, player, skin, held, x, y, z, partial, light);
      return this.recordName(player, renderer, x, y, z, partial);
   }

   private static Submission opaqueFallback() {
      return GlStateManager.isDepthEnabled() && GlStateManager.isDepthMaskEnabled()
         && GlStateManager.getDepthFunc() == org.lwjgl.opengl.GL11.GL_LEQUAL ? Submission.OPAQUE : Submission.BARRIER;
   }

   private boolean ordinaryVillager(EntityVillager villager) {
      if (villager.getLeashedToEntity() != null || villager.getCurrentArmor(3) != null
         || villager.deathTime != 0 || villager.hurtTime != 0) return false;
      Render render = this.manager.getEntityRenderObject(villager);
      if (render == null || render.getClass() != RenderVillager.class || render.getLocationTextureCustom() != null) return false;
      RenderVillager renderer = (RenderVillager)render;
      return renderer.mainModel.getClass() == ModelVillager.class && renderer.layerRenderers.size() == 1
         && renderer.layerRenderers.get(0).getClass() == LayerCustomHead.class;
   }

   private Submission recordLabel(EntityArmorStand stand, double x, double y, double z, float partial, int light) {
      if (!stand.isInvisible() || !stand.isInvisibleToPlayer(Minecraft.getMinecraft().thePlayer)
         || !stand.getAlwaysRenderNameTag() || ClientManagers.moduleManager.antiInvisibles.isToggled()
         || stand.hurtTime != 0 || stand.deathTime != 0) return Submission.BARRIER;
      for (ItemStack equipment : stand.getInventory()) {
         if (equipment != null) return Submission.BARRIER;
      }
      Render render = this.manager.getEntityRenderObject(stand);
      if (render == null || render.getClass() != ArmorStandRenderer.class || render.getLocationTextureCustom() != null) return Submission.BARRIER;
      ArmorStandRenderer renderer = (ArmorStandRenderer)render;
      if (renderer.mainModel.getClass() != ModelArmorStand.class || renderer.layerRenderers.size() != 3
         || renderer.layerRenderers.get(0).getClass() != ArmorStandRenderer.DefaultLayerBipedArmor.class
         || renderer.layerRenderers.get(1).getClass() != LayerHeldItem.class
         || renderer.layerRenderers.get(2).getClass() != LayerCustomHead.class) return Submission.BARRIER;

      renderer.setRenderOutlines(false);
      this.prepareLight(light);
      for (int i = 0; i <= renderer.layerRenderers.size(); ++i) {
         EntityColorListener.onEntityColor(stand, 1, 0, 0, 0.3F);
      }
      return this.recordName(stand, renderer, x, y, z, partial);
   }

   private void prepareLight(int light) {
      OpenGlHelper.lastBrightnessX = light & 65535;
      OpenGlHelper.lastBrightnessY = light >>> 16;
      this.pending = true;
   }

   private Submission recordName(EntityLivingBase entity, RendererLivingEntity renderer, double x, double y, double z, float partial) {
      RenderEntityListener.onRenderEntity(entity, renderer, partial, x, y, z);
      this.recordingName = entity;
      try {
         renderer.renderName(entity, x, y, z);
      } finally {
         this.recordingName = null;
      }
      return Submission.QUEUED;
   }

   private static boolean standard(RenderPlayer renderer, AbstractClientPlayer player) {
      if (renderer.mainModel.getClass() != ModelPlayer.class || !PlayerPose.rigid(renderer.getPlayerModel())) return false;
      if (renderer.layerRenderers.size() != LAYERS.length || player.hasCosmetics()) return false;
      boolean wrapped = renderer.layerRenderers.get(0) instanceof CosmeticLayerRenderer;
      Class<?>[] expected = wrapped ? COSMETIC_LAYERS : LAYERS;
      for (int i = 0; i < expected.length; i++) {
         if (renderer.layerRenderers.get(i).getClass() != expected[i]) return false;
      }
      String name = EnumChatFormatting.getTextWithoutFormattingCodes(player.getName());
      if ("Dinnerbone".equals(name) || "Grumm".equals(name) || "deadmau5".equals(name)) return false;
      if (ClientManagers.moduleManager.customCape.isToggled() && player.getName().equals(Minecraft.getMinecraft().thePlayer.getName())) return false;
      if (VideoSettings.current().ofShowCapes) {
         if (player.hasPlayerInfo() && player.isWearing(EnumPlayerModelParts.CAPE) && player.getLocationCape() != null) return false;
         PlayerConfiguration config = PlayerConfigurations.getPlayerConfiguration(player);
         if (config != null && config.isInitialized() && config.getPlayerItemModels().length > 0) return false;
      }
      LayerBipedArmor layer = (LayerBipedArmor)renderer.layerRenderers.get(wrapped ? 1 : 0);
      for (int slot = 4; slot > 0; slot--) {
         ItemStack stack = layer.getCurrentArmor(player, slot);
         if (stack == null) continue;
         if (!(stack.getItem() instanceof ItemArmor) || layer.getArmorModel(slot).getClass() != ModelBiped.class
            || !PlayerPose.rigid((ModelBiped)layer.getArmorModel(slot))
            || stack.isItemEnchanted() && immediate(EventItemGlint.ID)) return false;
      }
      return true;
   }

   boolean renderOpaque(Entity entity, double x, double y, double z, float yaw, float partial) {
      this.recordingName = entity;
      try {
         return this.manager.doRenderEntity(entity, x, y, z, yaw, partial, false);
      } finally {
         this.recordingName = null;
      }
   }

   boolean recordingName(Entity entity) {
      return this.recordingName == entity;
   }

   void flush() {
      if (!this.pending) return;
      this.pending = false;
      float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
      try {
         int draws = this.batch.flush(this.manager.renderEngine);
         if (RenderCounters.ENABLED && draws > 0) RenderCounters.playerFlushes++;
         GlStateManager.enableAlpha();
         GlStateManager.enableCull();
         GlStateManager.color(1, 1, 1, 1);
      } finally {
         OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
      }
   }

   void end() {
      this.manager = null;
      this.recordingName = null;
      this.pending = false;
      this.batch.discard();
   }

   void release() {
      this.end();
      this.items.release(this.batch.current());
      this.batch.release();
   }
}

package net.minecraft.client.renderer.entity;

import java.util.ArrayList;
import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.events.EventManager;
import net.augustus.events.listeners.RenderEntityListener;
import net.augustus.modules.render.EntityColor;
import net.augustus.utils.render.BlurShadowManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.entity.EntityOtherPlayerMP;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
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
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.entity.Entity;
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
   private final PlayerBatch batch = new PlayerBatch();
   private final HeldItemMeshes items = new HeldItemMeshes();
   private final PlayerPose pose = new PlayerPose();
   private final List<Label> labels = new ArrayList<>();
   private int used;
   private RenderManager manager;
   private boolean recordingName;
   private boolean pending;

   void begin(RenderManager manager) {
      if (this.manager != null || ShaderPipeline.shaderPackLoaded || ShaderPipeline.isShadowPass
         || !OpenGlHelper.vboSupported || !VideoSettings.current().useVbo || VideoSettings.isMultiTexture()
         || CustomEntityModels.isActive() || EmissiveTextures.isActive() || RendererLivingEntity.ANIMATE_MODEL_LIVING
         || manager.isDebugBoundingBox() || manager.renderEngine == null || manager.options == null
         || ClientManagers.moduleManager.chams.isToggled() || ClientManagers.moduleManager.brightPlayers.isToggled()
         || ClientManagers.moduleManager.nameTags.isToggled() || ClientManagers.moduleManager.freelook.isToggled()
         || ClientManagers.moduleManager.child.isToggled() || ClientManagers.moduleManager.customGlint.isToggled()
         || ClientManagers.moduleManager.noArmorOverlay.isToggled() || BlurShadowManager.isInRenderPass()
         || EventManager.getEventBus().hasSubscriber(31)) {
         return;
      }
      Object[] colors = EventManager.getEventBus().getSubscribers(10);
      if (colors != null) {
         for (Object listener : colors) {
            if (!(listener instanceof EntityColor)) return;
         }
      }
      ResourcePackRepository packs = Minecraft.getMinecraft().getResourcePackRepository();
      if (packs.getResourcePackInstance() != null || !packs.getRepositoryEntries().isEmpty()) return;
      if (!this.batch.current()) this.items.release(false);
      if (this.batch.begin()) this.manager = manager;
   }

   boolean active(RenderManager manager) {
      return this.manager == manager;
   }

   boolean record(Entity entity, double x, double y, double z, float partial, int light) {
      if (entity.getClass() != EntityOtherPlayerMP.class || entity.isInvisible() || entity.isBurning() || entity.canRenderOnFire()
         || entity.isRiding() || entity.isSneaking() || entity == this.manager.livingPlayer
         || this.manager.options.entityShadows && this.manager.isRenderShadow() && x * x + y * y + z * z < 256
         || EventManager.getEventBus().hasSubscriber(31)) return false;
      AbstractClientPlayer player = (AbstractClientPlayer)entity;
      if (player.isChild() || player.deathTime != 0 || player.isSpectator() || player.isPlayerSleeping()
         || player.getArrowCountInEntity() != 0 || player.fishEntity != null || player.getItemInUse() != null
         || ClientManagers.moduleManager.modelRenderer.shouldRenderCustomModel(player)) return false;
      Render render = this.manager.getEntityRenderObject(player);
      if (render == null || render.getClass() != RenderPlayer.class || render.getLocationTextureCustom() != null) return false;
      RenderPlayer renderer = (RenderPlayer)render;
      if (!standard(renderer, player)) return false;
      ResourceLocation skin = renderer.getEntityTexture(player);
      if (skin == null) return false;
      ItemStack stack = player.getHeldItem();
      PlayerMesh held = null;
      if (stack != null) {
         if (ClientManagers.moduleManager.blur.isToggled() || ClientManagers.moduleManager.shadow.isToggled()
            || stack.hasEffect() && EventManager.getEventBus().hasSubscriber(12)) return false;
         held = this.items.get(Minecraft.getMinecraft().getRenderItem(), stack);
         if (held == null) return false;
      }
      // Nothing above this boundary dispatches a colour or render event. Failure can still fall through once.
      OpenGlHelper.lastBrightnessX = light & 65535;
      OpenGlHelper.lastBrightnessY = light >>> 16;
      this.pose.record(this.batch, renderer, player, skin, held, x, y, z, partial, light);
      this.pending = true;
      RenderEntityListener.onRenderEntity(player, renderer, partial, x, y, z);
      this.recordingName = true;
      try {
         renderer.renderName(player, x, y, z);
      } finally {
         this.recordingName = false;
      }
      return true;
   }

   private static boolean standard(RenderPlayer renderer, AbstractClientPlayer player) {
      if (renderer.mainModel.getClass() != ModelPlayer.class || !PlayerPose.rigid(renderer.getPlayerModel())) return false;
      if (renderer.layerRenderers.size() != LAYERS.length) return false;
      for (int i = 0; i < LAYERS.length; i++) {
         if (renderer.layerRenderers.get(i).getClass() != LAYERS[i]) return false;
      }
      String name = EnumChatFormatting.getTextWithoutFormattingCodes(player.getName());
      if ("Dinnerbone".equals(name) || "Grumm".equals(name) || "deadmau5".equals(name)) return false;
      if (VideoSettings.current().ofShowCapes) {
         if (player.hasPlayerInfo() && player.isWearing(EnumPlayerModelParts.CAPE) && player.getLocationCape() != null) return false;
         PlayerConfiguration config = PlayerConfigurations.getPlayerConfiguration(player);
         if (config != null && config.isInitialized() && config.getPlayerItemModels().length > 0) return false;
      }
      LayerBipedArmor layer = (LayerBipedArmor)renderer.layerRenderers.get(0);
      for (int slot = 4; slot > 0; slot--) {
         ItemStack stack = layer.getCurrentArmor(player, slot);
         if (stack == null) continue;
         if (!(stack.getItem() instanceof ItemArmor) || layer.getArmorModel(slot).getClass() != ModelBiped.class
            || !PlayerPose.rigid((ModelBiped)layer.getArmorModel(slot))
            || stack.isItemEnchanted() && EventManager.getEventBus().hasSubscriber(12)) return false;
      }
      return true;
   }

   boolean defer(RenderPlayer renderer, Entity entity, String text, double x, double y, double z, int distance) {
      if (!this.recordingName) return false;
      if (this.used == this.labels.size()) this.labels.add(new Label());
      Label label = this.labels.get(this.used++);
      label.renderer = renderer;
      label.entity = entity;
      label.text = text;
      label.x = x;
      label.y = y;
      label.z = z;
      label.distance = distance;
      label.lightX = OpenGlHelper.lastBrightnessX;
      label.lightY = OpenGlHelper.lastBrightnessY;
      return true;
   }

   void flush() {
      if (!this.pending) return;
      this.pending = false;
      float lightX = OpenGlHelper.lastBrightnessX, lightY = OpenGlHelper.lastBrightnessY;
      try {
         this.batch.flush(this.manager.renderEngine);
         GlStateManager.enableAlpha();
         GlStateManager.enableCull();
         GlStateManager.color(1, 1, 1, 1);
         for (int i = 0; i < this.used; i++) {
            Label label = this.labels.get(i);
            OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, label.lightX, label.lightY);
            label.renderer.renderLivingLabel(label.entity, label.text, label.x, label.y, label.z, label.distance);
         }
      } finally {
         this.clearLabels();
         OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, lightX, lightY);
      }
   }

   void end() {
      this.manager = null;
      this.recordingName = this.pending = false;
      this.clearLabels();
      this.batch.discard();
   }

   void release() {
      this.end();
      this.items.release(this.batch.current());
      this.batch.release();
   }

   private void clearLabels() {
      for (int i = 0; i < this.used; i++) {
         Label label = this.labels.get(i);
         label.renderer = null;
         label.entity = null;
         label.text = null;
      }
      this.used = 0;
   }

   private static final class Label {
      RenderPlayer renderer;
      Entity entity;
      String text;
      double x, y, z;
      float lightX, lightY;
      int distance;
   }
}

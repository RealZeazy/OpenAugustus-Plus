package net.minecraft.client.renderer.entity;

import net.augustus.cosmetics.CosmeticRenderState;
import net.augustus.cosmetics.render.CosmeticLayerRenderer;
import net.augustus.events.EventEntityColor;
import net.augustus.events.EventItemGlint;
import net.augustus.events.listeners.EntityColorListener;
import net.augustus.events.listeners.ItemGlintListener;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.layers.LayerArmorBase;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.entity.layers.LayerHeldItem;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraft.client.renderer.texture.SmartAnimations;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.item.ItemArmor;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.Sys;

final class PlayerPose {
   private final PlayerTransform root = new PlayerTransform();
   private final PlayerTransform hand = new PlayerTransform();
   private final PlayerTransform[] parts = new PlayerTransform[6];
   private final float[] overlay = new float[4];
   private int light;
   private float swing, amount, age, head, pitch;

   PlayerPose() {
      for (int i = 0; i < this.parts.length; ++i) this.parts[i] = new PlayerTransform();
   }

   static boolean rigid(ModelBiped biped) {
      if (!rigid(biped.bipedHead) || !rigid(biped.bipedHeadwear) || !rigid(biped.bipedBody)
         || !rigid(biped.bipedRightArm) || !rigid(biped.bipedLeftArm) || !rigid(biped.bipedRightLeg) || !rigid(biped.bipedLeftLeg)) {
         return false;
      }
      if (biped.getClass() == ModelPlayer.class) {
         ModelPlayer player = (ModelPlayer)biped;
         return rigid(player.bipedBodyWear) && rigid(player.bipedLeftArmwear) && rigid(player.bipedRightArmwear)
            && rigid(player.bipedLeftLegwear) && rigid(player.bipedRightLegwear);
      }
      return biped.getClass() == ModelBiped.class;
   }

   private static boolean rigid(ModelRenderer part) {
      return part != null && !part.isHidden && part.getClass() == ModelRenderer.class && part.instanceBox() != null;
   }

   void record(PlayerBatch batch, RenderPlayer renderer, AbstractClientPlayer player, ResourceLocation skin, PlayerMesh item,
               double x, double y, double z, float partial, int light) {
      this.light = light;
      renderer.setRenderOutlines(false);
      renderer.setModelVisibilities(player);
      ModelPlayer model = renderer.getPlayerModel();
      model.isChild = model.isRiding = false;
      model.swingProgress = renderer.getSwingProgress(player, partial);
      float yaw = renderer.interpolateRotation(player.prevRenderYawOffset, player.renderYawOffset, partial);
      this.head = renderer.interpolateRotation(player.prevRotationYawHead, player.rotationYawHead, partial) - yaw;
      this.pitch = player.prevRotationPitch + (player.rotationPitch - player.prevRotationPitch) * partial;
      this.age = renderer.handleRotationFloat(player, partial);
      this.swing = player.limbSwing - player.limbSwingAmount * (1.0F - partial);
      this.amount = Math.min(1, player.prevLimbSwingAmount + (player.limbSwingAmount - player.prevLimbSwingAmount) * partial);
      this.root.player(x, y, z, yaw);
      this.animate(model, player, partial);
      this.parts[0].part(this.root, model.bipedHead, 0);
      this.parts[1].part(this.root, model.bipedBody, 0);
      this.parts[2].part(this.root, model.bipedRightArm, 0);
      this.parts[3].part(this.root, model.bipedLeftArm, 0);
      this.parts[4].part(this.root, model.bipedRightLeg, 0);
      this.parts[5].part(this.root, model.bipedLeftLeg, 0);
      this.overlay(player, true);
      this.body(batch.group(PlayerBatch.SKIN, skin, null, false), model, -1, 0);
      for (int i = 0; i < renderer.layerRenderers.size(); i++) {
         LayerRenderer layer = (LayerRenderer)renderer.layerRenderers.get(i);
         // setBrightness posts the colour event even for layers with nothing to draw.
         this.overlay(player, layer.shouldCombineTextures());
         if (layer instanceof CosmeticLayerRenderer) {
            CosmeticRenderState.ageInTicks = this.age;
            CosmeticRenderState.partialTicks = partial;
         } else if (layer instanceof LayerBipedArmor) {
            this.armor(batch, (LayerBipedArmor)layer, model, player, partial);
         } else if (layer instanceof LayerHeldItem && item != null) {
            this.item(batch, item, model, renderer.hasSmallArms(), player.getHeldItem());
         }
      }
   }

   private void overlay(AbstractClientPlayer player, boolean combine) {
      EventEntityColor color = EntityColorListener.onEntityColor(player, 1, 0, 0, 0.3F);
      this.overlay[0] = color.getRed();
      this.overlay[1] = color.getGreen();
      this.overlay[2] = color.getBlue();
      this.overlay[3] = color.isOverrideColor() || combine && player.hurtTime > 0 ? color.getAlpha() : 0;
   }

   private void animate(ModelBiped model, AbstractClientPlayer player, float partial) {
      model.setLivingAnimations(player, this.swing, this.amount, partial);
      model.setRotationAngles(this.swing, this.amount, this.age, this.head, this.pitch, 0.0625F, player);
   }

   private void armor(PlayerBatch batch, LayerBipedArmor layer, ModelPlayer skin, AbstractClientPlayer player, float partial) {
      boolean outerReady = false;
      for (int slot = 4; slot > 0; --slot) {
         ItemStack stack = layer.getCurrentArmor(player, slot);
         if (stack == null) continue;
         ItemArmor armor = (ItemArmor)stack.getItem();
         ModelBiped model = (ModelBiped)layer.getArmorModel(slot);
         boolean leggings = slot == 2;
         if (leggings || !outerReady) {
            model.setModelAttributes(skin);
            this.animate(model, player, partial);
            if (!leggings) outerReady = true;
         }
         layer.setModelPartVisible(model, slot);
         if (slot == 3) {
            this.parts[2].attach(this.root, this.parts[2], model.bipedRightArm, 0);
            this.parts[3].attach(this.root, this.parts[3], model.bipedLeftArm, 0);
         }
         int pass = 1 + (4 - slot) * 3;
         boolean dyed = armor.getArmorMaterial() == ItemArmor.ArmorMaterial.LEATHER;
         ResourceLocation texture = layer.getArmorResource(armor, leggings, false);
         this.body(batch.group(pass, texture, null, false), model, dyed ? armor.getColor(stack) | 0xFF000000 : -1, 0);
         if (dyed) {
            this.body(batch.group(pass + 1, layer.getArmorResource(armor, leggings, true), null, false), model, -1, 0);
         }
         if (stack.isItemEnchanted()) {
            EventItemGlint event = ItemGlintListener.onItemGlint(stack, -8372020, 1.0);
            if (!event.isCancelled()) {
               float time = (float)(player.ticksExisted * event.getSpeed()) + partial;
               this.body(batch.group(pass + 2, LayerArmorBase.ENCHANTED_ITEM_GLINT_RES, null, true), model, event.getColor(), time);
            }
         }
      }
   }

   private void body(PlayerBatch.Group group, ModelBiped model, int color, float time) {
      this.wear(group, 0, model.bipedHead, color, time);
      this.wear(group, 1, model.bipedBody, color, time);
      this.wear(group, 2, model.bipedRightArm, color, time);
      this.wear(group, 3, model.bipedLeftArm, color, time);
      this.wear(group, 4, model.bipedRightLeg, color, time);
      this.wear(group, 5, model.bipedLeftLeg, color, time);
      this.wear(group, 0, model.bipedHeadwear, color, time);
      if (model instanceof ModelPlayer) {
         ModelPlayer player = (ModelPlayer)model;
         this.wear(group, 5, player.bipedLeftLegwear, color, time);
         this.wear(group, 4, player.bipedRightLegwear, color, time);
         this.wear(group, 3, player.bipedLeftArmwear, color, time);
         this.wear(group, 2, player.bipedRightArmwear, color, time);
         this.wear(group, 1, player.bipedBodyWear, color, time);
      }
   }

   private void wear(PlayerBatch.Group group, int index, ModelRenderer part, int color, float time) {
      if (part.showModel && !part.isHidden) {
         group.add(this.parts[index], part.instanceBox(), this.light, color, this.overlay, 0, time);
      }
   }

   private void item(PlayerBatch batch, PlayerMesh mesh, ModelPlayer model, boolean slim, ItemStack stack) {
      this.hand.attach(this.root, this.parts[2], model.bipedRightArm, slim ? 1 : 0);
      this.hand.heldItem(mesh.model.getItemCameraTransforms().thirdPerson);
      if (mesh.sprites != null && SmartAnimations.isActive()) SmartAnimations.spritesRendered(mesh.sprites);
      batch.group(PlayerBatch.ITEM, TextureMap.locationBlocksTexture, mesh, false).add(this.hand, null, this.light, -1, this.overlay, 0, 0);
      if (stack.hasEffect()) {
         EventItemGlint event = ItemGlintListener.onItemGlint(stack, -8372020, 1.0);
         if (!event.isCancelled()) {
            long ms = (long)(Sys.getTime() * 1000.0 * event.getSpeed() / Sys.getTimerResolution());
            batch.group(PlayerBatch.ITEM + 1, LayerArmorBase.ENCHANTED_ITEM_GLINT_RES, mesh, true)
               .add(this.hand, null, this.light, event.getColor(), this.overlay, (ms % 3000) / 3000F, -(ms % 4873) / 4873F);
         }
      }
   }
}

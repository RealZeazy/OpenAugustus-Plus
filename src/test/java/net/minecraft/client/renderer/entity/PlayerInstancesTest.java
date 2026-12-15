package net.minecraft.client.renderer.entity;

import net.augustus.events.EventEntityColor;
import net.augustus.events.EventItemGlint;
import net.augustus.events.EventRenderEntity;
import net.augustus.events.listeners.RenderEntityListener;
import net.augustus.modules.misc.helper.EventWarmupDummyModule;
import net.augustus.modules.render.Blur;
import net.augustus.modules.render.EntityColor;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.ResourceLocation;
import org.junit.Test;
import static org.junit.Assert.*;

public class PlayerInstancesTest {
   @Test
   public void warmupCallbacksDoNotBlockRealPlayerCapture() {
      assertFalse(PlayerInstances.requiresBarrier(EventWarmupDummyModule.class, EventRenderEntity.ID));
      assertFalse(PlayerInstances.requiresBarrier(EventWarmupDummyModule.class, EventEntityColor.ID));
      assertFalse(PlayerInstances.requiresBarrier(EventWarmupDummyModule.class, EventItemGlint.ID));
      assertFalse(PlayerInstances.requiresBarrier(EntityColor.class, EventEntityColor.ID));
      assertTrue(PlayerInstances.requiresBarrier(EntityColor.class, EventRenderEntity.ID));
      assertTrue(PlayerInstances.requiresBarrier(Blur.class, EventRenderEntity.ID));
      assertTrue(PlayerInstances.requiresBarrier(Object.class, EventEntityColor.ID));
   }

   @Test
   public void subscribersMustExplicitlyAllowDeferredDrawingForEachEntity() {
      RenderEntityListener unknown = event -> {};
      assertTrue(PlayerInstances.requiresBarrier(unknown, EventRenderEntity.ID, null));
      class Conditional implements RenderEntityListener {
         boolean drawing;

         @Override
         public boolean needsImmediateRender(EntityLivingBase entity) {
            return this.drawing;
         }

         @Override
         public void onRenderEntity(EventRenderEntity event) {
            fail("The guard must not post a render event");
         }
      }
      Conditional listener = new Conditional();
      assertFalse(PlayerInstances.requiresBarrier(listener, EventRenderEntity.ID, null));
      assertTrue(PlayerInstances.requiresBarrier(listener, EventEntityColor.ID, null));
      listener.drawing = true;
      assertTrue(PlayerInstances.requiresBarrier(listener, EventRenderEntity.ID, null));
   }

   @Test
   public void rejectsAWholeModelWithAnUnsupportedLastPart() {
      ModelPlayer model = new ModelPlayer(0, true);
      assertTrue(PlayerPose.rigid(model));
      model.bipedBodyWear.setTextureLocation(new ResourceLocation("test:overlay.png"));
      assertFalse(PlayerPose.rigid(model));
      model.bipedBodyWear.setTextureLocation(null);
      model.bipedBodyWear.addChild(new ModelRenderer(model));
      assertFalse(PlayerPose.rigid(model));
   }

   @Test
   public void movingArmorAndHandReuseTheSkinsRotationNotItsPivot() {
      for (boolean slim : new boolean[]{false, true}) {
         ModelPlayer skin = new ModelPlayer(0, slim);
         ModelBiped armor = new ModelBiped(1);
         skin.heldItemRight = 1;
         skin.swingProgress = 0.43F;
         skin.setRotationAngles(1.1F, 0.65F, 7.2F, 37, -9, 0.0625F, null);
         armor.setModelAttributes(skin);
         armor.setRotationAngles(1.1F, 0.65F, 7.2F, 37, -9, 0.0625F, null);
         PlayerTransform base = new PlayerTransform();
         base.player(-0.6, 0.4, 0.3, -62);
         PlayerTransform joint = new PlayerTransform();
         PlayerTransform hand = new PlayerTransform();
         PlayerTransform expected = new PlayerTransform();
         joint.part(base, skin.bipedRightArm, 0);
         joint.attach(base, joint, armor.bipedRightArm, 0);
         expected.part(base, armor.bipedRightArm, 0);
         assertArrayEquals(expected.rows, joint.rows, 1.0e-6F);
         hand.attach(base, joint, skin.bipedRightArm, slim ? 1 : 0);
         expected.part(base, skin.bipedRightArm, slim ? 1 : 0);
         assertArrayEquals(expected.rows, hand.rows, 1.0e-6F);
      }
   }

   @Test
   public void usesTheSlimHandOffsetBeforeRotating() {
      ModelPlayer model = new ModelPlayer(0, true);
      ModelRenderer arm = model.bipedRightArm;
      PlayerTransform base = new PlayerTransform();
      PlayerTransform hand = new PlayerTransform();
      base.player(1, 2, 3, 180);
      arm.rotateAngleZ = (float)(Math.PI * 0.5);
      hand.part(base, arm, 1);
      assertEquals(1.0F + 4.0F * 0.9375F / 16, hand.rows[3], 1.0e-6F);
      assertEquals(-0.9375F, hand.rows[4], 1.0e-6F);
      assertEquals(0.9375F, hand.rows[1], 1.0e-6F);
      assertEquals(-5.0F, arm.rotationPointX, 0);
   }
}

package net.minecraft.client.renderer.entity;

import net.augustus.events.EventEntityColor;
import net.augustus.events.EventItemGlint;
import net.augustus.events.EventRenderEntity;
import net.augustus.modules.misc.helper.EventWarmupDummyModule;
import net.augustus.modules.render.Blur;
import net.augustus.modules.render.EntityColor;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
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

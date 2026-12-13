package net.minecraft.client.model;

import java.nio.FloatBuffer;
import net.minecraft.client.renderer.entity.layers.LayerBipedArmor;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.util.ResourceLocation;
import org.junit.Test;

import static org.junit.Assert.*;

public class BipedBatchTest {
   private static final int BOX = 24 * 8;
   private final BipedBatch batch = new BipedBatch();

   @Test
   public void keepsLayerOrderAndVisibility() {
      ModelPlayer player = new ModelPlayer(0.0F, true);
      assertEquals(6 * BOX, this.batch.prepare(player, false, false).remaining());
      FloatBuffer skin = this.batch.prepare(player, true, false);
      assertEquals(12 * BOX, skin.remaining());
      assertEquals(24.0F / 64.0F, skin.get(0), 0.0F);
      assertEquals(0.125F, skin.get(1), 0.0F);
      assertEquals(56.0F / 64.0F, skin.get(6 * BOX), 0.0F);
      assertEquals(36.0F / 64.0F, skin.get(11 * BOX + 1), 0.0F);
      player.bipedRightLegwear.showModel = false;
      player.bipedBodyWear.isHidden = true;
      assertEquals(10 * BOX, this.batch.prepare(player, true, false).remaining());
      player.setInvisible(false);
      assertNull(this.batch.prepare(player, true, false));
      player.bipedHead.showModel = player.bipedHeadwear.showModel = true;
      assertEquals(2 * BOX, this.batch.prepare(player, true, false).remaining());
   }

   @Test
   public void eachArmorSlotHasItsOwnPass() {
      LayerBipedArmor armor = new LayerBipedArmor(null);
      int[] boxes = {0, 2, 3, 3, 2};
      float[] firstX = {0.0F, 1.1F, 4.5F, 5.0F, 5.0F};
      for (int slot = 4; slot > 0; --slot) {
         ModelBiped model = (ModelBiped)armor.getArmorModel(slot);
         armor.setModelPartVisible(model, slot);
         FloatBuffer vertices = this.batch.prepare(model, true, false);
         assertEquals(boxes[slot] * BOX, vertices.remaining());
         assertEquals(firstX[slot], vertices.get(5) * 16.0F, 0.0001F);
      }
   }

   @Test
   public void transformsPositionsAndNormalsInModelOrder() {
      ModelBiped model = new ModelBiped();
      ModelRenderer part = model.bipedHead;
      part.setRotationPoint(1.0F, 2.0F, 3.0F);
      part.rotateAngleX = part.rotateAngleY = (float)(Math.PI / 2.0);
      part.rotateAngleZ = (float)Math.PI;
      FloatBuffer vertices = this.batch.prepare(model, false, true);
      // First vertex of +X: (4, -8, 4) -> (4, -4, -8) -> (-8, -4, -4) -> (8, 4, -4).
      assertEquals(-1.0F / 255.0F, vertices.get(2), 0.000001F);
      assertEquals(1.0F / 255.0F, vertices.get(3), 0.000001F);
      assertEquals(-1.0F, vertices.get(4), 0.000001F);
      assertEquals(9.0F / 16.0F, vertices.get(5), 0.000001F);
      assertEquals(6.0F / 16.0F + 0.2F, vertices.get(6), 0.000001F);
      assertEquals(-1.0F / 16.0F, vertices.get(7), 0.000001F);
      assertEquals(-253.0F / 255.0F, vertices.get(3 * BOX + 2), 0.0F);
      part.rotateAngleX = part.rotateAngleY = part.rotateAngleZ = 0.0F;
      assertEquals(5.0F / 16.0F, this.batch.prepare(model, false, false).get(5), 0.0F);
   }

   @Test
   public void rejectsTheWholePassAndDoesNotReusePartialData() {
      ModelPlayer model = new ModelPlayer(0.0F, false);
      ModelRenderer last = model.bipedBodyWear;
      last.setTextureLocation(new ResourceLocation("test:overlay.png"));
      assertNull(this.batch.prepare(model, true, false));
      assertEquals(6 * BOX, this.batch.prepare(model, false, false).remaining());
      last.setTextureLocation(null);
      last.scaleZ = 1.5F;
      assertNull(this.batch.prepare(model, true, false));
      last.scaleZ = 1.0F;
      last.addChild(new ModelRenderer(model));
      assertNull(this.batch.prepare(model, true, false));
      model.bipedBodyWear = new ModelRenderer(model, 0, 0);
      model.bipedBodyWear.addBox(1.0F, 0.0F, 0.0F, 2, 2, 2);
      FloatBuffer updated = this.batch.prepare(model, true, false);
      assertEquals(12 * BOX, updated.remaining());
      assertEquals(3.0F / 16.0F, updated.get(11 * BOX + 5), 0.0F);
   }

   @Test
   public void reusedSlotsTrackPoseAndPackingAfterRejectedPasses() {
      ModelPlayer player = new ModelPlayer(0.0F, true);
      ModelRenderer arm = player.bipedLeftArm;
      this.checkSkin(player, false);
      this.checkSkin(player, false);
      arm.rotateAngleX = 0.2F;
      this.checkSkin(player, false);
      arm.rotateAngleY = -0.1F;
      this.checkSkin(player, false);
      arm.rotateAngleZ = 0.3F;
      this.checkSkin(player, false);
      arm.rotationPointX += 0.5F;
      this.checkSkin(player, false);
      arm.rotationPointY -= 1.0F;
      this.checkSkin(player, false);
      arm.rotationPointZ += 2.0F;
      this.checkSkin(player, false);
      this.checkSkin(player, true);

      player.bipedHead.isHidden = true;
      player.bipedBodyWear.scaleZ = 2.0F;
      assertNull(this.batch.prepare(player, true, false));
      player.bipedBodyWear.scaleZ = 1.0F;
      this.checkSkin(player, false);
      player.bipedHead.isHidden = false;
      this.checkSkin(player, false);
      this.checkSkin(new ModelPlayer(0.0F, false), false);
   }

   private void checkSkin(ModelPlayer player, boolean sneaking) {
      FloatBuffer actual = this.batch.prepare(player, true, sneaking);
      assertEquals(new BipedBatch().prepare(player, true, sneaking), actual);
      actual.position(actual.limit());
   }

   @Test
   public void rejectsNonstandardPasses() {
      ModelPlayer model = new ModelPlayer(0.0F, false);
      assertFalse(BipedBatch.supports(model, BipedBatch.SCALE));
      model.isChild = false;
      assertTrue(BipedBatch.supports(model, BipedBatch.SCALE));
      assertFalse(BipedBatch.supports(model, 0.125F));
      ModelBiped custom = new ModelBiped() {};
      custom.isChild = false;
      assertFalse(BipedBatch.supports(custom, BipedBatch.SCALE));
      boolean shaders = ShaderPipeline.shaderPackLoaded;
      boolean shadow = ShaderPipeline.isShadowPass;
      try {
         ShaderPipeline.shaderPackLoaded = true;
         assertFalse(BipedBatch.supports(model, BipedBatch.SCALE));
         ShaderPipeline.shaderPackLoaded = false;
         ShaderPipeline.isShadowPass = true;
         assertFalse(BipedBatch.supports(model, BipedBatch.SCALE));
      } finally {
         ShaderPipeline.shaderPackLoaded = shaders;
         ShaderPipeline.isShadowPass = shadow;
      }
   }
}

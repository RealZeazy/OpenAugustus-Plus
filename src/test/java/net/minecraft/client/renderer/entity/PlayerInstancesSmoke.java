package net.minecraft.client.renderer.entity;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import net.augustus.utils.render.ItemModelListCache;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemCameraTransforms;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.model.SimpleBakedModel;
import net.minecraft.util.EnumFacing;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelPlayer;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.texture.ITextureObject;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.client.settings.GameSettings;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.util.ResourceLocation;
import org.lwjgl.BufferUtils;
import org.lwjgl.opengl.Display;
import org.lwjgl.opengl.DisplayMode;
import org.lwjgl.opengl.PixelFormat;
import static org.lwjgl.opengl.GL11.*;
import static org.lwjgl.opengl.GL13.*;
import static org.lwjgl.opengl.GL15.*;
import static org.lwjgl.opengl.GL20.*;
import static org.lwjgl.opengl.GL30.*;

/** Run on the packaged client classpath, without a game profile. */
public final class PlayerInstancesSmoke {
   private static final int SIZE = 300;
   private static final int LIGHT = 48 | 184 << 16;
   private static final ResourceLocation SKIN = new ResourceLocation("skin");
   private static final ResourceLocation OTHER = new ResourceLocation("other");
   private final PlayerBatch batch = new PlayerBatch();
   private final ByteBuffer before = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
   private final ByteBuffer after = BufferUtils.createByteBuffer(SIZE * SIZE * 4);
   private final FloatBuffer depth = BufferUtils.createFloatBuffer(SIZE * SIZE);
   private final FloatBuffer result = BufferUtils.createFloatBuffer(SIZE * SIZE);
   private final PlayerTransform root = new PlayerTransform();
   private final PlayerTransform part = new PlayerTransform();
   private final Map<ResourceLocation, SimpleTexture> crowdSkins = new HashMap<>();
   private final SimpleTexture skin = new SimpleTexture(SKIN, false);
   private final SimpleTexture other = new SimpleTexture(OTHER, false);
   private final TextureManager textures = new TextureManager(null) {
      public ITextureObject getTexture(ResourceLocation location) {
         if (crowdSkins.containsKey(location)) return crowdSkins.get(location);
         return OTHER.equals(location) ? other : skin;
      }

      public void bindTexture(ResourceLocation location) {
         GlStateManager.bindTexture(getTexture(location).getGlTextureId());
      }
   };
   private int failures;

   private static void check(boolean condition, String what) {
      if (!condition) throw new AssertionError(what);
   }

   private static void texture(int texture, int size, int seed) {
      GlStateManager.bindTexture(texture);
      GlStateManager.enableTexture2D();
      ByteBuffer image = BufferUtils.createByteBuffer(size * size * 4);
      for (int y = 0; y < size; ++y) {
         for (int x = 0; x < size; ++x) {
            image.put((byte)(65 + (x * 61 + y * 13 + seed) % 190)).put((byte)(75 + (y * 67) % 180))
               .put((byte)180).put((byte)(size == 64 && (x + y) % 7 == 0 ? 0 : 255));
         }
      }
      image.flip();
      glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, size, size, 0, GL_RGBA, GL_UNSIGNED_BYTE, image);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
      glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
   }

   private void setup() {
      OpenGlHelper.defaultTexUnit = GL_TEXTURE0;
      OpenGlHelper.lightmapTexUnit = GL_TEXTURE1;
      OpenGlHelper.vboSupported = true;
      OpenGlHelper.GL_ARRAY_BUFFER = GL_ARRAY_BUFFER;
      glViewport(0, 0, SIZE, SIZE);
      glMatrixMode(GL_PROJECTION);
      glLoadIdentity();
      glOrtho(-1.4, 1.4, -1.4, 1.4, -4, 4);
      glMatrixMode(GL_MODELVIEW);
      glLoadIdentity();
      glRotatef(-7, 1, 0, 0);
      glEnable(GL_DEPTH_TEST);
      glDepthFunc(GL_LEQUAL);
      glEnable(GL_ALPHA_TEST);
      glAlphaFunc(GL_GREATER, 0.1F);
      RenderHelper.enableStandardItemLighting();
      GlStateManager.enableRescaleNormal();
      texture(this.other.getGlTextureId(), 64, 89);
      texture(this.skin.getGlTextureId(), 64, 0);
      GlStateManager.setActiveTexture(GL_TEXTURE1);
      texture(glGenTextures(), 2, 90);
      glMatrixMode(GL_TEXTURE);
      glLoadIdentity();
      glScalef(1F / 256, 1F / 256, 1);
      glMatrixMode(GL_MODELVIEW);
      glMultiTexCoord2f(GL_TEXTURE1, 48, 184);
      GlStateManager.setActiveTexture(GL_TEXTURE0);
      glClearColor(0.03F, 0.02F, 0.04F, 1);
      GlStateManager.setFogStart(0.1F);
      GlStateManager.setFogEnd(2);
      GlStateManager.setFogDensity(0.6F);
      glFogfv(GL_FOG_COLOR, new float[]{0.3F, 0.6F, 0.1F, 1});
      check(glGetError() == 0, "setup");
      check(this.batch.begin(), "instancing unavailable");
   }

   private static void damage(float[] color) {
      glActiveTexture(GL_TEXTURE1);
      glTexEnvi(GL_TEXTURE_ENV, GL_TEXTURE_ENV_MODE, GL_COMBINE);
      glTexEnvi(GL_TEXTURE_ENV, GL_COMBINE_RGB, GL_INTERPOLATE);
      glTexEnvi(GL_TEXTURE_ENV, GL_SOURCE0_RGB, GL_CONSTANT);
      glTexEnvi(GL_TEXTURE_ENV, GL_SOURCE1_RGB, GL_PREVIOUS);
      glTexEnvi(GL_TEXTURE_ENV, GL_SOURCE2_RGB, GL_CONSTANT);
      glTexEnvi(GL_TEXTURE_ENV, GL_OPERAND2_RGB, GL_SRC_ALPHA);
      glTexEnvfv(GL_TEXTURE_ENV, GL_TEXTURE_ENV_COLOR, color);
      int texture = glGetInteger(GL_TEXTURE_BINDING_2D);
      glActiveTexture(GL_TEXTURE2);
      glEnable(GL_TEXTURE_2D);
      glBindTexture(GL_TEXTURE_2D, texture);
      glMultiTexCoord2f(GL_TEXTURE2, 48 / 256F, 184 / 256F);
      glActiveTexture(GL_TEXTURE0);
   }

   private void compare(String name) {
      glReadPixels(0, 0, SIZE, SIZE, GL_RGBA, GL_UNSIGNED_BYTE, this.after);
      glReadPixels(0, 0, SIZE, SIZE, GL_DEPTH_COMPONENT, GL_FLOAT, this.result);
      int error = glGetError();
      check(error == 0, name + " GL error " + error);
      int visible = 0, color = 0, z = 0;
      int x0 = SIZE, x1 = 0, y0 = SIZE, y1 = 0;
      float peak = 0;
      for (int i = 0; i < SIZE * SIZE; ++i) {
         if (this.depth.get(i) < 1) visible++;
         int max = 0;
         for (int j = i * 4; j < i * 4 + 4; ++j) {
            max = Math.max(max, Math.abs((this.before.get(j) & 255) - (this.after.get(j) & 255)));
         }
         if (max > 1) color++;
         float dz = Math.abs(this.depth.get(i) - this.result.get(i));
         if (dz > 2.0e-6F) {
            peak = Math.max(peak, dz);
            x0 = Math.min(x0, i % SIZE);
            x1 = Math.max(x1, i % SIZE);
            y0 = Math.min(y0, i / SIZE);
            y1 = Math.max(y1, i / SIZE);
            if (z++ < 2) System.out.println("depth " + i % SIZE + "," + i / SIZE + ": " + this.depth.get(i) + " vs " + this.result.get(i));
         }
      }
      System.out.println(name + " visible=" + visible + " rgba>1=" + color + " depth>2e-6=" + z);
      if (z > 0) System.out.println("peak=" + peak + " bounds=" + x0 + "," + y0 + " to " + x1 + "," + y1);
      int limit = Math.max(5, visible / 300);
      if (visible <= 250 || color > limit || z > limit) this.failures++;
   }

   private void reference() {
      glReadPixels(0, 0, SIZE, SIZE, GL_RGBA, GL_UNSIGNED_BYTE, this.before);
      glReadPixels(0, 0, SIZE, SIZE, GL_DEPTH_COMPONENT, GL_FLOAT, this.depth);
      glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
   }

   private void model(ModelBiped m, String name, int fog, int tint, boolean hurt) {
      m.isChild = false;
      m.heldItemRight = 1;
      m.setRotationAngles(2.37F, 0.73F, 11.4F, 45, -17, 0.0625F, null);
      ModelPlayer p = m instanceof ModelPlayer ? (ModelPlayer)m : null;
      ResourceLocation texture = name.equals("second skin") ? OTHER : SKIN;
      boolean glint = name.equals("enchanted");
      this.textures.bindTexture(texture);
      ModelRenderer[] parts = {m.bipedHead, m.bipedBody, m.bipedRightArm, m.bipedLeftArm, m.bipedRightLeg, m.bipedLeftLeg,
         m.bipedHeadwear, p == null ? null : p.bipedLeftLegwear, p == null ? null : p.bipedRightLegwear,
         p == null ? null : p.bipedLeftArmwear, p == null ? null : p.bipedRightArmwear, p == null ? null : p.bipedBodyWear};
      float[] overlay = {1, 0, 0, hurt ? 0.3F : 0};
      if (fog != 0) {
         GlStateManager.enableFog();
         GlStateManager.setFog(fog);
      } else {
         GlStateManager.disableFog();
      }
      glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
      glPushAttrib(GL_TEXTURE_BIT | GL_CURRENT_BIT | GL_ENABLE_BIT);
      glPushMatrix();
      glTranslatef(0, -0.9F, -1);
      glRotatef(24, 0, 1, 0);
      glScalef(-0.9375F, -0.9375F, 0.9375F);
      glTranslatef(0, -1.5078125F, 0);
      glColor4ub((byte)(tint >> 16), (byte)(tint >> 8), (byte)tint, (byte)255);
      if (hurt) damage(overlay);
      for (ModelRenderer part : parts) if (part != null) part.render(0.0625F);
      if (glint) {
         glPushAttrib(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
         glDepthMask(false);
         glDepthFunc(GL_EQUAL);
         glDisable(GL_LIGHTING);
         glEnable(GL_BLEND);
         glBlendFunc(GL_SRC_COLOR, GL_ONE);
         glColor4ub((byte)128, (byte)64, (byte)204, (byte)255);
         for (int i = 0; i < 2; ++i) {
            glMatrixMode(GL_TEXTURE);
            glPushMatrix();
            glLoadIdentity();
            glScalef(1F / 3, 1F / 3, 1F / 3);
            glRotatef(30 - 60 * i, 0, 0, 1);
            glTranslatef(0, 4.5F * (0.001F + i * 0.003F) * 20, 0);
            glMatrixMode(GL_MODELVIEW);
            for (ModelRenderer part : parts) if (part != null) part.render(0.0625F);
            glMatrixMode(GL_TEXTURE);
            glPopMatrix();
            glMatrixMode(GL_MODELVIEW);
         }
         glPopAttrib();
      }
      glPopMatrix();
      glPopAttrib();
      this.reference();
      this.root.player(0, -0.9F, -1, 156);
      PlayerBatch.Group group = this.batch.group(p == null ? 1 : 0, texture, null, false);
      for (ModelRenderer part : parts) {
         if (part == null) continue;
         this.part.part(this.root, part, 0);
         group.add(this.part, part.instanceBox(), LIGHT, tint, overlay, 0, 0);
         if (glint) this.batch.group(3, SKIN, null, true).add(this.part, part.instanceBox(), LIGHT, 0xFF8040CC, overlay, 0, 4.5F);
      }
      check(this.batch.flush(this.textures) == (glint ? 3 : 1), "pass order");
      check(glGetInteger(GL_CURRENT_PROGRAM) == 0 && glGetInteger(GL_VERTEX_ARRAY_BINDING) == 0, "restore");
      this.compare(name);
   }

   private static PlayerMesh item() {
      int[] quad = new int[28];
      for (int v = 0; v < 4; ++v) {
         float x = v == 1 || v == 2 ? 1 : 0;
         float y = v >= 2 ? 1 : 0;
         quad[7 * v] = quad[7 * v + 4] = Float.floatToIntBits(x);
         quad[7 * v + 1] = quad[7 * v + 5] = Float.floatToIntBits(y);
         quad[7 * v + 2] = Float.floatToIntBits(0.5F);
      }
      BakedQuad face = new BakedQuad(quad, -1, EnumFacing.SOUTH);
      SimpleBakedModel model = new SimpleBakedModel(Collections.singletonList(face), Collections.nCopies(6, Collections.emptyList()),
         false, true, null, ItemCameraTransforms.DEFAULT);
      return PlayerMesh.bake(model, null, new ItemModelListCache.Entry(), 0);
   }

   private static void handQuad() {
      glNormal3b((byte)0, (byte)0, (byte)127);
      glBegin(GL_QUADS);
      glTexCoord2f(0, 0); glVertex3f(0, 0, 0.5F);
      glTexCoord2f(1, 0); glVertex3f(1, 0, 0.5F);
      glTexCoord2f(1, 1); glVertex3f(1, 1, 0.5F);
      glTexCoord2f(0, 1); glVertex3f(0, 1, 0.5F);
      glEnd();
   }

   private void hand(PlayerMesh item, boolean enchanted) {
      ModelPlayer player = new ModelPlayer(0, true);
      ModelRenderer arm = player.bipedRightArm;
      arm.rotateAngleZ = 0.08F;
      arm.rotateAngleX = -0.35F;
      GlStateManager.disableFog();
      glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT);
      glPushMatrix();
      glTranslatef(0, -0.9F, -1);
      glRotatef(24, 0, 1, 0);
      glScalef(-0.9375F, -0.9375F, 0.9375F);
      glTranslatef(0, -1.5078125F, 0);
      player.postRenderArm(0.0625F);
      glTranslatef(-0.0625F, 0.4375F, 0.0625F);
      glTranslatef(-0.5F, -0.5F, -0.5F);
      glColor4f(1, 1, 1, 1);
      handQuad();
      if (enchanted) {
         glPushAttrib(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT | GL_ENABLE_BIT | GL_CURRENT_BIT);
         glDepthMask(false);
         glDepthFunc(GL_EQUAL);
         glDisable(GL_LIGHTING);
         glDisable(GL_ALPHA_TEST);
         glEnable(GL_BLEND);
         glBlendFunc(GL_SRC_COLOR, GL_ONE);
         glColor4ub((byte)128, (byte)64, (byte)204, (byte)255);
         for (int i = 0; i < 2; ++i) {
            glMatrixMode(GL_TEXTURE);
            glPushMatrix();
            glScalef(8, 8, 8);
            glTranslatef((i == 0 ? 0.4F : -0.7F) / 8, 0, 0);
            glRotatef(i == 0 ? -50 : 10, 0, 0, 1);
            handQuad();
            glPopMatrix();
         }
         glMatrixMode(GL_MODELVIEW);
         glPopAttrib();
      }
      glPopMatrix();
      this.reference();
      this.part.part(this.root, arm, 0);
      this.part.attach(this.root, this.part, arm, 1);
      this.part.heldItem(item.model.getItemCameraTransforms().thirdPerson);
      this.batch.group(PlayerBatch.ITEM, TextureMap.locationBlocksTexture, item, false).add(this.part, null, LIGHT, -1, new float[4], 0, 0);
      if (enchanted) {
         this.batch.group(PlayerBatch.ITEM + 1, SKIN, item, true).add(this.part, null, LIGHT, 0xFF8040CC, new float[4], 0.4F, -0.7F);
      }
      check(this.batch.flush(this.textures) == (enchanted ? 3 : 1), "hand draw");
      this.compare(enchanted ? "held glint" : "held");
   }

   private void crowd(PlayerMesh item) {
      ModelPlayer model = new ModelPlayer(0, false);
      float[] box = model.bipedBody.instanceBox();
      float[] overlay = new float[4];
      for (int i = 0; i < 50; i++) {
         this.root.player((i % 10 - 5) * 0.2F, -1, -i / 10F, i * 15);
         ResourceLocation face = new ResourceLocation("crowd/" + i);
         SimpleTexture source = new SimpleTexture(face, false);
         texture(source.getGlTextureId(), 64, i * 3);
         this.crowdSkins.put(face, source);
         PlayerBatch.Group body = this.batch.group(PlayerBatch.SKIN, face, null, false);
         for (int j = 0; j < 12; j++) {
            body.add(this.root, box, LIGHT, -1, overlay, 0, 0);
         }
         for (int slot = 0; slot < 4; slot++) {
            for (int j = 0; j < (slot == 0 || slot == 3 ? 2 : 3); ++j) {
               this.batch.group(1 + slot * 3, SKIN, null, false).add(this.root, box, LIGHT, -1, overlay, 0, 0);
            }
         }
         this.batch.group(PlayerBatch.ITEM, TextureMap.locationBlocksTexture, item, false).add(this.root, null, LIGHT, -1, overlay, 0, 0);
      }
      int draws = this.batch.flush(this.textures);
      check(draws == 6, "crowd draws: " + draws);
      this.textures.bindTexture(SKIN);
      for (SimpleTexture source : this.crowdSkins.values()) GlStateManager.deleteTexture(source.getGlTextureId());
      this.crowdSkins.clear();
      check(this.batch.flush(this.textures) == 0, "batch consumed twice");
      this.batch.group(3, OTHER, null, true).add(this.root, box, LIGHT, -8372020, overlay, 0, 4.5F);
      this.batch.group(PlayerBatch.ITEM + 1, OTHER, item, true).add(this.root, null, LIGHT, -8372020, overlay, 0.4F, -0.7F);
      check(this.batch.flush(this.textures) == 4, "two passes per glint");
      check(glGetError() == 0 && glGetBoolean(GL_DEPTH_WRITEMASK) && glGetInteger(GL_DEPTH_FUNC) == GL_LEQUAL, "state after glint");
      System.out.println("crowd 50 players, 200 armor slots, 50 items: " + draws + " draws");
   }

   private void run() {
      this.setup();
      this.model(new ModelPlayer(0, false), "normal", 0, -1, false);
      this.model(new ModelPlayer(0, true), "slim", GL_LINEAR, -1, false);
      this.model(new ModelPlayer(0, true), "second skin", 0, -1, false);
      this.model(new ModelBiped(1), "enchanted", 0, -1, false);
      this.model(new ModelBiped(1), "armor", GL_EXP, -1, false);
      this.model(new ModelBiped(0.5F), "leggings", 0, -1, false);
      this.model(new ModelBiped(0.5F), "team tint", GL_EXP2, 0xFFECB183, false);
      this.model(new ModelPlayer(0, false), "hurt", 0, -1, true);
      PlayerMesh item = item();
      this.hand(item, false);
      this.hand(item, true);
      this.crowd(item);
      int buffer = item.buffer;
      item.release(true);
      check(buffer != 0 && !glIsBuffer(buffer), "release item");
      this.batch.release();
      check(this.batch.begin(), "recreate");
      this.model(new ModelPlayer(0, false), "reload", 0, -1, false);
      check(this.failures == 0, this.failures + " parity failures");
   }

   public static void main(String[] args) throws Exception {
      VideoSettings.init(new GameSettings());
      Display.setVisible(false);
      Display.setDisplayMode(new DisplayMode(SIZE, SIZE));
      Display.create(new PixelFormat().withDepthBits(24));
      PlayerInstancesSmoke test = new PlayerInstancesSmoke();
      try {
         test.run();
         Display.destroy();
         Display.setVisible(false);
         Display.create(new PixelFormat().withDepthBits(24));
         int foreign = glGenBuffers();
         glBindBuffer(GL_ARRAY_BUFFER, foreign);
         check(test.batch.begin() && glIsBuffer(foreign), "rebuild without deleting names in new context");
         glDeleteBuffers(foreign);
         check(glGetError() == 0, "recreated context");
      } finally {
         test.batch.release();
         Display.destroy();
      }
   }
}

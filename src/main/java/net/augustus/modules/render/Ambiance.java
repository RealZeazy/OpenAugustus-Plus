package net.augustus.modules.render;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.LinearGradientPaint;
import java.awt.RadialGradientPaint;
import java.awt.RenderingHints;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.image.BufferedImage;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import net.augustus.Augustus;
import net.augustus.events.EventLoadWorld;
import net.augustus.events.EventPacket;
import net.augustus.events.EventWorldColor;
import net.augustus.events.EventWorldTime;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.listeners.PacketListener;
import net.augustus.events.listeners.RenderListener;
import net.augustus.events.listeners.WorldColorListener;
import net.augustus.events.listeners.WorldTimeListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.render.BufferedImageTextureUtil;
import net.augustus.render.RenderUtil;
import net.augustus.render.StencilUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.settings.StringValue;
import net.augustus.utils.render.BlackWhiteRenderer;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.WorldRenderer;
import net.minecraft.client.renderer.entity.RenderManager;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.shader.Framebuffer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.play.server.S03PacketTimeUpdate;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;
import org.lwjgl.opengl.GL11;

public class Ambiance extends Module implements PacketListener, WorldColorListener, WorldTimeListener, RenderListener, LoadWorldListener {
   public final DoubleValue time;
   public final DoubleValue timeSpeed;
   public final DoubleValue rain;
   public final BooleanValue snow;
   public final DoubleValue thunder;
   public final BooleanValue customWorldColor;
   public final ColorSetting worldColor;
   public final BooleanValue customFogColor;
   public final ColorSetting fogColor;
   public final BooleanValue customFogDistance;
   public final DoubleValue fogDistance;
   public final SettingGroup blackWhiteGroup;
   public final BooleanValue blackWhite;
   public final SettingGroup blackWhiteToggles;
   public final BooleanValue bwWorld;
   public final BooleanValue bwPlayers;
   public final BooleanValue bwMob;
   public final BooleanValue bwMyself;
   public final BooleanValue bwHands;
   public final BooleanValue bwHud;
   public final BooleanValue bwHotbar;
   public final BooleanValue bwInventory;
   public final SettingGroup blackWhiteLook;
   public final DoubleValue bwSaturation;
   public final DoubleValue bwContrast;
   public final DoubleValue bwBrightness;
   public final BooleanValue bwInvert;
   public final BooleanValue bwAffectFog;
   public final SettingGroup particleGroup;
   public final BooleanValue particlesEnabled;
   public final StringValue particleType;
   public final DoubleValue particleAmount;
   public final DoubleValue particleLifetime;
   public final DoubleValue particleSize;
   public final DoubleValue particleRadius;
   public final DoubleValue particleBrightness;
   public final StringValue particleSpawn;
   public final DoubleValue particleYMin;
   public final DoubleValue particleYMax;
   public final DoubleValue particleRenderDistance;
   public final DoubleValue particleSpin;
   public final DoubleValue particleMaxCount;
   public final BooleanValue particlePreventInsideBlock;
   public final BooleanValue particleHideBehindWall;
   public final SettingGroup particlePhysicsGroup;
   public final StringValue particleDirection;
   public final DoubleValue particleSpeed;
   public final DoubleValue particleSpread;
   public final DoubleValue particleGravity;
   public final DoubleValue particleDrag;
   public final DoubleValue particleWind;
   public final DoubleValue particleBounce;
   private static final int PARTICLE_TEXTURE_SIZE = 128;
   private static final long PARTICLE_VISIBILITY_INTERVAL_MS = 100L;
   private static final String[] PARTICLE_TYPES = new String[]{"Orbs", "Stars", "Snowflakes", "Hearts", "Dollars", "Sparkles"};
   public long elapsedTimeOffset;
   private final int[] particleTextures = new int[PARTICLE_TYPES.length];
   private final byte[] particleTextureStates = new byte[PARTICLE_TYPES.length];
   private float savedRainStrength;
   private float savedThunderStrength;
   private final List<WorldParticle> particles = new ArrayList<>();
   private final List<WorldParticle> particlePool = new ArrayList<>();
   private long lastFrameNanos;
   private double spawnAccumulator;
   private float cameraRightX;
   private float cameraRightY;
   private float cameraRightZ;
   private float cameraUpX;
   private float cameraUpY;
   private float cameraUpZ;
   private float cameraForwardX;
   private float cameraForwardY;
   private float cameraForwardZ;
   private double cameraX;
   private double cameraY;
   private double cameraZ;

   public Ambiance() {
       super("Ambiance", "Ambiente", new Color(224, 93, 40), Categorys.RENDER);
      this.time = new DoubleValue(this, "Time", 1900.0, 0.0, 24000.0, 0);
      this.timeSpeed = new DoubleValue(this, "TimeSpeed", 0.0, 0.0, 100.0, 1);
      this.rain = new DoubleValue(this, "Rain", 0.0, 0.0, 1.0, 2);
      this.snow = new BooleanValue(this, "Snow", false);
      this.thunder = new DoubleValue(this, "Thunder", 0.0, 0.0, 1.0, 2);
      this.customWorldColor = (BooleanValue)new BooleanValue(this, "CustomWorldColor", false).withChangeListener(() -> this.warnIfFullBrightGammaActive());
      ColorSetting colorSetting = new ColorSetting(this, "WorldColor", Augustus.getInstance().getClientColor());
      BooleanValue customWorldColor2 = this.customWorldColor;
      this.customWorldColor.getClass();
      BooleanValue booleanValue2 = customWorldColor2;
      this.worldColor = (ColorSetting)colorSetting.withVisibility(() -> booleanValue2.getValue());
      this.customFogColor = new BooleanValue(this, "CustomFogColor", false);
      ColorSetting colorSetting2 = new ColorSetting(this, "FogColor", Augustus.getInstance().getClientColor());
      customWorldColor2 = this.customFogColor;
      this.customFogColor.getClass();
      BooleanValue booleanValue3 = customWorldColor2;
      this.fogColor = (ColorSetting)colorSetting2.withVisibility(() -> booleanValue3.getValue());
      this.customFogDistance = new BooleanValue(this, "CustomFogDistance", false);
      DoubleValue stringValue = new DoubleValue(this, "FogDistance", 192.0, 0.0, 1000.0, 0);
      customWorldColor2 = this.customFogDistance;
      this.customFogDistance.getClass();
      BooleanValue booleanValue4 = customWorldColor2;
      this.fogDistance = stringValue.visibleWhen(() -> booleanValue4.getValue());
      this.blackWhiteGroup = new SettingGroup(this, "BlackWhite");
      this.blackWhite = new BooleanValue(this, "BlackWhite", false, this.blackWhiteGroup);
      this.blackWhiteToggles = new SettingGroup(this, "Toggles", this.blackWhiteGroup).visibleWhen(() -> this.blackWhite.getValue());
      this.bwWorld = new BooleanValue(this, "World", true, this.blackWhiteToggles);
      this.bwPlayers = new BooleanValue(this, "Players", true, this.blackWhiteToggles);
      this.bwMob = new BooleanValue(this, "Mob", true, this.blackWhiteToggles);
      this.bwMyself = new BooleanValue(this, "Myself", true, this.blackWhiteToggles);
      this.bwHands = new BooleanValue(this, "Hands", true, this.blackWhiteToggles);
      this.bwHud = new BooleanValue(this, "Hud", false, this.blackWhiteToggles);
      this.bwHotbar = new BooleanValue(this, "Hotbar", false, this.blackWhiteToggles);
      this.bwInventory = new BooleanValue(this, "Inventory", false, this.blackWhiteToggles);
      this.blackWhiteLook = new SettingGroup(this, "Look", this.blackWhiteGroup).visibleWhen(() -> this.blackWhite.getValue());
      this.bwSaturation = new DoubleValue(this, "Saturation", 0.0, 0.0, 1.0, 2, this.blackWhiteLook);
      this.bwContrast = new DoubleValue(this, "Contrast", 1.0, 0.5, 2.0, 2, this.blackWhiteLook);
      this.bwBrightness = new DoubleValue(this, "Brightness", 1.0, 0.5, 1.5, 2, this.blackWhiteLook);
      this.bwInvert = new BooleanValue(this, "Invert", false, this.blackWhiteLook);
      this.bwAffectFog = new BooleanValue(this, "AffectFog", true, this.blackWhiteLook);
      this.particleGroup = new SettingGroup(this, "Particles");
      this.particlesEnabled = new BooleanValue(this, "Particles", false, this.particleGroup);
      SettingVisibilityCondition particlesVisible = () -> this.particlesEnabled.getValue();
      this.particleType = (StringValue)new StringValue(
         this, "Type", "Orbs", new String[]{"Orbs", "Stars", "Snowflakes", "Hearts", "Dollars", "Sparkles"}, this.particleGroup
      ).withVisibility(particlesVisible);
      this.particleAmount = (DoubleValue)new DoubleValue(this, "Amount", 8.0, 1.0, 100.0, 1, this.particleGroup).visibleWhen(particlesVisible);
      this.particleLifetime = (DoubleValue)new DoubleValue(this, "Lifetime", 4.0, 0.5, 20.0, 1, this.particleGroup).visibleWhen(particlesVisible);
      this.particleSize = (DoubleValue)new DoubleValue(this, "Size", 0.12, 0.02, 0.5, 2, this.particleGroup).visibleWhen(particlesVisible);
      this.particleRadius = (DoubleValue)new DoubleValue(this, "Radius", 10.0, 1.0, 50.0, 1, this.particleGroup).visibleWhen(particlesVisible);
      this.particleBrightness = (DoubleValue)new DoubleValue(this, "Brightness", 1.0, 0.2, 1.5, 2, this.particleGroup).visibleWhen(particlesVisible);
      this.particleSpawn = (StringValue)new StringValue(this, "Spawn", "Around", new String[]{"Around", "Everywhere"}, this.particleGroup).withVisibility(particlesVisible);
      this.particleYMin = (DoubleValue)new DoubleValue(this, "YMin", -3.0, -32.0, 64.0, 1, this.particleGroup).visibleWhen(particlesVisible);
      this.particleYMin.withDisplayName("Y-Min");
      this.particleYMax = (DoubleValue)new DoubleValue(this, "YMax", 10.0, -32.0, 64.0, 1, this.particleGroup).visibleWhen(particlesVisible);
      this.particleYMax.withDisplayName("Y-Max");
      this.particleRenderDistance = (DoubleValue)new DoubleValue(this, "RenderDistance", 48.0, 8.0, 160.0, 0, this.particleGroup).visibleWhen(particlesVisible);
      this.particleSpin = (DoubleValue)new DoubleValue(this, "Spin", 1.0, 0.0, 3.0, 2, this.particleGroup).visibleWhen(particlesVisible);
      this.particleMaxCount = (DoubleValue)new DoubleValue(this, "MaxParticles", 200.0, 20.0, 600.0, 0, this.particleGroup).visibleWhen(particlesVisible);
      this.particlePreventInsideBlock = (BooleanValue)new BooleanValue(this, "PreventParticlesInsideBlock", false, this.particleGroup).withVisibility(particlesVisible);
      this.particleHideBehindWall = (BooleanValue)new BooleanValue(this, "HideBehindWall", false, this.particleGroup).withVisibility(particlesVisible);
      this.particlePhysicsGroup = new SettingGroup(this, "ParticlePhysics", this.particleGroup).visibleWhen(particlesVisible);
      this.particleDirection = new StringValue(
         this, "Direction", "Up", new String[]{"Up", "Down", "Random", "AroundPlayer", "Wind", "Outwards"}, this.particlePhysicsGroup
      );
      this.particleSpeed = new DoubleValue(this, "Speed", 0.6, 0.05, 4.0, 2, this.particlePhysicsGroup);
      this.particleSpread = new DoubleValue(this, "Spread", 0.2, 0.0, 2.0, 2, this.particlePhysicsGroup);
      this.particleGravity = new DoubleValue(this, "Gravity", 0.15, -1.0, 3.0, 2, this.particlePhysicsGroup);
      this.particleDrag = new DoubleValue(this, "Drag", 0.4, 0.0, 5.0, 2, this.particlePhysicsGroup);
      this.particleWind = new DoubleValue(this, "Wind", 0.2, -2.0, 2.0, 2, this.particlePhysicsGroup);
      this.particleBounce = new DoubleValue(this, "Bounce", 0.0, 0.0, 1.0, 2, this.particlePhysicsGroup);
      this.savedRainStrength = 0.0F;
      this.savedThunderStrength = 0.0F;
   }

   @Override
   public void onEnable() {
      this.elapsedTimeOffset = 0L;
      this.resetParticles();
      if (mc.theWorld != null) {
         this.savedRainStrength = mc.theWorld.getRainStrength(1.0F);
         this.savedThunderStrength = mc.theWorld.getThunderStrength(1.0F);
      }
   }

   @Override
   public void onDisable() {
      this.elapsedTimeOffset = 0L;
      this.resetParticles();
      if (mc.theWorld != null) {
         mc.theWorld.setRainStrength(this.savedRainStrength);
         mc.theWorld.setThunderStrength(this.savedThunderStrength);
      }
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)26);
      this.toggleEventSubscription((byte)44);
      this.toggleEventSubscription((byte)45);
      this.toggleEventSubscription((byte)32);
      this.toggleEventSubscription((byte)17);
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.resetParticles();
   }

   private void resetParticles() {
      for (WorldParticle particle : this.particles) {
         if (this.particlePool.size() < 600) {
            this.particlePool.add(particle);
         }
      }

      this.particles.clear();
      this.spawnAccumulator = 0.0;
      this.lastFrameNanos = 0L;
   }

   private boolean needsEntityStencil() {
      boolean world = this.bwWorld.getValue();
      boolean players = this.bwPlayers.getValue();
      boolean mob = this.bwMob.getValue();
      boolean myself = this.bwMyself.getValue();
      return (world || players || mob || myself) && !(world && players && mob && myself);
   }

   private boolean needsHandStencil() {
      return this.bwHands.getValue() && !this.bwHud.getValue();
   }

   public boolean hasActiveBlackWhite() {
      return this.isToggled() && this.blackWhite.getValue();
   }

   public boolean needsBlackWhiteStencil() {
      if (!this.hasActiveBlackWhite()) {
         return false;
      }

      if (ShaderPipeline.shaderPackLoaded && ShaderPipeline.isShadowPass) {
         return false;
      }

      return this.needsEntityStencil() || this.needsHandStencil();
   }

   public void prepareBlackWhiteStencil() {
      if (!this.needsBlackWhiteStencil()) {
         return;
      }

      Framebuffer framebuffer = mc.getFramebuffer();
      if (framebuffer == null) {
         return;
      }

      framebuffer.bindFramebuffer(false);
      StencilUtil.checkSetupFBO(framebuffer);
      GL11.glStencilMask(255);
      GL11.glDisable(GL11.GL_STENCIL_TEST);
      boolean scissorEnabled = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
      if (scissorEnabled) {
         GL11.glDisable(GL11.GL_SCISSOR_TEST);
      }

      GL11.glClear(GL11.GL_STENCIL_BUFFER_BIT);
      if (scissorEnabled) {
         GL11.glEnable(GL11.GL_SCISSOR_TEST);
      }
   }

   public boolean beginBlackWhiteEntityMask(EntityLivingBase entity) {
      if (entity == null || !this.hasActiveBlackWhite() || !this.needsEntityStencil()) {
         return false;
      }

      if (ShaderPipeline.shaderPackLoaded && ShaderPipeline.isShadowPass) {
         return false;
      }

      int mask;
      if (entity == mc.thePlayer) {
         mask = BlackWhiteRenderer.STENCIL_SELF;
      } else if (entity instanceof EntityPlayer) {
         mask = BlackWhiteRenderer.STENCIL_PLAYERS;
      } else {
         mask = BlackWhiteRenderer.STENCIL_MOB;
      }

      BlackWhiteRenderer.beginStencilMask(mask);
      return true;
   }

   public void endBlackWhiteEntityMask() {
      BlackWhiteRenderer.endStencilMask();
   }

   public boolean beginBlackWhiteHandMask() {
      if (!this.hasActiveBlackWhite() || !this.needsHandStencil()) {
         return false;
      }

      if (ShaderPipeline.shaderPackLoaded && ShaderPipeline.isShadowPass) {
         return false;
      }

      BlackWhiteRenderer.beginStencilMask(BlackWhiteRenderer.STENCIL_HAND);
      return true;
   }

   public void endBlackWhiteHandMask() {
      BlackWhiteRenderer.endStencilMask();
   }

   private void applyWorldBlackWhite() {
      boolean world = this.bwWorld.getValue();
      boolean players = this.bwPlayers.getValue();
      boolean mob = this.bwMob.getValue();
      boolean myself = this.bwMyself.getValue();
      if (!world && !players && !mob && !myself) {
         return;
      }

      float saturation = (float)this.bwSaturation.getValue();
      float contrast = (float)this.bwContrast.getValue();
      float brightness = (float)this.bwBrightness.getValue();
      boolean invert = this.bwInvert.getValue();
      if (world && players && mob && myself) {
         BlackWhiteRenderer.apply(saturation, contrast, brightness, invert);
         return;
      }

      if (world) {
         BlackWhiteRenderer.applyWithStencil(saturation, contrast, brightness, invert, 0, 255);
      }

      if (players) {
         BlackWhiteRenderer.applyWithStencil(
            saturation, contrast, brightness, invert, BlackWhiteRenderer.STENCIL_PLAYERS, 255
         );
      }

      if (mob) {
         BlackWhiteRenderer.applyWithStencil(saturation, contrast, brightness, invert, BlackWhiteRenderer.STENCIL_MOB, 255);
      }

      if (myself) {
         BlackWhiteRenderer.applyWithStencil(
            saturation, contrast, brightness, invert, BlackWhiteRenderer.STENCIL_SELF, 255
         );
      }
   }

   private void applyBlackWhiteLook() {
      BlackWhiteRenderer.apply(
         (float)this.bwSaturation.getValue(),
         (float)this.bwContrast.getValue(),
         (float)this.bwBrightness.getValue(),
         this.bwInvert.getValue()
      );
   }

   @Override
   public void onRender(float partialTicks) {
      if (mc.thePlayer == null || mc.theWorld == null) {
         this.resetParticles();
         return;
      }

      if (this.blackWhite.getValue()) {
         this.applyWorldBlackWhite();
      }

      this.updateParticles(partialTicks);
      this.renderParticles();
   }

   @Override
   public void onRender2(float partialTicks, ScaledResolution sr) {
      if (!this.blackWhite.getValue() || mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      if (this.isToggled() && this.needsHandStencil()) {
         BlackWhiteRenderer.applyWithStencil(
            (float)this.bwSaturation.getValue(),
            (float)this.bwContrast.getValue(),
            (float)this.bwBrightness.getValue(),
            this.bwInvert.getValue(),
            BlackWhiteRenderer.STENCIL_HAND,
            255
         );
      }
   }

   @Override
   public void onRender(float partialTicks, ScaledResolution sr) {
      if (!this.blackWhite.getValue() || mc.thePlayer == null || mc.theWorld == null || sr == null) {
         return;
      }

      if (this.bwHud.getValue()) {
         this.applyBlackWhiteLook();
         return;
      }

      if (this.bwHotbar.getValue()) {
         int scale = Math.max(1, mc.displayWidth / Math.max(1, sr.getScaledWidth()));
         int width = 182 * scale;
         int height = 22 * scale;
         int x = (mc.displayWidth - width) / 2;
         BlackWhiteRenderer.applyRegion(
            (float)this.bwSaturation.getValue(),
            (float)this.bwContrast.getValue(),
            (float)this.bwBrightness.getValue(),
            this.bwInvert.getValue(),
            x,
            0,
            width,
            height
         );
      }
   }

   public void onScreenRendered() {
      if (this.blackWhite.getValue() && mc.currentScreen instanceof GuiContainer && this.bwInventory.getValue()) {
         this.applyBlackWhiteLook();
      }
   }

   private void desaturateWorldColor(EventWorldColor event) {
      float red = event.getRed();
      float green = event.getGreen();
      float blue = event.getBlue();
      float luminance = 0.299F * red + 0.587F * green + 0.114F * blue;
      if (this.bwInvert.getValue()) {
         luminance = 1.0F - luminance;
      }

      float factor = (float)this.bwSaturation.getValue();
      red = red * factor + luminance * (1.0F - factor);
      green = green * factor + luminance * (1.0F - factor);
      blue = blue * factor + luminance * (1.0F - factor);
      float contrast = (float)this.bwContrast.getValue();
      float brightness = (float)this.bwBrightness.getValue();
      red = clamp(((red - 0.5F) * contrast + 0.5F) * brightness);
      green = clamp(((green - 0.5F) * contrast + 0.5F) * brightness);
      blue = clamp(((blue - 0.5F) * contrast + 0.5F) * brightness);
      event.setRed(red * 255.0F);
      event.setGreen(green * 255.0F);
      event.setBlue(blue * 255.0F);
   }

   private static float clamp(float value) {
      return Math.max(0.0F, Math.min(1.0F, value));
   }

   @Override
   public void onWorldColor(EventWorldColor event) {
      if (this.blackWhite.getValue() && this.bwWorld.getValue()) {
         this.desaturateWorldColor(event);
      } else if (this.customWorldColor.getValue()) {
         this.worldColor.getColorInt((byte)0);
         event.setRed((float)this.worldColor.getRed());
         event.setGreen((float)this.worldColor.getGreen());
         event.setBlue((float)this.worldColor.getBlue());
      }
   }

   @Override
   public void onWorldColor2(EventWorldColor event) {
      if (this.blackWhite.getValue() && this.bwWorld.getValue() && this.bwAffectFog.getValue()) {
         this.desaturateWorldColor(event);
      } else if (this.customFogColor.getValue()) {
         this.fogColor.getColorInt((byte)0);
         event.setRed((float)this.fogColor.getRed());
         event.setGreen((float)this.fogColor.getGreen());
         event.setBlue((float)this.fogColor.getBlue());
      }
   }

   @Override
   public void onPacket(EventPacket event) {
      if (event.getPacket() instanceof S03PacketTimeUpdate) {
         event.cancel();
      }
   }

   @Override
   public void onWorldTime(EventWorldTime event) {
      this.elapsedTimeOffset = this.timeSpeed.getValue() > 0.0 ? (long)((double)this.elapsedTimeOffset + this.timeSpeed.getValue()) : 0L;
      event.setWorldTime((long)(this.time.getValue() + (double)this.elapsedTimeOffset));
      if (this.elapsedTimeOffset > 24000L) {
         this.elapsedTimeOffset = 0L;
      }
   }

   private void warnIfFullBrightGammaActive() {
      if (Augustus.getInstance().getModuleManager().fullBright.isToggled() && Augustus.getInstance().getModuleManager().fullBright.mode.getSelectedValue().equals("Gamma") && this.customWorldColor.getValue()) {
         this.sendChatMessage2("Disable gamma mode in FullBright module");
      }
   }

   private void updateParticles(float partialTicks) {
      if (!this.particlesEnabled.getValue()) {
         if (!this.particles.isEmpty()) {
            this.resetParticles();
         }

         this.lastFrameNanos = 0L;
         return;
      }

      long now = System.nanoTime();
      double dt;
      if (this.lastFrameNanos == 0L) {
         dt = 0.016;
      } else {
         dt = (double)(now - this.lastFrameNanos) / 1.0E9;
      }

      this.lastFrameNanos = now;
      if (dt <= 0.0) {
         return;
      }

      if (dt > 0.1) {
         dt = 0.1;
      }

      int maxParticles = (int)MathHelper.clamp_double(this.particleMaxCount.getValue(), 10.0, 600.0);
      this.spawnAccumulator += this.particleAmount.getValue() * dt;
      int guard = 0;
      while (this.spawnAccumulator >= 1.0 && guard < 100) {
         this.spawnAccumulator -= 1.0;
         if (this.particles.size() < maxParticles) {
            this.spawnParticle();
         }

         guard++;
      }

      if (this.spawnAccumulator > 2.0) {
         this.spawnAccumulator = 2.0;
      }

      double gravityValue = this.particleGravity.getValue();
      double dragValue = this.particleDrag.getValue();
      double windValue = this.particleWind.getValue();
      double bounceValue = this.particleBounce.getValue();
      double dragFactor = Math.exp(-dragValue * dt);
      for (int i = this.particles.size() - 1; i >= 0; i--) {
         WorldParticle particle = this.particles.get(i);
         particle.age += dt;
         if (particle.age >= particle.life) {
            this.releaseParticle(i);
            continue;
         }

         particle.vx = particle.vx * dragFactor + windValue * dt;
         particle.vy = particle.vy * dragFactor - gravityValue * dt;
         particle.vz *= dragFactor;
         particle.x += particle.vx * dt;
         particle.y += particle.vy * dt;
         particle.z += particle.vz * dt;
         if ((gravityValue != 0.0 || bounceValue > 0.0) && physicsCollides(particle.x, particle.y, particle.z)) {
            if (bounceValue > 0.0 && particle.vy < 0.0) {
               particle.y += 0.05;
               particle.vy = -particle.vy * bounceValue;
               particle.vx *= 0.7;
               particle.vz *= 0.7;
            } else {
               particle.vy = 0.0;
               particle.vx *= 0.6;
               particle.vz *= 0.6;
            }
         }
      }
   }

   private static boolean physicsCollides(double x, double y, double z) {
      if (mc.theWorld == null) {
         return false;
      }

      int blockY = (int)Math.floor(y);
      if (blockY < 0 || blockY > 255) {
         return false;
      }

      return mc.theWorld.getBlockState2((int)Math.floor(x), blockY, (int)Math.floor(z)).getBlock().getMaterial().isSolid();
   }

   private static boolean isInsideSolidBlock(double x, double y, double z) {
      if (mc.theWorld == null) {
         return false;
      }

      int blockX = (int)Math.floor(x);
      int blockY = (int)Math.floor(y);
      int blockZ = (int)Math.floor(z);
      if (blockY < 0 || blockY > 255) {
         return false;
      }

      return mc.theWorld.getBlockState2(blockX, blockY, blockZ).getBlock().getMaterial().isSolid();
   }

   private static boolean isHiddenBehindWall(double eyeX, double eyeY, double eyeZ, double x, double y, double z) {
      if (mc.theWorld == null) {
         return false;
      }

      Vec3 eye = new Vec3(eyeX, eyeY, eyeZ);
      Vec3 target = new Vec3(x, y, z);
      MovingObjectPosition hit = mc.theWorld.rayTraceBlocks(
         eye.xCoord, eye.yCoord, eye.zCoord, target.xCoord, target.yCoord, target.zCoord, false, true, false
      );
      return hit != null && hit.hitVec != null && hit.hitVec.squareDistanceTo(eye) < eye.squareDistanceTo(target) - 0.01;
   }

   private WorldParticle acquireParticle() {
      int poolSize = this.particlePool.size();
      return poolSize > 0 ? this.particlePool.remove(poolSize - 1) : new WorldParticle();
   }

   private void releaseParticle(int index) {
      int last = this.particles.size() - 1;
      WorldParticle removed = index == last ? this.particles.remove(last) : this.particles.set(index, this.particles.remove(last));
      if (this.particlePool.size() < 600) {
         this.particlePool.add(removed);
      }
   }

   private void spawnParticle() {
      ThreadLocalRandom random = ThreadLocalRandom.current();
      double radius = this.particleRadius.getValue();
      double x = 0.0;
      double y = 0.0;
      double z = 0.0;
      double headY = mc.thePlayer.posY + (double)mc.thePlayer.height;
      boolean preventInside = this.particlePreventInsideBlock.getValue();
      int attempts = preventInside ? 8 : 1;

      for (int attempt = 0; attempt < attempts; attempt++) {
         if ("Everywhere".equals(this.particleSpawn.getSelectedValue())) {
            double distance = radius * Math.cbrt(random.nextDouble());
            double cosTheta = random.nextDouble() * 2.0 - 1.0;
            double sinTheta = Math.sqrt(Math.max(0.0, 1.0 - cosTheta * cosTheta));
            double phi = random.nextDouble() * Math.PI * 2.0;
            x = mc.thePlayer.posX + distance * sinTheta * Math.cos(phi);
            y = headY + distance * cosTheta;
            z = mc.thePlayer.posZ + distance * sinTheta * Math.sin(phi);
         } else {
            double angle = random.nextDouble() * Math.PI * 2.0;
            double distance = Math.sqrt(random.nextDouble()) * radius;
            double minY = Math.min(this.particleYMin.getValue(), this.particleYMax.getValue());
            double maxY = Math.max(this.particleYMin.getValue(), this.particleYMax.getValue());
            x = mc.thePlayer.posX + Math.cos(angle) * distance;
            y = headY + minY + random.nextDouble() * (maxY - minY);
            z = mc.thePlayer.posZ + Math.sin(angle) * distance;
         }

         if (!preventInside || !isInsideSolidBlock(x, y, z)) {
            break;
         }

         if (attempt == attempts - 1) {
            return;
         }
      }

      double particleSpeed = this.particleSpeed.getValue();
      double spreadValue = this.particleSpread.getValue();
      double vx;
      double vy;
      double vz;
      String dir = this.particleDirection.getSelectedValue();
      if (dir.equals("Down")) {
         vx = 0.0;
         vy = -particleSpeed;
         vz = 0.0;
      } else if (dir.equals("Random")) {
         vx = (random.nextDouble() * 2.0 - 1.0) * particleSpeed;
         vy = (random.nextDouble() * 2.0 - 1.0) * particleSpeed;
         vz = (random.nextDouble() * 2.0 - 1.0) * particleSpeed;
      } else if (dir.equals("AroundPlayer")) {
         double dx = x - mc.thePlayer.posX;
         double dz = z - mc.thePlayer.posZ;
         double length = Math.max(0.001, Math.sqrt(dx * dx + dz * dz));
         vx = -dz / length * particleSpeed;
         vy = 0.2 * particleSpeed;
         vz = dx / length * particleSpeed;
      } else if (dir.equals("Wind")) {
         vx = particleSpeed * 0.85;
         vy = 0.15 * particleSpeed;
         vz = particleSpeed * 0.35;
      } else if (dir.equals("Outwards")) {
         double dx = x - mc.thePlayer.posX;
         double dy = y - mc.thePlayer.posY;
         double dz = z - mc.thePlayer.posZ;
         double length = Math.max(0.001, Math.sqrt(dx * dx + dy * dy + dz * dz));
         vx = dx / length * particleSpeed;
         vy = dy / length * particleSpeed + 0.2 * particleSpeed;
         vz = dz / length * particleSpeed;
      } else {
         vx = 0.0;
         vy = particleSpeed;
         vz = 0.0;
      }

      vx += (random.nextDouble() * 2.0 - 1.0) * spreadValue * 0.3;
      vy += (random.nextDouble() * 2.0 - 1.0) * spreadValue * 0.3;
      vz += (random.nextDouble() * 2.0 - 1.0) * spreadValue * 0.3;
      double life = this.particleLifetime.getValue() * (0.7 + random.nextDouble() * 0.6);
      double size = this.particleSize.getValue() * (0.7 + random.nextDouble() * 0.7);
      WorldParticle particle = this.acquireParticle();
      particle.x = x;
      particle.y = y;
      particle.z = z;
      particle.vx = vx;
      particle.vy = vy;
      particle.vz = vz;
      particle.age = 0.0;
      particle.life = life;
      particle.size = size;
      particle.seed = (float)(random.nextDouble() * Math.PI * 2.0);
      particle.rotation = (float)(random.nextDouble() * Math.PI * 2.0);
      particle.spin = (float)((random.nextDouble() * 2.0 - 1.0) * 0.9);
      particle.hiddenBehindWall = false;
      particle.nextVisibilityCheckMs = 0L;
      particle.insideBlock = false;
      particle.nextBlockCheckMs = 0L;
      this.particles.add(particle);
   }

   private void renderParticles() {
      if (this.particles.isEmpty()) {
         return;
      }

      Entity view = mc.getRenderViewEntity();
      if (view == null) {
         return;
      }

      RenderManager renderManager = mc.getRenderManager();
      this.cameraX = renderManager.getRenderPosX();
      this.cameraY = renderManager.getRenderPosY();
      this.cameraZ = renderManager.getRenderPosZ();
      float yaw = (float)((double)view.rotationYaw * Math.PI / 180.0);
      float pitch = (float)((double)view.rotationPitch * Math.PI / 180.0);
      float sinYaw = (float)Math.sin(yaw);
      float cosYaw = (float)Math.cos(yaw);
      float sinPitch = (float)Math.sin(pitch);
      float cosPitch = (float)Math.cos(pitch);
      this.cameraRightX = -cosYaw;
      this.cameraRightY = 0.0F;
      this.cameraRightZ = -sinYaw;
      this.cameraUpX = -sinYaw * sinPitch;
      this.cameraUpY = cosPitch;
      this.cameraUpZ = cosYaw * sinPitch;
      this.cameraForwardX = -sinYaw * cosPitch;
      this.cameraForwardY = -sinPitch;
      this.cameraForwardZ = cosYaw * cosPitch;
      int typeIndex = this.getParticleTypeIndex(this.particleType.getSelectedValue());
      this.ensureParticleTexture(typeIndex);
      int texture = this.particleTextures[typeIndex];
      float baseBrightness = (float)Math.max(0.0F, Math.min(1.5F, this.particleBrightness.getValue()));
      double renderDistance = this.particleRenderDistance.getValue();
      double maxDistanceSq = renderDistance * renderDistance;
      boolean preventInside = this.particlePreventInsideBlock.getValue();
      boolean hideBehindWall = this.particleHideBehindWall.getValue();
      double eyeX = 0.0;
      double eyeY = 0.0;
      double eyeZ = 0.0;
      if (hideBehindWall) {
         Vec3 eye = view.getPositionEyes(mc.getTimer().renderPartialTicks);
         eyeX = eye.xCoord;
         eyeY = eye.yCoord;
         eyeZ = eye.zCoord;
      }

      float spinMultiplier = (float)Math.max(0.0, Math.min(3.0, this.particleSpin.getValue()));
      long nowMs = System.currentTimeMillis();
      RenderUtil.begin3DRender();
      if (texture > 0) {
         int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         GlStateManager.enableTexture2D();
         if (ShaderPipeline.shaderPackLoaded) {
            ShaderPipeline.enableTexture2D();
         }

         GlStateManager.bindTexture(texture);
         Tessellator tessellator = Tessellator.getInstance();
         WorldRenderer worldRenderer = tessellator.getWorldRenderer();
         worldRenderer.begin(7, DefaultVertexFormats.POSITION_TEX_COLOR);

         for (WorldParticle particle : this.particles) {
            double px = particle.x - this.cameraX;
            double py = particle.y - this.cameraY;
            double pz = particle.z - this.cameraZ;
            double distSq = px * px + py * py + pz * pz;
            if (distSq > maxDistanceSq) {
               continue;
            }

            double radius = particle.size * 1.5;
            double along = px * this.cameraForwardX + py * this.cameraForwardY + pz * this.cameraForwardZ;
            if (along < -radius) {
               continue;
            }

            if (preventInside) {
               if (nowMs >= particle.nextBlockCheckMs) {
                  particle.insideBlock = isInsideSolidBlock(particle.x, particle.y, particle.z);
                  particle.nextBlockCheckMs = nowMs + PARTICLE_VISIBILITY_INTERVAL_MS;
               }

               if (particle.insideBlock) {
                  continue;
               }
            }

            if (hideBehindWall) {
               if (nowMs >= particle.nextVisibilityCheckMs) {
                  particle.hiddenBehindWall = isHiddenBehindWall(eyeX, eyeY, eyeZ, particle.x, particle.y, particle.z);
                  particle.nextVisibilityCheckMs = nowMs + PARTICLE_VISIBILITY_INTERVAL_MS;
               }

               if (particle.hiddenBehindWall) {
                  continue;
               }
            }

            float progress = (float)(particle.age / particle.life);
            float fade = (float)Math.min(1.0, Math.min(particle.age * 5.0, (particle.life - particle.age) * 5.0));
            float alpha = Math.max(0.0F, Math.min(1.0F, fade * (1.0F - progress * 0.5F)));
            float tone = (0.65F + 0.35F * (float)Math.sin(particle.age * 6.0 + particle.seed)) * baseBrightness;
            tone = Math.max(0.0F, Math.min(1.0F, tone));
            float pulse = 0.92F + 0.08F * (float)Math.sin(particle.age * 3.0 + particle.seed);
            float halfSize = (float)particle.size * 1.5F * pulse;
            float rotation = particle.rotation + particle.spin * spinMultiplier * (float)particle.age;
            float cos = (float)Math.cos(rotation);
            float sin = (float)Math.sin(rotation);
            float rx = (this.cameraRightX * cos + this.cameraUpX * sin) * halfSize;
            float ry = (this.cameraRightY * cos + this.cameraUpY * sin) * halfSize;
            float rz = (this.cameraRightZ * cos + this.cameraUpZ * sin) * halfSize;
            float ux = (this.cameraUpX * cos - this.cameraRightX * sin) * halfSize;
            float uy = (this.cameraUpY * cos - this.cameraRightY * sin) * halfSize;
            float uz = (this.cameraUpZ * cos - this.cameraRightZ * sin) * halfSize;
            int c = Math.max(0, Math.min(255, (int)(tone * 255.0F)));
            int a = Math.max(0, Math.min(255, (int)(alpha * 255.0F)));
            worldRenderer.pos(px - rx - ux, py - ry - uy, pz - rz - uz).tex(0.0, 1.0).color(c, c, c, a).endVertex();
            worldRenderer.pos(px + rx - ux, py + ry - uy, pz + rz - uz).tex(1.0, 1.0).color(c, c, c, a).endVertex();
            worldRenderer.pos(px + rx + ux, py + ry + uy, pz + rz + uz).tex(1.0, 0.0).color(c, c, c, a).endVertex();
            worldRenderer.pos(px - rx + ux, py - ry + uy, pz - rz + uz).tex(0.0, 0.0).color(c, c, c, a).endVertex();
         }

         tessellator.draw();
         GlStateManager.bindTexture(previousTexture);
         GlStateManager.resetColor();
      } else {
         Tessellator tessellator = Tessellator.getInstance();
         WorldRenderer worldRenderer = tessellator.getWorldRenderer();
         worldRenderer.begin(7, DefaultVertexFormats.POSITION_COLOR);

         for (WorldParticle particle : this.particles) {
            double px = particle.x - this.cameraX;
            double py = particle.y - this.cameraY;
            double pz = particle.z - this.cameraZ;
            double distSq = px * px + py * py + pz * pz;
            if (distSq > maxDistanceSq) {
               continue;
            }

            float progress = (float)(particle.age / particle.life);
            float fade = (float)Math.min(1.0, Math.min(particle.age * 5.0, (particle.life - particle.age) * 5.0));
            float alpha = Math.max(0.0F, Math.min(1.0F, fade * (1.0F - progress * 0.5F)));
            float tone = (0.65F + 0.35F * (float)Math.sin(particle.age * 6.0 + particle.seed)) * baseBrightness;
            tone = Math.max(0.0F, Math.min(1.0F, tone));
            float halfSize = (float)particle.size * 1.5F;
            float rx = this.cameraRightX * halfSize;
            float rz = this.cameraRightZ * halfSize;
            float ux = this.cameraUpX * halfSize;
            float uy = this.cameraUpY * halfSize;
            float uz = this.cameraUpZ * halfSize;
            int c = Math.max(0, Math.min(255, (int)(tone * 255.0F)));
            int a = Math.max(0, Math.min(255, (int)(alpha * 255.0F)));
            worldRenderer.pos(px - rx - ux, py - uy, pz - rz - uz).color(c, c, c, a).endVertex();
            worldRenderer.pos(px + rx - ux, py - uy, pz + rz - uz).color(c, c, c, a).endVertex();
            worldRenderer.pos(px + rx + ux, py + uy, pz + rz + uz).color(c, c, c, a).endVertex();
            worldRenderer.pos(px - rx + ux, py + uy, pz - rz + uz).color(c, c, c, a).endVertex();
         }

         tessellator.draw();
         GlStateManager.resetColor();
      }

      RenderUtil.end3DRender();
   }

   private void ensureParticleTexture(int index) {
      if (index < 0 || index >= this.particleTextures.length || this.particleTextureStates[index] != 0) {
         return;
      }

      try {
         int previousTexture = GL11.glGetInteger(GL11.GL_TEXTURE_BINDING_2D);
         BufferedImage image = createParticleSprite(PARTICLE_TYPES[index]);
         if (image != null) {
            this.particleTextures[index] = BufferedImageTextureUtil.uploadTexture(image);
            this.particleTextureStates[index] = 1;
         } else {
            this.particleTextureStates[index] = 2;
         }

         GlStateManager.bindTexture(previousTexture);
      } catch (Throwable ignored) {
         this.particleTextures[index] = 0;
         this.particleTextureStates[index] = 2;
      }
   }

   private int getParticleTypeIndex(String type) {
      for (int i = 0; i < PARTICLE_TYPES.length; i++) {
         if (PARTICLE_TYPES[i].equals(type)) {
            return i;
         }
      }

      return 0;
   }

   private static BufferedImage createParticleSprite(String type) {
      BufferedImage image = new BufferedImage(PARTICLE_TEXTURE_SIZE, PARTICLE_TEXTURE_SIZE, BufferedImage.TYPE_INT_ARGB);
      Graphics2D g = image.createGraphics();
      g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
      g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
      g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
      g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
      float cx = PARTICLE_TEXTURE_SIZE / 2.0F;
      float cy = PARTICLE_TEXTURE_SIZE / 2.0F;
      if (type.equals("Stars")) {
         drawStarSprite(g, cx, cy);
      } else if (type.equals("Snowflakes")) {
         drawSnowflakeSprite(g, cx, cy);
      } else if (type.equals("Hearts")) {
         drawHeartSprite(g, cx, cy);
      } else if (type.equals("Dollars")) {
         drawDollarSprite(g, cx, cy);
      } else if (type.equals("Sparkles")) {
         drawSparkleSprite(g, cx, cy);
      } else {
         drawOrbSprite(g, cx, cy);
      }

      g.dispose();
      return image;
   }

   private static void drawGlow(Graphics2D g, float cx, float cy, float radius, int alpha) {
      RadialGradientPaint paint = new RadialGradientPaint(
         new Point2D.Float(cx, cy),
         radius,
         new float[]{0.0F, 0.35F, 0.7F, 1.0F},
         new Color[]{
            new Color(255, 255, 255, alpha),
            new Color(255, 255, 255, (int)(alpha * 0.5F)),
            new Color(255, 255, 255, (int)(alpha * 0.15F)),
            new Color(255, 255, 255, 0)
         }
      );
      g.setPaint(paint);
      g.fill(new Ellipse2D.Float(cx - radius, cy - radius, radius * 2.0F, radius * 2.0F));
   }

   private static void drawOrbSprite(Graphics2D g, float cx, float cy) {
      drawGlow(g, cx, cy, 62.0F, 115);
      RadialGradientPaint halo = new RadialGradientPaint(
         new Point2D.Float(cx, cy),
         36.0F,
         new float[]{0.0F, 0.65F, 1.0F},
         new Color[]{new Color(255, 255, 255, 95), new Color(255, 255, 255, 55), new Color(255, 255, 255, 0)}
      );
      g.setPaint(halo);
      g.fill(new Ellipse2D.Float(cx - 36.0F, cy - 36.0F, 72.0F, 72.0F));
      RadialGradientPaint body = new RadialGradientPaint(
         new Point2D.Float(cx, cy),
         28.0F,
         new float[]{0.0F, 0.35F, 0.72F, 1.0F},
         new Color[]{
            new Color(255, 255, 255, 255),
            new Color(246, 246, 246, 245),
            new Color(216, 216, 216, 195),
            new Color(200, 200, 200, 0)
         }
      );
      g.setPaint(body);
      g.fill(new Ellipse2D.Float(cx - 27.0F, cy - 27.0F, 54.0F, 54.0F));
      g.setColor(new Color(255, 255, 255, 145));
      g.setStroke(new BasicStroke(2.0F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(new Ellipse2D.Float(cx - 26.0F, cy - 26.0F, 52.0F, 52.0F));
      g.setColor(new Color(255, 255, 255, 195));
      g.fill(new Ellipse2D.Float(cx - 14.0F, cy - 16.0F, 12.0F, 8.0F));
   }

   private static void drawStarSprite(Graphics2D g, float cx, float cy) {
      drawGlow(g, cx, cy, 60.0F, 105);
      float outer = 46.0F;
      float inner = 19.0F;
      Path2D.Float star = new Path2D.Float();
      for (int i = 0; i < 10; i++) {
         double angle = -Math.PI / 2.0 + i * Math.PI / 5.0;
         float radius = i % 2 == 0 ? outer : inner;
         float x = cx + (float)Math.cos(angle) * radius;
         float y = cy + (float)Math.sin(angle) * radius;
         if (i == 0) {
            star.moveTo(x, y);
         } else {
            star.lineTo(x, y);
         }
      }

      star.closePath();
      RadialGradientPaint paint = new RadialGradientPaint(
         new Point2D.Float(cx, cy),
         outer,
         new float[]{0.0F, 0.55F, 1.0F},
         new Color[]{new Color(255, 255, 255, 255), new Color(245, 245, 245, 235), new Color(205, 205, 205, 155)}
      );
      g.setPaint(paint);
      g.fill(star);
      g.setColor(new Color(255, 255, 255, 175));
      g.setStroke(new BasicStroke(2.0F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(star);
   }

   private static void drawSnowflakeSprite(Graphics2D g, float cx, float cy) {
      drawGlow(g, cx, cy, 60.0F, 95);
      for (int pass = 0; pass < 2; pass++) {
         if (pass == 0) {
            g.setStroke(new BasicStroke(12.0F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 255, 255, 45));
         } else {
            g.setStroke(new BasicStroke(4.5F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            g.setColor(new Color(255, 255, 255, 245));
         }

         for (int i = 0; i < 6; i++) {
            double angle = i * Math.PI / 3.0;
            float dx = (float)Math.cos(angle);
            float dy = (float)Math.sin(angle);
            g.draw(new Line2D.Float(cx, cy, cx + dx * 46.0F, cy + dy * 46.0F));
            for (int branch = 0; branch < 2; branch++) {
               float distance = branch == 0 ? 27.0F : 38.0F;
               float length = branch == 0 ? 15.0F : 11.0F;
               float bx = cx + dx * distance;
               float by = cy + dy * distance;
               for (int side = -1; side <= 1; side += 2) {
                  double branchAngle = angle + side * Math.PI / 3.0;
                  g.draw(
                     new Line2D.Float(
                        bx,
                        by,
                        bx + (float)Math.cos(branchAngle) * length,
                        by + (float)Math.sin(branchAngle) * length
                     )
                  );
               }
            }
         }
      }

      g.setColor(new Color(255, 255, 255, 235));
      g.fill(new Ellipse2D.Float(cx - 5.0F, cy - 5.0F, 10.0F, 10.0F));
   }

   private static void drawHeartSprite(Graphics2D g, float cx, float cy) {
      drawGlow(g, cx, cy, 60.0F, 100);
      float scale = 1.85F;
      Path2D.Float heart = new Path2D.Float();
      for (int i = 0; i <= 72; i++) {
         double t = i * Math.PI * 2.0 / 72.0;
         double sin = Math.sin(t);
         double x = 16.0 * sin * sin * sin;
         double y = 13.0 * Math.cos(t) - 5.0 * Math.cos(2.0 * t) - 2.0 * Math.cos(3.0 * t) - Math.cos(4.0 * t);
         float px = cx + (float)(x * scale);
         float py = cy - 2.0F - (float)(y * scale);
         if (i == 0) {
            heart.moveTo(px, py);
         } else {
            heart.lineTo(px, py);
         }
      }

      heart.closePath();
      RadialGradientPaint paint = new RadialGradientPaint(
         new Point2D.Float(cx, cy),
         50.0F,
         new float[]{0.0F, 0.6F, 1.0F},
         new Color[]{new Color(255, 255, 255, 255), new Color(240, 240, 240, 235), new Color(205, 205, 205, 165)}
      );
      g.setPaint(paint);
      g.fill(heart);
      g.setColor(new Color(255, 255, 255, 180));
      g.setStroke(new BasicStroke(2.2F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(heart);
      g.setColor(new Color(255, 255, 255, 170));
      g.fill(new Ellipse2D.Float(cx - 24.0F, cy - 22.0F, 12.0F, 7.0F));
   }

   private static void drawDollarSprite(Graphics2D g, float cx, float cy) {
      drawGlow(g, cx, cy, 58.0F, 105);
      g.setColor(new Color(255, 255, 255, 55));
      g.fill(new Ellipse2D.Float(cx - 44.0F, cy - 44.0F, 88.0F, 88.0F));
      g.setColor(new Color(255, 255, 255, 120));
      g.setStroke(new BasicStroke(2.5F, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
      g.draw(new Ellipse2D.Float(cx - 43.0F, cy - 43.0F, 86.0F, 86.0F));
      g.setFont(new Font("SansSerif", Font.BOLD, 92));
      FontMetrics metrics = g.getFontMetrics();
      String text = "$";
      float x = cx - metrics.stringWidth(text) / 2.0F;
      float y = cy + (metrics.getAscent() - metrics.getDescent()) / 2.0F - 3.0F;
      g.setColor(new Color(90, 90, 90, 95));
      g.drawString(text, x + 2.0F, y + 2.0F);
      LinearGradientPaint paint = new LinearGradientPaint(
         cx,
         cy - 42.0F,
         cx,
         cy + 42.0F,
         new float[]{0.0F, 1.0F},
         new Color[]{Color.WHITE, new Color(218, 218, 218, 240)}
      );
      g.setPaint(paint);
      g.drawString(text, x, y);
   }

   private static void drawSparkleSprite(Graphics2D g, float cx, float cy) {
      drawGlow(g, cx, cy, 62.0F, 125);
      float outer = 54.0F;
      float inner = 10.0F;
      Path2D.Float sparkle = new Path2D.Float();
      for (int i = 0; i < 8; i++) {
         double angle = -Math.PI / 2.0 + i * Math.PI / 4.0;
         float radius = i % 2 == 0 ? outer : inner;
         float x = cx + (float)Math.cos(angle) * radius;
         float y = cy + (float)Math.sin(angle) * radius;
         if (i == 0) {
            sparkle.moveTo(x, y);
         } else {
            sparkle.lineTo(x, y);
         }
      }

      sparkle.closePath();
      RadialGradientPaint paint = new RadialGradientPaint(
         new Point2D.Float(cx, cy),
         outer,
         new float[]{0.0F, 0.45F, 1.0F},
         new Color[]{new Color(255, 255, 255, 255), new Color(245, 245, 245, 220), new Color(210, 210, 210, 115)}
      );
      g.setPaint(paint);
      g.fill(sparkle);
      RadialGradientPaint core = new RadialGradientPaint(
         new Point2D.Float(cx, cy),
         15.0F,
         new float[]{0.0F, 1.0F},
         new Color[]{new Color(255, 255, 255, 255), new Color(255, 255, 255, 0)}
      );
      g.setPaint(core);
      g.fill(new Ellipse2D.Float(cx - 15.0F, cy - 15.0F, 30.0F, 30.0F));
   }

   private static final class WorldParticle {
      private double x;
      private double y;
      private double z;
      private double vx;
      private double vy;
      private double vz;
      private double age;
      private double life;
      private double size;
      private float seed;
      private float rotation;
      private float spin;
      private boolean hiddenBehindWall;
      private long nextVisibilityCheckMs;
      private boolean insideBlock;
      private long nextBlockCheckMs;
   }
}

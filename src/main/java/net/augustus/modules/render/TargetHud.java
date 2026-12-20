package net.augustus.modules.render;

import java.awt.Color;
import java.util.Locale;
import java.util.function.BiFunction;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.events.EventEntityHurt;
import net.augustus.events.listeners.EntityHurtListener;
import net.augustus.events.listeners.RenderListener;
import net.augustus.modules.misc.HitSound;
import net.augustus.settings.BlurShadowSettings;
import net.augustus.settings.ColorSetting;
import net.augustus.ClientManagers;
import net.augustus.settings.ModeSetting;
import net.augustus.modules.modes.targethud.ModernTargetHudMode;
import net.augustus.modules.modes.targethud.MinecraftTargetHudMode;
import net.augustus.modules.modes.targethud.AbstractTargetHudMode;
import net.augustus.modules.modes.targethud.LiquidGlassTargetHudMode;
import net.augustus.render.RenderUtil;
import net.augustus.render.ProjectionUtil;
import net.augustus.events.listeners.TickListener;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.utils.animation.AnimationUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.StringValue;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.animation.EasingType;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.util.Vec3;

public class TargetHud extends Module implements RenderListener, TickListener, EntityHurtListener {
   public final ModeSetting modes;
   public final StringValue healthMode;
   public final BooleanValue distance;
   public final StringValue distanceFormat;
   public final StringValue distanceDecimals;
   public final DoubleValue distanceScale;
   public final BooleanValue distanceShadow;
   public final ColorSetting distanceColor;
   public final BooleanValue trackEntity;
   public final DoubleValue maxSize;
   public final BooleanValue pulse;
   public final DoubleValue pulseStrength;
   public final DoubleValue pulseDuration;
   public final StringValue pulseEasing;
   public final StringValue pulseTrigger;
   public final DoubleValue trackY;
   public final DoubleValue trackX;
   public final DoubleValue xCoord;
   public final DoubleValue yCoord;
   public final StringValue toggleAnimation2;
   public final DoubleValue animationTime;
   public final BlurShadowSettings blurShadowSettings;
   private AbstractClientPlayer displayedTarget;
   private AbstractClientPlayer lastActiveTarget;
   private long lastHitSoundCount;
   private long pulseStartMs;
   public Vec3 projectedTargetPos;

   public TargetHud() {
       super("TargetHud", "Angriffszieloberfläche", new Color(50, 168, 158), Categorys.RENDER);
      BiFunction[] biFunctions = new BiFunction[]{
         MinecraftTargetHudMode.factory(), ModernTargetHudMode.factory(), LiquidGlassTargetHudMode.factory()
      };
      this.modes = new ModeSetting(this, "Modes", "LiquidGlass", biFunctions);
      this.healthMode = new StringValue(this, "HealthMode", "Entity", new String[]{"Entity", "Scoreboard", "NameTags"});
      this.distance = new BooleanValue(this, "Distance", true);
      this.distanceFormat = (StringValue)new StringValue(this, "DistanceFormat", "Blocks", new String[]{"Blocks", "Short", "Meters"})
         .withVisibility(() -> this.distance.getValue());
      this.distanceDecimals = (StringValue)new StringValue(this, "DistanceDecimals", "1", new String[]{"0", "1", "2"})
         .withVisibility(() -> this.distance.getValue());
      this.distanceScale = new DoubleValue(this, "DistanceScale", 1.5, 0.5, 3.0, 2).visibleWhen(() -> this.distance.getValue());
      this.distanceShadow = (BooleanValue)new BooleanValue(this, "DistanceShadow", true).withVisibility(() -> this.distance.getValue());
      this.distanceColor = (ColorSetting)new ColorSetting(this, "DistanceColor", new Color(255, 255, 255)).withVisibility(() -> this.distance.getValue());
      this.trackEntity = new BooleanValue(this, "TrackEntity", true);
      DoubleValue stringValue = new DoubleValue(this, "TrackY", 0.0, -2.0, 2.0, 2);
      BooleanValue trackEntity2 = this.trackEntity;
      this.trackEntity.getClass();
      BooleanValue booleanValue = trackEntity2;
      this.trackY = stringValue.visibleWhen(() -> booleanValue.getValue());
      DoubleValue stringValue2 = new DoubleValue(this, "TrackX", 0.0, -200.0, 200.0, 2);
      trackEntity2 = this.trackEntity;
      this.trackEntity.getClass();
      BooleanValue booleanValue2 = trackEntity2;
      this.trackX = stringValue2.visibleWhen(() -> booleanValue2.getValue());
      this.maxSize = new DoubleValue(this, "MaxSize", 1.5, 0.5, 4.0, 2).visibleWhen(() -> this.trackEntity.getValue());
      this.pulse = new BooleanValue(this, "Pulse", true);
      this.pulseStrength = new DoubleValue(this, "PulseStrength", 15.0, 0.0, 100.0, 0).named("Strength").visibleWhen(() -> this.pulse.getValue());
      this.pulseDuration = new DoubleValue(this, "PulseDuration", 180.0, 50.0, 1000.0, 0).named("Duration").withStep(10.0).visibleWhen(() -> this.pulse.getValue());
      this.pulseEasing = new StringValue(
         this, "PulseEasing", "Linear", new String[]{"Linear", "easeInQuad", "easeOutQuad", "easeOutCubic", "easeInOutSine", "easeOutBack", "easeOutElastic"}
      );
      this.pulseEasing.withDisplayName("Easing");
      this.pulseEasing.withVisibility(() -> this.pulse.getValue());
      this.pulseTrigger = new StringValue(this, "PulseTrigger", "Both", new String[]{"Both", "HitSound", "Hurt"});
      this.pulseTrigger.withDisplayName("Trigger");
      this.pulseTrigger.withVisibility(() -> this.pulse.getValue());
      this.xCoord = new DoubleValue(this, "XCoord", 60.0, 0.0, 100.0, 2).visibleWhen(() -> this.isXCoordVisible());
      this.yCoord = new DoubleValue(this, "YCoord", 50.0, 0.0, 100.0, 2).visibleWhen(() -> this.isYCoordVisible());
      this.toggleAnimation2 = new StringValue(this, "ToggleAnimation", "easeOutBack", AnimationUtil.getEasingNames(true));
      this.animationTime = new DoubleValue(this, "AnimationTime", 500.0, 0.0, 2000.0, 0).visibleWhen(() -> this.isAnimationTimeVisible());
      this.blurShadowSettings = new BlurShadowSettings(this).withCustomShadowColor(Color.black);
      this.displayedTarget = null;
      this.lastActiveTarget = null;
      this.lastHitSoundCount = 0L;
      this.pulseStartMs = -1L;
      this.projectedTargetPos = new Vec3(0.0, 0.0, 0.0);
   }

   @Override
   public void onEnable() {
      this.lastHitSoundCount = HitSound.getPlayedCount();
      this.pulseStartMs = -1L;
   }

   @Override
   public void onDisable() {
      this.displayedTarget = null;
      this.lastActiveTarget = null;
      this.lastHitSoundCount = HitSound.getPlayedCount();
      this.pulseStartMs = -1L;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)32);
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)50);
   }

   @Override
   public void onEntityHurt(EventEntityHurt event) {
      if (!this.pulse.getValue() || event.getEntity() == null || !this.isPulseTriggerEnabled("Hurt")) {
         return;
      }

      if (event.getEntity() == this.displayedTarget || event.getEntity() == this.getActiveTarget()) {
         this.triggerPulse();
      }
   }

   private boolean isPulseTriggerEnabled(String source) {
      String trigger = this.pulseTrigger.getSelectedValue();
      return "Both".equals(trigger) || source.equals(trigger);
   }

   private void triggerPulse() {
      this.pulseStartMs = System.currentTimeMillis();
   }

   @Override
   public void onTick() {
      this.setSuffix(this.modes.getSelectedValue());
      long played = HitSound.getPlayedCount();
      if (this.pulse.getValue()) {
         if (played != this.lastHitSoundCount) {
            this.lastHitSoundCount = played;
            if (this.isPulseTriggerEnabled("HitSound") && (this.displayedTarget != null || this.getActiveTarget() != null)) {
               this.triggerPulse();
            }
         }
      } else {
         this.lastHitSoundCount = played;
         this.pulseStartMs = -1L;
      }
   }

   public double getPulseScale() {
      if (!this.pulse.getValue() || this.pulseStartMs < 0L) {
         return 1.0;
      }

      double duration = Math.max(1.0, this.pulseDuration.getValue());
      double progress = (double)(System.currentTimeMillis() - this.pulseStartMs) / duration;
      if (progress >= 1.0) {
         this.pulseStartMs = -1L;
         return 1.0;
      }

      EasingType easingType = AnimationUtil.parseEasingType(this.pulseEasing.getSelectedValue());
      double eased = MathHelper.clamp_double(AnimationUtil.applyEasing(easingType, progress), 0.0, 1.0);
      double strength = Math.max(0.0, this.pulseStrength.getValue()) / 100.0;
      return 1.0 + strength * Math.sin(Math.PI * eased);
   }

   @Override
   public void onRender(float f, ScaledResolution sr) {
      AbstractClientPlayer activeTarget = this.getActiveTarget();
      if (activeTarget != this.lastActiveTarget && this.modes.getAbstractSubMode() != null) {
         ((AbstractTargetHudMode)this.modes.getAbstractSubMode()).onTargetChanged(activeTarget);
      }

      if (activeTarget != null) {
         this.displayedTarget = activeTarget;
      }

      if ((!this.trackEntity.getValue() || this.projectedTargetPos.zCoord >= 0.0 && this.projectedTargetPos.zCoord <= 1.0) && this.displayedTarget != null) {
         AbstractTargetHudMode abstractSubMode = (AbstractTargetHudMode)this.modes.getAbstractSubMode();
         if (abstractSubMode != null) {
            abstractSubMode.renderTargetHud(this.displayedTarget, activeTarget, sr);
            if (this.displayedTarget != null) {
               abstractSubMode.recordLastTarget(this.displayedTarget);
            }
         }
      }

      this.lastActiveTarget = activeTarget;
      RenderUtil.resetGlColorState();
   }

   @Override
   public void onRender(float f) {
      if (this.trackEntity.getValue()
         && this.displayedTarget != null
         && this.modes.getAbstractSubMode() != null
         && (((AbstractTargetHudMode)this.modes.getAbstractSubMode()).toggleAnimation.getLinearProgress() != 1.0 || this.lastActiveTarget != null)) {
         Vec3 vec = new Vec3(
            this.displayedTarget.lastTickPosX + (this.displayedTarget.posX - this.displayedTarget.lastTickPosX) * (double)mc.getTimer().renderPartialTicks - mc.getRenderManager().getRenderPosX(),
            this.displayedTarget.lastTickPosY + (this.displayedTarget.posY - this.displayedTarget.lastTickPosY) * (double)mc.getTimer().renderPartialTicks - mc.getRenderManager().getRenderPosY(),
            this.displayedTarget.lastTickPosZ + (this.displayedTarget.posZ - this.displayedTarget.lastTickPosZ) * (double)mc.getTimer().renderPartialTicks - mc.getRenderManager().getRenderPosZ()
         );
         this.projectedTargetPos = ProjectionUtil.project3DTo2D(
            vec.xCoord, vec.yCoord + (double)(this.displayedTarget.height / 2.0F) + this.trackY.getValue(), vec.zCoord, new ScaledResolution(mc)
         );
      }
   }

   public String getDistanceText(AbstractClientPlayer target) {
      if (target == null || mc.thePlayer == null) {
         return "";
      }

      double distanceValue = (double)mc.thePlayer.getDistanceToEntity(target);
      int decimals = 1;
      try {
         decimals = Integer.parseInt(this.distanceDecimals.getSelectedValue());
      } catch (NumberFormatException ignored) {
      }

      String text = String.format(Locale.ROOT, "%." + decimals + "f", distanceValue);
      String format = this.distanceFormat.getSelectedValue();
      if ("Short".equals(format)) {
         return text + "b";
      } else if ("Meters".equals(format)) {
         return text + "m";
      } else {
         return text + " blocks";
      }
   }

   private AbstractClientPlayer getActiveTarget() {
      if (ClientManagers.moduleManager.killAura.target instanceof AbstractClientPlayer) {
         return (AbstractClientPlayer)ClientManagers.moduleManager.killAura.target;
      } else if (ClientManagers.moduleManager.aimBot.target instanceof AbstractClientPlayer) {
         return (AbstractClientPlayer)ClientManagers.moduleManager.aimBot.target;
      } else {
         return ClientManagers.moduleManager.aimAssist.target instanceof AbstractClientPlayer ? (AbstractClientPlayer)ClientManagers.moduleManager.aimAssist.target : null;
      }
   }

   private boolean isAnimationTimeVisible() {
      return !this.toggleAnimation2.getSelectedValue().equals("None");
   }

   private boolean isYCoordVisible() {
      return !this.trackEntity.getValue();
   }

   private boolean isXCoordVisible() {
      return !this.trackEntity.getValue();
   }

}

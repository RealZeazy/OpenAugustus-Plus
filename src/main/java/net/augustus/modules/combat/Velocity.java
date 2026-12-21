package net.augustus.modules.combat;

import java.awt.Color;
import java.util.function.BiFunction;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.events.listeners.RenderListener;
import net.augustus.settings.ShowSettings;
import net.augustus.settings.TextLabelSetting;
import net.augustus.settings.ToggleTextSetting;
import net.minecraft.client.gui.ScaledResolution;
import net.augustus.events.EventPacket;
import net.augustus.utils.LicenseTimestampStore;
import net.augustus.ClientManagers;
import net.augustus.settings.MultiModeSetting;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.events.EventPacketDelay;
import net.augustus.settings.options.VelocityLagTimingOption;
import net.augustus.settings.options.VelocityExplosionLagTimingOption;
import net.augustus.modules.modes.velocity.PushGroundVelocityMode;
import net.augustus.modules.modes.velocity.KarhuVelocityMode;
import net.augustus.modules.modes.velocity.FenceVelocityMode;
import net.augustus.modules.modes.velocity.PushVelocityMode;
import net.augustus.modules.modes.velocity.PolarBlockVelocityMode;
import net.augustus.modules.modes.velocity.ReverseVelocityMode;
import net.augustus.modules.modes.velocity.SpoofVelocityMode;
import net.augustus.modules.modes.velocity.HypixelTestVelocityMode;
import net.augustus.modules.modes.velocity.BasicVelocityMode;
import net.augustus.modules.modes.velocity.IntavePolarFlagVelocityMode;
import net.augustus.modules.modes.velocity.LegitVelocityMode;
import net.augustus.modules.modes.velocity.IntaveVelocityMode;
import net.augustus.modules.modes.velocity.WaterVelocityMode;
import net.augustus.modules.modes.velocity.LadderVelocityMode;
import net.augustus.modules.modes.velocity.OldMinemenVelocityMode;
import net.augustus.modules.modes.velocity.Grim117VelocityMode;
import net.augustus.modules.modes.velocity.BoundingBoxVelocityMode;
import net.augustus.modules.modes.velocity.Intave13VelocityMode;
import net.augustus.modules.modes.velocity.SafeWalkVelocityMode;
import net.augustus.modules.modes.velocity.CustomMotionVelocityMode;
import net.augustus.events.listeners.PacketDelayListener;
import net.augustus.events.listeners.MoveInputListener;
import net.augustus.events.EventMoveInput;
import net.augustus.events.listeners.TickListener;
import net.augustus.settings.options.VelocityCancelPacketOption;
import net.augustus.events.listeners.PacketListener;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.StringValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.TimeHelper;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;
import net.minecraft.network.play.server.S12PacketEntityVelocity;
import net.minecraft.network.play.server.S27PacketExplosion;
import net.minecraft.network.play.server.S29PacketSoundEffect;
import net.minecraft.network.play.server.S0BPacketAnimation;

public class Velocity extends Module implements MoveInputListener, PacketListener, TickListener, PacketDelayListener, RenderListener {
   public final MultiModeSetting mode;
   public final BooleanValue notWhileSPressed;
   public final BooleanValue notWhileLongJump;
   public final BooleanValue ignoreFire;
   public final BooleanValue cancelDamageSoundsFromOtherPlayers;
   private final SettingGroup lag;
   private final DoubleValue lagDuration;
   private final DoubleValue lagChance;
   private final DoubleValue lagInterval;
   private final ToggleTextSetting lagIntervalSwap;
   private final MultiOptionSetting lagTimings;
   private final BooleanValue lagOnlyPlayers;
   private final TextLabelSetting explosionLabel;
   private final DoubleValue lagDurationExplosion;
   private final DoubleValue lagChanceExplosion;
   private final DoubleValue lagIntervalExplosion;
   private final ToggleTextSetting lagIntervalSwapExplosion;
   private final MultiOptionSetting lagTimingsExplosion;
   private boolean velocityLagPending;
   private boolean explosionLagPending;
   private int velocityLagIntervalIndex;
   private int explosionLagIntervalIndex;
   private final SettingGroup packetCancelingGroup;
   private final MultiOptionSetting packetToCancel;
   private final TimeHelper velocityLagTimer;
   private final TimeHelper explosionLagTimer;
   private final ShowSettings show;
   public int attackSlowdownCount;
   public boolean movingBackward;
   private long lastOtherPlayerAttackTimeMs = -1L;

   public Velocity() {
       super("Velocity", "Rückstoß", new Color(83, 102, 109, 255), Categorys.COMBAT);
      BiFunction[] biFunctions = new BiFunction[]{
         BasicVelocityMode.factory(),
         LegitVelocityMode.factory(),
         PushGroundVelocityMode.factory(),
         PushVelocityMode.factory(),
         IntavePolarFlagVelocityMode.factory(),
         IntaveVelocityMode.factory(),
         Intave13VelocityMode.factory(),
         WaterVelocityMode.factory(),
         LadderVelocityMode.factory(),
         ReverseVelocityMode.factory(),
         SpoofVelocityMode.factory(),
         SafeWalkVelocityMode.factory(),
         OldMinemenVelocityMode.factory(),
         KarhuVelocityMode.factory(),
         CustomMotionVelocityMode.factory(),
         BoundingBoxVelocityMode.factory(),
         Grim117VelocityMode.factory(),
         HypixelTestVelocityMode.factory(),
         PolarBlockVelocityMode.factory(),
         FenceVelocityMode.factory()
      };
      this.mode = new MultiModeSetting(this, "Mode", biFunctions);
      this.notWhileSPressed = (BooleanValue)(new BooleanValue(this, "NotWhileSPressed", false)).markVisualOnly();
      this.notWhileLongJump = (BooleanValue)(new BooleanValue(this, "NotWhileLongJump", false)).markVisualOnly();
      this.ignoreFire = new BooleanValue(this, "IgnoreFire", true);
      this.cancelDamageSoundsFromOtherPlayers = (BooleanValue)(new BooleanValue(this, "CancelDamageSoundsFromOtherPlayers", false)).markVisualOnly();
      this.lag = new SettingGroup(this, "Lag");
      this.lagDuration = new DoubleValue(this, "LagDuration", 0.0, 0.0, 400.0, 0, this.lag);
      this.lagChance = (DoubleValue)new DoubleValue(this, "LagChance", 100.0, 0.0, 100.0, 0, this.lag).named("Chance");
      this.lagInterval = (DoubleValue)new DoubleValue(this, "LagInterval", 0.0, 0.0, 5.0, 0, this.lag).named("Interval").withStep(1.0);
      this.lagIntervalSwap = new ToggleTextSetting(this, this.lag, "LagIntervalSwap", false);
      this.lagIntervalSwap.setDisplayName("Swap");
      this.lagInterval.withInlineToggle(this.lagIntervalSwap);
      this.lagTimings = new MultiOptionSetting(this, "LagTimings", VelocityLagTimingOption.values(), this.lag);
      this.lagOnlyPlayers = (BooleanValue)new BooleanValue(this, "LagOnlyPlayers", false, this.lag).withDisplayName("OnlyPlayers");
      this.explosionLabel = new TextLabelSetting(this, this.lag, "ExplosionLabel", 0xFF9A9A9A);
      this.explosionLabel.setDisplayName("Explosion");
      this.lagDurationExplosion = (DoubleValue)new DoubleValue(this, "LagDurationExplosion", 0.0, 0.0, 400.0, 0, this.lag).named("LagDuration");
      this.lagChanceExplosion = (DoubleValue)new DoubleValue(this, "LagChanceExplosion", 100.0, 0.0, 100.0, 0, this.lag).named("Chance");
      this.lagIntervalExplosion = (DoubleValue)new DoubleValue(this, "LagIntervalExplosion", 0.0, 0.0, 5.0, 0, this.lag).named("Interval").withStep(1.0);
      this.lagIntervalSwapExplosion = new ToggleTextSetting(this, this.lag, "LagIntervalSwapExplosion", false);
      this.lagIntervalSwapExplosion.setDisplayName("Swap");
      this.lagIntervalExplosion.withInlineToggle(this.lagIntervalSwapExplosion);
      this.lagTimingsExplosion = new MultiOptionSetting(this, "LagTimingsExplosion", VelocityExplosionLagTimingOption.values(), this.lag)
         .named("LagTimings");
      this.show = new ShowSettings(
         this, this.lag, true, new String[]{"Holding", "Lagging", "Lag", "Custom"}, "Holding", false, null, null, false, null, null
      );
      this.packetCancelingGroup = (SettingGroup)new SettingGroup(this, "PacketCancelingGroup", true).withDisplayName("PacketCanceling");
      this.packetToCancel = new MultiOptionSetting(this, "PacketToCancel", VelocityCancelPacketOption.values(), this.packetCancelingGroup).named("PacketsToCancel");
      this.velocityLagTimer = new TimeHelper();
      this.explosionLagTimer = new TimeHelper();
      this.velocityLagPending = false;
      this.explosionLagPending = false;
      this.velocityLagIntervalIndex = 0;
      this.explosionLagIntervalIndex = 0;
      this.attackSlowdownCount = 0;
      this.movingBackward = false;

      for (VelocityCancelPacketOption option : VelocityCancelPacketOption.values()) {
         SettingGroup doubleValue3 = new SettingGroup(this, option.getName(), this.packetCancelingGroup).visibleWhen(option::isSelected);
         VelocityCancelPacketOption.setCancelTypeSetting(option, (StringValue)new StringValue(
            this, option.getName() + "CancelType", "None", new String[]{"None", "OnlyOnGround", "OnlyInAir", "Always"}, doubleValue3
         ).withDisplayName("CancelType"));
         VelocityCancelPacketOption.setPacketCountSetting(option, new DoubleValue(this, option.getName() + "PacketCount", 6.0, 1.0, 10.0, 0, doubleValue3).named("PacketCount").visibleWhen(() -> isPacketCountVisible(option)));
      }
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
      this.velocityLagPending = false;
      this.explosionLagPending = false;
      this.lastOtherPlayerAttackTimeMs = -1L;
   }

   private boolean matchesVelocityTiming() {
      if (mc.thePlayer == null) {
         return false;
      }

      return mc.thePlayer.onGround
         ? VelocityLagTimingOption.isOptionSelected(VelocityLagTimingOption.ON_GROUND)
         : VelocityLagTimingOption.isOptionSelected(VelocityLagTimingOption.IN_AIR);
   }

   private boolean matchesExplosionTiming() {
      if (mc.thePlayer == null) {
         return false;
      }

      return mc.thePlayer.onGround
         ? VelocityExplosionLagTimingOption.isOptionSelected(VelocityExplosionLagTimingOption.ON_GROUND)
         : VelocityExplosionLagTimingOption.isOptionSelected(VelocityExplosionLagTimingOption.IN_AIR);
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)21);
      this.toggleEventSubscription((byte)26);
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)25);
      this.toggleEventSubscription((byte)32);
   }

   private boolean canProcessVelocity(EntityPlayerSP player) {
      return player == null
         ? false
         : (!this.notWhileSPressed.getValue() || !this.movingBackward)
            && (!player.isBurning() || !this.ignoreFire.getValue())
            && (!ClientManagers.moduleManager.longJump.isToggled() || !this.notWhileLongJump.getValue());
   }

   @Override
   public void onTick2() {
      this.attackSlowdownCount = 0;
      this.updateShow(null, false);
   }

   @Override
   public void onRender(float f, ScaledResolution sr) {
      this.updateShow(sr, true);
   }

   private boolean isVelocityLaggingForShow() {
      if (mc.thePlayer == null) {
         return false;
      }

      boolean velocityLag = this.velocityLagPending
         && this.lagDuration.getValue() > 0.0
         && this.matchesVelocityTiming()
         && !this.velocityLagTimer.reached(this.lagDuration.getValue());
      boolean explosionLag = this.explosionLagPending
         && this.lagDurationExplosion.getValue() > 0.0
         && this.matchesExplosionTiming()
         && !this.explosionLagTimer.reached(this.lagDurationExplosion.getValue());
      return velocityLag || explosionLag;
   }

   private void updateShow(ScaledResolution sr, boolean renderHud) {
      if (mc.thePlayer == null) {
         return;
      }

      boolean active = this.isVelocityLaggingForShow();
      if (renderHud) {
         if (sr != null) {
            this.show.renderHud(sr, active, null, null, null);
         }
      } else {
         this.show.updateArrayList(active, null, null, null);
      }
   }

   @Override
   public void onPacketDelay2(EventPacketDelay event) {
      EntityPlayerSP thePlayer = mc.thePlayer;
      if (!this.canProcessVelocity(thePlayer)) {
         return;
      }

      Packet packet = event.getPacket();
      boolean velocityTiming = this.matchesVelocityTiming();
      boolean explosionTiming = this.matchesExplosionTiming();
      if (packet instanceof S12PacketEntityVelocity && ((S12PacketEntityVelocity)packet).getEntityID() == thePlayer.getEntityId()) {
         if (this.lagDuration.getValue() > 0.0 && thePlayer.ticksExisted > 20 && velocityTiming && this.isVelocityFromPlayer()) {
            this.handleLagTrigger(true);
         }
      } else if (packet instanceof S27PacketExplosion) {
         if (this.lagDurationExplosion.getValue() > 0.0 && thePlayer.ticksExisted > 20 && explosionTiming) {
            this.handleLagTrigger(false);
         }
      }

      boolean delayVelocity = this.consumeActiveLag(true, thePlayer.ticksExisted > 20, velocityTiming);
      boolean delayExplosion = this.consumeActiveLag(false, thePlayer.ticksExisted > 20, explosionTiming);
      if (delayVelocity || delayExplosion) {
         event.setDelayed(true);
      }
   }

   private boolean isVelocityFromPlayer() {
      return !this.lagOnlyPlayers.getValue()
         || this.lastOtherPlayerAttackTimeMs > 0L
            && System.currentTimeMillis() - this.lastOtherPlayerAttackTimeMs <= 500L;
   }

   private void handleLagTrigger(boolean velocity) {
      boolean swap = velocity ? this.lagIntervalSwap.getValue() : this.lagIntervalSwapExplosion.getValue();
      int interval = (int)Math.round(velocity ? this.lagInterval.getValue() : this.lagIntervalExplosion.getValue());
      double chance = velocity ? this.lagChance.getValue() : this.lagChanceExplosion.getValue();
      int index = velocity ? this.velocityLagIntervalIndex : this.explosionLagIntervalIndex;
      boolean intervalAllows = true;
      if (interval > 0) {
         int cycle = interval + 1;
         intervalAllows = swap ? index % cycle != interval : index % cycle == 0;
         index = (index + 1) % cycle;
      } else {
         index = 0;
      }

      if (velocity) {
         this.velocityLagIntervalIndex = index;
      } else {
         this.explosionLagIntervalIndex = index;
      }

      boolean chanceAllows = chance >= 100.0 || chance > 0.0 && Math.random() * 100.0 < chance;
      boolean apply = intervalAllows && chanceAllows;
      if (velocity) {
         this.velocityLagPending = apply;
         if (apply) {
            this.velocityLagTimer.reset();
         }
      } else {
         this.explosionLagPending = apply;
         if (apply) {
            this.explosionLagTimer.reset();
         }
      }
   }

   private boolean consumeActiveLag(boolean velocity, boolean worldReady, boolean timingMatches) {
      if (!worldReady) {
         return false;
      }

      if (velocity) {
         double duration = this.lagDuration.getValue();
         if (duration <= 0.0 || !this.velocityLagPending) {
            return false;
         }

         if (this.velocityLagTimer.reached(duration)) {
            this.velocityLagPending = false;
            return false;
         }

         return timingMatches;
      } else {
         double duration = this.lagDurationExplosion.getValue();
         if (duration <= 0.0 || !this.explosionLagPending) {
            return false;
         }

         if (this.explosionLagTimer.reached(duration)) {
            this.explosionLagPending = false;
            return false;
         }

         return timingMatches;
      }
   }

   @Override
   public void onPacket(EventPacket event) {
      if (this.canProcessVelocity(mc.thePlayer)) {
         Packet packet = event.getPacket();
         if (packet instanceof S0BPacketAnimation && mc.theWorld != null && mc.thePlayer != null) {
            S0BPacketAnimation animation = (S0BPacketAnimation)packet;
            if (animation.getAnimationType() == 0) {
               Entity entity = mc.theWorld.getEntityByID(animation.getEntityID());
               if (entity instanceof EntityPlayer && entity != mc.thePlayer) {
                  this.lastOtherPlayerAttackTimeMs = System.currentTimeMillis();
               }
            }
         }

         if (mc.thePlayer != null && mc.thePlayer.ticksExisted > 20) {
            this.handlePacketCanceling(event);
         }

         if (packet instanceof S29PacketSoundEffect && this.cancelDamageSoundsFromOtherPlayers.getValue()) {
            S29PacketSoundEffect packet2 = (S29PacketSoundEffect)packet;
            if (packet2.getSoundName().equalsIgnoreCase("game.player.hurt") || packet2.getSoundName().equalsIgnoreCase("game.player.die")) {
               event.cancel();
            }
         }
      }
   }

   @Override
   public void onMoveInput3(EventMoveInput event) {
      this.movingBackward = event.getMoveForward() < 0.0F;
   }

   public void handlePacketCanceling(EventPacket event) {
      Packet packet = event.getPacket();
      if (packet instanceof S12PacketEntityVelocity) {
         S12PacketEntityVelocity packet2 = (S12PacketEntityVelocity)packet;
         if (packet2.getEntityID() == mc.thePlayer.getEntityId() && packet2.getMotionX() != 0 && packet2.getMotionZ() != 0) {
            for (VelocityCancelPacketOption option : VelocityCancelPacketOption.values()) {
               if (this.shouldCancelPacketOption(option)) {
                  VelocityCancelPacketOption.setRemainingCancelCount(option, (int)VelocityCancelPacketOption.getPacketCountSetting(option).getValue());
               }
            }

            return;
         }
      } else if (packet instanceof S08PacketPlayerPosLook) {
         for (VelocityCancelPacketOption option2 : VelocityCancelPacketOption.values()) {
            VelocityCancelPacketOption.setRemainingCancelCount(option2, (byte)0);
         }

         return;
      }

      for (VelocityCancelPacketOption option3 : VelocityCancelPacketOption.values()) {
         if (packet.getClass().equals(VelocityCancelPacketOption.getPacketClass(option3))) {
            if (this.shouldCancelPacketOption(option3) && VelocityCancelPacketOption.getRemainingCancelCount(option3) > 0) {
               event.cancel();
               VelocityCancelPacketOption.decrementRemainingCancelCount(option3);
            }

            return;
         }
      }
   }

   private boolean shouldCancelPacketOption(VelocityCancelPacketOption option) {
      return this.isLicenseTimestampValid()
         && option.isSelected()
         && (
            VelocityCancelPacketOption.getCancelTypeSetting(option).getSelectedValue().equals("Always")
               || VelocityCancelPacketOption.getCancelTypeSetting(option).getSelectedValue().equals("OnlyInAir") && !mc.thePlayer.onGround
               || VelocityCancelPacketOption.getCancelTypeSetting(option).getSelectedValue().equals("OnlyOnGround") && mc.thePlayer.onGround
         );
   }

   private static boolean isPacketCountVisible(VelocityCancelPacketOption option) {
      return !VelocityCancelPacketOption.getCancelTypeSetting(option).getSelectedValue().equals("None");
   }

   private boolean isLicenseTimestampValid() {
      byte[] timestampBytes = LicenseTimestampStore.timestampBytes;
      boolean flag = false;
      if (timestampBytes != null) {
         long l = 0L;

         for (int i = 0; i < 8; i++) {
            l <<= 8;
            l |= (long)(timestampBytes[i] & 255);
         }

         long l2 = System.currentTimeMillis() - l;
         String str = "518400000";
         long l3 = 0L;
         int n = 0;
         int length = str.length();

         while (n < length) {
            int n2 = Character.digit(str.charAt(n++), 10);
            l3 *= 10L;
            l3 -= (long)n2;
         }

         l3 = -l3;
         flag = l2 <= l3;
      }

      return flag;
   }

}

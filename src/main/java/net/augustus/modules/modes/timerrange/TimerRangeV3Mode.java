package net.augustus.modules.modes.timerrange;

import java.util.Optional;
import java.util.function.ToDoubleFunction;
import net.augustus.ClientManagers;
import net.augustus.events.EventBestClickTiming;
import net.augustus.events.EventPostTick;
import net.augustus.events.EventRunGameLoop;
import net.augustus.events.EventRunTick;
import net.augustus.events.listeners.BestClickTimingListener;
import net.augustus.events.listeners.PostTickListener;
import net.augustus.events.listeners.RunGameLoopListener;
import net.augustus.events.listeners.RunTickListener;
import net.augustus.modules.Module;
import net.augustus.modules.modes.AbstractSubMode;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.settings.TargetSelectionSettings;
import net.augustus.utils.ChatUtil;
import net.augustus.utils.TimeHelper;
import net.augustus.utils.combat.CombatTargetUtil;
import net.augustus.utils.combat.EntityTargetSelector;
import net.augustus.utils.combat.TargetFilterPresets;
import net.augustus.utils.player.PlayerUtil;
import net.augustus.utils.rotation.RotationUtil;
import net.augustus.utils.simulation.SimulatedPlayer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.util.AxisAlignedBB;

public class TimerRangeV3Mode extends AbstractSubMode implements RunGameLoopListener, BestClickTimingListener, PostTickListener, RunTickListener {
   public final DoubleValue maxTicks;
   public final DoubleValue maxTargetHurtTime;
   public final DoubleValue partialTicks;
   public final DoubleValue additionalTicks;
   public final DoubleValue threshold;
   public final DoubleValue tickDelay;
   public final StringValue snapConditions;
   public final BooleanValue debug;
   public final SettingGroup targets;
   public final BooleanValue onlyWhileKillAura;
   public final TargetSelectionSettings targetSelection;
   public final DoubleValue preAimRange;

   private int teleportTicks;
   private final TimeHelper timer = new TimeHelper();
   private EntityLivingBase target;

   public TimerRangeV3Mode(Module parentModule, SettingGroup modeSetting) {
      super(parentModule, modeSetting, "V3");
      this.maxTicks = new DoubleValue(parentModule, "V3MaxTicks", 4.0, 0.0, 20.0, 0, modeSetting).named("MaxTicks");
      this.maxTargetHurtTime = new DoubleValue(parentModule, "V3MaxTargetHurtTime", 4.0, 0.0, 10.0, 0, modeSetting).named("MaxTargetHurtTime");
      this.partialTicks = new DoubleValue(parentModule, "V3PartialTicks", 1.0, 0.0, 2.5, 1, modeSetting).named("PartialTicks");
      this.additionalTicks = new DoubleValue(parentModule, "V3AdditionalTicks", 1.0, 0.0, 5.0, 0, modeSetting).named("AdditionalTicks");
      this.threshold = new DoubleValue(parentModule, "V3Threshold", 50.0, 0.0, 100.0, 0, modeSetting).named("Threshold");
      this.tickDelay = new DoubleValue(parentModule, "V3TickDelay", 0.0, 0.0, 20.0, 0, modeSetting).named("TickDelay");
      this.snapConditions = new StringValue(parentModule, "V3SnapConditions", "ToClick", new String[]{"ToClick", "ToTeleport"}, modeSetting);
      this.snapConditions.setDisplayName("SnapConditions");
      this.debug = new BooleanValue(parentModule, "V3Debug", false, modeSetting);
      this.debug.setDisplayName("Debug");
      this.targets = new SettingGroup(parentModule, "V3Targets", modeSetting);
      this.targets.setDisplayName("Targets");
      this.onlyWhileKillAura = new BooleanValue(parentModule, "V3OnlyWhileKillAura", true, this.targets);
      this.onlyWhileKillAura.setDisplayName("OnlyWhileKillAura");
      this.targetSelection = new TargetSelectionSettings(parentModule, "V3", TargetFilterPresets.createCombatFilter(), this.targets)
         .withSorting()
         .withVisibility(() -> !this.onlyWhileKillAura.getValue());
      this.preAimRange = new DoubleValue(parentModule, "V3PreAimRange", 4.0, 0.0, 15.0, 1, this.targets)
         .named("PreAimRange")
         .visibleWhen(() -> !this.onlyWhileKillAura.getValue());
   }

   private void sendChatMessage2(String str) {
      ChatUtil.sendPrefixedChat("TimerRange", str);
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
      this.target = null;
      this.targetSelection.setCurrentTarget((Entity)null);
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription(EventRunGameLoop.ID);
      this.toggleEventSubscription(EventBestClickTiming.ID);
      this.toggleEventSubscription(EventPostTick.ID);
      this.toggleEventSubscription(EventRunTick.ID);
   }

   @Override
   public void onRunGameLoop(EventRunGameLoop event) {
      if (net.augustus.modules.latency.TimerRangeV3.balance > 0) {
         mc.timer.renderPartialTicks = (float)this.partialTicks.getValue();
      }
   }

   @Override
   public void onBestClickTiming(EventBestClickTiming event) {
      if (net.augustus.modules.latency.TimerRangeV3.click) {
         if (this.target != null && mc.objectMouseOver.entityHit == this.target) {
            mc.clickMouse();
            if (this.debug.getValue()) {
               this.sendChatMessage2("Click");
            }
         }

         net.augustus.modules.latency.TimerRangeV3.click = false;
      }
   }

   @Override
   public void onPostTick(EventPostTick event) {
      if (net.augustus.modules.latency.TimerRangeV3.balance > 0) {
         if (this.target != null && this.target.hurtTime > 0) {
            this.target.hurtTime--;
         }
      }
   }

   @Override
   public void onRunTick(EventRunTick event) {
      EntityLivingBase target = this.findTarget();
      this.target = target;
      this.targetSelection.setCurrentTarget(target);

      if (net.augustus.modules.latency.TimerRangeV3.teleporting) {
         return;
      }

      if (net.augustus.modules.latency.TimerRangeV3.balance > 0) {
         event.cancel();
         net.augustus.modules.latency.TimerRangeV3.balance--;
         return;
      }

      this.teleportTicks = 0;

      if (target == null) {
         return;
      }

      if (mc.thePlayer.motionX == 0 && mc.thePlayer.motionZ == 0) {
         return;
      }

      AxisAlignedBB box = RotationUtil.getExpandedEntityBox(target)
         .offset(target.serverPosX / 32.0D - target.posX, target.serverPosY / 32.0D - target.posY, target.serverPosZ / 32.0D - target.posZ);

      if (target.hurtTime > this.maxTargetHurtTime.getValue() || PlayerUtil.getDistance(box) <= 3.0 || !this.timer.reached2((long)this.tickDelay.getValue() * 50L)) {
         return;
      }

      SimulatedPlayer simulatedPlayer = SimulatedPlayer.fromClientPlayer(mc.thePlayer.movementInput, 1, mc.thePlayer.rotationYaw);

      for (int times = 0; times <= this.maxTicks.getValue(); times++) {
         double distance = PlayerUtil.getDistance(simulatedPlayer.getPosEyes(), box);
         double factor = this.threshold.getValue() / 100.0;

         if (distance < 2.0 + factor) {
            break;
         }

         if (distance > 3.0) {
            simulatedPlayer.tick();
            continue;
         }

         this.teleportTicks = times;
         break;
      }

      if (this.teleportTicks == 0) {
         return;
      }

      net.augustus.modules.latency.TimerRangeV3.teleporting = true;
      net.augustus.modules.latency.TimerRangeV3.balance = PlayerUtil.tick(this.teleportTicks, (int)this.additionalTicks.getValue());

      if (net.augustus.modules.latency.TimerRangeV3.balance > 0) {
         this.timer.reset();
         net.augustus.modules.latency.TimerRangeV3.click = true;
         if (this.debug.getValue()) {
            this.sendChatMessage2("Teleport " + this.teleportTicks + " (" + net.augustus.modules.latency.TimerRangeV3.balance + ")");
         }
      }

      net.augustus.modules.latency.TimerRangeV3.teleporting = false;
   }

   private EntityLivingBase findTarget() {
      EntityLivingBase activeTarget = CombatTargetUtil.getActiveTarget();
      if (!this.onlyWhileKillAura.getValue() && activeTarget == null) {
         EntityTargetSelector entityTargetSelector = EntityTargetSelector.of(mc.theWorld.loadedEntityList);
         entityTargetSelector = entityTargetSelector.withTargetFilter(this.targetSelection.getTargetFilter()).filterFocus();
         entityTargetSelector = entityTargetSelector.maxDistance(this.preAimRange.getValue());
         ToDoubleFunction<Entity> toDoubleFunction = this.targetSelection.createTargetComparatorKey(
            ClientManagers.rotationController.getPreviousRotation(),
            ClientManagers.moduleManager.range.isCombatRangeActive() ? ClientManagers.moduleManager.range.getCurrentRange() : 3.0
         );
         Optional<Entity> optional = entityTargetSelector.sortBy(toDoubleFunction).findBest();
         return optional.isPresent() && optional.get() instanceof EntityLivingBase ? (EntityLivingBase)optional.get() : null;
      }

      return activeTarget;
   }
}

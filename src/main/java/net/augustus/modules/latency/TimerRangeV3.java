package net.augustus.modules.latency;

import java.awt.Color;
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
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.settings.TargetSelectionSettings;
import net.augustus.settings.options.PingFlushConditionOption;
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

public class TimerRangeV3 extends Module implements RunGameLoopListener, BestClickTimingListener, PostTickListener, RunTickListener {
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

   public static boolean teleporting = false, click = false;
   public static int balance = 0;
   int teleportTicks;

   TimeHelper timer = new TimeHelper();

   public TimerRangeV3(TimerRange owner, SettingGroup parentGroup) {
      super("TimerRangeV3", "ZeitDistanzV3", new Color(23, 233, 123), Categorys.LATENCY);
      this.maxTicks = new DoubleValue(this, "MaxTicks", 4.0, 0.0, 20.0, 0, parentGroup);
      this.maxTargetHurtTime = new DoubleValue(this, "MaxTargetHurtTime", 4.0, 0.0, 10.0, 0, parentGroup);
      this.partialTicks = new DoubleValue(this, "PartialTicks", 1.0, 0.0, 2.5, 1, parentGroup);
      this.additionalTicks = new DoubleValue(this, "AdditionalTicks", 1.0, 0.0, 5.0, 0, parentGroup);
      this.threshold = new DoubleValue(this, "Threshold", 50.0, 0.0, 100.0, 0, parentGroup);
      this.tickDelay = new DoubleValue(this, "TickDelay", 0.0, 0.0, 20.0, 0, parentGroup);
      this.snapConditions = new StringValue(this, "SnapConditions", "ToClick", new String[]{"ToClick", "ToTeleport"}, parentGroup);
      this.debug = new BooleanValue(this, "Debug", false, parentGroup);
      this.targets = new SettingGroup(this, "Targets", parentGroup);
      this.onlyWhileKillAura = new BooleanValue(this, "OnlyWhileKillAura", true, this.targets);
      this.targetSelection = new TargetSelectionSettings(this, TargetFilterPresets.createCombatFilter(), this.targets)
         .withSorting()
         .withVisibility(() -> !this.onlyWhileKillAura.getValue());
      this.preAimRange = new DoubleValue(this, "PreAimRange", 4.0, 0.0, 15.0, 1, this.targets)
         .visibleWhen(() -> !this.onlyWhileKillAura.getValue());
   }

   @Override
   public boolean isShownInArrayList() {
      return false;
   }

   private EntityLivingBase target;

   @Override
   public void onEnable() {}

   @Override
   public void onDisable() {
      this.target = null;
      this.targetSelection.setCurrentTarget((Entity)null);
   }

   @Override
   public void updateEventSubscriptions() {
      toggleEventSubscription(EventRunGameLoop.ID);
      toggleEventSubscription(EventBestClickTiming.ID);
      toggleEventSubscription(EventPostTick.ID);
      toggleEventSubscription(EventRunTick.ID);
   }

   @Override
   public void onRunGameLoop(EventRunGameLoop event) {
      if (balance > 0) {
         mc.timer.renderPartialTicks = (float)partialTicks.getValue();
      }
   }

   @Override
   public void onBestClickTiming(EventBestClickTiming event) {
      if (click) {
         if (target != null && mc.objectMouseOver.entityHit == target) {
            mc.clickMouse();
            if (this.debug.getValue()) {
               this.sendChatMessage2("Click");
            }
         }
         click = false;
      }
   }

   @Override
   public void onPostTick(EventPostTick event) {
      if (balance > 0) {
         if (target != null && target.hurtTime > 0) {
            target.hurtTime--;
         }
      }
   }

   @Override
   public void onRunTick(EventRunTick event) {
      EntityLivingBase target = this.findTarget();
      this.target = target;
      this.targetSelection.setCurrentTarget(target);

      if (teleporting)
         return;

      if (balance > 0) {
         event.cancel();
         balance--;
         return;
      }

      teleportTicks = 0;

      if (target == null) {
         return;
      }

      if (mc.thePlayer.motionX == 0 && mc.thePlayer.motionZ == 0)
         return;

      AxisAlignedBB box = RotationUtil.getExpandedEntityBox(target)
         .offset(target.serverPosX / 32.0D - target.posX, target.serverPosY / 32.0D - target.posY, target.serverPosZ / 32.0D - target.posZ);

      if (target.hurtTime > maxTargetHurtTime.getValue() || PlayerUtil.getDistance(box) <= 3.0 || !timer.reached2((long)tickDelay.getValue() * 50L))
         return;

      SimulatedPlayer simulatedPlayer = SimulatedPlayer.fromClientPlayer(mc.thePlayer.movementInput, 1, mc.thePlayer.rotationYaw);

      for (int times = 0; times <= maxTicks.getValue(); times++) {
         double distance = PlayerUtil.getDistance(simulatedPlayer.getPosEyes(), box);
         double factor = threshold.getValue() / 100D;

         if (distance < 2.0D + factor) {
            break;
         }

         if (distance > 3.0D) {
            simulatedPlayer.tick();
            continue;
         }

         teleportTicks = times;
         break;
      }

      if (teleportTicks == 0)
         return;

      teleporting = true;
      balance = PlayerUtil.tick(teleportTicks, (int)additionalTicks.getValue());

      if (balance > 0) {
         timer.reset();
         click = true;
         PingFlushConditionOption.tryFlush(PingFlushConditionOption.TIMER_RANGE);
         if (this.debug.getValue()) {
            this.sendChatMessage2("Teleport " + teleportTicks + " (" + balance + ")");
         }
      }

      teleporting = false;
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

   public static boolean isWorking() {
      return ClientManagers.moduleManager.timerRangeV3.isToggled() && (click || balance > 0 || teleporting);
   }

   public static boolean needSnap() {
      if (!isWorking())
         return false;

      switch (ClientManagers.moduleManager.timerRangeV3.snapConditions.getSelectedValue()) {
         case "ToTeleport":
            return teleporting || balance > 0;
         case "ToClick":
            return click;
         default:
            return false;
      }
   }
}

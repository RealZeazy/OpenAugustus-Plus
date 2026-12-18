package net.augustus.modules.combat;

import net.minecraft.util.MovingObjectPosition;
import java.awt.Color;
import java.util.concurrent.ThreadLocalRandom;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.latency.TimerRangeV3;
import net.augustus.events.EventPacket;
import net.augustus.settings.RandomizedRangeSettings;
import net.augustus.events.EventOrientCamera;
import net.augustus.utils.rotation.RotationUtil;
import net.augustus.ClientManagers;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.utils.math.DefaultRandomGenerator;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.EventLoadWorld;
import net.augustus.utils.combat.CombatOptimizationUtil;
import net.augustus.events.listeners.MoveInputListener;
import net.augustus.utils.combat.CombatTargetUtil;
import net.augustus.events.EventMoveInput;
import net.augustus.utils.TickCounter;
import net.augustus.events.listeners.OrientCameraListener;
import net.augustus.events.EventAttackEntity;
import net.augustus.events.listeners.TickListener;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.utils.UnaryFunction;
import net.augustus.settings.options.MoreKbModeOption;
import net.augustus.events.listeners.PacketListener;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.TimeHelper;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C0BPacketEntityAction;

public class MoreKB extends Module implements LoadWorldListener, MoveInputListener, TickListener, OrientCameraListener, PacketListener, AttackEntityListener {
   private final MultiOptionSetting modes;
   private final SettingGroup modeSettings;
   private BooleanValue hideSneakAnimation;
   private final DoubleValue fov;
   private final BooleanValue ignoreEatingTargets;
   private final BooleanValue onlyAtSprinting;
   private final BooleanValue dontSprintResetIfYouAlreadyDidLegit;
   private final BooleanValue waitForDamage;
   private final SettingGroup timing;
   private final RandomizedRangeSettings sprintResetTime;
   private final RandomizedRangeSettings minimalSprintResetDelay;
   private final SettingGroup duration;
   private final RandomizedRangeSettings sprintResetTicks;
   private final SettingGroup doubleReset;
   private final BooleanValue doubleSprintReset;
   private final RandomizedRangeSettings doubleResetTiming;
   private final RandomizedRangeSettings doubleResetDelay;
   private final BooleanValue noDoubleSprintresetWhenReducingNeeded;
   private final SettingGroup fail;
   private final BooleanValue failSprintReset;
   private final RandomizedRangeSettings failDelay;
   private final RandomizedRangeSettings failDuration;
   private final SettingGroup dynamic;
   private final BooleanValue dynamicEnabled;
   private final DoubleValue dynamicRange;
   private final BooleanValue onlyWhileBacktrack;
   private final DoubleValue backtrackRange;
   private final BooleanValue whileAirborne;
   private final DoubleValue airborneRange;
   private final BooleanValue whileOnGround;
   private final DoubleValue onGroundRange;
   private final DoubleValue dynamicInterval;
   private final DoubleValue dynamicChance;
   private final BooleanValue onlyWhileKBItem;
   private final BooleanValue onlyWhenNotClicking;
   private final TickCounter tickCounter;
   private final TimeHelper timeHelper;
   private int remainingFailHits;
   private int remainingResetTicks;
   private int hitsSinceLastFail;
   private int ticksSinceHit;
   private boolean pendingSprintReset;
   private EntityLivingBase target;
   private boolean resettingSprint;
   private int ticksSinceLegitSneak;
   private boolean doubleResetPerformed;
   private boolean sentStartSprintingPacket;
   private boolean restartedSprintBeforeHit;
   private boolean legitResetDetected;
   private MoreKbModeOption activeMode;
   private int minDelayTicks;
   private int dynamicCooldownTicks;

   public MoreKB() {
       super("MoreKB", "MehrRückstoß", new Color(252, 73, 3), Categorys.COMBAT);
      this.modes = new MultiOptionSetting(this, "Modes", MoreKbModeOption.values());
      this.modeSettings = new SettingGroup(this, "ModeSettings", true);
      this.fov = new DoubleValue(this, "FOV", 180.0, 20.0, 180.0, 0);
      this.ignoreEatingTargets = new BooleanValue(this, "IgnoreEatingTargets", false);
      this.onlyAtSprinting = new BooleanValue(this, "OnlyAtSprinting", true);
      this.dontSprintResetIfYouAlreadyDidLegit = new BooleanValue(this, "DontSprintResetIfYouAlreadyDidLegit", false);
      this.waitForDamage = new BooleanValue(this, "WaitForDamage", false);
      this.timing = new SettingGroup(this, "Timing", true);
      RandomizedRangeSettings randomizedRangeSettings = (new RandomizedRangeSettings(this, "SprintResetTime", 3.0, 5.0, 0.0, 10.0, 0, this.timing)).withMaxInARow();
      double d = 30.0;
      double d2 = 15.0;
      double d3 = 10.0;
      double d4 = 0.0;
      double d5 = 7.0;
      randomizedRangeSettings = randomizedRangeSettings.withOutliers(1.0, d5, d4, d3, d2, d);
      double d7 = 5.0;
      double d8 = 0.5;
      this.sprintResetTime = randomizedRangeSettings.withNormalDistribution(1.0, d8, d7, false);
      this.minimalSprintResetDelay = new RandomizedRangeSettings(this, "MinimalSprintResetDelay", 0.0, 0.0, 0.0, 20.0, 0, this.timing);
      this.duration = new SettingGroup(this, "Duration", true);
      randomizedRangeSettings = (new RandomizedRangeSettings(this, "SprintResetTicks", 1.0, 1.0, 1.0, 5.0, 0, this.duration)).withMaxInARow();
      double d10 = 3.0;
      double d11 = 0.0;
      double d12 = 5.0;
      double d13 = 1.0;
      double d14 = 2.0;
      randomizedRangeSettings = randomizedRangeSettings.withOutliers(2.0, d14, d13, d12, d11, d10);
      randomizedRangeSettings = (RandomizedRangeSettings)randomizedRangeSettings.withDisplayNamePrefix("SprintResetDuration");
      double d16 = 4.0;
      double d17 = 0.5;
      this.sprintResetTicks = randomizedRangeSettings.withNormalDistribution(1.0, d17, d16, false);
      this.doubleReset = new SettingGroup(this, "DoubleReset", true);
      this.doubleSprintReset = new BooleanValue(this, "DoubleSprintReset", true, this.doubleReset);
      randomizedRangeSettings = new RandomizedRangeSettings(this, "DoubleResetTiming", 10.0, 14.0, 0.0, 20.0, 0, this.doubleReset);
      double d19 = 5.0;
      double d20 = 0.5;
      randomizedRangeSettings = randomizedRangeSettings.withNormalDistribution(1.0, d20, d19, false);
      BooleanValue doubleSprintReset2 = this.doubleSprintReset;
      this.doubleSprintReset.getClass();
      BooleanValue booleanValue = doubleSprintReset2;
      this.doubleResetTiming = (RandomizedRangeSettings)randomizedRangeSettings.withVisibility(() -> booleanValue.getValue());
      randomizedRangeSettings = (new RandomizedRangeSettings(this, "DoubleResetDelay", 10.0, 15.0, 0.0, 30.0, 0, this.doubleReset)).withoutNotInARow();
      double d22 = 15.0;
      double d23 = 10.0;
      double d24 = 30.0;
      double d25 = 0.0;
      double d26 = 20.0;
      randomizedRangeSettings = randomizedRangeSettings.withOutliers(5.0, d26, d25, d24, d23, d22);
      doubleSprintReset2 = this.doubleSprintReset;
      this.doubleSprintReset.getClass();
      BooleanValue booleanValue2 = doubleSprintReset2;
      this.doubleResetDelay = (RandomizedRangeSettings)randomizedRangeSettings.withVisibility(() -> booleanValue2.getValue());
      this.noDoubleSprintresetWhenReducingNeeded = new BooleanValue(this, "No double sprintreset when reducing needed", false, this.doubleReset);
      this.fail = new SettingGroup(this, "Fail", true);
      this.failSprintReset = new BooleanValue(this, "FailSprintReset", true, this.fail);
      RandomizedRangeSettings randomizedRangeSettings3 = ((RandomizedRangeSettings)new RandomizedRangeSettings(this, "FailDelay", 15.0, 18.0, 0.0, 150.0, 0, this.fail).withDisplayNamePrefix("FailInterval")).withoutNotInARow();
      BooleanValue failSprintReset2 = this.failSprintReset;
      this.failSprintReset.getClass();
      this.failDelay = (RandomizedRangeSettings)randomizedRangeSettings3.withVisibility(() -> failSprintReset2.getValue());
      RandomizedRangeSettings randomizedRangeSettings4 = new RandomizedRangeSettings(this, "FailDuration", 1.0, 2.0, 1.0, 10.0, 0, this.fail);
      double d28 = 5.0;
      double d29 = 0.5;
      RandomizedRangeSettings randomizedRangeSettings5 = randomizedRangeSettings4.withNormalDistribution(1.0, d29, d28, false);
      BooleanValue failSprintReset3 = this.failSprintReset;
      this.failSprintReset.getClass();
      this.failDuration = (RandomizedRangeSettings)randomizedRangeSettings5.withVisibility(() -> failSprintReset3.getValue());
      this.dynamic = new SettingGroup(this, "Dynamic", true);
      this.dynamicEnabled = new BooleanValue(this, "Dynamic", false, this.dynamic);
      this.dynamicRange = new DoubleValue(this, "DynamicRange", 3.0, 0.0, 6.0, 2, this.dynamic)
         .named("Dynamic range")
         .visibleWhen(() -> this.dynamicEnabled.getValue());
      BooleanValue onlyWhileBacktrack = (BooleanValue)new BooleanValue(this, "OnlyWhileBacktrack", false, this.dynamic)
         .withDisplayName("Only while backtrack");
      this.onlyWhileBacktrack = (BooleanValue)onlyWhileBacktrack.withVisibility(() -> this.dynamicEnabled.getValue());
      this.backtrackRange = new DoubleValue(this, "BacktrackRange", 3.5, 0.0, 6.0, 2, this.dynamic)
         .named("Backtrack range")
         .visibleWhen(() -> this.dynamicEnabled.getValue() && this.onlyWhileBacktrack.getValue());
      BooleanValue whileAirborne = (BooleanValue)new BooleanValue(this, "WhileAirborne", true, this.dynamic)
         .withDisplayName("While airborne");
      this.whileAirborne = (BooleanValue)whileAirborne.withVisibility(() -> this.dynamicEnabled.getValue());
      this.airborneRange = new DoubleValue(this, "AirborneRange", 3.0, 0.0, 6.0, 2, this.dynamic)
         .named("Airborne range")
         .visibleWhen(() -> this.dynamicEnabled.getValue() && this.whileAirborne.getValue());
      BooleanValue whileOnGround = (BooleanValue)new BooleanValue(this, "WhileOnGround", false, this.dynamic)
         .withDisplayName("While onground");
      this.whileOnGround = (BooleanValue)whileOnGround.withVisibility(() -> this.dynamicEnabled.getValue());
      this.onGroundRange = new DoubleValue(this, "OnGroundRange", 3.0, 0.0, 6.0, 2, this.dynamic)
         .named("Onground range")
         .visibleWhen(() -> this.dynamicEnabled.getValue() && this.whileOnGround.getValue());
      this.dynamicInterval = new DoubleValue(this, "DynamicInterval", 4.0, 1.0, 10.0, 0, this.dynamic)
         .named("Dynamic interval")
         .visibleWhen(() -> this.dynamicEnabled.getValue());
      this.dynamicChance = new DoubleValue(this, "DynamicChance", 100.0, 0.0, 100.0, 0, this.dynamic)
         .named("Dynamic chance")
         .visibleWhen(() -> this.dynamicEnabled.getValue());
      this.onlyWhileKBItem = new BooleanValue(this, "OnlyWhileKBItem", false);
      BooleanValue booleanValue5 = new BooleanValue(this, "OnlyWhenNotClicking", true);
      BooleanValue onlyAtSprinting2 = this.onlyAtSprinting;
      this.onlyAtSprinting.getClass();
      this.onlyWhenNotClicking = (BooleanValue)booleanValue5.withVisibility(() -> onlyAtSprinting2.getValue());
      this.tickCounter = new TickCounter();
      this.timeHelper = new TimeHelper();
      this.remainingFailHits = 0;
      this.remainingResetTicks = 0;
      this.hitsSinceLastFail = 0;
      this.ticksSinceHit = 0;
      this.pendingSprintReset = true;
      this.resettingSprint = false;
      this.ticksSinceLegitSneak = 0;
      this.doubleResetPerformed = false;
      this.sentStartSprintingPacket = false;
      this.restartedSprintBeforeHit = false;
      this.legitResetDetected = false;
      this.minDelayTicks = 0;
      this.dynamicCooldownTicks = 0;

      for (MoreKbModeOption moreKbModeOption : MoreKbModeOption.values()) {
         MoreKbModeOption.initOptionSettings(moreKbModeOption, this, this.modeSettings);
         if (moreKbModeOption == MoreKbModeOption.LEGIT_SNEAK) {
            this.hideSneakAnimation = new BooleanValue(this, "HideSneakAnimation", true, MoreKbModeOption.getSettingsGroup(moreKbModeOption));
         }
      }

      String str3 = "Only sprintresets if the player is holding an item with knockback enchantment";
      this.onlyWhileKBItem.setDescription(str3);
   }

   public static void initialize() {
   }

   @Override
   public void onEnable() {
      this.pendingSprintReset = true;
      this.resettingSprint = false;
      this.restartedSprintBeforeHit = false;
      this.sentStartSprintingPacket = false;
      this.doubleResetDelay.nextValue();
      this.doubleResetTiming.nextValue();
      this.legitResetDetected = false;
      this.activeMode = this.selectWeightedMode();
      this.dynamicCooldownTicks = 0;
   }

   @Override
   public void onDisable() {
      this.target = null;
      this.dynamicCooldownTicks = 0;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)21);
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)24);
      this.toggleEventSubscription((byte)17);
      this.toggleEventSubscription((byte)26);
      this.toggleEventSubscription((byte)1);
   }

   @Override
   public void onMoveInput3(EventMoveInput event) {
      if (event.isSneak() || event.getMoveForward() != 1.0F) {
         this.legitResetDetected = true;
      }

      this.ticksSinceLegitSneak++;
      if (this.activeMode == MoreKbModeOption.LEGIT_SNEAK && this.remainingResetTicks > 0) {
         this.remainingResetTicks--;
         event.setSneak(true);
         this.resettingSprint = true;
         this.ticksSinceLegitSneak = 0;
      }
   }

   @Override
   public void onTick2() {
      this.setSuffix(this.activeMode.getName());
      EntityLivingBase entity = this.findTarget();
      if (entity != null) {
         this.target = entity;
      }

      if (this.target != null && this.target.hurtResistantTime == 20) {
         this.legitResetDetected = false;
      }

      if (mc.thePlayer.isBlocking()) {
         this.legitResetDetected = true;
      }

      if (this.legitResetDetected && this.dontSprintResetIfYouAlreadyDidLegit.getValue()) {
         this.doubleResetPerformed = false;
         this.pendingSprintReset = false;
         this.remainingResetTicks = 0;
      }

      if (mc.thePlayer.hurtResistantTime == 20) {
         this.timeHelper.reset();
      }

      if (this.target != null && this.target.hurtResistantTime == 20 && !this.isBacktrackTooFar() && this.isTargetAllowed()) {
         this.activeMode = this.selectWeightedMode();
         this.sentStartSprintingPacket = false;
         if (((double)RotationUtil.getEntityLookAngleToPlayer(this.target)) <= this.fov.getValue() && (!this.onlyWhileKBItem.getValue() || EnchantmentHelper.getKnockbackModifier(mc.thePlayer) > 0)) {
            this.pendingSprintReset = !this.shouldFailSprintReset();
         }

         this.ticksSinceHit = 0;
         this.target = null;
         this.tickCounter.increment();
         if (this.remainingFailHits <= 0) {
            this.hitsSinceLastFail++;
         }

         this.doubleResetPerformed = false;
      }

      int n;
      exitBlock: {
         if (this.waitForDamage.getValue()) {
            if (this.timeHelper.reached2(500L)) {
               n = -1;
               break exitBlock;
            }
         }

         n = this.ticksSinceHit;
      }

      boolean isServerSprintState = mc.thePlayer.isServerSprintState();
      if (this.onlyWhenNotClicking.getValue()) {
         isServerSprintState = mc.thePlayer.isSprinting();
      }

      if (this.pendingSprintReset && n == this.sprintResetTime.getLastIntValue() && (!this.onlyAtSprinting.getValue() || isServerSprintState)) {
         this.sprintResetTime.nextSecureValue();
         this.remainingResetTicks = (int)this.sprintResetTicks.nextSecureValue();
         this.pendingSprintReset = false;
         if (ClientManagers.moduleManager.debug.isToggled() && ClientManagers.moduleManager.debug.devToggleA != null && ClientManagers.moduleManager.debug.devToggleA.getValue()) {
            String str = "Sprint rest count: " + n + " " + this.remainingResetTicks;
            ClientManagers.moduleManager.debug.sendChatMessage2(str);
         }
      }

      if (this.dynamicCooldownTicks > 0) {
         this.dynamicCooldownTicks--;
      }
      if (this.dynamicEnabled.getValue()
         && !this.pendingSprintReset
         && this.remainingResetTicks <= 0
         && this.dynamicCooldownTicks <= 0
         && (!this.legitResetDetected || !this.dontSprintResetIfYouAlreadyDidLegit.getValue())
         && (!this.onlyAtSprinting.getValue() || isServerSprintState)
         && this.isDynamicConditionMet()
         && this.rollDynamicChance()) {
         this.remainingResetTicks = (int)this.sprintResetTicks.nextSecureValue();
         this.dynamicCooldownTicks = Math.max(1, (int)Math.round(this.dynamicInterval.getValue()));
      }

      this.resettingSprint = this.remainingResetTicks > 0;
      if (this.remainingResetTicks > 0 && this.activeMode != MoreKbModeOption.LEGIT_SNEAK) {
         this.remainingResetTicks--;
         this.executeSprintReset(false);
      }

      if ((!this.legitResetDetected || !this.dontSprintResetIfYouAlreadyDidLegit.getValue()) && this.doubleSprintReset.getValue() && !this.resettingSprint && n == this.doubleResetTiming.getLastIntValue()) {
         TickCounter tickCounter2 = this.tickCounter;
         int lastIntValue = this.doubleResetDelay.getLastIntValue();
         exitBlock2:
         if (tickCounter2.hasReached2(lastIntValue) && !this.doubleResetPerformed) {
            if (this.noDoubleSprintresetWhenReducingNeeded.getValue()) {
               if (this.target == null) {
                  break exitBlock2;
               }

               float rotationYaw = mc.thePlayer.rotationYaw;
               if (!CombatOptimizationUtil.shouldReduceSprintKnockback(this.target, rotationYaw)) {
                  break exitBlock2;
               }
            }

            this.executeSprintReset(true);
            this.doubleResetDelay.nextValue();
            this.doubleResetTiming.nextValue();
            this.tickCounter.reset();
            this.doubleResetPerformed = true;
         }
      }

      if (!TimerRangeV3.teleporting) {
         this.ticksSinceHit++;
      }
   }

   private EntityLivingBase findTarget() {
      EntityLivingBase entity = null;
      if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && mc.objectMouseOver.entityHit instanceof EntityLivingBase) {
         entity = (EntityLivingBase)mc.objectMouseOver.entityHit;
      }

      return CombatTargetUtil.getActiveTargetOrDefault(entity);
   }

   private void executeSprintReset(boolean flag) {
      if (!flag && this.minDelayTicks < this.minimalSprintResetDelay.getLastIntValue()) {
         this.minDelayTicks++;
      } else {
         this.minimalSprintResetDelay.nextInt();
         UnaryFunction sprintResetAction = MoreKbModeOption.getSprintResetAction(this.activeMode);
         Boolean bool = flag;
         boolean flag2 = (Boolean)sprintResetAction.apply(bool);
         if (flag2) {
            this.remainingResetTicks = 0;
         }
      }
   }

   private boolean shouldFailSprintReset() {
      if (this.remainingFailHits > 0 && this.restartedSprintBeforeHit) {
         this.remainingFailHits++;
      }

      this.remainingFailHits--;
      if (this.failSprintReset.getValue() && this.hitsSinceLastFail >= this.failDelay.getLastIntValue()) {
         this.remainingFailHits = (int)this.failDuration.nextValue();
         this.hitsSinceLastFail = 0;
         this.failDelay.nextSecureValue();
      }

      return this.remainingFailHits > 0;
   }

   private boolean isBacktrackTooFar() {
      return ClientManagers.moduleManager.backTrack.isToggled()
         && ClientManagers.moduleManager.backTrack.improve.getValue()
         && ClientManagers.moduleManager.backTrack.isBacktracking()
         && mc.thePlayer.getDistance(this.target.realPosX, this.target.realPosY, this.target.realPosZ) > 3.0;
   }

   private boolean isTargetAllowed() {
      return !this.ignoreEatingTargets.getValue() || !this.target.isEating();
   }

   private boolean isDynamicConditionMet() {
      if (mc.thePlayer == null || mc.theWorld == null) {
         return false;
      }

      EntityLivingBase dynamicTarget = this.target != null ? this.target : this.findTarget();
      if (dynamicTarget == null || dynamicTarget == mc.thePlayer || dynamicTarget.isDead || dynamicTarget.getCurrentHealth() <= 0.0F) {
         return false;
      }

      if (this.ignoreEatingTargets.getValue() && dynamicTarget.isEating()) {
         return false;
      }

      double distanceToTarget = (double)mc.thePlayer.getDistanceToEntityBox(dynamicTarget);
      if (distanceToTarget < this.dynamicRange.getValue()) {
         return false;
      }

      if (this.onlyWhileBacktrack.getValue()) {
         if (!ClientManagers.moduleManager.backTrack.isToggled() || !ClientManagers.moduleManager.backTrack.isBacktracking()) {
            return false;
         }

         double distanceToReal = mc.thePlayer.getDistance(dynamicTarget.realPosX, dynamicTarget.realPosY, dynamicTarget.realPosZ);
         if (distanceToReal < this.backtrackRange.getValue()) {
            return false;
         }
      }

      if (dynamicTarget.onGround) {
         if (!this.whileOnGround.getValue() || distanceToTarget < this.onGroundRange.getValue()) {
            return false;
         }
      } else if (!this.whileAirborne.getValue() || distanceToTarget < this.airborneRange.getValue()) {
         return false;
      }

      return true;
   }

   private boolean rollDynamicChance() {
      double chance = this.dynamicChance.getValue();
      if (chance >= 100.0) {
         return true;
      }

      if (chance <= 0.0) {
         return false;
      }

      return ThreadLocalRandom.current().nextDouble(100.0) < chance;
   }

   @Override
   public void onOrientCamera(EventOrientCamera event) {
      if (this.ticksSinceLegitSneak < 3 && this.hideSneakAnimation.getValue()) {
         event.setEyeHeight(1.62F);
      }
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.target = null;
      this.dynamicCooldownTicks = 0;
   }

   @Override
   public void onAttackEntity(EventAttackEntity event) {
      Entity target2 = event.getTarget();
      if (target2 instanceof EntityLivingBase) {
         if (((EntityLivingBase)target2).hurtTime < 3) {
            this.restartedSprintBeforeHit = this.sentStartSprintingPacket;
            this.sentStartSprintingPacket = false;
         }
      }
   }

   @Override
   public void onPacket2(EventPacket event) {
      Packet packet = event.getPacket();
      if (packet instanceof C0BPacketEntityAction) {
         if (((C0BPacketEntityAction)packet).getAction() == C0BPacketEntityAction.Action.START_SPRINTING) {
            this.sentStartSprintingPacket = true;
         }
      }
   }

   private MoreKbModeOption selectWeightedMode() {
      int n = 0;

      for (MoreKbModeOption moreKbModeOption : MoreKbModeOption.values()) {
         if (moreKbModeOption.isSelected()) {
            int value = (int)MoreKbModeOption.getChanceSetting(moreKbModeOption).getValue(true);
            n += value;
         }
      }

      int n2 = n - 1;
      int n3 = DefaultRandomGenerator.instance.nextInt2((byte)0, n2);
      n = 0;

      for (MoreKbModeOption moreKbModeOption2 : MoreKbModeOption.values()) {
         if (moreKbModeOption2.isSelected()) {
            int value2 = (int)MoreKbModeOption.getChanceSetting(moreKbModeOption2).getValue(true);
            if (n3 >= n && n3 < n + value2) {
               return moreKbModeOption2;
            }

            n += value2;
         }
      }

      return MoreKbModeOption.LEGIT;
   }

}

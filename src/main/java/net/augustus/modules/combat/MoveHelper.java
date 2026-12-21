package net.augustus.modules.combat;

import net.minecraft.util.MovingObjectPosition;
import java.awt.Color;
import net.augustus.ClientManagers;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.utils.rotation.RotationUtil;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.settings.options.MoveHelperModeOption;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.EventLoadWorld;
import net.augustus.events.EventSprint;
import net.augustus.events.listeners.MoveInputListener;
import net.augustus.events.listeners.SprintListener;
import net.augustus.utils.world.BlockUtil;
import net.augustus.utils.math.MathStatisticsUtil;
import net.augustus.utils.combat.CombatTargetUtil;
import net.augustus.events.EventMoveInput;
import net.augustus.utils.TickCounter;
import net.augustus.events.EventAttackEntity;
import net.augustus.utils.player.PlayerUtil;
import net.augustus.events.listeners.SoundListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.events.EventSound;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.TimeHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.potion.Potion;
import net.minecraft.util.Vec3;
import java.util.concurrent.ThreadLocalRandom;

public class MoveHelper extends Module implements LoadWorldListener, MoveInputListener, AttackEntityListener, TickListener, SoundListener, SprintListener {
   private boolean shouldHitSelect;
   public final MultiOptionSetting modes;
   public final DoubleValue combos;
   private final BooleanValue doNotBreakCombosWhilePlayerHasJumpboost;
   private final DoubleValue hitSelectHurtTime;
   private final DoubleValue hitSelectChance;
   private final DoubleValue hitSelectMinRange;
   private final DoubleValue hitSelectMaxRange;
   private final BooleanValue hitSelectOnlySprinting;
   private boolean externalAttackBlock;
   private EntityLivingBase hitSelectRollTarget;
   private int hitSelectRollTicksExisted;
   private boolean hitSelectRollPassed;
   private final DoubleValue rangeControlDistance;
   private final BooleanValue rangeControlOnlyAfterHit;
   private boolean rangeControlActive;
   private boolean rangeControlStartSprint;
   private boolean rangeControlArmed;
   private EntityLivingBase rangeControlTarget;
   private int incomingComboHits;
   private int hitSelectTicks;
   private final TickCounter tickCounter;
   private EntityLivingBase currentTarget;
   private EntityLivingBase lastTarget;
   private final TimeHelper playerFallHurtTimer;
   private final TimeHelper targetFallHurtTimer;
   private boolean previousShouldHitSelect;

   public MoveHelper() {
       super("MoveHelper", "BewegungsHelfer", new Color(50, 168, 82), Categorys.COMBAT);
      this.shouldHitSelect = false;
      this.modes = (MultiOptionSetting)(new MultiOptionSetting(this, "Modes", MoveHelperModeOption.values())).markVisualOnly();
      this.combos = (DoubleValue)new DoubleValue(this, "Combos", 1.0, 0.0, 4.0, 0).visibleWhen(() -> MoveHelperModeOption.isOptionSelected(MoveHelperModeOption.COMBO_BREAKER)).markVisualOnly();
      this.doNotBreakCombosWhilePlayerHasJumpboost = (BooleanValue)((BooleanValue)new BooleanValue(this, "Do not break combos while player has jumpboost", true).withVisibility(() -> MoveHelperModeOption.isOptionSelected(MoveHelperModeOption.COMBO_BREAKER))).markVisualOnly();
      this.incomingComboHits = 0;
      this.hitSelectTicks = 0;
      this.tickCounter = new TickCounter();
      this.currentTarget = null;
      this.lastTarget = null;
      this.playerFallHurtTimer = new TimeHelper();
      this.targetFallHurtTimer = new TimeHelper();
      this.previousShouldHitSelect = false;
      SettingVisibilityCondition hitSelectSelected = () -> MoveHelperModeOption.isOptionSelected(MoveHelperModeOption.HIT_SELECT);
      this.hitSelectHurtTime = (DoubleValue)((DoubleValue)new DoubleValue(this, "HitSelectHurtTime", 0.0, 0.0, 9.0, 0)).visibleWhen(hitSelectSelected);
      this.hitSelectChance = (DoubleValue)((DoubleValue)new DoubleValue(this, "HitSelectChance", 100.0, 0.0, 100.0, 0)).visibleWhen(hitSelectSelected);
      this.hitSelectMinRange = (DoubleValue)((DoubleValue)new DoubleValue(this, "HitSelectMinRange", 0.0, 0.0, 6.0, 1)).visibleWhen(hitSelectSelected);
      this.hitSelectMaxRange = (DoubleValue)((DoubleValue)new DoubleValue(this, "HitSelectMaxRange", 4.0, 0.0, 6.0, 1)).visibleWhen(hitSelectSelected);
      this.hitSelectOnlySprinting = (BooleanValue)new BooleanValue(this, "HitSelectOnlySprinting", false).withVisibility(hitSelectSelected);
      this.externalAttackBlock = false;
      this.hitSelectRollTarget = null;
      this.hitSelectRollTicksExisted = -1;
      this.hitSelectRollPassed = true;
      SettingVisibilityCondition rangeControlSelected = () -> MoveHelperModeOption.isOptionSelected(MoveHelperModeOption.RANGE_CONTROL);
      this.rangeControlDistance = (DoubleValue)((DoubleValue)new DoubleValue(this, "RangeControlDistance", 3.5, 1.0, 6.0, 1)).visibleWhen(rangeControlSelected);
      this.rangeControlOnlyAfterHit = (BooleanValue)new BooleanValue(this, "RangeControlOnlyAfterHit", true).withVisibility(rangeControlSelected);
      this.resetRangeControlState();
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
      this.lastTarget = null;
      this.currentTarget = null;
      this.hitSelectTicks = 0;
      this.incomingComboHits = 0;
      this.resetRangeControlState();
      this.externalAttackBlock = false;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)21, 1000);
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)35);
      this.toggleEventSubscription((byte)17);
      this.toggleEventSubscription((byte)1);
      this.toggleEventSubscription((byte)36, 100);
   }

   @Override
   public void onTick() {
      EntityLivingBase entity = this.findTarget();
      if (entity != null) {
         this.currentTarget = entity;
      }

      if (this.lastTarget != this.currentTarget) {
         this.incomingComboHits = 0;
      }

      this.lastTarget = this.currentTarget;
      if (MoveHelperModeOption.HIT_SELECTION.isSelected()) {
         this.updateHitSelection();
      }

      if (!MoveHelperModeOption.RANGE_CONTROL.isSelected()) {
         this.resetRangeControlState();
      }
   }

   @Override
   public void onSound(EventSound event) {
      if (MathStatisticsUtil.isWithinTolerance(event.getX(), mc.thePlayer.posX, 0.01)
         && MathStatisticsUtil.isWithinTolerance(event.getY(), mc.thePlayer.posY, 0.01)
         && MathStatisticsUtil.isWithinTolerance(event.getZ(), mc.thePlayer.posZ, 0.01)) {
         if (event.getSoundName().equals("game.player.hurt.fall.small") || event.getSoundName().equals("game.player.hurt.fall.big")) {
            this.playerFallHurtTimer.reset();
         }

         if (event.getSoundName().equals("game.player.hurt")) {
            if (this.playerFallHurtTimer.reached2(100L)) {
               this.incomingComboHits++;
            }
         }
      } else if (this.currentTarget != null
         && MathStatisticsUtil.isWithinTolerance(event.getX(), this.currentTarget.realPosX, 0.7)
         && MathStatisticsUtil.isWithinTolerance(event.getY(), this.currentTarget.realPosY, 2.0)
         && MathStatisticsUtil.isWithinTolerance(event.getZ(), this.currentTarget.realPosZ, 0.7)) {
         if (event.getSoundName().equals("game.player.hurt.fall.small") || event.getSoundName().equals("game.player.hurt.fall.big")) {
            this.targetFallHurtTimer.reset();
         }

         if (event.getSoundName().equals("game.player.hurt")) {
            if (this.targetFallHurtTimer.reached2(100L)) {
               this.incomingComboHits = 0;
            }
         }
      }
   }

   @Override
   public void onMoveInput3(EventMoveInput event) {
      if (MoveHelperModeOption.COMBO_BREAKER.isSelected()) {
         this.applyComboBreaker(event);
      }

      if (MoveHelperModeOption.RANGE_CONTROL.isSelected()) {
         this.updateRangeControl();
      }
   }

   @Override
   public void onTick5() {
      this.tickCounter.increment();
   }

   @Override
   public void onAttackEntity(EventAttackEntity event) {
      if (event.getTarget() instanceof EntityLivingBase) {
         this.lastTarget = (EntityLivingBase)event.getTarget();
         if (MoveHelperModeOption.RANGE_CONTROL.isSelected()) {
            EntityLivingBase activeTarget = CombatTargetUtil.getActiveTarget();
            if (activeTarget == null || activeTarget == event.getTarget()) {
               this.rangeControlArmed = true;
               this.rangeControlTarget = (EntityLivingBase)event.getTarget();
            }
         }
      }
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.lastTarget = null;
      this.currentTarget = null;
      this.resetRangeControlState();
      this.externalAttackBlock = false;
   }

   @Override
   public void onSprint3(EventSprint event) {
      if (!MoveHelperModeOption.RANGE_CONTROL.isSelected()) {
         return;
      }

      if (this.rangeControlActive) {
         event.setSprintKeyDown(false);
         event.setForceSprint(false);
      } else if (this.rangeControlStartSprint) {
         event.setSprintKeyDown(true);
      }
   }

   private void resetRangeControlState() {
      this.rangeControlActive = false;
      this.rangeControlStartSprint = false;
      this.rangeControlArmed = false;
      this.rangeControlTarget = null;
   }

   private void updateRangeControl() {
      this.rangeControlActive = false;
      this.rangeControlStartSprint = false;
      if (mc.thePlayer == null || mc.theWorld == null) {
         this.resetRangeControlState();
         return;
      }

      if (BlockUtil.isScaffoldActiveAndValid() || mc.thePlayer.isOnLadder()) {
         return;
      }

      if (ClientManagers.moduleManager.targetStrafe.isToggled() && ClientManagers.moduleManager.targetStrafe.target != null) {
         return;
      }

      EntityLivingBase target = CombatTargetUtil.getActiveTarget();
      if (target == null) {
         target = this.currentTarget;
      }

      if (target == null || target == mc.thePlayer || target.isDead || mc.thePlayer.getDistanceToEntity(target) > 8.0F) {
         this.resetRangeControlState();
         return;
      }

      if (this.rangeControlTarget != target) {
         this.resetRangeControlState();
      }

      if (this.rangeControlOnlyAfterHit.getValue() && !this.rangeControlArmed) {
         return;
      }

      double distance = (double)mc.thePlayer.getDistanceToEntityBox(target);
      if (distance >= this.rangeControlDistance.getValue()) {
         return;
      }

      if (target.hurtTime <= 1) {
         this.rangeControlStartSprint = true;
         return;
      }

      this.rangeControlActive = true;
      if (mc.thePlayer.isSprinting()) {
         mc.thePlayer.setSprinting(false);
      }
   }

   public boolean shouldBlockHitSelect(EntityLivingBase target) {
      if (this.externalAttackBlock) {
         return true;
      }

      if (!this.isToggled() || target == null || mc.thePlayer == null || !MoveHelperModeOption.HIT_SELECT.isSelected()) {
         return false;
      }

      if ((double)target.hurtTime <= this.hitSelectHurtTime.getValue()) {
         return false;
      }

      double distance = (double)mc.thePlayer.getDistanceToEntityBox(target);
      if (distance < this.hitSelectMinRange.getValue() || distance > this.hitSelectMaxRange.getValue()) {
         return false;
      }

      if (this.hitSelectOnlySprinting.getValue() && !mc.thePlayer.isSprinting()) {
         return false;
      }

      return this.rollHitSelectChance(target);
   }

   private boolean rollHitSelectChance(EntityLivingBase target) {
      double chance = this.hitSelectChance.getValue();
      if (chance >= 100.0) {
         return true;
      }

      if (chance <= 0.0) {
         return false;
      }

      int ticks = mc.thePlayer != null ? mc.thePlayer.ticksExisted : 0;
      if (this.hitSelectRollTarget != target || this.hitSelectRollTicksExisted != ticks) {
         this.hitSelectRollTarget = target;
         this.hitSelectRollTicksExisted = ticks;
         this.hitSelectRollPassed = ThreadLocalRandom.current().nextDouble(100.0) < chance;
      }

      return this.hitSelectRollPassed;
   }

   public void setExternalAttackBlock(boolean flag) {
      this.externalAttackBlock = flag;
   }

   public boolean isRangeControlActive() {
      return this.rangeControlActive;
   }

   private void updateHitSelection() {
      if (this.currentTarget != null && mc.thePlayer != null && mc.thePlayer.getSmoothedServerPos() != null && this.currentTarget.rawServerPos != null && mc.thePlayer.ticksExisted >= 10) {
         Vec3 nearestPointOnEntity = RotationUtil.getNearestPointOnEntity(this.currentTarget);
         double d = mc.thePlayer.getPositionEyes(1.0F).distanceTo(nearestPointOnEntity);
         double[] doubles = PlayerUtil.predictPlayerPosition(0, mc.thePlayer);
         double[] doubles2 = PlayerUtil.getInterpolatedEntityPosition(this.currentTarget);
         Vec3 vec = new Vec3(doubles[0], doubles[1] + (double)this.currentTarget.getEyeHeight(), doubles[2]);
         double d2 = doubles2[0];
         double d3 = doubles2[1];
         double d4 = doubles2[2];
         double d5 = d3;
         double d6 = d2;
         double d7 = vec.distanceTo(RotationUtil.getNearestPointOnEntityAt(vec, this.currentTarget, d6, d5, d4));
         Vec3 positionEyes = mc.thePlayer.getPositionEyes(1.0F);
         d2 = doubles2[0];
         d3 = doubles2[1];
         double d8 = doubles2[2];
         double d9 = d3;
         double d10 = d2;
         double d11 = RotationUtil.getNearestPointOnEntityAt(positionEyes, this.currentTarget, d10, d9, d8).distanceToXZ(mc.thePlayer.getPositionEyes(1.0F));
         double d12 = mc.thePlayer.getPositionEyes(1.0F).distanceToXZ(nearestPointOnEntity);
         this.hitSelectTicks = this.currentTarget.hurtTime != this.currentTarget.prevHurtTime || mc.thePlayer.hurtTime != mc.thePlayer.prevHurtTime && (!(d7 < 2.9) || !(d < 3.0) || mc.thePlayer.hurtTime <= 8)
            ? 0
            : this.hitSelectTicks + 1;
         this.previousShouldHitSelect = this.shouldHitSelect;
         this.shouldHitSelect = d12 > d11 && d7 < 2.9 && d > 2.0 && this.hitSelectTicks > 3;
      } else {
         this.shouldHitSelect = false;
      }
   }

   private void applyComboBreaker(EventMoveInput event) {
      if ((double)this.incomingComboHits > this.combos.getValue() && mc.thePlayer.hurtTime == 9 && mc.thePlayer.onGround) {
         if (this.doNotBreakCombosWhilePlayerHasJumpboost.getValue() && mc.thePlayer.getActivePotionEffect(Potion.jump) != null) {
            return;
         }

         event.setJump(true);
         this.incomingComboHits = 0;
      }
   }

   public boolean shouldHitSelect() {
      return this.shouldHitSelect;
   }

   public boolean isPreviousShouldHitSelect() {
      return this.previousShouldHitSelect;
   }

   private EntityLivingBase findTarget() {
      EntityLivingBase entity = null;
      if (mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && mc.objectMouseOver.entityHit instanceof EntityLivingBase) {
         entity = (EntityLivingBase)mc.objectMouseOver.entityHit;
      }

      return CombatTargetUtil.getActiveTargetOrDefault(entity);
   }

}

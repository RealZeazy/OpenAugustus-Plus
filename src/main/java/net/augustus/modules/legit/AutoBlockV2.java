package net.augustus.modules.legit;

import java.awt.Color;
import java.util.concurrent.ThreadLocalRandom;
import net.augustus.ClientManagers;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.events.EventAttackEntity;
import net.augustus.events.EventClick;
import net.augustus.events.EventLoadWorld;
import net.augustus.events.EventPacketDelay;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.events.listeners.ClickListener;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.listeners.PacketDelayListener;
import net.augustus.events.listeners.RenderListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.render.helper.BlockingHudElement;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.utils.TimeHelper;
import net.augustus.utils.combat.EntityTargetFilter;
import net.augustus.utils.combat.TargetFilterPresets;
import net.augustus.utils.rotation.Rotation;
import net.augustus.utils.rotation.RotationUtil;
import net.augustus.utils.rotation.RayTraceUtil;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.passive.EntityVillager;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C02PacketUseEntity;
import net.minecraft.util.MovingObjectPosition;

public class AutoBlockV2 extends Module implements ClickListener, PacketDelayListener, AttackEntityListener, RenderListener, LoadWorldListener {
   private static final int RE_BLOCK_COOLDOWN_TICKS = 10;

   private final SettingGroup main;
   private final DoubleValue range;
   private final DoubleValue maximumHurtTime;
   private final DoubleValue maximumHoldDuration;
   private final BooleanValue firstAttack;
   private final DoubleValue firstAttackDegrees;

   private final SettingGroup forceBlockAnimationGroup;
   private final BooleanValue forceBlockAnimation;
   private final BooleanValue onlyWithinRange;
   private final BooleanValue blockAnimationFix;

   private final SettingGroup lagGroup;
   private final DoubleValue lagChance;
   private final DoubleValue maximumLagDuration;
   private final BooleanValue preventDelayingAttacks;
   private final BooleanValue blockAgainImmediately;

   private final SettingGroup conditionsGroup;
   private final BooleanValue leftMousePressed;
   private final BooleanValue rightMousePressed;
   private final BooleanValue damaged;

   private final SettingGroup hudGroup;
   private final BooleanValue blockingHud;
   private final DoubleValue blockingHudX;
   private final DoubleValue blockingHudY;
   private final BooleanValue blockingHudBackground;
   private final ColorSetting blockingHudBackgroundColor;
   private final ColorSetting blockingHudTextColor;
   private final BooleanValue blockingHudShadow;
   private final DoubleValue blockingHudScale;
   private final DoubleValue blockingHudPadding;
   private final BooleanValue blockingHudLagging;
   private final BlockingHudElement blockingHudElement;
   private final EntityTargetFilter targetFilter = TargetFilterPresets.createCombatFilter();

   private final TimeHelper targetResetTimer;
   private EntityLivingBase target;

   private boolean blocking;
   private boolean rightMouseRequired;
   private int reBlockCooldown;
   private int ticksHeld;
   private volatile int lagTicksLeft;
   private EntityLivingBase firstAttackHitTarget;
   private EntityLivingBase lastCombatTarget;

   public AutoBlockV2() {
       super("AutoBlockV2", "AutoBlockV2", Color.green, Categorys.LEGIT);
      this.setDescription("Blocks your sword for you in combat.");

      this.main = new SettingGroup(this, "Main", true);
      this.range = new DoubleValue(this, "Range", 3.0, 0.0, 6.0, 2, this.main);
      this.maximumHurtTime = new DoubleValue(this, "MaximumHurtTime", 200.0, 0.0, 500.0, 0, this.main).named("Maximum hurt time");
      this.maximumHoldDuration = new DoubleValue(this, "MaximumHoldDuration", 150.0, 0.0, 500.0, 0, this.main).named("Maximum hold duration");
      this.firstAttack = (BooleanValue)new BooleanValue(this, "FirstAttack", false, this.main).withDisplayName("First Attack");
      this.firstAttackDegrees = new DoubleValue(this, "FirstAttackDegrees", 25.0, 1.0, 90.0, 0, this.main)
         .named("First attack degrees")
         .visibleWhen(() -> this.firstAttack.getValue());

      this.forceBlockAnimationGroup = new SettingGroup(this, "ForceBlockAnimation", true);
      this.forceBlockAnimationGroup.withDisplayName("Force block animation");
      this.forceBlockAnimation = new BooleanValue(this, "Enabled", true, this.forceBlockAnimationGroup);
      BooleanValue onlyWithinRange = (BooleanValue)new BooleanValue(this, "OnlyWithinRange", false, this.forceBlockAnimationGroup)
         .withDisplayName("Only within range");
      this.onlyWithinRange = (BooleanValue)onlyWithinRange.withVisibility(() -> this.forceBlockAnimation.getValue());
      this.blockAnimationFix = (BooleanValue)new BooleanValue(this, "BlockAnimationFix", false, this.forceBlockAnimationGroup)
         .withDisplayName("Block Animation Fix");

      this.lagGroup = new SettingGroup(this, "Lag", true);
      this.lagChance = new DoubleValue(this, "Chance", 10.0, 0.0, 100.0, 0, this.lagGroup);
      this.maximumLagDuration = new DoubleValue(this, "MaximumDuration", 150.0, 0.0, 1000.0, 0, this.lagGroup).named("Maximum duration");
      this.preventDelayingAttacks = (BooleanValue)new BooleanValue(this, "PreventDelayingAttacks", true, this.lagGroup)
         .withDisplayName("Prevent delaying attacks");
      this.blockAgainImmediately = (BooleanValue)new BooleanValue(this, "BlockAgainImmediately", false, this.lagGroup)
         .withDisplayName("Block again immediately");

      this.conditionsGroup = new SettingGroup(this, "Conditions", true);
      this.leftMousePressed = (BooleanValue)new BooleanValue(this, "LeftMousePressed", true, this.conditionsGroup)
         .withDisplayName("Left mouse pressed");
      this.rightMousePressed = (BooleanValue)new BooleanValue(this, "RightMousePressed", true, this.conditionsGroup)
         .withDisplayName("Right mouse pressed");
      this.damaged = new BooleanValue(this, "Damaged", false, this.conditionsGroup);

      this.hudGroup = new SettingGroup(this, "Hud", true);
      this.hudGroup.withDisplayName("HUD");
      this.blockingHud = (BooleanValue)new BooleanValue(this, "BlockingHUD", false, this.hudGroup).withDisplayName("Blocking HUD");
      this.blockingHudX = new DoubleValue(this, "BlockingHUDX", 2.0, 0.0, 100.0, 2, this.hudGroup)
         .named("HUD X")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudY = new DoubleValue(this, "BlockingHUDY", 14.0, 0.0, 100.0, 2, this.hudGroup)
         .named("HUD Y")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudBackground = (BooleanValue)new BooleanValue(this, "BlockingHUDBackground", true, this.hudGroup)
         .withDisplayName("HUD background")
         .withVisibility(() -> this.blockingHud.getValue());
      this.blockingHudBackgroundColor = (ColorSetting)new ColorSetting(this, "BlockingHUDBackgroundColor", new Color(0, 0, 0, 120), this.hudGroup)
         .withDisplayName("HUD background color")
         .withVisibility(() -> this.blockingHud.getValue() && this.blockingHudBackground.getValue());
      this.blockingHudTextColor = (ColorSetting)new ColorSetting(this, "BlockingHUDTextColor", this.getColor(), this.hudGroup)
         .withDisplayName("HUD text color")
         .withVisibility(() -> this.blockingHud.getValue());
      this.blockingHudShadow = (BooleanValue)new BooleanValue(this, "BlockingHUDShadow", true, this.hudGroup)
         .withDisplayName("HUD shadow")
         .withVisibility(() -> this.blockingHud.getValue());
      this.blockingHudScale = new DoubleValue(this, "BlockingHUDScale", 1.0, 0.5, 3.0, 2, this.hudGroup)
         .named("HUD scale")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudPadding = new DoubleValue(this, "BlockingHUDPadding", 2.0, 0.0, 10.0, 1, this.hudGroup)
         .named("HUD padding")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudLagging = (BooleanValue)new BooleanValue(this, "BlockingHUDLagging", true, this.hudGroup)
         .withDisplayName("Show Lagging")
         .withVisibility(() -> this.blockingHud.getValue());
      this.blockingHudElement = new BlockingHudElement(
         this,
         this.blockingHud,
         this.blockingHudX,
         this.blockingHudY,
         this.blockingHudBackground,
         this.blockingHudBackgroundColor,
         this.blockingHudTextColor,
         this.blockingHudShadow,
         this.blockingHudScale,
         this.blockingHudPadding
      );
      this.blockingHudElement.setDisplayProviders(this::isBlockingHudVisible, this::getBlockingHudText);

      this.targetResetTimer = new TimeHelper();
   }

   @Override
   public void onEnable() {
      this.resetState();
   }

   @Override
   public void onDisable() {
      this.resetState();
   }

   private void resetState() {
      this.target = null;
      this.blocking = false;
      this.rightMouseRequired = false;
      this.reBlockCooldown = 0;
      this.ticksHeld = 0;
      this.lagTicksLeft = 0;
      this.firstAttackHitTarget = null;
      this.lastCombatTarget = null;
      this.targetResetTimer.reset();
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.resetState();
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)7, 90000);
      this.toggleEventSubscription((byte)25);
      this.toggleEventSubscription((byte)1);
      this.toggleEventSubscription((byte)32);
      this.toggleEventSubscription((byte)17);
   }

   @Override
   public void onRender(float f, ScaledResolution sr) {
      if (!(mc.currentScreen instanceof ClickGuiScreen)) {
         this.blockingHudElement.renderInGame(sr);
      }
   }

   @Override
   public void onAttackEntity(EventAttackEntity event) {
      if (event.getTarget() instanceof EntityLivingBase && event.getTarget() != mc.thePlayer) {
         this.target = (EntityLivingBase)event.getTarget();
         this.targetResetTimer.reset();
         if (this.firstAttack.getValue() && this.getCombatTarget() == event.getTarget()) {
            this.firstAttackHitTarget = (EntityLivingBase)event.getTarget();
         }
      }
   }

   @Override
   public void onPacketDelay(EventPacketDelay event) {
      if (this.lagTicksLeft <= 0) {
         return;
      }

      Packet packet = event.getPacket();
      if (this.preventDelayingAttacks.getValue() && packet instanceof C02PacketUseEntity) {
         if (((C02PacketUseEntity)packet).getAction() == C02PacketUseEntity.Action.ATTACK) {
            this.lagTicksLeft = 0;
            return;
         }
      }

      if (this.lagTicksLeft > 0) {
         event.setDelayed(true);
      }
   }

   @Override
   public void onClick(EventClick event) {
      if (mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      boolean holdingSword = mc.thePlayer.getHeldItem() != null && mc.thePlayer.getHeldItem().getItem() instanceof ItemSword;
      if (!holdingSword || this.isNpcRightClick()) {
         // Never touch right click input for potions, food, trading or any other non-combat interaction.
         this.resetBlockingState();
         return;
      }

      this.updateTarget();
      this.refreshCombatTargetState();
      EntityLivingBase combatTarget = this.getCombatTarget();
      boolean crosshairOnCombatTarget = this.isCrosshairOnEntity(combatTarget);
      boolean firstAttackAllowsBlocking = this.canBlockUnderFirstAttack(
         combatTarget, crosshairOnCombatTarget, this.getAngleDistanceToEntity(combatTarget)
      );

      int hurtTime = mc.thePlayer.hurtTime;
      boolean physicalLeft = mc.gameSettings.keyBindAttack.isKeyDown();
      boolean physicalRight = mc.gameSettings.keyBindUseItem.isKeyDown();
      this.rightMouseRequired = this.rightMousePressed.getValue();

      if (this.reBlockCooldown > 0) {
         this.reBlockCooldown--;
      }

      boolean giveKeyBack;
      if (this.leftMousePressed.getValue() && !physicalLeft) {
         giveKeyBack = true;
      } else if (this.rightMouseRequired != physicalRight) {
         giveKeyBack = true;
      } else {
         int allowedHurtTicks = this.randomRound(this.maximumHurtTime.getValue() / 50.0);
         if (hurtTime == 0 && this.damaged.getValue()) {
            giveKeyBack = true;
         } else if (hurtTime > allowedHurtTicks) {
            giveKeyBack = true;
         } else {
            giveKeyBack = false;
         }
      }

      boolean ours = !giveKeyBack;

      if (hurtTime == 10) {
         this.reBlockCooldown = 0;
      }

      int lag = this.lagTicksLeft;
      if (lag > 0) {
         lag--;
         this.lagTicksLeft = lag;
         if (lag <= 0 && this.blockAgainImmediately.getValue()) {
            this.reBlockCooldown = 0;
         }
      }

      if (!firstAttackAllowsBlocking) {
         // First Attack: the crosshair is on the KillAura target, so unblock and let the hit pass.
         if (this.blocking || mc.thePlayer.isUsingItem() || physicalRight) {
            event.setRightMouseDown(false);
         }
         this.blocking = false;
         this.ticksHeld = 0;
         this.reBlockCooldown = 0;
         return;
      }

      if (!ours) {
         if (this.blocking) {
            this.blocking = false;
            this.ticksHeld = 0;
            event.setRightMouseDown(false);
         }
         return;
      }

      if (this.blocking) {
         this.ticksHeld++;
         int holdLimit = this.randomRound(this.maximumHoldDuration.getValue() / 50.0);
         if (this.ticksHeld < holdLimit) {
            event.setRightMouseDown(true);
            return;
         }

         event.setRightMouseDown(false);
         this.blocking = false;
         double chance = this.lagChance.getValue();
         if (chance > 0.0 && ThreadLocalRandom.current().nextDouble(100.0) < chance) {
            int duration = this.randomRound(this.maximumLagDuration.getValue() / 50.0);
            if (duration > 0) {
               this.lagTicksLeft = duration;
            }
         }

         return;
      }

      // AutoBlockV2 controls blocking while its conditions apply. Do not let the held RMB key
      // keep the shield up during cooldowns or when no target is in range.
      event.setRightMouseDown(false);

      if (this.reBlockCooldown != 0 || !this.isTargetInRange()) {
         return;
      }

      event.setRightMouseDown(true);
      event.setRightClickAction(AutoBlockV2::startBlocking);
      event.addRightClicks((byte)1);
      this.blocking = true;
      this.reBlockCooldown = RE_BLOCK_COOLDOWN_TICKS;
      this.ticksHeld = 0;
      this.lagTicksLeft = 0;
   }

   private void resetBlockingState() {
      this.blocking = false;
      this.ticksHeld = 0;
      this.lagTicksLeft = 0;
      this.rightMouseRequired = this.rightMousePressed.getValue();
   }

   private boolean isNpcRightClick() {
      if (mc.objectMouseOver == null || mc.objectMouseOver.typeOfHit != MovingObjectPosition.MovingObjectType.ENTITY) {
         return false;
      }

      Entity hit = mc.objectMouseOver.entityHit;
      if (hit == null) {
         return false;
      }

      if (hit instanceof EntityVillager) {
         return true;
      }

      return hit instanceof EntityLivingBase && !(hit instanceof EntityPlayer) && !this.targetFilter.matches(hit);
   }

   private void refreshCombatTargetState() {
      EntityLivingBase combatTarget = this.getCombatTarget();
      if (combatTarget != this.lastCombatTarget) {
         if (this.firstAttackHitTarget != null && this.firstAttackHitTarget != combatTarget) {
            this.firstAttackHitTarget = null;
         }

         this.lastCombatTarget = combatTarget;
      }

      if (this.firstAttackHitTarget != null
         && (this.firstAttackHitTarget.isDead || this.firstAttackHitTarget.getCurrentHealth() <= 0.0F || this.firstAttackHitTarget != combatTarget)) {
         this.firstAttackHitTarget = null;
      }
   }

   private EntityLivingBase getCombatTarget() {
      if (ClientManagers.moduleManager.killAura != null
         && ClientManagers.moduleManager.killAura.isToggled()
         && ClientManagers.moduleManager.killAura.target != null) {
         return ClientManagers.moduleManager.killAura.target;
      }

      return this.target;
   }

   private boolean isCrosshairOnEntity(EntityLivingBase entity) {
      return entity != null
         && mc.objectMouseOver != null
         && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
         && mc.objectMouseOver.entityHit == entity;
   }

   private double getAngleDistanceToEntity(EntityLivingBase entity) {
      if (entity == null || mc.thePlayer == null) {
         return Double.MAX_VALUE;
      }

      float[] diff = RotationUtil.getAngleDiffToEntityEyes(entity, mc.thePlayer.rotationYaw, mc.thePlayer.rotationPitch);
      return Math.sqrt((double)(diff[0] * diff[0] + diff[1] * diff[1]));
   }

   private boolean canBlockUnderFirstAttack(EntityLivingBase combatTarget, boolean crosshairOnTarget, double angleDistance) {
      if (!this.firstAttack.getValue()) {
         return true;
      }

      if (combatTarget == null) {
         return true;
      }

      if (crosshairOnTarget) {
         return false;
      }

      if (this.firstAttackHitTarget == combatTarget) {
         return true;
      }

      return angleDistance <= this.firstAttackDegrees.getValue();
   }

   private boolean isBlockingHudVisible() {
      if (mc.thePlayer == null) {
         return false;
      }

      return this.blockingHudLagging.getValue() && this.lagTicksLeft > 0 || mc.thePlayer.isBlocking() || this.blocking;
   }

   private String getBlockingHudText() {
      boolean blockingNow = mc.thePlayer != null && mc.thePlayer.isBlocking();
      boolean laggingNow = this.blockingHudLagging.getValue() && this.lagTicksLeft > 0;
      if (blockingNow && laggingNow) {
         return "Blocking + Lagging";
      } else if (laggingNow) {
         return "Lagging";
      } else {
         return "Blocking";
      }
   }

   public boolean isActivelyBlocking() {
      return this.isToggled() && mc.thePlayer != null && (this.blocking || mc.thePlayer.isBlocking());
   }

   public boolean shouldForceBlockAnimation() {
      if (!this.forceBlockAnimation.getValue()) {
         return false;
      }

      return !this.onlyWithinRange.getValue() || this.isTargetInRange();
   }

   public boolean shouldFixBlockAnimation() {
      return this.blockAnimationFix.getValue() && (this.blocking || mc.thePlayer != null && mc.thePlayer.isBlocking());
   }

   private boolean isTargetInRange() {
      EntityLivingBase target = this.getCombatTarget();
      if (mc.thePlayer == null || target == null) {
         return false;
      }

      if (target == mc.thePlayer || target.isDead || target.getCurrentHealth() <= 0.0F || !this.targetFilter.matches(target)) {
         return false;
      }

      return (double)mc.thePlayer.getDistanceToEntityBox(target) <= this.range.getValue();
   }

   private void updateTarget() {
      if (this.targetResetTimer.reached2(600L)) {
         this.target = null;
      }

      if (this.target == null) {
         Rotation previousRotation = ClientManagers.rotationController.getPreviousRotation();
         double maxSearchRange = Math.max(6.0, this.range.getValue());
         MovingObjectPosition hit = RayTraceUtil.rayTraceEntity(1.0F, previousRotation, maxSearchRange, 1.0);
         if (hit != null
            && hit.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
            && hit.entityHit instanceof EntityLivingBase
            && this.targetFilter.matches(hit.entityHit)) {
            this.target = (EntityLivingBase)hit.entityHit;
         }
      }

      if (this.target != null) {
         if (this.target == mc.thePlayer
            || this.target.isDead
            || this.target.getCurrentHealth() <= 0.0F
            || !this.targetFilter.matches(this.target)) {
            this.target = null;
         } else if ((double)mc.thePlayer.getDistanceToEntityBox(this.target) > Math.max(8.0, this.range.getValue())) {
            this.target = null;
         }
      }
   }

   private int randomRound(double value) {
      if (value <= 0.0) {
         return 0;
      }

      int whole = (int)value;
      double fraction = value - (double)whole;
      if (fraction > 0.0 && ThreadLocalRandom.current().nextDouble() < fraction) {
         whole++;
      }

      return whole;
   }

   private static void startBlocking() {
      if (mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      if (!mc.playerController.isHittingBlock() || ClientManagers.moduleManager.fixes.isPlaceWhileBreakEnabled()) {
         mc.rightClickDelayTimer = 4;
         ItemStack currentItem = mc.thePlayer.inventory.getCurrentItem();
         if (currentItem != null && mc.playerController.sendUseItem(mc.thePlayer, mc.theWorld, currentItem)) {
            mc.entityRenderer.itemRenderer.resetEquippedProgress2();
         }
      }
   }
}

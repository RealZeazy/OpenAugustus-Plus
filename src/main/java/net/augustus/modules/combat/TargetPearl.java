package net.augustus.modules.combat;

import java.awt.Color;
import java.util.OptionalInt;
import net.augustus.ClientManagers;
import net.augustus.events.EventClick;
import net.augustus.events.EventLoadWorld;
import net.augustus.events.listeners.ClickListener;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.listeners.SilentSlotListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.TimeHelper;
import net.augustus.utils.combat.CombatTargetUtil;
import net.augustus.utils.combat.EntityTargetFilter;
import net.augustus.utils.combat.TargetFilterPresets;
import net.augustus.utils.player.ContainerSlotQuery;
import net.augustus.utils.player.PlayerUtil;
import net.augustus.utils.player.SilentSlotManager;
import net.augustus.utils.rotation.Rotation;
import net.augustus.utils.rotation.RotationUtil;
import net.augustus.utils.simulation.ProjectileSimulator;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityEnderPearl;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

public class TargetPearl extends Module implements TickListener, ClickListener, LoadWorldListener, SilentSlotListener {
   private final BooleanValue onlyTarget;
   private final DoubleValue throwerRange;
   private final DoubleValue minDistance;
   private final DoubleValue maxDistance;
   private final DoubleValue landingRadius;
   private final DoubleValue predictTicks;
   private final DoubleValue cooldown;
   private final BooleanValue silentSlot;
   private final BooleanValue debug;
   private final EntityTargetFilter targetFilter;
   private final TimeHelper cooldownTimer;
   private EntityEnderPearl trackedPearl;
   private EntityLivingBase trackedOwner;
   private Rotation throwRotation;
   private int aimTicks;
   private int pearlHotbarSlot;
   private boolean cooldownActive;

   public TargetPearl() {
      super("TargetPearl", "TargetPearl", new Color(150, 130, 255), Categorys.COMBAT);
      this.onlyTarget = new BooleanValue(this, "OnlyTarget", false);
      this.throwerRange = new DoubleValue(this, "ThrowerRange", 4.0, 1.0, 8.0, 1);
      this.minDistance = new DoubleValue(this, "MinDistance", 6.0, 0.0, 30.0, 1);
      this.maxDistance = new DoubleValue(this, "MaxDistance", 40.0, 5.0, 100.0, 1);
      this.landingRadius = new DoubleValue(this, "LandingRadius", 0.7, 0.1, 2.0, 2);
      this.predictTicks = new DoubleValue(this, "PredictTicks", 300.0, 20.0, 400.0, 0);
      this.cooldown = new DoubleValue(this, "Cooldown", 800.0, 0.0, 5000.0, 0);
      this.silentSlot = new BooleanValue(this, "SilentSlot", true);
      this.debug = new BooleanValue(this, "Debug", false);
      this.targetFilter = TargetFilterPresets.createCombatFilter();
      this.cooldownTimer = new TimeHelper();
      this.pearlHotbarSlot = -1;
      this.cooldownActive = false;
      this.setDescription("Follows enemy ender pearls and throws a pearl toward their landing point");
   }

   @Override
   public void onEnable() {
      this.resetPearlState();
      this.cooldownActive = false;
   }

   @Override
   public void onDisable() {
      this.resetPearlState();
      this.cooldownActive = false;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)17);
      this.toggleEventSubscription((byte)34);
      this.toggleEventSubscription((byte)7);
   }

   @Override
   public void onTick() {
      if (mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      this.pearlHotbarSlot = this.findPearlHotbarSlot();
      if (this.pearlHotbarSlot < 0) {
         this.resetPearlState();
         return;
      }

      if (!mc.isNotInGui()) {
         return;
      }

      if (this.cooldownActive && !this.cooldownTimer.reached(this.cooldown.getValue())) {
         this.resetPearlState();
         return;
      }

      if (this.throwRotation != null) {
         ClientManagers.rotationController.requestRotation(this.throwRotation, (byte)0, this);
         this.aimTicks++;
         if (this.aimTicks > 20) {
            this.resetPearlState();
         }
         return;
      }

      if (this.trackedPearl != null && (this.trackedPearl.isDead || this.trackedPearl.ticksExisted > 20 || !this.isValidOwner(this.trackedOwner))) {
         this.resetPearlState();
      }

      if (this.trackedPearl == null) {
         EntityEnderPearl pearl = this.findCandidatePearl();
         if (pearl != null) {
            this.trackedPearl = pearl;
            this.trackedOwner = this.findOwner(pearl);
         }
      }

      if (this.trackedPearl != null && this.trackedOwner != null && this.trackedPearl.ticksExisted >= 3) {
         ProjectileSimulator simulator = new ProjectileSimulator();
         simulator.initFromThrowable(this.trackedPearl);
         simulator.simulateThrowableTrajectory((short)Math.max(1, (int)this.predictTicks.getValue()));
         MovingObjectPosition hitResult = simulator.getHitResult();
         if (hitResult == null || hitResult.hitVec == null) {
            this.resetPearlState();
            return;
         }

         Vec3 impact = hitResult.hitVec;
         double distance = mc.thePlayer.getDistance(impact.xCoord, impact.yCoord, impact.zCoord);
         if (distance < this.minDistance.getValue() || distance > this.maxDistance.getValue()) {
            this.resetPearlState();
            return;
         }

         Rotation rotation = this.calculateInterceptRotation(impact, this.trackedOwner);
         if (rotation.yaw == 0.0F && rotation.pitch == 0.0F) {
            this.resetPearlState();
            return;
         }

         this.throwRotation = RotationUtil.applyGcdFix(rotation, ClientManagers.rotationController.getPreviousRotation());
         this.aimTicks = 0;
         if (this.debug.getValue()) {
            this.sendChatMessage2("Pearl target " + (int)distance + " blocks");
         }
      }

      if (this.throwRotation != null) {
         ClientManagers.rotationController.requestRotation(this.throwRotation, (byte)0, this);
         this.aimTicks++;
      }
   }

   @Override
   public void onSilentSlot() {
      if (mc.isNotInGui() && this.throwRotation != null && this.pearlHotbarSlot >= 0) {
         SilentSlotManager.requestSlot(this, (byte)0, this.pearlHotbarSlot, this.silentSlot.getValue());
      }
   }

   @Override
   public void onClick(EventClick event) {
      if (mc.isNotInGui() && this.throwRotation != null && this.aimTicks > 2) {
         event.addRightClicks((byte)1);
         this.cooldownTimer.reset();
         this.cooldownActive = true;
         this.resetPearlState();
      }
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.resetPearlState();
   }

   private void resetPearlState() {
      this.trackedPearl = null;
      this.trackedOwner = null;
      this.throwRotation = null;
      this.aimTicks = 0;
   }

   private int findPearlHotbarSlot() {
      ContainerSlotQuery query = ContainerSlotQuery.of(mc.thePlayer.inventoryContainer).fromSlot((byte)36);
      OptionalInt slot = query.filterItemExact(Items.ender_pearl).findFirstSlotIndex();
      return !slot.isPresent() ? -1 : slot.getAsInt() - 36;
   }

   private EntityEnderPearl findCandidatePearl() {
      EntityEnderPearl best = null;
      double bestDistance = Double.MAX_VALUE;

      for (Object obj : mc.theWorld.loadedEntityList) {
         if (!(obj instanceof EntityEnderPearl)) {
            continue;
         }

         EntityEnderPearl pearl = (EntityEnderPearl)obj;
         if (pearl.isDead || pearl.ticksExisted > 2) {
            continue;
         }

         EntityLivingBase owner = this.findOwner(pearl);
         if (owner == null) {
            continue;
         }

         double ownerDistance = (double)owner.getDistanceToEntityBox(pearl);
         if (ownerDistance > this.throwerRange.getValue()) {
            continue;
         }

         double playerDistance = (double)mc.thePlayer.getDistanceToEntityBox(pearl);
         if ((double)playerDistance <= ownerDistance) {
            continue;
         }

         if (ownerDistance < bestDistance) {
            bestDistance = ownerDistance;
            best = pearl;
         }
      }

      return best;
   }

   private EntityLivingBase findOwner(EntityEnderPearl pearl) {
      EntityLivingBase active = CombatTargetUtil.getActiveTarget();
      if (this.onlyTarget.getValue()) {
         if (!this.isValidEnemy(active)) {
            return null;
         }

         return (double)active.getDistanceToEntityBox(pearl) <= this.throwerRange.getValue() ? active : null;
      }

      if (this.isValidEnemy(active) && (double)active.getDistanceToEntityBox(pearl) <= this.throwerRange.getValue()) {
         return active;
      }

      EntityLivingBase best = null;
      double bestDistance = this.throwerRange.getValue();

      for (Object obj : mc.theWorld.loadedEntityList) {
         if (!(obj instanceof EntityLivingBase)) {
            continue;
         }

         EntityLivingBase entity = (EntityLivingBase)obj;
         if (!this.isValidEnemy(entity)) {
            continue;
         }

         double distance = (double)entity.getDistanceToEntityBox(pearl);
         if (distance <= bestDistance) {
            bestDistance = distance;
            best = entity;
         }
      }

      return best;
   }

   private boolean isValidOwner(EntityLivingBase owner) {
      return this.isValidEnemy(owner) && mc.theWorld.getEntityByID(owner.getEntityId()) == owner;
   }

   private boolean isValidEnemy(EntityLivingBase entity) {
      if (entity == null || entity == mc.thePlayer || entity.isDead || entity.getCurrentHealth() <= 0.0F) {
         return false;
      }

      if (this.onlyTarget.getValue()) {
         return entity == CombatTargetUtil.getActiveTarget();
      }

      return this.targetFilter.matches(entity);
   }

   private Rotation calculateInterceptRotation(Vec3 point, EntityLivingBase collidable) {
      float yaw = 0.0F;
      float pitch = 0.0F;
      double[] predicted = PlayerUtil.predictPlayerPosition(0, mc.thePlayer);
      double dx = point.xCoord - predicted[0];
      double dy = point.yCoord - (predicted[1] + (double)mc.thePlayer.getEyeHeight());
      double dz = point.zCoord - predicted[2];
      float baseYaw = (float)Math.toDegrees(Math.atan2(dz, dx)) - 90.0F;
      float basePitch = (float)(-(MathHelper.atan2(dy, (double)MathHelper.sqrt_double(dx * dx + dz * dz)) * 180.0 / Math.PI));
      float fixedYaw = RotationUtil.updateAngle(ClientManagers.rotationController.getPreviousRotation().yaw, baseYaw, 180.0F);
      double radius = this.landingRadius.getValue();
      AxisAlignedBB targetBox = new AxisAlignedBB(
         point.xCoord - radius, point.yCoord - radius, point.zCoord - radius, point.xCoord + radius, point.yCoord + radius, point.zCoord + radius
      );

      for (float offset = 0.0F; offset < 60.0F; offset += 0.2F) {
         for (int direction = -1; direction < 2; direction += 2) {
            float testPitch = RotationUtil.updateAngle(
               ClientManagers.rotationController.getPreviousRotation().pitch, basePitch + offset * (float)direction, 180.0F
            );
            ProjectileSimulator simulator = new ProjectileSimulator();
            simulator.initFromPosAndAngles(
               mc.thePlayer, new ItemStack(Items.ender_pearl), fixedYaw, testPitch, predicted[0], predicted[1], predicted[2]
            );
            int hitTick = simulator.simulateThrowableHitTick(
               (short)Math.min(200, Math.max(20, (int)this.predictTicks.getValue())), collidable, targetBox
            );
            if (hitTick != Integer.MAX_VALUE) {
               return new Rotation(fixedYaw, testPitch);
            }
         }
      }

      return new Rotation(yaw, pitch);
   }
}

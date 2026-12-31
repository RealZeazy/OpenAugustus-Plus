package net.augustus.modules.combat;

import net.minecraft.util.MovingObjectPosition;
import net.augustus.ClientManagers;
import net.augustus.events.EventClick;
import net.augustus.events.EventPacket;
import net.augustus.events.listeners.ClickListener;
import net.augustus.events.listeners.PacketListener;
import net.augustus.events.listeners.TickListener;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.init.Items;
import net.minecraft.network.play.client.C08PacketPlayerBlockPlacement;
import net.minecraft.network.play.server.S0EPacketSpawnObject;
import net.minecraft.util.Vec3;
import net.minecraft.world.World;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.utils.math.DefaultRandomGenerator;
import net.augustus.utils.rotation.Rotation;
import net.augustus.utils.world.BlockUtil;
import java.awt.Color;
import java.util.Comparator;
import net.augustus.modules.Categorys;
import net.augustus.modules.EntityRotationModule;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.TimeHelper;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.network.play.client.C02PacketUseEntity;

public class AntiFireBall extends EntityRotationModule implements ClickListener, TickListener, PacketListener {
   private final Set<Integer> ownFireballs = new HashSet<>();
   private World trackedWorld;
   private Vec3 launchOrigin;
   private Vec3 launchFeet;
   private Vec3 launchDirection;
   private long launchTime;
   public final BooleanValue noRotate;
   public final DoubleValue preAimRange;
   public final DoubleValue delay;
   public final DoubleValue range;
   public final BooleanValue slowDown;
   public final DoubleValue ticksExisted;
   public final BooleanValue notWhileDigging;
   private final TimeHelper timeHelper;
   private Object[] sortedFireballs;
   private Entity targetFireball;
   private static final long b = 79445506740855L;

   public AntiFireBall() {
       super("AntiFireBall", "GegenFeuerbälle", new Color(232, 147, 0), Categorys.COMBAT);
      this.noRotate = new BooleanValue(this, "NoRotate", true);
      this.preAimRange = new DoubleValue(this, "PreAimRange", 4.0, 0.0, 15.0, 1).visibleWhen(() -> isRotateEnabled());
      this.delay = new DoubleValue(this, "Delay", 60.0, 0.0, 400.0, 0);
      this.range = new DoubleValue(this, "Range", 4.0, 0.0, 6.0, 2).visibleWhen(() -> isNoRotateEnabled());
      this.slowDown = new BooleanValue(this, "SlowDown", true);
      this.ticksExisted = new DoubleValue(this, "TicksExisted", 10.0, 0.0, 20.0, 0);
      this.notWhileDigging = new BooleanValue(this, "NotWhileDigging", false);
      this.timeHelper = new TimeHelper();
   }

   @Override
   public void onEnable() {
      super.onEnable();
   }

   @Override
   public void onDisable() {
      super.onDisable();
      resetLaunches(null);
      this.targetFireball = null;
      this.sortedFireballs = null;
   }

   @Override
   public void updateEventSubscriptions() {
      super.updateEventSubscriptions();
      this.toggleEventSubscription((byte)7);
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)EventPacket.ID);
   }

   @Override
   public void onPacket2(EventPacket event) {
      if (!(event.getPacket() instanceof C08PacketPlayerBlockPlacement) || mc.thePlayer == null || event.isCancelled()) return;
      C08PacketPlayerBlockPlacement use = (C08PacketPlayerBlockPlacement)event.getPacket();
      if (use.getStack() == null || use.getStack().getItem() != Items.fire_charge) return;

      if (trackedWorld != mc.theWorld) resetLaunches(mc.theWorld);
      launchOrigin = mc.thePlayer.getPositionEyes(1.0F);
      launchFeet = new Vec3(mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ);
      launchDirection = mc.thePlayer.getLookVec();
      launchTime = System.nanoTime();
   }

   @Override
   public void onPacket(EventPacket event) {
      if (!(event.getPacket() instanceof S0EPacketSpawnObject) || mc.thePlayer == null || event.isCancelled()) return;
      S0EPacketSpawnObject spawn = (S0EPacketSpawnObject)event.getPacket();
      if (spawn.getType() != 63 && spawn.getType() != 64) return;
      if (trackedWorld != mc.theWorld) resetLaunches(mc.theWorld);

      // The spawn packet carries the shooter entity ID before NetHandlerPlayClient handles and clears it.
      int shooter = spawn.getData();
      int id = spawn.getEntityID();
      ownFireballs.remove(id);
      if (shooter != 0 && shooter != id) {
         if (shooter != mc.thePlayer.getEntityId()) return;
      } else if (!matchesLaunch(spawn)) {
         return;
      }
      ownFireballs.add(id);
      launchOrigin = null;
   }

   private boolean matchesLaunch(S0EPacketSpawnObject spawn) {
      if (launchOrigin == null || System.nanoTime() - launchTime > 1_500_000_000L) return false;
      Vec3 spawnPos = new Vec3(spawn.getX() / 32.0, spawn.getY() / 32.0, spawn.getZ() / 32.0);
      Vec3 offset = spawnPos.subtract(launchOrigin);
      double offsetSq = offset.dotProduct(offset);
      Vec3 feetOffset = launchFeet != null ? spawnPos.subtract(launchFeet) : offset;
      double feetOffsetSq = feetOffset.dotProduct(feetOffset);
      if (offsetSq > 16.0 && feetOffsetSq > 16.0) return false;

      // Some servers omit acceleration and spawn the fireball at the eyes or feet.
      Vec3 direction = new Vec3(spawn.getSpeedX(), spawn.getSpeedY(), spawn.getSpeedZ());
      if (direction.dotProduct(direction) == 0.0) {
         if (offsetSq < 2.25 || feetOffsetSq < 2.25) return true;
         return offset.normalize().dotProduct(launchDirection) > 0.75;
      }
      return direction.normalize().dotProduct(launchDirection) > 0.75;
   }

   private void resetLaunches(World world) {
      trackedWorld = world;
      ownFireballs.clear();
      launchOrigin = null;
      launchFeet = null;
      launchDirection = null;
   }

   @Override
   public void onTick() {
      if (trackedWorld != mc.theWorld) resetLaunches(mc.theWorld);
      ownFireballs.removeIf(id -> !(mc.theWorld.getEntityByID(id) instanceof EntityFireball));
      long l = b ^ 34658976266996L;
      long l2 = l ^ 31567849911694L;
      l2 = l ^ 54903849138326L;
      this.sortedFireballs = null;
      this.targetFireball = null;
      this.sortedFireballs = mc.theWorld
         .loadedEntityList
         .stream()
         .filter(obj -> this.isValidFireball((Entity)obj))
         .sorted(Comparator.comparingDouble(obj2 -> (double)mc.thePlayer.getDistanceToEntity((Entity)obj2)))
         .toArray();
      if (this.sortedFireballs.length > 0) {
         this.targetFireball = (Entity)this.sortedFireballs[0];
      }

      if (!this.noRotate.getValue()) {
         if (this.canTargetFireball() && !BlockUtil.isScaffoldActiveAndValid() && ClientManagers.moduleManager.killAura.target == null) {
            Rotation rotation = this.calculateRotationToEntity(this.targetFireball);
            ClientManagers.rotationController.requestRotation(rotation, (byte)-1, this);
         }
      } else if (this.targetFireball != null && (!mc.playerController.isHittingBlock || !this.notWhileDigging.getValue()) && mc.isNotInGui()) {
         double d = mc.thePlayer.canEntityBeSeen(this.targetFireball) ? this.range.getValue() : Math.min(3.0, this.range.getValue());
         if ((double)mc.thePlayer.getDistanceToEntity(this.targetFireball) < d) {
            TimeHelper timeHelper2 = this.timeHelper;
            if (this.delay.getValue() != 0.0) {
               l2 = (long)(this.delay.getValue() + (double)DefaultRandomGenerator.instance.nextSecureInt((byte)0, (byte)60));
            } else {
               l2 = 0L;
            }

            if (timeHelper2.reached2(l2)) {
               mc.thePlayer.swingItem();
               mc.playerController.attackEntity(mc.thePlayer, this.targetFireball);
               this.timeHelper.reset();
            }
         }
      }
   }

   @Override
   public void onClick(EventClick event) {
      long l = b ^ 122345520594139L;
      long l2 = l ^ 119252263007137L;
      l2 = l ^ 45348103242546L;
      int n = (int)(l2 << 48 >>> 48);
      this.rotating = this.canTargetFireball() && !this.noRotate.getValue() && ClientManagers.rotationController.isOwnedBy(this);
      if (this.canTargetFireball() && !this.noRotate.getValue() && mc.objectMouseOver != null && mc.objectMouseOver.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY
            && mc.objectMouseOver.entityHit == this.targetFireball) {
         TimeHelper timeHelper2 = this.timeHelper;
         if (this.delay.getValue() != 0.0) {
            l2 = (long)(this.delay.getValue() + (double)DefaultRandomGenerator.instance.nextSecureInt((byte)0, (byte)60));
         } else {
            l2 = 0L;
         }

         if (timeHelper2.reached2(l2)) {
            if (this.slowDown.getValue()) {
               event.addLeftClicks((byte)1);
            } else {
               event.addLeftClicks((byte)1);
               char ch = (char)n;
               Entity target = this.targetFireball;
               Runnable runnable = () -> {
                  if (mc.objectMouseOver == null || mc.objectMouseOver.entityHit != target) return;
                  mc.thePlayer.swingItem();
                  mc.thePlayer.sendQueue.addToSendQueue(new C02PacketUseEntity(target, C02PacketUseEntity.Action.ATTACK));
               };
               event.setLeftClickAction(runnable);
            }

            this.timeHelper.reset();
         }
      }
   }

   private boolean canTargetFireball() {
      return this.targetFireball != null
         && ClientManagers.moduleManager.killAura.target == null
         && !BlockUtil.isScaffoldActiveAndValid()
         && mc.isNotInGui()
         && (!mc.playerController.isHittingBlock || !this.notWhileDigging.getValue());
   }

   private boolean isValidFireball(Entity entity) {
      return entity instanceof EntityFireball
         && !ownFireballs.contains(entity.getEntityId())
         && (((EntityFireball)entity).shootingEntity == null || !((EntityFireball)entity).shootingEntity.isEntityEqual(mc.thePlayer))
         && this.isMovingTowardPlayer((EntityFireball)entity)
         && (double)entity.ticksExisted > this.ticksExisted.getValue()
         && (double)mc.thePlayer.getDistanceToEntity(entity) < this.preAimRange.getValue()
         && (double)mc.thePlayer.getDistanceToEntity(entity) <= mc.thePlayer.getDistance(entity.prevPosX, entity.prevPosY, entity.prevPosZ);
   }

   private boolean isMovingTowardPlayer(EntityFireball fireball) {
      double d0 = mc.thePlayer.posX - fireball.posX;
      double d1 = mc.thePlayer.posY + (double)mc.thePlayer.getEyeHeight() - fireball.posY;
      double d2 = mc.thePlayer.posZ - fireball.posZ;
      return fireball.motionX * d0 + fireball.motionY * d1 + fireball.motionZ * d2 >= 0.0D;
   }

   private static boolean isNoRotateEnabled() {
      return ClientManagers.moduleManager.antiFireBall.noRotate.getValue();
   }

   private static boolean isRotateEnabled() {
      return !ClientManagers.moduleManager.antiFireBall.noRotate.getValue();
   }

}

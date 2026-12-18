package net.augustus.modules.latency.helper;

import java.util.function.BooleanSupplier;
import java.util.function.IntSupplier;
import java.util.function.Supplier;
import net.augustus.events.EventEntityHurt;
import net.augustus.modules.Module;
import net.augustus.utils.combat.EntityTargetFilter;
import net.augustus.utils.combat.TargetFilterPresets;
import net.augustus.utils.interfaces.MC;
import net.minecraft.entity.EntityLivingBase;

/**
 * Detects when the player gets hit from outside vanilla reach and asks the host module to
 * counter it with that module's own timer configuration. It has no settings of its own.
 */
public class BacktrackCounter implements MC {
   private static final double VANILLA_REACH = 3.0;
   private static final double MAX_COUNTER_RANGE = 6.0;
   private static final long COOLDOWN_MS = 250L;

   private final Module module;
   private final BooleanSupplier conditions;
   private final Supplier<EntityLivingBase> targetSupplier;
   private final IntSupplier counterTicksSupplier;
   private final EntityTargetFilter targetFilter = TargetFilterPresets.createCombatFilter();
   private EntityLivingBase target;
   private long forcedUntilMs;
   private long cooldownUntilMs;

   public BacktrackCounter(Module module, BooleanSupplier conditions, Supplier<EntityLivingBase> targetSupplier, IntSupplier counterTicksSupplier) {
      this.module = module;
      this.conditions = conditions;
      this.targetSupplier = targetSupplier;
      this.counterTicksSupplier = counterTicksSupplier;
   }

   public void handleEntityHurt(EventEntityHurt event) {
      if (!this.module.isToggled() || mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      if (event.getEntity() != mc.thePlayer) {
         return;
      }

      if (this.conditions != null && !this.conditions.getAsBoolean()) {
         return;
      }

      long now = System.currentTimeMillis();
      if (now < this.cooldownUntilMs) {
         return;
      }

      EntityLivingBase enemy = this.targetSupplier != null ? this.targetSupplier.get() : null;
      if (enemy == null || enemy == mc.thePlayer || enemy.isDead || enemy.getCurrentHealth() <= 0.0F) {
         return;
      }

      if (!this.isValidTarget(enemy)) {
         return;
      }

      EntityLivingBase lastAttacker = mc.thePlayer.getLastAttacker();
      if (lastAttacker != null && lastAttacker != enemy) {
         return;
      }

      double distance = (double)mc.thePlayer.getDistanceToEntityBox(enemy);
      if (distance <= VANILLA_REACH || distance > MAX_COUNTER_RANGE) {
         return;
      }

      this.target = enemy;
      int ticks = this.getCounterTicks();
      this.forcedUntilMs = now + (long)ticks * 50L + 300L;
      this.cooldownUntilMs = now + COOLDOWN_MS;
   }

   private boolean isValidTarget(EntityLivingBase entity) {
      return entity != null
         && entity != mc.thePlayer
         && !entity.isDead
         && entity.getCurrentHealth() > 0.0F
         && this.targetFilter.matches(entity);
   }

   public boolean isForcing() {
      if (!this.module.isToggled() || mc.thePlayer == null || mc.theWorld == null) {
         return false;
      }

      long now = System.currentTimeMillis();
      if (this.target == null || now > this.forcedUntilMs) {
         this.target = null;
         return false;
      }

      if (!this.isValidTarget(this.target)) {
         this.target = null;
         this.forcedUntilMs = 0L;
         return false;
      }

      return true;
   }

   public EntityLivingBase getTarget() {
      return this.isForcing() ? this.target : null;
   }

   public int getCounterTicks() {
      if (this.counterTicksSupplier == null) {
         return 1;
      }

      return Math.max(1, this.counterTicksSupplier.getAsInt());
   }

   public void consume() {
      this.forcedUntilMs = 0L;
      this.target = null;
   }

   public void reset() {
      this.target = null;
      this.forcedUntilMs = 0L;
      this.cooldownUntilMs = 0L;
   }
}

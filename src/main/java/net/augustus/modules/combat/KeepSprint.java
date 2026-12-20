package net.augustus.modules.combat;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.events.listeners.AttackSlowdownListener;
import net.augustus.events.EventAttackSlowdown;
import net.augustus.utils.combat.CombatOptimizationUtil;
import net.augustus.utils.combat.CombatTargetUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.network.play.client.C0BPacketEntityAction;
import net.minecraft.util.MovingObjectPosition;

public class KeepSprint extends Module implements AttackSlowdownListener {
   private final DoubleValue moveSlowdownOnGround;
   private final BooleanValue sprintOnGround;
   private final DoubleValue moveSlowdownInAir;
   private final BooleanValue sprintOnGroundInAir;
   private final BooleanValue smart;
   private final BooleanValue legit;
   private final DoubleValue legitSlowdownOnGround;
   private final DoubleValue legitSlowdownInAir;

   public KeepSprint() {
       super("KeepSprint", "BeibehaltenSprinten", new Color(66, 132, 245), Categorys.COMBAT);
      this.legit = new BooleanValue(this, "Legit", false);
      this.moveSlowdownOnGround = (DoubleValue)new DoubleValue(this, "MoveSlowdownOnGround", 1.0, 0.0, 1.0, 2)
         .visibleWhen(() -> !this.legit.getValue());
      this.sprintOnGround = new BooleanValue(this, "SprintOnGround", true);
      this.moveSlowdownInAir = (DoubleValue)new DoubleValue(this, "MoveSlowdownInAir", 1.0, 0.0, 1.0, 2)
         .visibleWhen(() -> !this.legit.getValue());
      this.sprintOnGroundInAir = new BooleanValue(this, "SprintOnGroundInAir", true);
      this.smart = new BooleanValue(this, "Smart", true);
      this.legitSlowdownOnGround = (DoubleValue)new DoubleValue(this, "LegitSlowdownOnGround", 0.85, 0.6, 1.0, 2)
         .visibleWhen(() -> this.legit.getValue());
      this.legitSlowdownInAir = (DoubleValue)new DoubleValue(this, "LegitSlowdownInAir", 0.85, 0.6, 1.0, 2)
         .visibleWhen(() -> this.legit.getValue());
   }

   public void onEnable() {
   }

   public void onDisable() {
   }

   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)2, (byte)10);
   }

   private boolean shouldKeepSprint(EventAttackSlowdown event) {
      if (this.smart.getValue()) {
         if (event.isSimulated()) {
            return false;
         }

         MovingObjectPosition objectMouseOver = mc.objectMouseOver;
         if (objectMouseOver != null && objectMouseOver.entityHit != null) {
            EntityLivingBase activeTargetOrDefault = CombatTargetUtil.getActiveTargetOrDefault(objectMouseOver.entityHit instanceof EntityLivingBase ? (EntityLivingBase)objectMouseOver.entityHit : null);
            if (activeTargetOrDefault != null) {
               if (!CombatOptimizationUtil.shouldReduceSprintKnockback(activeTargetOrDefault, mc.thePlayer.rotationYaw)) {
                  return false;
               }
            }
         }
      }

      return true;
   }

   private void resyncSprint() {
      EntityPlayerSP player = mc.thePlayer;
      if (player == null || !player.isSprinting()) {
         return;
      }

      player.sendQueue.addToSendQueue(new C0BPacketEntityAction(player, C0BPacketEntityAction.Action.STOP_SPRINTING));
      player.sendQueue.addToSendQueue(new C0BPacketEntityAction(player, C0BPacketEntityAction.Action.START_SPRINTING));
      player.setServerSprintState(true);
   }

   public void onAttackSlowdown(EventAttackSlowdown event) {
      if (!this.shouldKeepSprint(event)) {
         return;
      }

      boolean keepSprint;
      if (mc.thePlayer.onGround) {
         event.setSlowDownFactor(this.legit.getValue() ? this.legitSlowdownOnGround.getValue() : this.moveSlowdownOnGround.getValue());
         keepSprint = this.sprintOnGround.getValue();
      } else {
         event.setSlowDownFactor(this.legit.getValue() ? this.legitSlowdownInAir.getValue() : this.moveSlowdownInAir.getValue());
         keepSprint = this.sprintOnGroundInAir.getValue();
      }

      event.setSprint(keepSprint);
      if (this.legit.getValue() && keepSprint && !event.isSimulated()) {
         this.resyncSprint();
      }
   }

}

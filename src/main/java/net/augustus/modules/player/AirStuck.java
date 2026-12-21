package net.augustus.modules.player;

import java.awt.Color;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.augustus.events.EventGameLoop;
import net.augustus.events.EventKey;
import net.augustus.events.EventMoveEntity;
import net.augustus.events.EventMoveInput;
import net.augustus.events.EventPacket;
import net.augustus.events.EventUpdate;
import net.augustus.events.listeners.GameLoopListener;
import net.augustus.events.listeners.KeyListener;
import net.augustus.events.listeners.MoveEntityListener;
import net.augustus.events.listeners.MoveInputListener;
import net.augustus.events.listeners.PacketListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.events.listeners.UpdateListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.RandomizedRangeSettings;
import net.augustus.settings.StringValue;
import net.augustus.utils.TickCounter;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.Packet;
import net.minecraft.network.play.client.C03PacketPlayer;
import net.minecraft.network.play.server.S08PacketPlayerPosLook;

public class AirStuck extends Module implements MoveEntityListener, MoveInputListener, UpdateListener, PacketListener, GameLoopListener, TickListener, KeyListener {
   private static final long POLAR_TIMEOUT_MS = 28000L;
   private static final String SERVER_PACKET_PREFIX = "net.minecraft.network.play.server.";
   public final StringValue mode;
   private final BooleanValue polarFallCheck;
   private final BooleanValue motionstopLegacy;
   private final BooleanValue sneak;
   private final BooleanValue delayIncomingPackets;
   private final BooleanValue onlyInAir;
   private final BooleanValue intervals;
   private final RandomizedRangeSettings interval;
   private final RandomizedRangeSettings intervalBreakDuration;
   private final BooleanValue blockKeyAndMouseInputs;
   private final TickCounter tickCounter;
   private final Queue<Packet> polarPackets;
   private long polarEnableTimeMs;
   private double savedMotionX;
   private double savedMotionY;
   private double savedMotionZ;
   private volatile boolean polarFlushing;
   private boolean disablePending;
   private boolean shouldMarkDead;

   public AirStuck() {
      super("AirStuck", "LuftStecken", new Color(78, 186, 112), Categorys.PLAYER);
      this.mode = new StringValue(this, "Mode", "NewNoRotate", new String[]{"NewNoRotate", "NoRotate", "CanRotate", "Intave", "Dead", "Polar", "Grim"});
      this.polarFallCheck = (BooleanValue)new BooleanValue(this, "PolarFallCheck", true).withVisibility(() -> this.isPolarOrGrim());
      this.motionstopLegacy = (BooleanValue)new BooleanValue(this, "MotionStop (Legacy)", false).withVisibility(() -> !this.isPolarOrGrim());
      BooleanValue booleanValue = new BooleanValue(this, "Sneak", true);
      BooleanValue motionstopLegacy2 = this.motionstopLegacy;
      motionstopLegacy2.getClass();
      this.sneak = (BooleanValue)booleanValue.withVisibility(() -> motionstopLegacy2.getValue() && !this.isPolarOrGrim());
      this.delayIncomingPackets = (BooleanValue)new BooleanValue(this, "DelayIncomingPackets", true).withVisibility(() -> !this.isPolarOrGrim());
      booleanValue = new BooleanValue(this, "OnlyInAir", true);
      this.onlyInAir = (BooleanValue)booleanValue.withVisibility(() -> this.isOnlyInAirVisible());
      booleanValue = new BooleanValue(this, "Intervals", true);
      this.intervals = (BooleanValue)booleanValue.withVisibility(() -> this.isIntervalsVisible());
      this.interval = (RandomizedRangeSettings)(new RandomizedRangeSettings(this, "Interval", 15.0, 20.0, 1.0, 100.0, 0)).withoutNotInARow().withVisibility(() -> this.isIntervalVisible());
      this.intervalBreakDuration = (RandomizedRangeSettings)(new RandomizedRangeSettings(this, "IntervalBreakDuration", 1.0, 1.0, 1.0, 10.0, 0)).withoutNotInARow().withVisibility(() -> this.isIntervalBreakDurationVisible());
      this.blockKeyAndMouseInputs = (BooleanValue)new BooleanValue(this, "BlockKeyAndMouseInputs", true).withVisibility(() -> !this.isPolarOrGrim());
      this.tickCounter = new TickCounter();
      this.polarPackets = new ConcurrentLinkedQueue<>();
      this.polarEnableTimeMs = 0L;
      this.polarFlushing = false;
      this.disablePending = false;
      this.shouldMarkDead = false;
   }

   @Override
   public void onEnable() {
      this.shouldMarkDead = true;
      if (!this.isPolarOrGrim()) {
         return;
      }

      this.polarPackets.clear();
      this.polarFlushing = false;
      this.disablePending = false;
      this.polarEnableTimeMs = System.currentTimeMillis();
      if (mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      if (mc.thePlayer.onGround && this.polarFallCheck.getValue()) {
         this.sendChatMessage2("§cYou need to be in the air.");
         this.disablePending = true;
         return;
      }

      this.saveMotion();
   }

   @Override
   public void onDisable() {
      if (this.mode.getSelectedValue().equals("Dead") && !this.shouldMarkDead && mc.thePlayer != null) {
         mc.thePlayer.isDead = false;
      }

      if (!this.isPolarOrGrim() || mc.thePlayer == null) {
         return;
      }

      if (mc.thePlayer.onGround && this.polarFallCheck.getValue()) {
         this.polarPackets.clear();
         return;
      }

      this.flushPolarPackets();
      mc.thePlayer.motionX = this.savedMotionX;
      mc.thePlayer.motionY = this.savedMotionY;
      mc.thePlayer.motionZ = this.savedMotionZ;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)20);
      this.toggleEventSubscription((byte)21);
      this.toggleEventSubscription((byte)43);
      this.toggleEventSubscription((byte)26);
      this.toggleEventSubscription((byte)16);
      this.toggleEventSubscription((byte)40);
      this.toggleEventSubscription((byte)14);
   }

   @Override
   public void onKey3(EventKey event) {
      if (!this.isPolarOrGrim() && this.blockKeyAndMouseInputs.getValue() && event.isPressed()) {
         event.cancel();
      }
   }

   @Override
   public void onKey(EventKey event) {
      if (!this.isPolarOrGrim() && this.blockKeyAndMouseInputs.getValue() && event.isPressed()) {
         event.cancel();
      }
   }

   @Override
   public void onTick() {
      this.tickCounter.increment();
   }

   @Override
   public void onMoveEntity(EventMoveEntity event) {
      if (this.isPolarOrGrim() || this.motionstopLegacy.getValue() && this.shouldFreeze()) {
         event.setX(0.0);
         event.setY(0.0);
         event.setZ(0.0);
      }
   }

   @Override
   public void onUpdate(EventUpdate event) {
      this.setSuffix(this.mode.getSelectedValue());
      if (this.isPolarOrGrim()) {
         if (!this.handlePolarUpdate()) {
            return;
         }

         this.zeroMotion();
         return;
      }

      if (this.shouldFreeze()) {
         if (this.mode.getSelectedValue().equals("Dead") && this.shouldMarkDead) {
            mc.thePlayer.isDead = true;
            this.shouldMarkDead = false;
         }

         if (this.motionstopLegacy.getValue()) {
            this.zeroMotion();
         } else {
            event.cancel();
         }
      }
   }

   @Override
   public void onGameLoop(EventGameLoop event) {
      if (this.shouldFreeze() && this.delayIncomingPackets.getValue()) {
         event.setSkipRender(true);
         event.setAllowSkipRender(true);
      }
   }

   @Override
   public void onUpdate2(EventUpdate event) {
      if (this.isPolarOrGrim()) {
         if (mc.thePlayer != null) {
            this.zeroMotion();
         }
         return;
      }

      if (this.shouldFreeze() && this.mode.getSelectedValue().equals("NewNoRotate")) {
         event.cancel();
      }
   }

   @Override
   public void onMoveInput3(EventMoveInput event) {
      if (this.isPolarOrGrim()) {
         event.setMoveForward(0.0F);
         event.setMoveStrafe(0.0F);
         event.setJump(false);
         event.setSneak(false);
         return;
      }

      if (this.sneak.getValue() && this.shouldFreeze() && this.motionstopLegacy.getValue()) {
         event.setSneak(true);
      }
   }

   @Override
   public void onPacket2(EventPacket event) {
      if (this.isPolarOrGrim()) {
         this.handlePolarOutgoingPacket(event);
         return;
      }

      Packet packet = event.getPacket();
      if (packet instanceof C03PacketPlayer && this.shouldFreeze()) {
         switch (this.mode.getSelectedValue()) {
            case "NoRotate":
               event.cancel();
               break;
            case "CanRotate":
               if (!(packet instanceof C03PacketPlayer.C05PacketPlayerLook)) {
                  event.cancel();
               }
         }
      }
   }

   @Override
   public void onPacket5(EventPacket event) {
      if (this.isPolarOrGrim()) {
         this.handlePolarOutgoingPacket(event);
      }
   }

   @Override
   public void onPacket(EventPacket event) {
      Packet packet = event.getPacket();
      if (mc.thePlayer == null) {
         this.setToggled(false);
         return;
      }

      if (this.mode.getSelectedValue().equals("Intave") && packet instanceof S08PacketPlayerPosLook) {
         event.cancel();
      }
   }

   private boolean handlePolarUpdate() {
      if (this.disablePending) {
         this.disablePending = false;
         this.setToggled(false);
         return false;
      }

      if (mc.thePlayer == null) {
         return false;
      }

      if (this.polarEnableTimeMs == 0L) {
         this.polarEnableTimeMs = System.currentTimeMillis();
         this.saveMotion();
      }

      if (this.isPolar() && System.currentTimeMillis() - this.polarEnableTimeMs >= POLAR_TIMEOUT_MS) {
         this.sendChatMessage2("§cAuto-disabled (kick protection)");
         this.setToggled(false);
         return false;
      }

      return true;
   }

   private void handlePolarOutgoingPacket(EventPacket event) {
      if (this.polarFlushing) {
         return;
      }

      Packet packet = event.getPacket();
      if (!isClientOutgoingPacket(packet)) {
         return;
      }

      if (packet instanceof C03PacketPlayer) {
         event.cancel();
         return;
      }

      if (this.isPolar()) {
         this.polarPackets.add(packet);
         event.cancel();
      }
   }

   private void flushPolarPackets() {
      if (this.polarPackets.isEmpty()) {
         return;
      }

      NetHandlerPlayClient netHandler = mc.getNetHandler();
      if (netHandler == null || netHandler.getNetworkManager() == null || !netHandler.getNetworkManager().isChannelOpen()) {
         this.polarPackets.clear();
         return;
      }

      this.polarFlushing = true;
      try {
         while (!this.polarPackets.isEmpty()) {
            Packet packet = this.polarPackets.poll();
            if (isClientOutgoingPacket(packet)) {
               netHandler.addToSendQueueUnchecked(packet);
            }
         }
      } finally {
         this.polarFlushing = false;
      }
   }

   private static boolean isClientOutgoingPacket(Packet packet) {
      return packet != null && !packet.getClass().getName().startsWith(SERVER_PACKET_PREFIX);
   }

   private void saveMotion() {
      this.savedMotionX = mc.thePlayer.motionX;
      this.savedMotionY = mc.thePlayer.motionY;
      this.savedMotionZ = mc.thePlayer.motionZ;
   }

   private void zeroMotion() {
      mc.thePlayer.motionX = 0.0;
      mc.thePlayer.motionY = 0.0;
      mc.thePlayer.motionZ = 0.0;
   }

   private boolean shouldFreeze() {
      if (this.isPolarOrGrim()) {
         return false;
      }

      boolean flag = mc.thePlayer != null && (!mc.thePlayer.onGround || !this.onlyInAir.getValue());
      if (flag && this.intervals.getValue()) {
         TickCounter tickCounter2 = this.tickCounter;
         if (tickCounter2.hasReached2(this.interval.getLastIntValue())) {
            tickCounter2 = this.tickCounter;
            if (!tickCounter2.hasReached2(this.interval.getLastIntValue() + this.intervalBreakDuration.getLastIntValue())) {
               flag = false;
            } else {
               this.interval.nextValue();
               this.intervalBreakDuration.nextValue();
               this.tickCounter.reset();
            }
         }
      }

      return flag;
   }

   private boolean isIntervalBreakDurationVisible() {
      return this.intervals.getValue() && this.intervals.isVisible();
   }

   private boolean isIntervalVisible() {
      return this.intervals.getValue() && this.intervals.isVisible();
   }

   private boolean isIntervalsVisible() {
      return !this.isPolarOrGrim() && !this.mode.getSelectedValue().equals("Intave");
   }

   private boolean isOnlyInAirVisible() {
      return !this.isPolarOrGrim() && !this.mode.getSelectedValue().equals("Intave");
   }

   private boolean isPolar() {
      return "Polar".equals(this.mode.getSelectedValue());
   }

   private boolean isGrim() {
      return "Grim".equals(this.mode.getSelectedValue());
   }

   private boolean isPolarOrGrim() {
      return this.isPolar() || this.isGrim();
   }
}

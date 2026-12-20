package net.augustus.modules.modes.autoeagle;

import net.augustus.events.EventMoveInput;
import net.augustus.events.listeners.MoveInputListener;
import net.augustus.settings.RandomizedRangeSettings;
import net.augustus.utils.MoveUtil;
import java.util.function.BiFunction;
import net.augustus.modules.legit.AutoEagle;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.util.AxisAlignedBB;
import net.minecraft.util.MathHelper;

public class EagleAutoEagleMode extends AutoEagleMode implements MoveInputListener {
   private static final int EAGLE_INTERVAL_BLOCKS = 2;
   private final RandomizedRangeSettings minSneakTicks;
   private final RandomizedRangeSettings startDistToBlockEagle;
   private final BooleanValue diagonalFix;
   private final BooleanValue acceleration;
   private final DoubleValue minBlocksBeforeStart;
   private final DoubleValue minBlocksBeforeStartDiagonal;
   private int ticksSinceEdge;
   private boolean wasSneaking;
   private int blocksSinceSneak;
   private int blocksWalked;
   private int lastBlockX;
   private int lastBlockZ;
   private boolean hasLastBlock;
   private int sneakTicksRemaining;
   private boolean accelerationStarted;

   public EagleAutoEagleMode(AutoEagle autoEagle, SettingGroup doubleValue) {
       super(autoEagle, doubleValue, "Eagle");
      RandomizedRangeSettings randomizedRangeSettings = (new RandomizedRangeSettings(this.parentModule, "MinSneakTicks", 1.0, 2.0, 1.0, 5.0, 0, this.modeSetting)).withoutNotInARow();
      double d = 25.0;
      double d2 = 15.0;
      double d3 = 2.0;
      double d4 = 1.0;
      double d5 = 3.0;
      randomizedRangeSettings = randomizedRangeSettings.withOutliers(3.0, d5, d4, d3, d2, d);
      this.minSneakTicks = (RandomizedRangeSettings)randomizedRangeSettings.withVisibility(() -> this.isSelected());
      randomizedRangeSettings = (new RandomizedRangeSettings(this.parentModule, "StartDistToBlockEagle", 0.05, 0.2, -0.2, 0.5, 2, this.modeSetting)).withoutNotInARow();
      randomizedRangeSettings = (RandomizedRangeSettings)randomizedRangeSettings.withDisplayNamePrefix("StartDistToBlock");
      this.startDistToBlockEagle = (RandomizedRangeSettings)randomizedRangeSettings.withVisibility(() -> this.isSelected());
      this.diagonalFix = new BooleanValue(this.parentModule, "DiagonalFix", true, this.modeSetting);
      this.diagonalFix.withVisibility(() -> this.isSelected());
      this.acceleration = new BooleanValue(this.parentModule, "Acceleration", false, this.modeSetting);
      this.acceleration.withVisibility(() -> this.isSelected());
      this.minBlocksBeforeStart = (DoubleValue)new DoubleValue(this.parentModule, "MinBlocksBeforeStart", 2.0, 1.0, 10.0, 0, this.modeSetting)
         .withStep(1.0)
         .visibleWhen(() -> this.isSelected() && this.acceleration.getValue());
      this.minBlocksBeforeStartDiagonal = (DoubleValue)new DoubleValue(this.parentModule, "MinBlocksBeforeStartDiagonal", 2.0, 1.0, 10.0, 0, this.modeSetting)
         .withStep(1.0)
         .visibleWhen(() -> this.isSelected() && this.acceleration.getValue());
      this.ticksSinceEdge = 0;
      this.wasSneaking = false;
      this.blocksSinceSneak = 0;
      this.blocksWalked = 0;
      this.hasLastBlock = false;
      this.sneakTicksRemaining = 0;
      this.accelerationStarted = false;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)21);
   }

   @Override
   public void onEnable() {
      this.startDistToBlockEagle.nextValue();
      this.minSneakTicks.nextValue();
      this.ticksSinceEdge = 0;
      this.wasSneaking = false;
      this.resetAccelerationProgress();
   }

   @Override
   public void onDisable() {
      this.resetAccelerationProgress();
   }

   private void resetAccelerationProgress() {
      this.blocksSinceSneak = 0;
      this.blocksWalked = 0;
      this.hasLastBlock = false;
      this.sneakTicksRemaining = 0;
      this.accelerationStarted = false;
   }

   @Override
   public void onMoveInput3(EventMoveInput event) {
      if (!((AutoEagle)this.parentModule).isPitchAboveMinimum()) {
         ((AutoEagle)this.parentModule).eagling = false;
         this.resetAccelerationProgress();
      } else {
         if (!((AutoEagle)this.parentModule).onlyWhileSneak.getValue()) {
            event.setSneak(true);
         }

         ((AutoEagle)this.parentModule).eagling = ((AutoEagle)this.parentModule).fastPlace.getValue() && event.isSneak() && ((AutoEagle)this.parentModule).isPitchAboveMinimum();
         if (event.isSneak() || !((AutoEagle)this.parentModule).onlyWhileSneak.getValue()) {
            this.handleEdgeSneak(event);
         }

         if (!event.isSneak() && this.wasSneaking) {
            this.startDistToBlockEagle.nextValue();
            this.minSneakTicks.nextValue();
         }

         this.wasSneaking = event.isSneak();
      }
   }

   private void handleEdgeSneak(EventMoveInput event) {
      if (!MoveUtil.isMoving()) {
         this.resetAccelerationProgress();
         return;
      }

      boolean onBlockInterior = this.isOnBlockInterior();
      if (this.acceleration.getValue()) {
         this.updateAccelerationBlockProgress();
         if (this.sneakTicksRemaining > 0) {
            this.sneakTicksRemaining--;
            event.setSneak(true);
            this.ticksSinceEdge = 0;
         } else {
            int requiredBlocks = this.accelerationStarted ? EAGLE_INTERVAL_BLOCKS : 1;
            if (!onBlockInterior && this.blocksSinceSneak >= requiredBlocks) {
               this.blocksSinceSneak = 0;
               int sneakTicks = Math.max(1, (int)Math.round(this.minSneakTicks.nextValue()));
               this.startDistToBlockEagle.nextValue();
               this.sneakTicksRemaining = sneakTicks - 1;
               event.setSneak(true);
               this.ticksSinceEdge = 0;
               if (!this.accelerationStarted && this.blocksWalked >= this.getBlocksBeforeStart()) {
                  this.accelerationStarted = true;
               }
            } else if (mc.gameSettings.keyBindUseItem.isKeyDown()) {
               event.setSneak(false);
               this.ticksSinceEdge = 0;
            }
         }
      } else if (event.isSneak() && !onBlockInterior) {
         event.setSneak(true);
         this.ticksSinceEdge = 0;
      } else if (this.ticksSinceEdge >= this.minSneakTicks.getLastIntValue() && mc.gameSettings.keyBindUseItem.isKeyDown()) {
         event.setSneak(false);
      }

      this.ticksSinceEdge++;
   }

   private boolean isOnBlockInterior() {
      EntityPlayerSP player = mc.thePlayer;
      boolean shrinkX = Math.abs(player.motionX) > 0.02;
      boolean shrinkZ = Math.abs(player.motionZ) > 0.02;
      if (this.diagonalFix.getValue() && this.isDiagonalMovement()) {
         if (Math.abs(player.motionX) >= Math.abs(player.motionZ)) {
            shrinkZ = false;
         } else {
            shrinkX = false;
         }
      }

      double startDist = this.startDistToBlockEagle.getLastValue();
      for (AxisAlignedBB box : (Iterable<AxisAlignedBB>)(mc.theWorld.getCollidingBoundingBoxesCapped(player, player.getEntityBoundingBox().offset(0.0, -1.0, 0.0)))) {
         if (player.getEntityBoundingBox()
            .expand(-0.3, 0.0, -0.3)
            .offset(0.0, -1.0, 0.0)
            .intersectsWith(box.expand(shrinkX ? -startDist : 0.0, 0.0, shrinkZ ? -startDist : 0.0))) {
            return true;
         }
      }

      return false;
   }

   private void updateAccelerationBlockProgress() {
      EntityPlayerSP player = mc.thePlayer;
      int blockX = MathHelper.floor_double(player.posX);
      int blockZ = MathHelper.floor_double(player.posZ);
      if (!this.hasLastBlock) {
         this.lastBlockX = blockX;
         this.lastBlockZ = blockZ;
         this.hasLastBlock = true;
         return;
      }

      if (blockX == this.lastBlockX && blockZ == this.lastBlockZ) {
         return;
      }

      boolean changedX = blockX != this.lastBlockX;
      boolean changedZ = blockZ != this.lastBlockZ;
      boolean countStep = true;
      if (this.diagonalFix.getValue() && this.isDiagonalMovement()) {
         if (Math.abs(player.motionX) >= Math.abs(player.motionZ)) {
            countStep = changedX;
         } else {
            countStep = changedZ;
         }
      }

      if (countStep) {
         this.blocksSinceSneak++;
         this.blocksWalked++;
      }

      this.lastBlockX = blockX;
      this.lastBlockZ = blockZ;
   }

   private boolean isDiagonalMovement() {
      EntityPlayerSP player = mc.thePlayer;
      return Math.abs(player.motionX) > 0.02 && Math.abs(player.motionZ) > 0.02;
   }

   private int getBlocksBeforeStart() {
      double configured = this.isDiagonalMovement() ? this.minBlocksBeforeStartDiagonal.getValue() : this.minBlocksBeforeStart.getValue();
      return Math.max(1, (int)Math.round(configured));
   }

   public static BiFunction factory() {
      return (obj, obj2) -> new EagleAutoEagleMode((AutoEagle)obj, (SettingGroup)obj2);
   }

}

package net.augustus.modules.player;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.combat.KillAura;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.RandomizedRangeSettings;
import net.augustus.settings.SettingGroup;
import net.augustus.ClientManagers;
import net.augustus.events.listeners.SilentSlotListener;
import net.augustus.events.listeners.RenderListener;
import net.augustus.utils.world.BlockUtil;
import net.augustus.utils.rotation.RayTraceUtil;
import net.augustus.events.EventAttackEntity;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.utils.player.InventoryUtil;
import net.augustus.utils.player.SilentSlotManager;
import net.augustus.utils.rotation.Rotation;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.StringValue;
import net.augustus.utils.TimeHelper;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.enchantment.Enchantment;
import net.minecraft.enchantment.EnchantmentHelper;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.init.Blocks;
import net.minecraft.inventory.Slot;
import net.minecraft.item.Item;
import net.minecraft.item.ItemAppleGold;
import net.minecraft.item.ItemAxe;
import net.minecraft.item.ItemBucketMilk;
import net.minecraft.item.ItemEgg;
import net.minecraft.item.ItemEnderPearl;
import net.minecraft.item.ItemExpBottle;
import net.minecraft.item.ItemFireball;
import net.minecraft.item.ItemFood;
import net.minecraft.item.ItemPickaxe;
import net.minecraft.item.ItemPotion;
import net.minecraft.item.ItemSnowball;
import net.minecraft.item.ItemShears;
import net.minecraft.item.ItemSpade;
import net.minecraft.item.ItemStack;
import net.minecraft.item.ItemSword;
import net.minecraft.item.ItemTool;
import net.minecraft.network.play.client.C0DPacketCloseWindow;
import net.minecraft.network.play.client.C16PacketClientStatus;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.world.World;

public class AutoTool extends Module implements SilentSlotListener, AttackEntityListener, RenderListener {
   private static final int INVENTORY_IDLE = 0;
   private static final int INVENTORY_WAIT_OPEN = 1;
   private static final int INVENTORY_WAIT_SWAP = 2;
   private static final int INVENTORY_WAIT_CLOSE = 3;
   private final SettingGroup generalGroup;
   private final SettingGroup delaysGroup;
   private final SettingGroup inventoryGroup;
   private final SettingGroup inventoryLegitGroup;
   private final SettingGroup inventoryTimingGroup;
   private final BooleanValue tools;
   private final BooleanValue silentTools;
   private final BooleanValue sword;
   private final BooleanValue silentSword;
   private final BooleanValue swapOnUse;
   private final BooleanValue dontSwapWithKnockbackItem;
   private final RandomizedRangeSettings delayBeforeSwitch;
   private final RandomizedRangeSettings delayAtItemSwitch;
   private final RandomizedRangeSettings backSwitchDelay;
   private final BooleanValue onlyAtSneak;
   private final BooleanValue fromInventory;
   private final StringValue inventoryMode;
   private final BooleanValue normalLegit;
   private final RandomizedRangeSettings delayBeforeInventoryOpen;
   private final RandomizedRangeSettings delayBeforeInventoryClose;
   private final RandomizedRangeSettings delayBeforeInventoryReturn;
   private final DoubleValue inventoryMaxMouseMoveSpeed;
   private final RandomizedRangeSettings inventoryMouseMoveRandom;
   private final BooleanValue inventorySilent;
   private int selectedSlot;
   private int previousBestSlot;
   private int ticksSinceToolNeeded;
   private int ticksWithBestTool;
   private int ticksSinceSlotChange;
   private final TimeHelper lastAttackTimer;
   private final TimeHelper lastClickTimer;
   private int inventoryOpenTicks;
   private int inventoryCloseTicks;
   private int inventoryReturnTicks;
   private int inventoryMoveTicks;
   private int inventoryMoveDelayTicks;
   private boolean lastBestSlotSword;
   private int inventoryState;
   private boolean inventoryActionReturn;
   private int pendingInventorySlot;
   private int pendingHotbarSlot;
   private int swappedInventorySlot;
   private int swappedHotbarSlot;
   private ItemStack swappedItemStack;
   private EntityPlayer swappedPlayer;
   private World swappedWorld;
   private boolean inventoryReturnDelayArmed;
   private boolean autoToolInventoryOpened;
   private boolean autoToolSpoofedInventory;
   private boolean autoToolVisibleInventory;
   public static boolean forceToolSwitch = false;

   public AutoTool() {
       super("AutoTool", "AutoWerkzeug", new Color(237, 237, 0), Categorys.PLAYER);
      this.generalGroup = new SettingGroup(this, "General");
      this.tools = new BooleanValue(this, "Tools", true, this.generalGroup);
      this.silentTools = (BooleanValue)new BooleanValue(this, "SilentTools", true, this.generalGroup)
         .withVisibility(() -> this.tools.getValue());
      this.silentTools.setDescription("Silent tool slot switching.");
      this.sword = new BooleanValue(this, "Sword", false, this.generalGroup);
      this.silentSword = (BooleanValue)new BooleanValue(this, "SilentSword", true, this.generalGroup)
         .withVisibility(() -> this.sword.getValue());
      this.silentSword.setDescription("Silent sword slot switching.");
      this.swapOnUse = (BooleanValue)new BooleanValue(this, "SwapOnUse", true, this.generalGroup)
         .withVisibility(() -> this.sword.getValue());
      this.dontSwapWithKnockbackItem = (BooleanValue)new BooleanValue(this, "DontSwapWithKnockbackItem", false, this.generalGroup)
         .withVisibility(() -> this.sword.getValue());
      this.onlyAtSneak = new BooleanValue(this, "OnlyAtSneak", false, this.generalGroup);
      this.delaysGroup = new SettingGroup(this, "Delays");
      this.delayBeforeSwitch = new RandomizedRangeSettings(this, "DelayBeforeSwitch", 0.0, 0.0, 0.0, 5.0, 0, this.delaysGroup);
      this.delayAtItemSwitch = new RandomizedRangeSettings(this, "DelayAtItemSwitch", 0.0, 0.0, 0.0, 5.0, 0, this.delaysGroup);
      this.backSwitchDelay = new RandomizedRangeSettings(this, "BackSwitchDelay", 2.0, 3.0, 0.0, 20.0, 0, this.delaysGroup);
      this.inventoryGroup = new SettingGroup(this, "Inventory");
      this.fromInventory = new BooleanValue(this, "FromInventory", false, this.inventoryGroup);
      this.inventorySilent = (BooleanValue)new BooleanValue(this, "Silent", true, this.inventoryGroup)
         .withVisibility(() -> this.fromInventory.getValue());
      this.inventorySilent.setDescription("Open and close the inventory silently.");
      this.inventoryMode = (StringValue)new StringValue(this, "Mode", "Legit", new String[]{"Legit", "Normal", "Unlegit"}, this.inventoryGroup)
         .withVisibility(() -> this.fromInventory.getValue());
      this.normalLegit = (BooleanValue)new BooleanValue(this, "Legit", false, this.inventoryGroup)
         .withVisibility(() -> this.isInventoryMode("Normal"));
      this.normalLegit.setDescription("Normal mode: opens the inventory (hidden when Silent is on), moves the item, then closes it like Legit mode.");
      this.inventoryLegitGroup = new SettingGroup(this, "Legit", this.inventoryGroup).visibleWhen(() -> this.isInventoryMode("Legit"));
      this.inventoryMaxMouseMoveSpeed = (DoubleValue)new DoubleValue(this, "InventoryMaxMouseMoveSpeed", 19.0, 0.0, 200.0, 0, this.inventoryLegitGroup).named("MaxMouseMoveSpeed");
      RandomizedRangeSettings mouseMoveRandom = (RandomizedRangeSettings)((RandomizedRangeSettings)(new RandomizedRangeSettings(this, "InventoryMouseMoveRandom", 0.0, 0.0, -1.0, 2.0, 0, this.inventoryLegitGroup))
            .withoutNotInARow()
            .withDisplayNamePrefix("MouseMoveRandom"))
         .withVisibility(() -> this.isInventoryMode("Legit"));
      this.inventoryMouseMoveRandom = mouseMoveRandom;
      this.inventoryTimingGroup = new SettingGroup(this, "Timing", this.inventoryGroup).visibleWhen(() -> this.fromInventory.getValue());
      this.delayBeforeInventoryOpen = new RandomizedRangeSettings(this, "DelayBeforeInventoryOpen", 1.0, 2.0, 0.0, 20.0, 0, this.inventoryTimingGroup);
      this.delayBeforeInventoryOpen.withVisibility(() -> this.isInventoryOpenDelayVisible());
      this.delayBeforeInventoryClose = new RandomizedRangeSettings(this, "DelayBeforeInventoryClose", 1.0, 2.0, 0.0, 20.0, 0, this.inventoryTimingGroup);
      this.delayBeforeInventoryClose.withVisibility(() -> this.isInventoryOpenDelayVisible());
      this.delayBeforeInventoryReturn = new RandomizedRangeSettings(this, "DelayBeforeInventoryReturn", 2.0, 3.0, 0.0, 20.0, 0, this.inventoryTimingGroup);
      this.selectedSlot = 0;
      this.previousBestSlot = 0;
      this.ticksSinceToolNeeded = 0;
      this.ticksWithBestTool = 0;
      this.ticksSinceSlotChange = 0;
      this.inventoryState = INVENTORY_IDLE;
      this.pendingInventorySlot = -1;
      this.pendingHotbarSlot = -1;
      this.swappedInventorySlot = -1;
      this.swappedHotbarSlot = -1;
      this.lastAttackTimer = new TimeHelper();
      this.lastClickTimer = new TimeHelper();
      this.inventoryOpenTicks = 0;
      this.inventoryCloseTicks = 0;
      this.inventoryReturnTicks = 0;
      this.inventoryMoveTicks = 0;
   }

   private boolean isInventoryMode(String mode) {
      return this.fromInventory.getValue() && mode.equals(this.inventoryMode.getSelectedValue());
   }

   private boolean isInventoryLegitFlow() {
      return this.isInventoryLegitFlow(this.inventoryMode.getSelectedValue());
   }

   private boolean isInventoryLegitFlow(String mode) {
      return "Legit".equals(mode) || "Normal".equals(mode) && this.normalLegit.getValue();
   }

   private boolean isInventoryOpenDelayVisible() {
      return this.fromInventory.getValue() && !"Unlegit".equals(this.inventoryMode.getSelectedValue());
   }

   private boolean shouldSpoofInventoryOpen() {
      return this.inventorySilent.getValue();
   }

   private boolean isSilentToolSwitch() {
      return this.silentTools.getValue();
   }

   private boolean isSilentSwordSwitch() {
      return this.silentSword.getValue();
   }

   public void onEnable() {
      if (mc.thePlayer != null && mc.theWorld != null) {
         this.selectedSlot = -1;
         this.ticksSinceToolNeeded = 0;
         this.ticksWithBestTool = 0;
         this.ticksSinceSlotChange = 0;
         this.delayBeforeSwitch.nextValue();
         this.delayAtItemSwitch.nextValue();
         this.backSwitchDelay.nextValue();
         this.delayBeforeInventoryOpen.nextValue();
         this.delayBeforeInventoryClose.nextValue();
         this.delayBeforeInventoryReturn.nextValue();
         this.inventoryMouseMoveRandom.nextValue();
         this.inventoryMoveDelayTicks = 0;
         this.inventoryMoveTicks = 0;
         this.inventoryOpenTicks = 0;
         this.inventoryCloseTicks = 0;
         this.inventoryReturnTicks = 0;
         this.lastBestSlotSword = false;
      }
   }

   public void onDisable() {
      this.cancelInventorySequence();
      if (this.swappedItemStack != null) {
         if (!this.isSwappedStateValid()) {
            this.clearSwappedState();
         } else if (this.canStartInventorySequence()) {
            mc.playerController.windowClick(mc.thePlayer.inventoryContainer.windowId, this.swappedInventorySlot, this.swappedHotbarSlot, 2, mc.thePlayer);
            this.clearSwappedState();
         }
      }
   }

   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)34);
      this.toggleEventSubscription((byte)1);
      this.toggleEventSubscription((byte)32);
   }

   @Override
   public void onRender(float partialTicks) {
      if (this.inventoryState != INVENTORY_IDLE && this.autoToolVisibleInventory) {
         this.advanceInventorySequence(this.pendingInventorySlot, true);
      }
   }

   public void onAttackEntity(EventAttackEntity event) {
      this.lastAttackTimer.reset();
   }

   public void onSilentSlot() {
      if (mc.thePlayer == null || mc.theWorld == null) {
         this.cancelInventorySequence();
         this.clearSwappedState();
         return;
      }

      if (this.inventoryOpenTicks < Integer.MAX_VALUE) {
         this.inventoryOpenTicks++;
      }

      if (this.inventoryCloseTicks < Integer.MAX_VALUE) {
         this.inventoryCloseTicks++;
      }

      if (this.inventoryReturnTicks < Integer.MAX_VALUE) {
         this.inventoryReturnTicks++;
      }

      if (this.inventoryMoveTicks < Integer.MAX_VALUE) {
         this.inventoryMoveTicks++;
      }

      if (mc.gameSettings.keyBindAttack.getPressTime() > 0) {
         this.lastClickTimer.reset();
      }

      if (this.shouldSwapOnUse()) {
         this.selectedSlot = SilentSlotManager.realHotbarSlot;
         this.previousBestSlot = this.selectedSlot;
         this.ticksSinceSlotChange = 0;
         this.ticksSinceToolNeeded = 0;
         this.resetBackSwitchTimer();
         SilentSlotManager.requestSlot(this, (byte)8, this.selectedSlot, this.isSilentToolSwitch() || this.isSilentSwordSwitch());
         this.tickInventoryManagement(-1, false);
         return;
      }

      double d = 0.0;
      MovingObjectPosition objectMouseOver = mc.objectMouseOver;
      MovingObjectPosition hit = ClientManagers.moduleManager.fucker.overrideRayTraceResult(objectMouseOver);
      int bestSlot = -1;
      boolean swordBest = false;
      if (hit != null && mc.playerController.isNotCreative()) {
         d = 1.0;
         boolean silentHeld = this.tools.getValue() && this.silentTools.getValue() || this.sword.getValue() && this.silentSword.getValue();
         ItemStack stack = silentHeld ? SilentSlotManager.heldItemStack : mc.thePlayer.inventoryContainer.getSlot(SilentSlotManager.clientHotbarSlot + 36).getStack();
         if (!mc.thePlayer.isUsingItem()) {
            boolean mining = hit.typeOfHit == MovingObjectPosition.MovingObjectType.BLOCK
               && hit.getBlockPos() != null
               && this.tools.getValue()
               && (forceToolSwitch || mc.gameSettings.keyBindAttack.isKeyDown());
            if (mining) {
               int passes = this.fromInventory.getValue() ? 2 : 1;

               for (int pass = 0; pass < passes; pass++) {
                  int from = pass == 0 ? 36 : 9;
                  int to = pass == 0 ? 45 : 36;

                  for (int i = from; i < to; i++) {
                     ItemStack stack2 = mc.thePlayer.inventoryContainer.getSlot(i).getStack();
                     if (stack2 != null && this.isMiningItem(stack2.getItem(), hit)) {
                        double d2 = this.scoreMiningTool(stack2, hit);
                        double d3 = this.scoreMiningTool(stack, hit);
                        if (d2 > 1.0 && d2 > d3 && d2 > d) {
                           bestSlot = i;
                           swordBest = false;
                           d = d2;
                        }
                     }
                  }
               }
            }
         }

         if (this.shouldSwitchToWeapon(hit)) {
            int passes = this.fromInventory.getValue() ? 2 : 1;

            for (int pass = 0; pass < passes; pass++) {
               int from = pass == 0 ? 36 : 9;
               int to = pass == 0 ? 45 : 36;

               for (int j = from; j < to; j++) {
                  ItemStack stack3 = mc.thePlayer.inventoryContainer.getSlot(j).getStack();
                  if (stack3 != null) {
                     double d4 = this.scoreWeapon(stack3);
                     double d5 = this.scoreWeapon(stack) + 0.01;
                     if (d4 > 1.0 && d4 > d5 && d4 > d) {
                        bestSlot = j;
                        swordBest = true;
                        d = d4;
                     }
                  }
               }
            }
         }
      }

      if (bestSlot != -1) {
         this.lastBestSlotSword = swordBest;
      }

      int n = bestSlot >= 36 ? bestSlot - 36 : -1;
      boolean allowInventoryAction = !mc.thePlayer.isUsingItem()
         && !BlockUtil.isScaffoldActiveAndValid()
         && (!this.onlyAtSneak.getValue() || mc.gameSettings.keyBindSneak.isKeyDown());
      this.tickInventoryManagement(bestSlot, allowInventoryAction);

      if (n < 0) {
         this.ticksWithBestTool = 0;
         if (this.previousBestSlot >= 0) {
            this.delayBeforeSwitch.nextValue();
         }
      } else {
         this.ticksWithBestTool++;
      }

      boolean flag = false;
      if (n != this.selectedSlot && this.selectedSlot > 0 && n > 0) {
         if (this.ticksSinceSlotChange < this.delayAtItemSwitch.getLastIntValue()) {
            flag = true;
         }

         this.ticksSinceSlotChange++;
      } else {
         if (this.ticksSinceSlotChange > 0) {
            this.delayAtItemSwitch.nextValue();
         }

         this.ticksSinceSlotChange = 0;
      }

      if (n != -1) {
         if (!flag) {
            this.selectedSlot = n;
         }

         this.resetBackSwitchTimer();
      }

      if (BlockUtil.isScaffoldActiveAndValid() || this.onlyAtSneak.getValue() && !mc.gameSettings.keyBindSneak.isKeyDown()) {
         this.selectedSlot = -1;
      }

      if (n >= 0 && this.ticksWithBestTool < this.delayBeforeSwitch.getLastIntValue() + 1) {
         this.selectedSlot = -1;
      }

      if (n < 0 && this.ticksSinceToolNeeded > this.backSwitchDelay.getLastIntValue()) {
         this.selectedSlot = -1;
      }

      if (this.selectedSlot > -1 && this.selectedSlot < 9) {
         boolean silentSwitch = this.lastBestSlotSword ? this.isSilentSwordSwitch() : this.isSilentToolSwitch();
         SilentSlotManager.requestSlot(this, (byte)8, this.selectedSlot, silentSwitch);
      }

      this.ticksSinceToolNeeded++;
      this.previousBestSlot = n;
   }

   private boolean isMiningItem(Item item, MovingObjectPosition hit) {
      return item instanceof ItemTool
         || item instanceof ItemSword && mc.theWorld.getBlockState(hit.getBlockPos()).getBlock().equals(Blocks.web)
         || item instanceof ItemShears;
   }

   private void tickInventoryManagement(int bestSlot, boolean allowInventoryAction) {
      if (mc.thePlayer == null || mc.theWorld == null) {
         this.cancelInventorySequence();
         this.clearSwappedState();
         return;
      }

      if (this.swappedItemStack != null && !this.isSwappedStateValid()) {
         this.clearSwappedState();
         if (this.inventoryState != INVENTORY_IDLE && this.inventoryActionReturn) {
            this.cancelInventorySequence();
         }
      }

      if (this.inventoryState != INVENTORY_IDLE) {
         this.advanceInventorySequence(bestSlot, allowInventoryAction);
         return;
      }

      if (this.swappedItemStack != null) {
         boolean needed = bestSlot >= 36 && bestSlot - 36 == this.swappedHotbarSlot;
         boolean wantsOtherInventoryItem = allowInventoryAction && this.fromInventory.getValue() && bestSlot >= 9 && bestSlot < 36;
         boolean shouldReturn = !needed && (this.swapOnUse.getValue() || !this.fromInventory.getValue() || wantsOtherInventoryItem);
         if (needed) {
            this.inventoryReturnDelayArmed = false;
            this.inventoryReturnTicks = 0;
         } else if (shouldReturn) {
            if (!this.inventoryReturnDelayArmed) {
               this.delayBeforeInventoryReturn.nextValue();
               this.inventoryReturnTicks = 0;
               this.inventoryReturnDelayArmed = true;
            }

            if (this.inventoryReturnTicks >= Math.max(0, this.delayBeforeInventoryReturn.getLastIntValue())
               && this.canStartInventorySequence()) {
               this.startInventorySequence(true, this.swappedInventorySlot, this.swappedHotbarSlot);
               return;
            }
         } else {
            this.inventoryReturnDelayArmed = false;
            this.inventoryReturnTicks = 0;
         }
      }

      if (this.inventoryState == INVENTORY_IDLE
         && this.swappedItemStack == null
         && allowInventoryAction
         && this.fromInventory.getValue()
         && bestSlot >= 9
         && bestSlot < 36
         && this.canStartInventorySequence()) {
         int hotbarSlot = this.chooseHotbarSlotForSwap();
         this.startInventorySequence(false, bestSlot, hotbarSlot);
      }
   }

   private boolean canStartInventorySequence() {
      return mc.thePlayer != null
         && mc.theWorld != null
         && mc.currentScreen == null
         && mc.previousScreen == null
         && mc.thePlayer.getSpoofedScreen() == null
         && mc.thePlayer.inventory.getItemStack() == null
         && mc.thePlayer.openContainer == mc.thePlayer.inventoryContainer
         && mc.playerController.isNotCreative()
         && !mc.thePlayer.isUsingItem()
         && !BlockUtil.isScaffoldActiveAndValid();
   }

   private int chooseHotbarSlotForSwap() {
      int selected = SilentSlotManager.realHotbarSlot;
      if (selected < 0 || selected > 8) {
         selected = mc.thePlayer.inventory.currentItem;
      }

      int serverSlot = SilentSlotManager.clientHotbarSlot;
      boolean hasServerSlot = serverSlot >= 0 && serverSlot <= 8;
      for (int i = 0; i < 9; i++) {
         if (i != selected && (!hasServerSlot || i != serverSlot) && mc.thePlayer.inventoryContainer.getSlot(36 + i).getStack() == null) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (i != selected && (!hasServerSlot || i != serverSlot)) {
            return i;
         }
      }

      for (int i = 0; i < 9; i++) {
         if (i != selected) {
            return i;
         }
      }

      return selected;
   }

   private void startInventorySequence(boolean isReturn, int sourceSlot, int hotbarSlot) {
      this.inventoryActionReturn = isReturn;
      this.pendingInventorySlot = sourceSlot;
      this.pendingHotbarSlot = hotbarSlot;
      if ("Unlegit".equals(this.inventoryMode.getSelectedValue())) {
         this.inventoryState = INVENTORY_IDLE;
         this.performInventorySwap(sourceSlot, hotbarSlot, isReturn);
         return;
      }

      this.delayBeforeInventoryOpen.nextValue();
      this.delayBeforeInventoryClose.nextValue();
      this.inventoryOpenTicks = 0;
      this.inventoryState = INVENTORY_WAIT_OPEN;
   }

   private void advanceInventorySequence(int bestSlot, boolean allowInventoryAction) {
      String mode = this.inventoryMode.getSelectedValue();
      if (this.inventoryState == INVENTORY_WAIT_OPEN) {
         if (this.inventoryActionReturn) {
            if (!this.canStartInventorySequence()) {
               this.cancelInventorySequence();
               return;
            }
         } else if (!allowInventoryAction || bestSlot != this.pendingInventorySlot || !this.canStartInventorySequence()) {
            this.cancelInventorySequence();
            return;
         }

         if (this.inventoryOpenTicks >= Math.max(0, this.delayBeforeInventoryOpen.getLastIntValue())) {
            if (!"Normal".equals(mode) && !"Legit".equals(mode)) {
               this.cancelInventorySequence();
               return;
            }

            this.beginInventoryOpen();
            this.inventoryState = INVENTORY_WAIT_SWAP;
         }
         return;
      }

      if (this.inventoryState == INVENTORY_WAIT_SWAP) {
         if (!this.isAutoToolInventoryOpen()) {
            this.abortInventorySequence();
            return;
         }

         if (this.isInventoryLegitFlow(mode) && this.inventoryMoveTicks < Math.max(0, this.inventoryMoveDelayTicks)) {
            return;
         }

         this.performInventorySwap(this.pendingInventorySlot, this.pendingHotbarSlot, this.inventoryActionReturn);
         this.inventoryState = INVENTORY_WAIT_CLOSE;
         this.inventoryCloseTicks = 0;
         return;
      }

      if (this.inventoryState == INVENTORY_WAIT_CLOSE) {
         if (this.isInventoryLegitFlow(mode) && !this.isAutoToolInventoryOpen() && (this.autoToolSpoofedInventory || this.autoToolVisibleInventory)) {
            this.autoToolSpoofedInventory = false;
            this.autoToolVisibleInventory = false;
            this.autoToolInventoryOpened = false;
            this.inventoryState = INVENTORY_IDLE;
            this.pendingInventorySlot = -1;
            this.pendingHotbarSlot = -1;
            return;
         }

         if (this.inventoryCloseTicks >= Math.max(0, this.delayBeforeInventoryClose.getLastIntValue())) {
            this.closeAutoToolInventory();
            this.inventoryState = INVENTORY_IDLE;
            this.pendingInventorySlot = -1;
            this.pendingHotbarSlot = -1;
         }
      }
   }

   private void beginInventoryOpen() {
      if (mc.thePlayer == null) {
         return;
      }

      String mode = this.inventoryMode.getSelectedValue();
      if (this.isInventoryLegitFlow(mode)) {
         mc.thePlayer.sendQueue.addToSendQueue(new C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT));
         this.autoToolInventoryOpened = true;
         if (this.shouldSpoofInventoryOpen()) {
            mc.thePlayer.setSpoofedScreen(new GuiInventory(mc.thePlayer));
            this.autoToolSpoofedInventory = true;
            this.autoToolVisibleInventory = false;
         } else {
            mc.displayGuiScreen(new GuiInventory(mc.thePlayer));
            this.autoToolSpoofedInventory = false;
            this.autoToolVisibleInventory = true;
         }

         this.armInventoryMouseMove(this.pendingInventorySlot);
      } else if ("Normal".equals(mode)) {
         mc.thePlayer.sendQueue.addToSendQueue(new C16PacketClientStatus(C16PacketClientStatus.EnumState.OPEN_INVENTORY_ACHIEVEMENT));
         this.autoToolInventoryOpened = true;
         this.autoToolSpoofedInventory = false;
         this.autoToolVisibleInventory = false;
      }
   }

   private void armInventoryMouseMove(int sourceSlot) {
      this.inventoryMoveDelayTicks = 0;
      this.inventoryMoveTicks = 0;
      if (!this.isInventoryLegitFlow() || mc.thePlayer == null || mc.thePlayer.inventoryContainer == null) {
         return;
      }

      if (sourceSlot < 0 || sourceSlot >= mc.thePlayer.inventoryContainer.inventorySlots.size()) {
         return;
      }

      double maxSpeed = this.inventoryMaxMouseMoveSpeed.getValue(true);
      if (maxSpeed <= 0.0) {
         return;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      int guiLeft = (sr.getScaledWidth() - 176) / 2;
      int guiTop = (sr.getScaledHeight() - 166) / 2;
      Slot slot = mc.thePlayer.inventoryContainer.getSlot(sourceSlot);
      double dx = Math.abs((double)(slot.xDisplayPosition + 2 + guiLeft) - InventoryUtil.getLastCursorPos().x);
      double dy = Math.abs((double)(slot.yDisplayPosition + 2 + guiTop) - InventoryUtil.getLastCursorPos().y);
      double distance = Math.sqrt(dx * dx + dy * dy);
      int ticks = (int)(distance / maxSpeed);
      if (ticks > 0) {
         ticks += this.inventoryMouseMoveRandom.getLastIntValue();
      }

      this.inventoryMoveDelayTicks = Math.max(0, ticks);
      if (distance > 19.0) {
         this.inventoryMouseMoveRandom.nextValue();
      }
   }

   private void updateInventoryCursor(int slotIndex) {
      if (mc.thePlayer == null || mc.thePlayer.inventoryContainer == null) {
         return;
      }

      if (slotIndex < 0 || slotIndex >= mc.thePlayer.inventoryContainer.inventorySlots.size()) {
         return;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      int guiLeft = (sr.getScaledWidth() - 176) / 2;
      int guiTop = (sr.getScaledHeight() - 166) / 2;
      Slot slot = mc.thePlayer.inventoryContainer.getSlot(slotIndex);
      InventoryUtil.setLastCursorPos((double)(slot.xDisplayPosition + 2 + guiLeft), (double)(slot.yDisplayPosition + 2 + guiTop));
      InventoryUtil.setLastClickedSlot(slotIndex);
   }

   private boolean isAutoToolInventoryOpen() {
      if (this.isInventoryLegitFlow()) {
         if (this.shouldSpoofInventoryOpen()) {
            return mc.thePlayer != null && mc.thePlayer.getSpoofedScreen() instanceof GuiInventory;
         }

         return mc.currentScreen instanceof GuiInventory;
      }

      return "Normal".equals(this.inventoryMode.getSelectedValue()) && this.autoToolInventoryOpened;
   }

   private void performInventorySwap(int sourceSlot, int hotbarSlot, boolean isReturn) {
      if (mc.thePlayer == null || mc.thePlayer.inventoryContainer == null) {
         return;
      }

      int windowId = mc.thePlayer.inventoryContainer.windowId;
      if (this.isInventoryLegitFlow()) {
         this.updateInventoryCursor(sourceSlot);
      }

      mc.playerController.windowClick(windowId, sourceSlot, hotbarSlot, 2, mc.thePlayer);
      if (isReturn) {
         this.clearSwappedState();
      } else {
         ItemStack moved = mc.thePlayer.inventoryContainer.getSlot(36 + hotbarSlot).getStack();
         if (moved != null) {
            this.swappedInventorySlot = sourceSlot;
            this.swappedHotbarSlot = hotbarSlot;
            this.swappedItemStack = moved;
            this.swappedPlayer = mc.thePlayer;
            this.swappedWorld = mc.theWorld;
            this.inventoryReturnDelayArmed = false;
            this.inventoryReturnTicks = 0;
         }
      }
   }

   private void closeAutoToolInventory() {
      if (mc.thePlayer == null) {
         this.autoToolInventoryOpened = false;
         this.autoToolSpoofedInventory = false;
         this.autoToolVisibleInventory = false;
         return;
      }

      String mode = this.inventoryMode.getSelectedValue();
      if (this.isInventoryLegitFlow(mode)) {
         if (this.autoToolSpoofedInventory) {
            if (this.autoToolInventoryOpened) {
               mc.thePlayer.sendQueue.addToSendQueue(new C0DPacketCloseWindow(mc.thePlayer.inventoryContainer.windowId));
            }

            if (mc.thePlayer.getSpoofedScreen() instanceof GuiInventory) {
               mc.thePlayer.setSpoofedScreen(null);
            }
         } else if (this.autoToolVisibleInventory) {
            if (mc.currentScreen instanceof GuiInventory) {
               mc.thePlayer.closeScreen();
            }
         }
      } else if ("Normal".equals(mode)) {
         if (this.autoToolInventoryOpened) {
            mc.thePlayer.sendQueue.addToSendQueue(new C0DPacketCloseWindow(mc.thePlayer.inventoryContainer.windowId));
         }
      }

      this.autoToolInventoryOpened = false;
      this.autoToolSpoofedInventory = false;
      this.autoToolVisibleInventory = false;
   }

   private void abortInventorySequence() {
      this.closeAutoToolInventory();
      this.inventoryState = INVENTORY_IDLE;
      this.pendingInventorySlot = -1;
      this.pendingHotbarSlot = -1;
   }

   private void cancelInventorySequence() {
      if (this.inventoryState != INVENTORY_IDLE) {
         this.closeAutoToolInventory();
      }

      this.inventoryState = INVENTORY_IDLE;
      this.pendingInventorySlot = -1;
      this.pendingHotbarSlot = -1;
      this.inventoryActionReturn = false;
   }

   private boolean isSwappedStateValid() {
      if (this.swappedItemStack == null || mc.thePlayer == null || mc.theWorld == null) {
         return false;
      }

      if (mc.thePlayer != this.swappedPlayer || mc.theWorld != this.swappedWorld) {
         return false;
      }

      if (this.swappedHotbarSlot < 0 || this.swappedHotbarSlot > 8 || this.swappedInventorySlot < 9 || this.swappedInventorySlot > 35) {
         return false;
      }

      ItemStack current = mc.thePlayer.inventoryContainer.getSlot(36 + this.swappedHotbarSlot).getStack();
      return current != null && current.getItem() == this.swappedItemStack.getItem();
   }

   private void clearSwappedState() {
      this.swappedInventorySlot = -1;
      this.swappedHotbarSlot = -1;
      this.swappedItemStack = null;
      this.swappedPlayer = null;
      this.swappedWorld = null;
      this.inventoryReturnDelayArmed = false;
      this.inventoryReturnTicks = 0;
   }

   private boolean shouldSwitchToWeapon(MovingObjectPosition hit) {
      if (this.sword.getValue()) {
         if (this.dontSwapWithKnockbackItem.getValue()) {
            ItemStack held = mc.thePlayer.getHeldItem();
            ItemStack silentHeld = SilentSlotManager.heldItemStack;
            if (held != null && EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, held) > 0
               || silentHeld != null && EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, silentHeld) > 0) {
               return false;
            }
         }

         if (ClientManagers.moduleManager.killAura.isToggled()) {
            KillAura killAura = ClientManagers.moduleManager.killAura;
            if (ClientManagers.rotationController.isOwnedBy(killAura) && ClientManagers.moduleManager.killAura.target != null && !mc.thePlayer.isUsingItem()) {
               return true;
            }
         }

         if (mc.gameSettings.keyBindAttack.getPressTime() <= 0 && !mc.gameSettings.keyBindAttack.isKeyDown()) {
            if (this.lastAttackTimer.reached2(650L)) {
               if (this.lastClickTimer.reached2(250L)) {
                  return false;
               }
            }
         }

         if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            Rotation previousRotation = ClientManagers.rotationController.getPreviousRotation();
            double d = 1.0;
            double d2 = 6.0;
            MovingObjectPosition hit2 = RayTraceUtil.rayTraceEntity(1.0F, previousRotation, d2, d);
            return hit2 != null && hit2.typeOfHit == MovingObjectPosition.MovingObjectType.ENTITY && hit2.entityHit instanceof EntityLivingBase;
         }
      }

      return false;
   }

   private boolean shouldSwapOnUse() {
      if (!this.swapOnUse.getValue() || mc.thePlayer == null || mc.thePlayer.inventoryContainer == null) {
         return false;
      }

      if (mc.gameSettings.keyBindAttack.isKeyDown() || mc.gameSettings.keyBindAttack.getPressTime() > 0) {
         return false;
      }

      boolean usingItem = mc.gameSettings.keyBindUseItem.isKeyDown()
         || mc.gameSettings.keyBindUseItem.isPressed()
         || mc.thePlayer.isUsingItem();
      if (!usingItem) {
         return false;
      }

      int slot = SilentSlotManager.realHotbarSlot;
      if (slot < 0 || slot > 8) {
         return false;
      }

      ItemStack stack = mc.thePlayer.inventoryContainer.getSlot(slot + 36).getStack();
      if (stack == null) {
         return false;
      }

      Item item = stack.getItem();
      return item instanceof ItemAppleGold
         || item instanceof ItemEnderPearl
         || item instanceof ItemFireball
         || item instanceof ItemPotion
         || item instanceof ItemFood
         || item instanceof ItemBucketMilk
         || item instanceof ItemExpBottle
         || item instanceof ItemSnowball
         || item instanceof ItemEgg;
   }

   private void resetBackSwitchTimer() {
      if (this.ticksSinceToolNeeded > 1) {
         this.backSwitchDelay.nextValue();
      }

      this.ticksSinceToolNeeded = 0;
   }

   private double scoreMiningTool(ItemStack stack, MovingObjectPosition hit) {
      double d = 0.0;
      if (stack != null && (stack.getItem() instanceof ItemTool || stack.getItem() instanceof ItemSword || stack.getItem() instanceof ItemShears)) {
         double strVsBlock = (double)stack.getItem().getStrVsBlock(stack, mc.theWorld.getBlockState(hit.getBlockPos()).getBlock());
         Item item = stack.getItem();
         if (!(item instanceof ItemAxe) && !(item instanceof ItemPickaxe) && !(stack.getItem() instanceof ItemSpade)) {
            d = strVsBlock;
         } else {
            d += strVsBlock + (double)(strVsBlock > 1.0 ? EnchantmentHelper.getEnchantmentLevel(Enchantment.efficiency.effectId, stack) : 0);
         }

         d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 11.0;
         d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.silkTouch.effectId, stack) / 11.0;
         d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) / 33.0;
         return d - (double)stack.getItemDamage() / 10000.0;
      } else {
         return 1.0;
      }
   }

   private double scoreWeapon(ItemStack stack) {
      double d = 0.0;
      if (stack != null) {
         if (stack.getItem() instanceof ItemSword) {
            d += (double)(((ItemSword)stack.getItem()).getAttackDamage() + (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 1.25F);
            d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) / 11.0;
            d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack) / 11.0;
            d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 11.0;
            d += 0.001;
         } else if (stack.getItem() instanceof ItemTool) {
            d += (double)(((ItemTool)stack.getItem()).getDamageVsEntity() + (float)EnchantmentHelper.getEnchantmentLevel(Enchantment.sharpness.effectId, stack) * 1.25F);
            d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.fireAspect.effectId, stack) / 11.0;
            d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.knockback.effectId, stack) / 11.0;
            d += (double)EnchantmentHelper.getEnchantmentLevel(Enchantment.unbreaking.effectId, stack) / 11.0;
         }
      }

      return d;
   }

}

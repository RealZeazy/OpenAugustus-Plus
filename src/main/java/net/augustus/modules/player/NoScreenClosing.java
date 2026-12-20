package net.augustus.modules.player;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.events.EventLoadWorld;
import net.augustus.events.EventPacket;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.settings.options.NoScreenClosingScreenOption;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.events.listeners.PacketListener;
import net.minecraft.client.gui.GuiChat;
import net.minecraft.client.gui.GuiDownloadTerrain;
import net.minecraft.client.gui.GuiMainMenu;
import net.minecraft.client.gui.GuiMultiplayer;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiChest;
import net.minecraft.client.gui.inventory.GuiInventory;
import net.minecraft.client.multiplayer.GuiConnecting;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S2EPacketCloseWindow;

public class NoScreenClosing extends Module implements PacketListener, LoadWorldListener, TickListener {
   private final MultiOptionSetting screensToNoClose;
   private final BooleanValue preventCloseOnWorldChange;
   private GuiScreen pendingRestoreScreen;

   public NoScreenClosing() {
       super("NoScreenClosing", "KeinBildschirmSchließen", new Color(255, 153, 64), Categorys.PLAYER);
      this.screensToNoClose = new MultiOptionSetting(this, "ScreensToNoClose", NoScreenClosingScreenOption.values());
      this.preventCloseOnWorldChange = new BooleanValue(this, "PreventCloseOnWorldChange", true);
      this.pendingRestoreScreen = null;
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
      this.pendingRestoreScreen = null;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)26);
      this.toggleEventSubscription((byte)17);
      this.toggleEventSubscription((byte)40);
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      if (!this.preventCloseOnWorldChange.getValue() || event.getWorld() == null || mc.currentScreen == null) {
         this.pendingRestoreScreen = null;
         return;
      }

      if (this.isScreenProtected(mc.currentScreen)) {
         this.pendingRestoreScreen = mc.currentScreen;
      } else {
         this.pendingRestoreScreen = null;
      }
   }

   @Override
   public void onTick2() {
      if (this.pendingRestoreScreen == null) {
         return;
      }

      GuiScreen screen = this.pendingRestoreScreen;
      this.pendingRestoreScreen = null;
      if (this.isToggled() && this.preventCloseOnWorldChange.getValue() && this.isScreenProtected(screen)) {
         mc.displayGuiScreen(screen);
      }
   }

   @Override
   public void onPacket(EventPacket event) {
      if (event.getPacket() instanceof S2EPacketCloseWindow && this.isScreenProtected(mc.currentScreen)) {
         event.cancel();
      }
   }

   private boolean isScreenProtected(GuiScreen screen) {
      if (screen == null) {
         return false;
      }

      if (screen instanceof GuiInventory) {
         return NoScreenClosingScreenOption.isOptionSelected(NoScreenClosingScreenOption.INVENTORY);
      }

      if (screen instanceof ClickGuiScreen) {
         return NoScreenClosingScreenOption.isOptionSelected(NoScreenClosingScreenOption.CLICK_GUI);
      }

      if (screen instanceof GuiChest) {
         return NoScreenClosingScreenOption.isOptionSelected(NoScreenClosingScreenOption.CHEST);
      }

      if (screen instanceof GuiChat) {
         return NoScreenClosingScreenOption.isOptionSelected(NoScreenClosingScreenOption.CHAT);
      }

      if (screen instanceof GuiDownloadTerrain || screen instanceof GuiMainMenu || screen instanceof GuiConnecting || screen instanceof GuiMultiplayer) {
         return false;
      }

      return NoScreenClosingScreenOption.isOptionSelected(NoScreenClosingScreenOption.OTHERS) && mc.thePlayer != null;
   }
}

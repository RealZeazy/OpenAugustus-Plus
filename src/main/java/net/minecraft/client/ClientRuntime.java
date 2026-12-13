package net.minecraft.client;

import java.awt.Desktop;
import java.net.URI;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.video.GuiMessage;
import net.minecraft.client.renderer.RenderLog;

public final class ClientRuntime {
   private ClientRuntime() {
   }

   public static void showGuiMessage(String str, String str2) {
      GuiMessage guiMessage = new GuiMessage(Minecraft.getMinecraft().currentScreen, str, str2);
      Minecraft.getMinecraft().displayGuiScreen((GuiScreen)guiMessage);
   }

   public static void sleep(long l) {
      try {
         Thread.sleep(l);
      } catch (InterruptedException e) {
         e.printStackTrace();
      }
   }

   public static boolean isIntegratedServerRunning() {
      return Minecraft.getMinecraft().getIntegratedServer() != null && Minecraft.getMinecraft().isIntegratedServerRunning();
   }

   public static boolean openWebLink(URI uri) {
      try {
         Desktop.getDesktop().browse(uri);
         return true;
      } catch (Exception e) {
         RenderLog.warn("Error opening link: " + uri);
         RenderLog.warn(e.getClass().getName() + ": " + e.getMessage());
         return false;
      }
   }
}

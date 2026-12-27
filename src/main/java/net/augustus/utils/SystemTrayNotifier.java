package net.augustus.utils;

import net.augustus.Augustus;
import net.augustus.ui.UiIconResources;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.TrayIcon.MessageType;
import java.io.InputStream;
import java.util.Objects;
import javax.imageio.ImageIO;

public class SystemTrayNotifier {
   private static TrayIcon trayIcon;

   public static void displayNotification(String str, String str2) {
      if (trayIcon == null) {
         return;
      }

      try {
         trayIcon.displayMessage(str, str2, MessageType.INFO);
      } catch (Throwable e) {
         trayIcon = null;
      }
   }

   public static void init() {
      if (!SystemTray.isSupported()) {
         trayIcon = null;
         return;
      }

      try {
         int size = SystemTray.getSystemTray().getTrayIconSize().width;
         if (size <= 0) {
            size = 16;
         }

         trayIcon = new TrayIcon(
            ImageIO.read(
               (InputStream)Objects.requireNonNull(
                  UiIconResources.class.getClassLoader().getResourceAsStream("assets/augustus/pictures/logoWindows.png")
               )
            ).getScaledInstance(size, size, java.awt.Image.SCALE_SMOOTH),
            "Augustus Message"
         );
         trayIcon.setImageAutoSize(true);
         trayIcon.setToolTip("Message from " + Augustus.getInstance().getName() + " hack client");
         SystemTray.getSystemTray().add(trayIcon);
      } catch (Throwable e) {
         trayIcon = null;
      }
   }
}

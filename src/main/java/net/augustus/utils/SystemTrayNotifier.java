package net.augustus.utils;

import net.augustus.Augustus;
import net.augustus.ui.UiIconResources;
import java.awt.AWTException;
import java.awt.Image;
import java.awt.SystemTray;
import java.awt.TrayIcon;
import java.awt.TrayIcon.MessageType;
import java.io.IOException;
import java.io.InputStream;
import javax.imageio.ImageIO;

public class SystemTrayNotifier {
   private static TrayIcon trayIcon;
   private static boolean initialized;

   public static void displayNotification(String str, String str2) {
      TrayIcon icon = trayIcon;
      if (icon != null) {
         icon.displayMessage(str, str2, MessageType.INFO);
      }
   }

   public static synchronized void init() {
      if (initialized) {
         return;
      }

      initialized = true;

      try {
         if (!SystemTray.isSupported()) {
            return;
         }

         Image image;
         try (InputStream stream = UiIconResources.class.getClassLoader().getResourceAsStream("assets/augustus/pictures/logoWindows.png")) {
            if (stream == null) {
               return;
            }

            image = ImageIO.read(stream);
         }

         if (image == null) {
            return;
         }

         TrayIcon icon = new TrayIcon(image, "Augustus Message");
         icon.setImageAutoSize(true);
         icon.setToolTip("Message from " + Augustus.getInstance().getName() + " hack client");
         SystemTray.getSystemTray().add(icon);
         trayIcon = icon;
      } catch (AWTException | IOException | RuntimeException e) {
         trayIcon = null;
      }
   }
}

package org.lwjgl;

import java.awt.Desktop;
import java.io.File;
import java.net.URI;
import java.util.concurrent.TimeUnit;

public final class Sys {
   private Sys() {
   }

   public static String getVersion() {
      return Version.getVersion();
   }

   public static long getTime() {
      return TimeUnit.NANOSECONDS.toMicros(System.nanoTime());
   }

   public static long getTimerResolution() {
      return 1000000L;
   }

   public static boolean openURL(String url) {
      try {
         Desktop desktop = Desktop.getDesktop();
         URI uri = new URI(url.replace(" ", "%20"));
         if ("file".equalsIgnoreCase(uri.getScheme())) {
            desktop.open(new File(uri));
         } else if ("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme())) {
            desktop.browse(uri);
         } else {
            return false;
         }
         return true;
      } catch (Exception e) {
         return false;
      }
   }
}

package net.minecraft.client.renderer;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class RenderLog {
   private static final boolean logDetail = System.getProperty("log.detail", "false").equals("true");
   private static final Logger LOGGER = LogManager.getLogger("Renderer");

   private RenderLog() {
   }

   public static void warn(String str) {
      LOGGER.warn("[Renderer] " + str);
   }

   public static void log(String str) {
      debug(str);
   }

   public static void error(String str) {
      LOGGER.error("[Renderer] " + str);
   }

   public static void detail(String str) {
      if (logDetail) {
         LOGGER.info("[Renderer] " + str);
      }
   }

   public static void debug(String str) {
      LOGGER.info("[Renderer] " + str);
   }
}

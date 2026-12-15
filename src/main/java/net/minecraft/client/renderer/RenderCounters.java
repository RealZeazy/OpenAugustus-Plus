package net.minecraft.client.renderer;

import org.apache.logging.log4j.LogManager;

public final class RenderCounters {
   public static final boolean ENABLED = System.getProperty("fpsdebug.dir") != null;
   public static int entityPasses, players, legacyPlayers, inlineBodies, specialItems, meshMisses;
   public static int playerFlushes, labels, labelFlushes, hudRows, hudFallbacks, hudDraws, blits;
   private static int frames;
   private static long start;

   private RenderCounters() {
   }

   public static void endFrame() {
      long now = System.nanoTime();
      if (start == 0) start = now;
      frames++;
      if (now - start < 3000000000L) return;
      LogManager.getLogger(RenderCounters.class).info("Render counts: frames={} entityPasses={} players={} legacyPlayers={} inlineBodies={} "
         + "specialItems={} meshMisses={} playerFlushes={} labels={} labelFlushes={} hudRows={} hudFallbacks={} hudDraws={} blits={}",
         frames, entityPasses, players, legacyPlayers, inlineBodies, specialItems, meshMisses, playerFlushes, labels, labelFlushes,
         hudRows, hudFallbacks, hudDraws, blits);
      start = now;
      frames = entityPasses = players = legacyPlayers = inlineBodies = specialItems = meshMisses = 0;
      playerFlushes = labels = labelFlushes = hudRows = hudFallbacks = hudDraws = blits = 0;
   }
}

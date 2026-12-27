package net.augustus.clickgui;

import net.augustus.ClientManagers;
import net.augustus.modules.render.ClickGui;

/** Shared, null-safe helpers for the ClickGui animations. */
public final class GuiAnimations {
   private GuiAnimations() {
   }

   public static ClickGui clickGui() {
      try {
         return ClientManagers.moduleManager == null ? null : ClientManagers.moduleManager.clickGui;
      } catch (Throwable e) {
         return null;
      }
   }

   public static double progress(long startMs, double durationMs, long nowMs) {
      return Math.max(0.0, Math.min(1.0, (double)(nowMs - startMs) / Math.max(1.0, durationMs)));
   }

   public static double easeOutCubic(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      double u = 1.0 - t;
      return 1.0 - u * u * u;
   }

   public static double easeOutBack(double t) {
      t = Math.max(0.0, Math.min(1.0, t));
      double c1 = 1.70158;
      double u = t - 1.0;
      return 1.0 + (c1 + 1.0) * u * u * u + c1 * u * u;
   }

   /** Frame-rate independent smoothing for sliders and the tab underline. */
   public static double approach(double current, double target, long lastMs, long nowMs, double speed) {
      long dt = Math.max(1L, Math.min(100L, nowMs - lastMs));
      double factor = 1.0 - Math.exp(-(dt / 1000.0) * 16.0 * speed);
      double next = current + (target - current) * factor;
      return Math.abs(target - next) < 0.0005 ? target : next;
   }
}

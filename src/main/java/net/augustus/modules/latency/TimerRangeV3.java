package net.augustus.modules.latency;

import net.augustus.ClientManagers;

/**
 * Shared state for the V3 mode of the combined TimerRange module.
 * Kept as a utility so other modules can query V3 teleport state.
 */
public final class TimerRangeV3 {
   public static boolean teleporting = false;
   public static boolean click = false;
   public static int balance = 0;

   private TimerRangeV3() {
   }

   public static boolean isWorking() {
      TimerRange timerRange = ClientManagers.moduleManager != null ? ClientManagers.moduleManager.timerRange : null;
      return timerRange != null && timerRange.isToggled() && timerRange.isV3Enabled() && (click || balance > 0 || teleporting);
   }

   public static boolean needSnap() {
      if (!isWorking()) {
         return false;
      }
      TimerRange timerRange = ClientManagers.moduleManager.timerRange;
      String mode = timerRange.v3SnapConditions != null ? timerRange.v3SnapConditions.getSelectedValue() : "ToClick";
      switch (mode) {
         case "ToTeleport":
            return teleporting || balance > 0;
         case "ToClick":
            return click;
         default:
            return false;
      }
   }
}

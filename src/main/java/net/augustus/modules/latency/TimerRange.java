package net.augustus.modules.latency;

import java.awt.Color;
import java.util.List;
import java.util.function.BiFunction;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.modes.timerrange.TimerRangeV1Mode;
import net.augustus.modules.modes.timerrange.TimerRangeV2Mode;
import net.augustus.modules.modes.timerrange.TimerRangeV3Mode;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.MultiModeSetting;
import net.augustus.settings.StringValue;
import net.augustus.settings.SettingGroup;

public class TimerRange extends Module {
   public final MultiModeSetting modes;
   public final TimerRangeV1Mode v1Mode;
   public final TimerRangeV2Mode v2Mode;
   public final TimerRangeV3Mode v3Mode;
   public final DoubleValue timerTicksForward;
   public StringValue v3SnapConditions;
   public int fastAttackScore;

   public TimerRange() {
      super("TimerRange", "ZeitDistanz", new Color(23, 233, 123), Categorys.LATENCY);
      BiFunction[] factories = new BiFunction[]{
         (module, group) -> new TimerRangeV1Mode((Module)module, (SettingGroup)group),
         (module, group) -> new TimerRangeV2Mode((Module)module, (SettingGroup)group),
         (module, group) -> new TimerRangeV3Mode((Module)module, (SettingGroup)group)
      };
      this.modes = new MultiModeSetting(this, "Modes", factories);
      // Keep V1 enabled by default so enabling TimerRange behaves like the old module.
      this.modes.getEnabledStates()[0] = true;
      List subModes = this.modes.getSubModes();
      this.v1Mode = (TimerRangeV1Mode)subModes.get(0);
      this.v2Mode = (TimerRangeV2Mode)subModes.get(1);
      this.v3Mode = (TimerRangeV3Mode)subModes.get(2);
      this.timerTicksForward = this.v1Mode.timerTicksForward;
      this.v3SnapConditions = this.v3Mode.snapConditions;
      this.fastAttackScore = 0;
   }

   public boolean isV1Enabled() {
      return this.modes.getEnabledStates()[0];
   }

   public boolean isV2Enabled() {
      return this.modes.getEnabledStates()[1];
   }

   public boolean isV3Enabled() {
      return this.modes.getEnabledStates()[2];
   }

   public boolean hasPredictedTargetBoxV2() {
      return this.v2Mode != null && this.v2Mode.isEnabled() && this.v2Mode.hasPredictedTargetBox();
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
   }
}

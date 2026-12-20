package net.augustus.settings.options;

import net.augustus.settings.SelectableOption;

public enum VelocityExplosionLagTimingOption implements SelectableOption {
   IN_AIR("InAir"),
   ON_GROUND("OnGround");

   private final String name;
   private boolean selected = true;

   private VelocityExplosionLagTimingOption(String str) {
      this.name = str;
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public boolean isSelected() {
      return this.selected;
   }

   @Override
   public void setSelected(boolean flag) {
      this.selected = flag;
   }

   public static boolean isOptionSelected(VelocityExplosionLagTimingOption option) {
      return option.selected;
   }
}

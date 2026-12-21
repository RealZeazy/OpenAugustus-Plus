package net.augustus.settings.options;

import net.augustus.settings.SelectableOption;

public enum RadiusMineInRangeOption implements SelectableOption {
   I_CAN_HIT("ICanHit", true),
   ENEMY_CAN_HIT("EnemyCanHit", false),
   ENEMY_ONLY("EnemyOnly", false),
   BOTH_CAN_HIT("BothCanHit", false);

   private final String name;
   private boolean selected;

   RadiusMineInRangeOption(String str, boolean flag) {
      this.name = str;
      this.selected = flag;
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
}

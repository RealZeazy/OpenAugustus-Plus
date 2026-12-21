package net.augustus.settings.options;

import net.augustus.settings.SelectableOption;

public enum RadiusEnemyInRangeOption implements SelectableOption {
   I_CAN_HIT("ICanHit", false),
   ENEMY_CAN_HIT("EnemyCanHit", true),
   ENEMY_ONLY("EnemyOnly", false),
   BOTH_CAN_HIT("BothCanHit", false);

   private final String name;
   private boolean selected;

   RadiusEnemyInRangeOption(String str, boolean flag) {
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

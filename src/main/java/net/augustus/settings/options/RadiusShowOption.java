package net.augustus.settings.options;

import net.augustus.settings.SelectableOption;

public enum RadiusShowOption implements SelectableOption {
   ENEMY("Enemy", true),
   MINE("Mine", true);

   private final String name;
   private boolean selected;

   RadiusShowOption(String str, boolean flag) {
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

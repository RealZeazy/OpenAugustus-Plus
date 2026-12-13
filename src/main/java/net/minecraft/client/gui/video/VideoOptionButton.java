package net.minecraft.client.gui.video;

import net.minecraft.client.gui.GuiOptionButton;
import net.minecraft.client.settings.GameSettings;

public class VideoOptionButton extends GuiOptionButton implements IOptionControl {
   private GameSettings.Options option = null;

   @Override
   public GameSettings.Options getOption() {
      return this.option;
   }

   public VideoOptionButton(int n, int n2, int n3, GameSettings.Options options, String str) {
      super(n, n2, n3, options, str);
      this.option = options;
   }
}

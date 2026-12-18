package net.augustus.ui.hud;

import net.augustus.ClientManagers;
import net.augustus.clickgui.ClickGuiWindow;
import net.augustus.font.FontManager;
import net.minecraft.client.gui.ScaledResolution;
import org.lwjgl.opengl.GL11;

public class HudEditorPanel extends ClickGuiWindow {
   public HudEditorPanel(String title, int x, int y, int width, int height) {
      super(title, x, y, width, height);
   }

   @Override
   public void drawWindow(int mouseX, int mouseY, float partialTicks) {
      super.drawWindow(mouseX, mouseY, partialTicks);
      if (!this.isRendered()) {
         return;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      GL11.glPushMatrix();
      GL11.glScaled(1.0 / (double)sr.getScaleFactor(), 1.0 / (double)sr.getScaleFactor(), 1.0);
      GL11.glTranslatef((float)this.getX(), (float)this.getY(), 0.0F);
      int color = ClientManagers.moduleManager.clickGui.textColor.getColorInt((byte)0);
      FontManager.esp32.drawString("HUD Editor", 14.0, 48.0, color);
      FontManager.consolas30.drawString("Drag HUD elements in the screen:", 14.0, 78.0, color);
      FontManager.consolas30.drawString("- ArrayList", 20.0, 102.0, color);
      FontManager.consolas30.drawString("- Scoreboard", 20.0, 122.0, color);
      FontManager.consolas30.drawString("- Blocking HUD (enable it in the module first)", 20.0, 142.0, color);
      FontManager.consolas30.drawString("Positions are saved in the module settings.", 14.0, 170.0, color);
      this.drawClassicOutline();
      GL11.glPopMatrix();
   }
}

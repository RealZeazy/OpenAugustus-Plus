package net.augustus.ui.hud;

import java.util.Collection;
import net.augustus.ClientManagers;
import net.augustus.modules.Module;
import net.augustus.modules.render.ArrayList;
import net.augustus.modules.render.Scoreboard;
import net.augustus.render.RenderUtil;
import net.augustus.utils.interfaces.MC;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.scoreboard.Score;
import net.minecraft.scoreboard.ScoreObjective;
import net.minecraft.scoreboard.ScorePlayerTeam;

/**
 * Draws movable HUD elements in the ClickGui and lets the player drag them to change their
 * saved position settings.
 */
public class HudEditorOverlay implements MC {
   private static String dragging;
   private static double dragOffsetX;
   private static double dragOffsetY;

   public static void render(ScaledResolution sr) {
      if (mc.theWorld == null || mc.thePlayer == null || ClientManagers.moduleManager == null) {
         return;
      }

      ArrayList arrayList = ClientManagers.moduleManager.arrayList;
      if (arrayList != null) {
         drawArrayList(arrayList, sr);
      }

      Scoreboard scoreboard = ClientManagers.moduleManager.scoreboard;
      if (scoreboard != null) {
         drawScoreboard(scoreboard, sr);
      }
   }

   private static void drawArrayList(ArrayList arrayList, ScaledResolution sr) {
      double scale = arrayList.font.getSelectedValue().equals("Minecraft") ? arrayList.scale.getValue() : 1.0;
      int width = getArrayListWidth(arrayList, scale);
      int height = getArrayListHeight(arrayList, scale);
      boolean leftSide = arrayList.side.getSelectedValue().equals("Left");
      double anchorX = arrayList.getHudXPercent() / 100.0 * (double)sr.getScaledWidth();
      double anchorY = arrayList.getHudYPercent() / 100.0 * (double)sr.getScaledHeight();
      int x1 = (int)Math.round(leftSide ? anchorX : anchorX - (double)width);
      int y1 = (int)Math.round(anchorY);
      drawBox(x1, y1, width, height, "ArrayList");
   }

   private static void drawScoreboard(Scoreboard scoreboard, ScaledResolution sr) {
      int lines = 8;
      int textWidth = 90;
      if (mc.theWorld != null) {
         net.minecraft.scoreboard.Scoreboard worldScoreboard = mc.theWorld.getScoreboard();
         if (worldScoreboard != null) {
            ScoreObjective objective = worldScoreboard.getObjectiveInDisplaySlot(1);
            if (objective == null && mc.thePlayer != null) {
               ScorePlayerTeam team = worldScoreboard.getPlayersTeam(mc.thePlayer.getName());
               if (team != null && team.getChatFormat().getColorIndex() >= 0) {
                  objective = worldScoreboard.getObjectiveInDisplaySlot(3 + team.getChatFormat().getColorIndex());
               }
            }

            if (objective != null) {
               Collection scores = worldScoreboard.getSortedScores(objective);
               int total = Math.min(15, scores.size());
               lines = Math.max(1, total);
               int maxWidth = mc.fontRendererObj.getStringWidth(objective.getDisplayName());
               int count = 0;
               for (Object obj : scores) {
                  if (count++ >= 15) {
                     break;
                  }

                  Score score = (Score)obj;
                  String line = ScorePlayerTeam.formatPlayerName(worldScoreboard.getPlayersTeam(score.getPlayerName()), score.getPlayerName());
                  maxWidth = Math.max(maxWidth, mc.fontRendererObj.getStringWidth(line));
               }

               textWidth = maxWidth + 5;
            }
         }
      }

      double scale = scoreboard.scale.getValue();
      int boxWidth = (int)Math.round((double)textWidth * scale);
      int boxHeight = (int)Math.round((double)((lines + 1) * mc.fontRendererObj.FONT_HEIGHT) * scale);
      double rangeX = Math.max(1.0, (double)sr.getScaledWidth() - (double)boxWidth - 3.0 * scale);
      double rangeY = Math.max(1.0, (double)sr.getScaledHeight() - (double)boxHeight);
      int x1 = (int)Math.round(rangeX * (scoreboard.positionX.getValue() / 100.0));
      int y1 = (int)Math.round(rangeY * (scoreboard.positionY.getValue() / 100.0));
      drawBox(x1, y1, boxWidth, boxHeight, "Scoreboard");
   }

   private static void drawBox(int x1, int y1, int width, int height, String label) {
      if (width <= 0 || height <= 0) {
         return;
      }

      int x2 = x1 + width;
      int y2 = y1 + height;
      int fill = 0x5533CCFF;
      int outline = 0xCC33CCFF;
      RenderUtil.drawRect3(x1, y1, x2, y2, fill);
      RenderUtil.drawRect3(x1, y1, x2, y1 + 1, outline);
      RenderUtil.drawRect3(x1, y2 - 1, x2, y2, outline);
      RenderUtil.drawRect3(x1, y1, x1 + 1, y2, outline);
      RenderUtil.drawRect3(x2 - 1, y1, x2, y2, outline);
      mc.fontRendererObj.drawStringWithShadow(label, x1 + 5, y1 + 4, 0xFFFFFFFF);
   }

   private static int getArrayListWidth(ArrayList arrayList, double scale) {
      int max = 0;
      for (Module module : (Iterable<Module>)(ClientManagers.moduleManager.getSortedModules())) {
         if (module.isToggled() && module.isShownInArrayList()) {
            max = Math.max(max, (int)Math.ceil(module.getFullDisplayWidth()));
         }
      }

      return Math.max(70, (int)Math.round((double)(max + 16) * scale));
   }

   private static int getArrayListHeight(ArrayList arrayList, double scale) {
      int rows = 0;
      for (Module module : (Iterable<Module>)(ClientManagers.moduleManager.getSortedModules())) {
         if (module.isToggled() && module.isShownInArrayList()) {
            rows++;
         }
      }

      rows = Math.max(1, rows);
      int rowHeight = (int)Math.max(9.0, Math.round(((double)mc.fontRendererObj.FONT_HEIGHT + arrayList.verticalSpacing.getValue() * 2.0) * scale));
      return rows * rowHeight + 4;
   }

   public static boolean mouseClicked(int mouseX, int mouseY, int button) {
      if (button != 0 || mc.theWorld == null || mc.thePlayer == null || ClientManagers.moduleManager == null) {
         return false;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      ArrayList arrayList = ClientManagers.moduleManager.arrayList;
      if (arrayList != null) {
         double scale = arrayList.font.getSelectedValue().equals("Minecraft") ? arrayList.scale.getValue() : 1.0;
         int width = getArrayListWidth(arrayList, scale);
         int height = getArrayListHeight(arrayList, scale);
         boolean leftSide = arrayList.side.getSelectedValue().equals("Left");
         double anchorX = arrayList.getHudXPercent() / 100.0 * (double)sr.getScaledWidth();
         double anchorY = arrayList.getHudYPercent() / 100.0 * (double)sr.getScaledHeight();
         int x1 = (int)Math.round(leftSide ? anchorX : anchorX - (double)width);
         int y1 = (int)Math.round(anchorY);
         if (isInside(mouseX, mouseY, x1, y1, width, height)) {
            dragging = "arraylist";
            dragOffsetX = (double)mouseX - anchorX;
            dragOffsetY = (double)mouseY - anchorY;
            return true;
         }
      }

      Scoreboard scoreboard = ClientManagers.moduleManager.scoreboard;
      if (scoreboard != null && !scoreboard.stick.getValue()) {
         double scale = scoreboard.scale.getValue();
         int lines = 8;
         int textWidth = 90;
         net.minecraft.scoreboard.Scoreboard worldScoreboard = mc.theWorld.getScoreboard();
         if (worldScoreboard != null) {
            ScoreObjective objective = worldScoreboard.getObjectiveInDisplaySlot(1);
            if (objective != null) {
               Collection scores = worldScoreboard.getSortedScores(objective);
               lines = Math.max(1, Math.min(15, scores.size()));
               int maxWidth = mc.fontRendererObj.getStringWidth(objective.getDisplayName());
               int count = 0;
               for (Object obj : scores) {
                  if (count++ >= 15) {
                     break;
                  }

                  Score score = (Score)obj;
                  String line = ScorePlayerTeam.formatPlayerName(worldScoreboard.getPlayersTeam(score.getPlayerName()), score.getPlayerName());
                  maxWidth = Math.max(maxWidth, mc.fontRendererObj.getStringWidth(line));
               }

               textWidth = maxWidth + 5;
            }
         }

         int boxWidth = (int)Math.round((double)textWidth * scale);
         int boxHeight = (int)Math.round((double)((lines + 1) * mc.fontRendererObj.FONT_HEIGHT) * scale);
         double rangeX = Math.max(1.0, (double)sr.getScaledWidth() - (double)boxWidth - 3.0 * scale);
         double rangeY = Math.max(1.0, (double)sr.getScaledHeight() - (double)boxHeight);
         int x1 = (int)Math.round(rangeX * (scoreboard.positionX.getValue() / 100.0));
         int y1 = (int)Math.round(rangeY * (scoreboard.positionY.getValue() / 100.0));
         if (isInside(mouseX, mouseY, x1, y1, boxWidth, boxHeight)) {
            dragging = "scoreboard";
            dragOffsetX = (double)mouseX - (double)x1;
            dragOffsetY = (double)mouseY - (double)y1;
            return true;
         }
      }

      return false;
   }

   public static boolean mouseClickMove(int mouseX, int mouseY) {
      if (dragging == null || mc.theWorld == null || mc.thePlayer == null || ClientManagers.moduleManager == null) {
         return false;
      }

      ScaledResolution sr = new ScaledResolution(mc);
      if ("arraylist".equals(dragging)) {
         ArrayList arrayList = ClientManagers.moduleManager.arrayList;
         if (arrayList != null) {
            double newAnchorX = (double)mouseX - dragOffsetX;
            double newAnchorY = (double)mouseY - dragOffsetY;
            arrayList.setHudXPercent(newAnchorX / (double)sr.getScaledWidth() * 100.0);
            arrayList.setHudYPercent(newAnchorY / (double)sr.getScaledHeight() * 100.0);
         }

         return true;
      }

      if ("scoreboard".equals(dragging)) {
         Scoreboard scoreboard = ClientManagers.moduleManager.scoreboard;
         if (scoreboard != null) {
            double scale = scoreboard.scale.getValue();
            int lines = 8;
            int textWidth = 90;
            net.minecraft.scoreboard.Scoreboard worldScoreboard = mc.theWorld.getScoreboard();
            if (worldScoreboard != null) {
               ScoreObjective objective = worldScoreboard.getObjectiveInDisplaySlot(1);
               if (objective != null) {
                  Collection scores = worldScoreboard.getSortedScores(objective);
                  lines = Math.max(1, Math.min(15, scores.size()));
                  int maxWidth = mc.fontRendererObj.getStringWidth(objective.getDisplayName());
                  int count = 0;
                  for (Object obj : scores) {
                     if (count++ >= 15) {
                        break;
                     }

                     Score score = (Score)obj;
                     String line = ScorePlayerTeam.formatPlayerName(worldScoreboard.getPlayersTeam(score.getPlayerName()), score.getPlayerName());
                     maxWidth = Math.max(maxWidth, mc.fontRendererObj.getStringWidth(line));
                  }

                  textWidth = maxWidth + 5;
               }
            }

            int boxWidth = (int)Math.round((double)textWidth * scale);
            int boxHeight = (int)Math.round((double)((lines + 1) * mc.fontRendererObj.FONT_HEIGHT) * scale);
            double rangeX = Math.max(1.0, (double)sr.getScaledWidth() - (double)boxWidth - 3.0 * scale);
            double rangeY = Math.max(1.0, (double)sr.getScaledHeight() - (double)boxHeight);
            double newX = ((double)mouseX - dragOffsetX) / rangeX * 100.0;
            double newY = ((double)mouseY - dragOffsetY) / rangeY * 100.0;
            newX = Math.max(0.0, Math.min(100.0, newX));
            newY = Math.max(0.0, Math.min(100.0, newY));
            scoreboard.positionX.setValue((double)Math.round(newX * 10.0) / 10.0);
            scoreboard.positionY.setValue((double)Math.round(newY * 10.0) / 10.0);
         }

         return true;
      }

      return false;
   }

   public static void mouseReleased() {
      dragging = null;
   }

   private static boolean isInside(int mouseX, int mouseY, int x1, int y1, int width, int height) {
      return mouseX >= x1 - 2 && mouseX <= x1 + width + 2 && mouseY >= y1 - 2 && mouseY <= y1 + height + 2;
   }
}

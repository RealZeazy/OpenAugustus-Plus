package net.minecraft.client.gui;

import java.util.ArrayList;
import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.modules.render.AntiStrike;
import net.augustus.utils.TextFormatUtil;
import net.minecraft.util.IChatComponent;

/** Shared layout for the vanilla overlay and the scaled TabList module. */
public final class TabListText {
   private final FontRenderer font;
   private final AntiStrike.Replacement mask;

   public TabListText(FontRenderer font) {
      this.font = font;
      this.mask = ClientManagers.moduleManager.antiStrike.tabList;
   }

   public String filter(String text) {
      return font.filterServerText(text, mask);
   }

   public List<String> lines(IChatComponent component, int width) {
      String raw = component.getFormattedText();
      String filtered = filter(raw);
      if ((mask.hide() || ClientManagers.moduleManager.antiStrike.other.hide()) && !raw.equals(filtered)) {
         filtered = removeEmptyLines(raw, filtered);
         if (filtered.isEmpty()) return new ArrayList<>();
      }
      return font.listFormattedStringToWidth(filtered, width);
   }

   private static boolean blank(String text) {
      return TextFormatUtil.stripFormattingCodes(text, (char)167).trim().isEmpty();
   }

   static String removeEmptyLines(String raw, String filtered) {
      String[] before = raw.split("\n", -1);
      String[] after = filtered.split("\n", -1);
      List<String> kept = new ArrayList<>();
      for (int i = 0; i < after.length; i++) {
         if (blank(after[i]) && i < before.length && !blank(before[i])) continue;
         kept.add(after[i]);
      }
      int start = 0, end = kept.size();
      while (start < end && blank(kept.get(start))) start++;
      while (end > start && blank(kept.get(end - 1))) end--;
      return String.join("\n", kept.subList(start, end));
   }

   public int width(String text) {
      return (int)Math.round(font.getStringWidthFloat(text));
   }

   public void draw(String text, float x, float y, int color, boolean shadow) {
      // Already masked before measuring. Do not apply the global filter again.
      font.drawStringInternal(text, x, y, color, shadow, false, true, false, 1.0F);
   }
}

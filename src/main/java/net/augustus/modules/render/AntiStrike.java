package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.settings.StringValue;
import net.augustus.settings.TextInputSetting;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.events.EventPacket;
import net.augustus.utils.TextFormatUtil;
import net.augustus.settings.MultiOptionSetting;
import net.augustus.settings.options.AntiStrikeComponentOption;
import net.augustus.events.listeners.PacketListener;
import net.augustus.settings.BooleanValue;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S02PacketChat;
import net.minecraft.network.play.server.S33PacketUpdateSign;
import net.minecraft.network.play.server.S45PacketTitle;

public class AntiStrike extends Module implements PacketListener {
   public final MultiOptionSetting componentsToHide;
   public final BooleanValue replaceServerName;
   public final BooleanValue removeColorCodes;
   public final BooleanValue useAdvancedFilter;
   private String scoreboardTitleServerIp;
   private String scoreboardLineServerIp;
   private String scoreboardTitleServerName;
   private String scoreboardLineServerName;
   public static final Pattern DOMAIN_PATTERN = Pattern.compile("(?:\\b[a-zA-Z0-9\\p{L}_-]+(?:\\.[a-zA-Z0-9\\p{L}_-]+)*\\.[a-zA-Z\\p{L}]{2,}\\b)", 64);
   public static final Pattern COLOR_CODE_PATTERN = Pattern.compile("(?:§(?:[0-9]|a|b|c|d|e|f|k|l|m|n|o|r|)|)*", 66);
   public final Replacement chat;
   public final Replacement scoreboard;
   public final Replacement tabList;
   public final Replacement tooltip;
   public final Replacement other;

   public final class Replacement {
      private final StringValue mode;
      private final TextInputSetting address;
      private final TextInputSetting name;

      Replacement(String section) {
         mode = (StringValue)new StringValue(AntiStrike.this, section + " Mode", "Default",
            new String[]{"Default", "Custom", "Hide"}).withVisibility(() -> replaceServerName.getValue());
         address = (TextInputSetting)new TextInputSetting(AntiStrike.this, section + " Server IP", "Augustus.top")
            .withVisibility(this::custom);
         name = (TextInputSetting)new TextInputSetting(AntiStrike.this, section + " Server Name", "Augustus")
            .withVisibility(this::custom);
      }

      private boolean custom() {
         return replaceServerName.getValue() && "Custom".equals(mode.getSelectedValue());
      }

      public boolean hide() {
         return active() && "Hide".equals(mode.getSelectedValue());
      }

      public String address() {
         return hide() ? "" : custom() ? address.getValue() : "Augustus.top";
      }

      public String name() {
         return hide() ? "" : custom() ? name.getValue() : "Augustus";
      }
   }

   public boolean active() {
      return isToggled() && replaceServerName.getValue();
   }


   public AntiStrike() {
       super("AntiStrike", "GegenStrike", new Color(82, 119, 222), Categorys.RENDER);
      this.componentsToHide = new MultiOptionSetting(this, "Components to hide", AntiStrikeComponentOption.values());
      this.replaceServerName = new BooleanValue(this, "Replace server name", true);
      this.chat = new Replacement("Chat");
      this.scoreboard = new Replacement("Scoreboard");
      this.tabList = new Replacement("Tablist");
      this.tooltip = new Replacement("Tooltip");
      this.other = new Replacement("Other");
      this.removeColorCodes = new BooleanValue(this, "Remove color codes", false);
      this.useAdvancedFilter = new BooleanValue(this, "Use advanced filter", false);
      this.scoreboardTitleServerIp = "";
      this.scoreboardLineServerIp = "";
      this.scoreboardTitleServerName = "";
      this.scoreboardLineServerName = "";
   }

   public void onEnable() {
      this.sendChatMessage2("Please rejoin the server for full Protection");
   }

   public void onDisable() {
   }

   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)26);
   }

   public void onPacket(EventPacket event) {
      Packet packet = event.getPacket();
      if (packet instanceof S45PacketTitle && AntiStrikeComponentOption.TITLE.isSelected()) {
         event.cancel();
      }

      if (packet instanceof S02PacketChat && this.shouldHideChat()) {
         S02PacketChat packet2 = (S02PacketChat)packet;
         event.cancel();
         if (packet2.getType() == 2) {
            event.cancel();
         }
      }

      if (packet instanceof S33PacketUpdateSign && AntiStrikeComponentOption.SIGNS.isSelected()) {
         event.cancel();
      }
   }

   public static String findDomain(String text) {
      Matcher m = DOMAIN_PATTERN.matcher(TextFormatUtil.stripFormattingCodes(text, (char)167));
      return m.find() ? m.group() : "";
   }

   public void updateScoreboardTitleServer(String str) {
      this.scoreboardTitleServerIp = str;
      this.scoreboardTitleServerName = str.isEmpty() ? "" : TextFormatUtil.findLongestString(str.split("\\."));
   }


   public String getScoreboardTitleServerIp() {
      return this.scoreboardTitleServerIp;
   }

   public String getScoreboardLineServerIp() {
      return this.scoreboardLineServerIp;
   }

   public String getScoreboardTitleServerName() {
      return this.scoreboardTitleServerName;
   }

   public String getScoreboardLineServerName() {
      return this.scoreboardLineServerName;
   }

   public void updateScoreboardLineServer(String str) {
      this.scoreboardLineServerIp = str;
      this.scoreboardLineServerName = str.isEmpty() ? "" : TextFormatUtil.findLongestString(str.split("\\."));
   }


   public boolean shouldHideChat() {
      return AntiStrikeComponentOption.isOptionSelected(AntiStrikeComponentOption.CHAT) && this.isToggled();
   }

   public boolean shouldHideTabList() {
      return AntiStrikeComponentOption.isOptionSelected(AntiStrikeComponentOption.TAB_LIST) && this.isToggled();
   }

   public boolean shouldHideScoreboard() {
      return AntiStrikeComponentOption.isOptionSelected(AntiStrikeComponentOption.SCOREBOARD) && this.isToggled();
   }

   public boolean shouldHideItemNames() {
      return AntiStrikeComponentOption.isOptionSelected(AntiStrikeComponentOption.ITEM_NAMES) && this.isToggled();
   }

   public boolean shouldHidePlayerNameTags() {
      return AntiStrikeComponentOption.isOptionSelected(AntiStrikeComponentOption.PLAYER_NAME_TAGS) && this.isToggled();
   }

   public boolean shouldHideOtherNameTags() {
      return AntiStrikeComponentOption.isOptionSelected(AntiStrikeComponentOption.OTHER_NAME_TAGS) && this.isToggled();
   }

   public boolean shouldHideTooltips() {
      return AntiStrikeComponentOption.isOptionSelected(AntiStrikeComponentOption.TOOL_TIPS) && this.isToggled();
   }

   public boolean shouldHideBooks() {
      return AntiStrikeComponentOption.BOOKS.isSelected() && this.isToggled();
   }

   public boolean shouldHideMaps() {
      return AntiStrikeComponentOption.MAPS.isSelected() && this.isToggled();
   }

   public boolean shouldHideChestNames() {
      return AntiStrikeComponentOption.CHEST_NAMES.isSelected() && this.isToggled();
   }


}

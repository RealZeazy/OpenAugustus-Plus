package net.minecraft.client.gui;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import net.minecraft.util.IChatComponent;

public class ChatLine {
   private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm");
   private final int updateCounterCreated;
   private final IChatComponent lineString;
   private final int chatLineID;
   private final long createdAtMillis;
   private final String timestamp;
   private final String senderName;
   private final boolean showPrefix;

   public IChatComponent getChatComponent() {
      return this.lineString;
   }

   public int getUpdatedCounter() {
      return this.updateCounterCreated;
   }

   public int getChatLineID() {
      return this.chatLineID;
   }

   public long getCreatedAtMillis() {
      return this.createdAtMillis;
   }

   public String getTimestamp() {
      return this.timestamp;
   }

   public String getSenderName() {
      return this.senderName;
   }

   public boolean isShowPrefix() {
      return this.showPrefix;
   }

   public ChatLine(int n, IChatComponent component, int n2) {
      this(n, component, n2, System.currentTimeMillis(), (String)null, true);
   }

   public ChatLine(int n, IChatComponent component, int n2, long createdAtMillis, String senderName) {
      this(n, component, n2, createdAtMillis, senderName, true);
   }

   public ChatLine(int n, IChatComponent component, int n2, long createdAtMillis, String senderName, boolean showPrefix) {
      this.lineString = component;
      this.updateCounterCreated = n;
      this.chatLineID = n2;
      this.createdAtMillis = createdAtMillis;
      this.timestamp = TIME_FORMAT.format(Instant.ofEpochMilli(createdAtMillis).atZone(ZoneId.systemDefault()));
      this.senderName = senderName;
      this.showPrefix = showPrefix;
   }
}

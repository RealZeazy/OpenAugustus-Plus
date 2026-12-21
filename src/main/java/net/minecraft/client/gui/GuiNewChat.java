package net.minecraft.client.gui;

import net.minecraft.entity.player.EntityPlayer;
import net.augustus.utils.render.ShaderRenderPass;
import com.google.common.collect.Lists;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import net.augustus.settings.BlurShadowSettings;
import net.augustus.ClientManagers;
import net.augustus.modules.render.Chat;
import net.augustus.render.RenderUtil;
import net.augustus.utils.render.ColorUtil;
import net.augustus.utils.render.BlurShadowManager;
import net.augustus.Augustus;
import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.AbstractClientPlayer;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.IChatComponent;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.StringUtils;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public class GuiNewChat extends Gui {
   private static final Logger logger = LogManager.getLogger();
   private static final String TIMESTAMP_SAMPLE = "[00:00] ";
   private final Minecraft mc;
   private final List sentMessages = Lists.newArrayList();
   private final List chatLines = Lists.newArrayList();
   private final List drawnChatLines = Lists.newArrayList();
   private int scrollPos;
   private boolean isScrolled;

   public void refreshChat() {
      this.drawnChatLines.clear();
      this.resetScroll();

      for (int i = this.chatLines.size() - 1; i >= 0; i--) {
         ChatLine chatLine = (ChatLine)this.chatLines.get(i);
         this.setChatLine(chatLine.getChatComponent(), chatLine.getChatLineID(), chatLine.getUpdatedCounter(), true, chatLine.getCreatedAtMillis());
      }
   }

   public boolean getChatOpen() {
      return this.mc.currentScreen instanceof GuiChat;
   }

   public void clearChatMessages() {
      if (!ClientManagers.moduleManager.chat.isToggled() || !ClientManagers.moduleManager.chat.noChatLimit.getValue()) {
         this.drawnChatLines.clear();
         this.chatLines.clear();
         this.sentMessages.clear();
      }
   }

   public int getChatHeight() {
      return calculateChatboxHeight(this.getChatOpen() ? this.mc.gameSettings.chatHeightFocused : this.mc.gameSettings.chatHeightUnfocused);
   }

   public void addToSentMessages(String str) {
      if (this.sentMessages.isEmpty() || !((String)this.sentMessages.get(this.sentMessages.size() - 1)).equals(str)) {
         this.sentMessages.add(str);
      }
   }

   public IChatComponent getChatComponent(int n, int n2) {
      if (!this.getChatOpen()) {
         return null;
      } else {
         int scaleFactor = new ScaledResolution(this.mc).getScaleFactor();
         float chatScale = this.getChatScale();
         int n3 = n / scaleFactor - 3;
         int n4 = n2 / scaleFactor - 27;
         n3 = MathHelper.floor_float((float)n3 / chatScale);
         n4 = MathHelper.floor_float((float)n4 / chatScale);
         if (n3 >= 0 && n4 >= 0) {
            int n5 = Math.min(this.getLineCount(), this.drawnChatLines.size());
            int chatRowWidth = MathHelper.floor_float((float)this.getChatWidth() / this.getChatScale()) + this.getRestylePrefixWidth();
            if (n3 <= chatRowWidth && n4 < this.mc.fontRendererObj.FONT_HEIGHT * n5 + n5) {
               int n6 = n4 / this.mc.fontRendererObj.FONT_HEIGHT + this.scrollPos;
               if (n6 >= 0 && n6 < this.drawnChatLines.size()) {
                  ChatLine chatLine = (ChatLine)this.drawnChatLines.get(n6);
                  int lineX = n3 - this.getLinePrefixWidth(chatLine);
                  if (lineX < 0) {
                     return null;
                  }

                  int n7 = 0;

                  for (IChatComponent component : (Iterable<IChatComponent>)(chatLine.getChatComponent())) {
                     if (component instanceof ChatComponentText) {
                        n7 += this.mc
                           .fontRendererObj
                           .getStringWidth(GuiUtilRenderComponents.removeTextColorsIfConfigured(((ChatComponentText)component).getChatComponentText_TextValue(), false));
                        if (n7 > lineX) {
                           return component;
                        }
                     }
                  }
               }

               return null;
            } else {
               return null;
            }
         } else {
            return null;
         }
      }
   }

   public int getScrollPos() {
      return this.scrollPos;
   }

   public synchronized void printChatMessage(IChatComponent component) {
      this.printChatMessageWithOptionalDeletion(component, 0);
   }

   public int getLineCount() {
      return this.getChatHeight() / 9;
   }

   public void printChatMessageWithOptionalDeletion(IChatComponent component, int n) {
      this.setChatLine(component, n, this.mc.ingameGUI.getUpdateCounter(), false, System.currentTimeMillis());
      logger.info("[CHAT] " + component.getUnformattedText());
   }

   public float getChatScale() {
      return this.mc.gameSettings.chatScale;
   }

   public static int calculateChatboxHeight(float f) {
      byte b = 20;
      return MathHelper.floor_float(f * (float)(((short)180) - b) + (float)b);
   }

   public static int calculateChatboxWidth(float f) {
      byte b = 40;
      return MathHelper.floor_float(f * (float)(((short)320) - b) + (float)b);
   }

   public List getDrawnChatLines() {
      return this.drawnChatLines;
   }

   public void resetScroll() {
      this.scrollPos = 0;
      this.isScrolled = false;
   }

   public GuiNewChat(Minecraft mc2) {
      this.mc = mc2;
   }

   public int getChatWidth() {
      return calculateChatboxWidth(this.mc.gameSettings.chatWidth);
   }

   public void scroll(int n) {
      this.scrollPos += n;
      int size = this.drawnChatLines.size();
      if (this.scrollPos > size - this.getLineCount()) {
         this.scrollPos = size - this.getLineCount();
      }

      if (this.scrollPos <= 0) {
         this.scrollPos = 0;
         this.isScrolled = false;
      }
   }

   public void deleteChatLine(int n) {
      Iterator it = this.drawnChatLines.iterator();

      while (it.hasNext()) {
         if (((ChatLine)it.next()).getChatLineID() == n) {
            it.remove();
         }
      }

      it = this.chatLines.iterator();

      while (it.hasNext()) {
         if (((ChatLine)it.next()).getChatLineID() == n) {
            it.remove();
            break;
         }
      }
   }

   private void setChatLine(IChatComponent component, int n, int n2, boolean flag) {
      this.setChatLine(component, n, n2, flag, System.currentTimeMillis());
   }

   private void setChatLine(IChatComponent component, int n, int n2, boolean flag, long createdAtMillis) {
      if (n != 0) {
         this.deleteChatLine(n);
      }

      int wrapWidth = MathHelper.floor_float((float)this.getChatWidth() / this.getChatScale()) - this.getRestylePrefixWidth();
      if (wrapWidth < 20) {
         wrapWidth = 20;
      }

      List list = GuiUtilRenderComponents.splitText(component, wrapWidth, this.mc.fontRendererObj, false, false);
      boolean chatOpen = this.getChatOpen();
      String senderName = this.resolveSenderName(component.getUnformattedText());

      for (int index = 0; index < list.size(); index++) {
         IChatComponent component2 = (IChatComponent)list.get(index);
         if (chatOpen && this.scrollPos > 0) {
            this.isScrolled = true;
            this.scroll(1);
         }

         this.drawnChatLines.add(0, new ChatLine(n2, component2, n, createdAtMillis, senderName, index == 0));
      }

      if (!ClientManagers.moduleManager.chat.isToggled() || !ClientManagers.moduleManager.chat.noChatLimit.getValue()) {
         while (this.drawnChatLines.size() > 100) {
            this.drawnChatLines.remove(this.drawnChatLines.size() - 1);
         }

         if (!flag) {
            this.chatLines.add(0, new ChatLine(n2, component, n, createdAtMillis, senderName, true));

            while (this.chatLines.size() > 100) {
               this.chatLines.remove(this.chatLines.size() - 1);
            }
         }
      }
   }

   public List getSentMessages() {
      return this.sentMessages;
   }

   public void drawChatCustom(int n, boolean flag, boolean flag2, int n2) {
      if (this.mc.gameSettings.chatVisibility != EntityPlayer.EnumChatVisibility.HIDDEN) {
         int lineCount = this.getLineCount();
         int n3 = 0;
         int size = this.drawnChatLines.size();
         float f = this.mc.gameSettings.chatOpacity * 0.9F + 0.1F;
         if (size > 0) {
            boolean flag3;
            if (this.getChatOpen()) {
               flag3 = true;
            } else {
               flag3 = false;
            }

            float chatScale = this.getChatScale();
            int n4 = MathHelper.ceiling_float_int((float)this.getChatWidth() / chatScale);
            int bgWidth = n4 + this.getRestylePrefixWidth();
            boolean showHeads = this.isPlayerHeadsEnabled();
            boolean showTimestamps = this.isTimestampsEnabled();
            boolean animate = this.isAnimationsEnabled();
            GlStateManager.pushMatrix();
            GlStateManager.translate(2.0F, 20.0F, 0.0F);
            GlStateManager.scale(chatScale, chatScale, 1.0F);
            if (flag2 && ClientManagers.moduleManager.chat.isToggled()) {
               BlurShadowManager.enableOneShotPass(ClientManagers.moduleManager.chat.blurShadowSettings.isBlurActive(), ClientManagers.moduleManager.chat.blurShadowSettings.isShadowActive());
               if (n2 == Integer.MIN_VALUE) {
                  n2 = 2130706432;
               }

               int n5 = n2;
               boolean flag4 = flag3;
               BlurShadowManager.submitRenderTask(false, shaderRenderPass -> {
                  this.drawChatBackground(flag4, this.mc.ingameGUI.getUpdateCounter(), f, lineCount, bgWidth, ClientManagers.moduleManager.chat.blurShadowSettings.resolvePassColor(shaderRenderPass, ColorUtil.resolvePassColor(shaderRenderPass, n5)));
               });
            } else if (flag2) {
               this.drawChatBackground(flag3, this.mc.ingameGUI.getUpdateCounter(), f, lineCount, bgWidth, 2130706432);
            }

            if (showHeads) {
               this.drawChatHeads(n, flag3, f, lineCount, animate);
            }

            int n7 = -1;

            boolean drewText = false;
            boolean vanilla = !ClientManagers.moduleManager.chat.isToggled() && !BlurShadowManager.isInRenderPass();
            try (FontRenderer.HudBatch rows = this.mc.fontRendererObj.new HudBatch(vanilla)) {
               for (int i = 0; i + this.scrollPos < this.drawnChatLines.size() && i < lineCount; i++) {
                  ChatLine chatLine = (ChatLine)this.drawnChatLines.get(i + this.scrollPos);
                  if (chatLine != null) {
                     n7++;
                     if (ClientManagers.moduleManager.antiStrike.shouldHideChat()) {
                        if (!chatLine.getChatComponent().getUnformattedText().startsWith("§6[§9" + Augustus.getInstance().getName() + "§6] ")) {
                           n7--;
                           continue;
                        }
                     }

                     int n8 = n - chatLine.getUpdatedCounter();
                     if (n8 < 200 || flag3) {
                        int n9 = this.computeLineAlpha(n8, flag3, f);
                        n9 = this.applyLineAnimationAlpha(n9, n8, animate);
                        n3++;
                        if (n9 > 3) {
                           int n10 = -n7 * 9;
                           int slideOffset = this.getLineSlideOffset(n8, animate);
                           String formattedText = chatLine.getChatComponent().getFormattedText();
                           int textX = slideOffset + (this.hasChatHeadIndent(chatLine) ? 10 : 0);
                           if (chatLine.isShowPrefix()) {
                              if (showTimestamps) {
                                 formattedText = "§7[" + chatLine.getTimestamp() + "] §r" + formattedText;
                              }
                           } else if (showTimestamps) {
                              textX += this.mc.fontRendererObj.getStringWidth(TIMESTAMP_SAMPLE);
                           }

                           rows.draw(formattedText, textX, n10 - 8, 16777215 + (n9 << 24), flag, false);
                           drewText = true;
                        }
                     }
                  }
               }
            }
            if (drewText) {
               GlStateManager.disableAlpha();
               GlStateManager.disableBlend();
            }

            if (flag3) {
               int fontheight = this.mc.fontRendererObj.FONT_HEIGHT;
               GlStateManager.translate(-3.0F, 0.0F, 0.0F);
               int n11 = size * fontheight + size;
               int n12 = n3 * fontheight + n3;
               int n13 = this.scrollPos * n12 / size;
               int n14 = n12 * n12 / n11;
               if (n11 != n12) {
                  int n15 = n13 > 0 ? 170 : 96;
                  int n16 = this.isScrolled ? 13382451 : 3355562;
                  if (flag2) {
                     drawRect(0, -n13, 2, -n13 - n14, n16 + (n15 << 24));
                     drawRect(2, -n13, 1, -n13 - n14, 13421772 + (n15 << 24));
                  }
               }
            }

            GlStateManager.popMatrix();
         } else {
            boolean flag5 = false;
         }
      }
   }

   private void drawChatHeads(int updateCounter, boolean chatOpen, float opacity, int lineCount, boolean animate) {
      int row = -1;
      boolean blendWasEnabled = GlStateManager.isBlendEnabled();
      GlStateManager.enableBlend();
      GlStateManager.tryBlendFuncSeparate(770, 771, 1, 0);
      GlStateManager.enableAlpha();
      GlStateManager.enableTexture2D();

      for (int i = 0; i + this.scrollPos < this.drawnChatLines.size() && i < lineCount; i++) {
         ChatLine chatLine = (ChatLine)this.drawnChatLines.get(i + this.scrollPos);
         if (chatLine == null) {
            continue;
         }

         row++;
         if (ClientManagers.moduleManager.antiStrike.shouldHideChat()) {
            if (!chatLine.getChatComponent().getUnformattedText().startsWith("§6[§9" + Augustus.getInstance().getName() + "§6] ")) {
               row--;
               continue;
            }
         }

         int age = updateCounter - chatLine.getUpdatedCounter();
         if (age >= 200 && !chatOpen) {
            continue;
         }

         String sender = chatLine.getSenderName();
         if (sender == null || !chatLine.isShowPrefix() || !this.isPlayerHeadsEnabled()) {
            continue;
         }

         int alpha = this.applyLineAnimationAlpha(this.computeLineAlpha(age, chatOpen, opacity), age, animate);
         if (alpha <= 3) {
            continue;
         }

         ResourceLocation skin = this.resolveSkin(sender);
         if (skin == null) {
            continue;
         }

         int x = this.getLineSlideOffset(age, animate);
         int y = -row * 9 - 8;
         GlStateManager.color(1.0F, 1.0F, 1.0F, (float)alpha / 255.0F);
         this.mc.getTextureManager().bindTexture(skin);
         drawScaledCustomSizeModalRect(x, y, 8.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
         drawScaledCustomSizeModalRect(x, y, 40.0F, 8.0F, 8, 8, 8, 8, 64.0F, 64.0F);
      }

      GlStateManager.color(1.0F, 1.0F, 1.0F, 1.0F);
      GlStateManager.disableAlpha();
      if (!blendWasEnabled) {
         GlStateManager.disableBlend();
      }
   }

   private int computeLineAlpha(int age, boolean chatOpen, float opacity) {
      int alpha;
      if (chatOpen) {
         alpha = 255;
      } else {
         double d = (double)age / 200.0;
         d = 1.0 - d;
         d *= 10.0;
         d = MathHelper.clamp_double(d, 0.0, 1.0);
         d *= d;
         alpha = (int)(255.0 * d);
      }

      return (int)((float)alpha * opacity);
   }

   private int applyLineAnimationAlpha(int alpha, int age, boolean animate) {
      if (!animate || age < 0 || age >= 6) {
         return alpha;
      } else {
         float progress = (float)age / 6.0F;
         return (int)((float)alpha * (0.35F + 0.65F * progress));
      }
   }

   private int getLineSlideOffset(int age, boolean animate) {
      if (!animate || age < 0 || age >= 6) {
         return 0;
      } else {
         float progress = (float)age / 6.0F;
         float eased = 1.0F - (float)Math.pow((double)(1.0F - progress), 3.0);
         return Math.round(-22.0F * (1.0F - eased));
      }
   }

   private boolean isRestyleActive() {
      Chat chat = ClientManagers.moduleManager.chat;
      return chat != null && chat.isToggled() && !chat.remove.getValue();
   }

   private boolean isTimestampsEnabled() {
      return this.isRestyleActive() && ClientManagers.moduleManager.chat.timestamps.getValue();
   }

   private boolean isPlayerHeadsEnabled() {
      return this.isRestyleActive() && ClientManagers.moduleManager.chat.playerHeads.getValue();
   }

   private boolean isAnimationsEnabled() {
      return this.isRestyleActive() && ClientManagers.moduleManager.chat.animations.getValue();
   }

   private int getRestylePrefixWidth() {
      if (!this.isRestyleActive()) {
         return 0;
      } else {
         int width = 0;
         if (ClientManagers.moduleManager.chat.playerHeads.getValue()) {
            width += 10;
         }

         if (ClientManagers.moduleManager.chat.timestamps.getValue()) {
            width += this.mc.fontRendererObj.getStringWidth(TIMESTAMP_SAMPLE);
         }

         return width;
      }
   }

   private int getLinePrefixWidth(ChatLine chatLine) {
      int width = 0;
      if (this.hasChatHeadIndent(chatLine)) {
         width += 10;
      }

      if (this.isTimestampsEnabled()) {
         width += this.mc.fontRendererObj.getStringWidth(TIMESTAMP_SAMPLE);
      }

      return width;
   }

   private boolean hasChatHeadIndent(ChatLine chatLine) {
      if (!this.isPlayerHeadsEnabled() || chatLine == null) {
         return false;
      }

      String sender = chatLine.getSenderName();
      return sender != null && this.resolveSkin(sender) != null;
   }

   private String resolveSenderName(String text) {
      if (text != null && !text.isEmpty()) {
         String clean = StringUtils.stripControlCodes(text);
         if (clean.isEmpty()) {
            return null;
         }

         String prefix = clean.substring(0, Math.min(clean.length(), 64));
         Set<String> names = new LinkedHashSet();
         if (this.mc.thePlayer != null && this.mc.thePlayer.getName() != null) {
            names.add(this.mc.thePlayer.getName());
         }

         if (this.mc.theWorld != null) {
            for (Object obj : this.mc.theWorld.playerEntities) {
               if (obj instanceof EntityPlayer) {
                  String name = ((EntityPlayer)obj).getName();
                  if (name != null) {
                     names.add(name);
                  }
               }
            }
         }

         if (this.mc.getNetHandler() != null) {
            for (Object obj : this.mc.getNetHandler().getPlayerInfoMap()) {
               if (obj instanceof NetworkPlayerInfo) {
                  NetworkPlayerInfo info = (NetworkPlayerInfo)obj;
                  if (info.getGameProfile() != null && info.getGameProfile().getName() != null) {
                     names.add(info.getGameProfile().getName());
                  }
               }
            }
         }

         String best = null;
         for (String name : names) {
            String cleanName = StringUtils.stripControlCodes(name);
            if (!cleanName.isEmpty() && this.findNameInPrefix(prefix, cleanName) >= 0 && (best == null || cleanName.length() > best.length())) {
               best = cleanName;
            }
         }

         return best;
      } else {
         return null;
      }
   }

   private int findNameInPrefix(String prefix, String name) {
      int from = 0;

      while (true) {
         int index = prefix.indexOf(name, from);
         if (index < 0 || index > 48) {
            return -1;
         }

         int end = index + name.length();
         boolean beforeOk;
         if (index == 0) {
            beforeOk = true;
         } else {
            char before = prefix.charAt(index - 1);
            beforeOk = before == '<' || before == '[' || before == '|' || before == ' ' || before == '(' || before == '>' || before == ':';
         }

         int afterIndex = end;

         while (afterIndex < prefix.length() && prefix.charAt(afterIndex) == ' ') {
            afterIndex++;
         }

         char after = afterIndex < prefix.length() ? prefix.charAt(afterIndex) : '\u0000';
         boolean afterOk = after == '>' || after == ':' || after == '\u00bb' || after == '\u203a' || after == ']' || after == '|';
         if (beforeOk && afterOk) {
            return index;
         }

         from = index + 1;
      }
   }

   private ResourceLocation resolveSkin(String name) {
      if (name != null && this.mc.getNetHandler() != null) {
         NetworkPlayerInfo info = this.mc.getNetHandler().getPlayerInfo(name);
         if (info != null) {
            return info.getLocationSkin();
         }

         if (this.mc.theWorld != null) {
            for (Object obj : this.mc.theWorld.playerEntities) {
               if (obj instanceof AbstractClientPlayer) {
                  AbstractClientPlayer player = (AbstractClientPlayer)obj;
                  if (name.equals(StringUtils.stripControlCodes(player.getName()))) {
                     return player.getLocationSkin();
                  }
               }
            }
         }
      }

      return null;
   }

   public void drawChatBackground(boolean flag, int n, float f, int n2, int n3, int n4) {
      int n5 = -1;
      byte b = 0;
      int n6 = 0;
      int n7 = 0;
      int n8 = 0;

      for (int i = 0; i + this.scrollPos < this.drawnChatLines.size() && i < n2; i++) {
         ChatLine chatLine = (ChatLine)this.drawnChatLines.get(i + this.scrollPos);
         if (chatLine != null) {
            n5++;
            if (ClientManagers.moduleManager.antiStrike.shouldHideChat()) {
               if (!chatLine.getChatComponent().getUnformattedText().startsWith("§6[§9" + Augustus.getInstance().getName() + "§6] ")) {
                  n5--;
                  continue;
               }
            }

            int n9 = n - chatLine.getUpdatedCounter();
            if (n9 < 200 || flag) {
               int n10 = this.computeLineAlpha(n9, flag, f);
               if (n10 > 3) {
                  byte b2 = 0;
                  int n11 = -n5 * 9;
                  if (i == 0) {
                     b = b2;
                     n8 = n11;
                  }

                  n6 = b2 + n3 + 4;
                  n7 = n11 - 9;
               }
            }
         }
      }

      if (n6 != 0) {
         RenderUtil.drawRect3(b, n7, n6, n8, n4);
      }
   }

}

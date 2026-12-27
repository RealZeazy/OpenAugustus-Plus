package net.augustus.commands.impl;

import java.util.HashSet;
import java.util.Set;
import java.util.TreeSet;
import net.augustus.ClientManagers;
import net.augustus.commands.Command;
import net.augustus.modules.misc.MidClick;
import net.augustus.utils.TextFormatUtil;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.client.network.NetworkPlayerInfo;

public class FriendCommand extends Command {

   public void commandAction(String[] strings, String str) {
      if (strings.length == 2 && strings[1].equalsIgnoreCase("list")) {
         this.listFriends();
         return;
      }

      if (strings.length != 3) {
         if (strings.length == 2 && strings[1].equalsIgnoreCase("removeall")) {
            ClientManagers.moduleManager.midClick.clearAllFriends();
            this.sendChat("Removed all friends from your friend list successfully.");
         } else {
            this.sendUsageMessage();
         }
      } else {
         String str3 = strings[2];
         if (!TextFormatUtil.isCleanPlayerName(str3)) {
            this.sendChat("Invalid name");
         } else {
            if (!strings[1].equalsIgnoreCase("add") && !strings[1].equalsIgnoreCase("permaAdd")) {
               if (strings[1].equalsIgnoreCase("remove")) {
                  if (ClientManagers.moduleManager.midClick.friends.contains(str3)) {
                     ClientManagers.moduleManager.midClick.friends.remove(str3);
                     ClientManagers.moduleManager.midClick.removeSavedFriend(str3);
                     this.sendChat("Player §c" + str3 + "§7 successfully removed.");
                  } else {
                     this.sendChat("Player §c" + str3 + "§7 isn't in your friend list.");
                  }
               } else if (strings[1].equalsIgnoreCase("removeall")) {
                  ClientManagers.moduleManager.midClick.clearAllFriends();
                  this.sendChat("Removed all friends from your friend list successfully.");
               } else {
                  this.sendUsageMessage();
               }
            } else {
               if (ClientManagers.moduleManager.midClick.friends.contains(str3)) {
                  this.sendChat("Player §c" + str3 + "§7 is already your friend.");
                  return;
               }


               for (NetworkPlayerInfo networkPlayerInfo : (Iterable<NetworkPlayerInfo>)(mc.thePlayer.sendQueue.getPlayerInfoMap())) {
                  String name = networkPlayerInfo.getGameProfile().getName();
                  if (!name.equals(mc.thePlayer.getGameProfile().getName()) && str3.equals(name)) {
                     ClientManagers.moduleManager.midClick.friends.add(str3);
                     if (strings[1].equalsIgnoreCase("permaAdd")) {
                        ClientManagers.moduleManager.midClick.saveFriend(str3);
                     }

                     this.sendChat("Player §c" + str3 + "§7 successfully added.");
                     return;
                  }
               }

               this.sendChat("Player §c" + str3 + "§7 isn't on the server.");
            }
         }
      }
   }

   private void listFriends() {
      MidClick midClick = ClientManagers.moduleManager.midClick;
      Set<String> permaAdded = new HashSet<>();
      for (Object object : midClick.savedFriendsCache) {
         if (object instanceof String) {
            permaAdded.add((String)object);
         }
      }

      for (Object object : midClick.friends2.getSet()) {
         if (object instanceof String) {
            permaAdded.add((String)object);
         }
      }

      Set<String> allFriends = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
      for (Object object : midClick.friends) {
         if (object instanceof String) {
            allFriends.add((String)object);
         }
      }

      allFriends.addAll(permaAdded);
      if (allFriends.isEmpty()) {
         this.sendChat("§7Your friend list is empty.");
         return;
      }

      StringBuilder builder = new StringBuilder("§7Friends (").append("§c").append(allFriends.size()).append("§7): ");
      boolean first = true;
      for (String name : allFriends) {
         if (!first) {
            builder.append("§7, ");
         }

         builder.append("§c").append(name);
         if (permaAdded.contains(name)) {
            builder.append(" §8(permaAdd)");
         }

         first = false;
      }

      this.sendChat(builder.toString());
   }

   public FriendCommand() {
      super("friend");
   }

   public void sendUsageMessage() {
      this.sendChat("§7" + this.getCommand() + "§7 [§cadd/permaAdd/remove/removeall/list§7] [§2playername§7]");
   }

   public void helpMessage() {
      this.sendChat("§c" + this.getCommand() + "§7 (Add, remove or list friends)");
   }

}

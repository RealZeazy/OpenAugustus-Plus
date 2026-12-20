package net.augustus.commands.impl;

import net.augustus.Augustus;
import net.augustus.commands.Command;
import net.augustus.modules.FeatureBase;
import net.augustus.modules.Module;
import org.lwjgl.input.Keyboard;

public class BindCommand extends Command {

   public void sendUsageMessage() {
      this.sendChat("§7" + this.getCommand() + " [§cModule§7] [§2Key§7] §7or §c" + this.getCommand() + " list §7/ §cnone");
   }

   public BindCommand() {
      super("bind");
   }

   public void helpMessage() {
      this.sendChat("§c" + this.getCommand() + "§7 (Binds a module to a key)");
   }

   public void commandAction(String[] strings, String str) {
      if (strings.length >= 2) {
         String action = strings[1].toLowerCase();
         if (action.equals("list") || action.equals("binds")) {
            BindsCommand.listAllBinds(this);
            return;
         }

         if (action.equals("none") || action.equals("clear") || action.equals("reset")) {
            BindsCommand.clearAllBinds(this);
            return;
         }
      }

      if (strings.length >= 3) {
         Integer mouseButton = parseMouseButton(strings[2]);
         for (Module module : (Iterable<Module>)(Augustus.getInstance().getModuleManager().getModules())) {
            if (strings[1].equalsIgnoreCase(((FeatureBase)module).getName())) {
               if (mouseButton != null) {
                  this.bindModuleKey(mouseButton + 10000, module, "Mouse" + mouseButton);
                  return;
               }

               for (int i = 0; i < Keyboard.KEYBOARD_SIZE; i++) {
                  String keyName = Keyboard.getKeyName(i);
                  if (keyName != null && keyName.equalsIgnoreCase(strings[2])) {
                     this.bindModuleKey(i, module, strings[2].toUpperCase());
                     return;
                  }
               }

               try {
                  int keyCode = Integer.parseInt(strings[2]);
                  if (keyCode >= 0 && keyCode < Keyboard.KEYBOARD_SIZE) {
                     this.bindModuleKey(keyCode, module, BindsCommand.getKeyName(keyCode));
                     return;
                  }
               } catch (NumberFormatException ignored) {
               }
            }
         }
      }

      this.sendUsageMessage();
   }

   private static Integer parseMouseButton(String str) {
      String lower = str.toLowerCase();
      if (!lower.startsWith("mouse")) {
         return null;
      }

      try {
         int button = Integer.parseInt(lower.substring("mouse".length()));
         return button >= 0 ? button : null;
      } catch (NumberFormatException e) {
         return null;
      }
   }

   private void bindModuleKey(int n, Module module, String str) {
      module.setKeyCode(n);
      this.sendChat("§c" + ((FeatureBase)module).getName() + " §7bound to §2" + str.toUpperCase());
   }

}

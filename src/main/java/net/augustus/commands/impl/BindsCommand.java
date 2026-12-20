package net.augustus.commands.impl;

import java.util.ArrayList;
import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.commands.Command;
import net.augustus.modules.Module;
import net.augustus.settings.KeybindSetting;
import net.augustus.settings.SettingGroup;
import org.lwjgl.input.Keyboard;
import org.lwjgl.input.Mouse;

public class BindsCommand extends Command {

   public BindsCommand() {
      super("binds");
   }

   public void helpMessage() {
      this.sendChat("§c" + this.getCommand() + "§7 (See all bound modules)");
   }

   public void commandAction(String[] strings, String str) {
      if (strings.length >= 2) {
         String action = strings[1].toLowerCase();
         if (action.equals("none") || action.equals("clear") || action.equals("reset")) {
            clearAllBinds(this);
            return;
         }

         if (action.equals("all")) {
            if (strings.length >= 3 && strings[2].toLowerCase().equals("none")) {
               clearAllBinds(this);
            } else {
               listAllBinds(this);
            }

            return;
         }
      }

      listAllBinds(this);
   }

   public static void listAllBinds(Command command) {
      int count = 0;

      for (Module module : (Iterable<Module>)ClientManagers.moduleManager.getModules()) {
         int keyCode = module.getStoredKeyCode();
         if (keyCode > 0) {
            command.sendChat("§c" + module.getName2() + "§7 bound to §2" + getKeyName(keyCode));
            count++;
         }
      }

      for (Module module : (Iterable<Module>)ClientManagers.moduleManager.getModules()) {
         for (KeybindSetting keybind : collectKeybindSettings(module)) {
            int keyCode = keybind.getKeyCode();
            if (keyCode > 0) {
               command.sendChat("§c" + module.getName2() + " §7> §c" + keybind.getDisplayName() + "§7 bound to §2" + getKeyName(keyCode));
               count++;
            }
         }
      }

      if (count == 0) {
         command.sendChat("§cNo binds are set");
      } else {
         command.sendChat("§7" + count + " bind" + (count == 1 ? "" : "s") + " set");
      }
   }

   public static void clearAllBinds(Command command) {
      int cleared = 0;

      for (Module module : (Iterable<Module>)ClientManagers.moduleManager.getModules()) {
         int storedKey = module.getStoredKeyCode();
         if (storedKey != 0) {
            module.setKeyCode(0);
            cleared++;
         }

         for (KeybindSetting keybind : collectKeybindSettings(module)) {
            if (keybind.getKeyCode() != 0) {
               keybind.setKeyCode(0);
               cleared++;
            }
         }
      }

      command.sendChat("§cAll binds cleared §7(" + cleared + " removed)");
   }

   public static String getKeyName(int keyCode) {
      if (keyCode >= 10000) {
         int button = keyCode - 10000;

         try {
            String buttonName = Mouse.getButtonName(button);
            return buttonName != null ? buttonName : "Mouse" + button;
         } catch (Exception e) {
            return "Mouse" + button;
         }
      } else {
         String keyName = Keyboard.getKeyName(keyCode);
         return keyName != null ? keyName : "Key" + keyCode;
      }
   }

   private static List<KeybindSetting> collectKeybindSettings(Module module) {
      List<KeybindSetting> result = new ArrayList<>();
      collectKeybindSettings(module.getSettings(), result);
      return result;
   }

   private static void collectKeybindSettings(List settings, List<KeybindSetting> result) {
      for (Object obj : settings) {
         if (obj instanceof SettingGroup) {
            collectKeybindSettings(((SettingGroup)obj).getChildren(), result);
         } else if (obj instanceof KeybindSetting) {
            result.add((KeybindSetting)obj);
         }
      }
   }
}

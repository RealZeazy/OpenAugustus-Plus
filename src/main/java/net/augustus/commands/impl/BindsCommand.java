package net.augustus.commands.impl;

import net.augustus.ClientManagers;
import net.augustus.commands.Command;
import net.augustus.modules.Module;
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
      this.listBinds();
   }

   public void listBinds() {
      int count = 0;

      for (Module module : (Iterable<Module>)(ClientManagers.moduleManager.getModules())) {
         int keyCode = module.getKeyCode();
         if (keyCode > 0) {
            String keyName;
            if (keyCode >= 10000) {
               keyName = Mouse.getButtonName(keyCode - 10000);
            } else {
               keyName = Keyboard.getKeyName(keyCode);
            }
            if (keyName == null) {
               keyName = "Key " + keyCode;
            }

            this.sendChat("§c" + module.getName2() + "§7 bound to §2" + keyName);
            count++;
         }
      }

      if (count == 0) {
         this.sendChat("§7No keybinds are set.");
      }
   }

}

package net.augustus.commands;

import net.augustus.Augustus;
import net.augustus.commands.impl.*;
import net.augustus.config.ConfigManager;
import net.augustus.utils.ChatUtil;
import net.augustus.events.EventChat;
import net.augustus.events.EventManager;
import net.augustus.events.listeners.ChatListener;
import java.util.ArrayList;
import java.util.List;

public class CommandManager implements ChatListener {
   public final AlertCommand alertCommand;
   private final List<Command> commands = new ArrayList<>();

   public CommandManager() {
      EventManager.getEventBus().subscribe(5, this);
      this.commands.add(new BindCommand());
      this.commands.add(new BindsCommand());
      this.commands.add(new HelpCommand());
      this.commands.add(new IgnCommand());
      this.commands.add(new ToggleCommand());
      this.commands.add(new FuckerCommand());
      this.commands.add(new ClickerCommand());
      this.commands.add(new ArrayListSuffixCommand());
      this.commands.add(new KillMessageCommand());
      this.commands.add(new FriendCommand());
      this.commands.add(new VClipCommand());
      this.commands.add(new HClipCommand());
      this.commands.add(new PathFinderCommand());
      this.commands.add(new ClientSpooferCommand());
      this.commands.add(new SpammerCommand());
      this.commands.add(new MotionModifierCommand());
      this.commands.add(new AutoRegisterCommand());
      this.commands.add(new GcCommand());
      this.commands.add(new CrashCommand());
      this.commands.add(new DeathMessageCommand());
      this.commands.add(this.alertCommand = new AlertCommand());
      this.commands.add(new PanicCommand());
      this.commands.add(new ResetBindsCommand());
      this.commands.add(new IRCChatCommand());
      this.commands.add(new CustomSkinCommand());
   }

   public void onChat(EventChat event) {
      String message = event.getMessage();
      String prefix = Augustus.getInstance().getModuleManager().clientSettings.commandPrefixes.getSelectedValue();
      if (message == null || message.length() <= 1) {
         return;
      }

      String commandName;
      if (prefix != null && !prefix.isEmpty() && message.startsWith(prefix) && message.length() > prefix.length()) {
         commandName = message.substring(prefix.length(), message.indexOf(' ') > 0 ? message.indexOf(' ') : message.length());
      } else if (message.startsWith(".") && message.length() > 1) {
         // Keep the default dot prefix working for configs that use a custom prefix.
         commandName = message.substring(1, message.indexOf(' ') > 0 ? message.indexOf(' ') : message.length());
      } else {
         return;
      }

      // Cancel before running: a command that throws must never leak into public chat.
      event.cancel();
      String[] strings = message.split(" ");

      for (Command command : this.getCommands()) {
         if (commandName.equalsIgnoreCase(command.command)) {
            try {
               command.commandAction(strings, message);
            } catch (Exception e) {
               e.printStackTrace();
               ChatUtil.sendChat3("\u00a7cCommand failed: " + strings[0] + " (" + e.getClass().getSimpleName() + ")");
            }

            Augustus.getInstance().getConfigManager().snapshotAll();
            return;
         }
      }
   }

   public List<Command> getCommands() {
      return this.commands;
   }
}

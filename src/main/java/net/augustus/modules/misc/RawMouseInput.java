package net.augustus.modules.misc;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import org.lwjgl.input.Mouse;

public class RawMouseInput extends Module {
   private static volatile boolean active = false;

   public RawMouseInput() {
       super("RawMouseInput", "RohMausEingabe", new Color(255, 211, 99), Categorys.MISC);
   }

   public void onEnable() {
      setActive(true);
   }

   public void onDisable() {
      setActive(false);
   }

   public void updateEventSubscriptions() {
   }

   public static synchronized boolean isActive() {
      return active;
   }

   public static void setActive(boolean flag) {
      active = flag;
      Mouse.setRawInput(flag);
   }

}

package net.augustus.utils;

import net.augustus.modules.misc.RawMouseInput;
import net.minecraft.util.MouseHelper;
import org.lwjgl.input.Mouse;

public class RawMouseHelper extends MouseHelper {
   @Override
   public void grabMouseCursor() {
      Mouse.setRawInput(RawMouseInput.isActive());
      super.grabMouseCursor();
   }
}

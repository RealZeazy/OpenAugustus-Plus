package net.augustus.utils;

import net.augustus.utils.input.RawMouseInputThread;
import net.augustus.modules.misc.RawMouseInput;
import net.minecraft.util.MouseHelper;

public class RawMouseHelper extends MouseHelper {

   @Override
   public void grabMouseCursor() {
      super.grabMouseCursor();
      RawMouseInputThread.clearDeltas();
   }

   @Override
   public void mouseXYChange() {
      if (!RawMouseInput.isActive() || !RawMouseInputThread.INSTANCE.isRawInputAvailable()) {
         super.mouseXYChange();
         RawMouseInputThread.clearDeltas();
      } else {
         this.deltaX = RawMouseInputThread.consumeDeltaX();
         this.deltaY = -RawMouseInputThread.consumeDeltaY();
      }
   }

   @Override
   public void resetMouseDelta() {
      super.resetMouseDelta();
      RawMouseInputThread.clearDeltas();
   }

}

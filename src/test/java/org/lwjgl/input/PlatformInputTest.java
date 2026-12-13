package org.lwjgl.input;

import org.lwjgl.Sys;

import static org.lwjgl.glfw.GLFW.*;

public final class PlatformInputTest {
   private static void check(boolean ok, String message) {
      if (!ok) throw new AssertionError(message);
   }

   @org.junit.Test
   public void verifyInput() {
      main(new String[0]);
   }

   public static void main(String[] args) {
      Keyboard.detach();
      Mouse.detach();
      testKeyboard();
      testMouse();
      check(Sys.getTimerResolution() > 0 && Sys.getTime() <= Sys.getTime(), "Monotonic clock");
      Keyboard.detach();
      Mouse.detach();
      System.out.println("Platform input OK");
   }

   @org.junit.Test
   public void repeatText() {
      Keyboard.detach();
      try {
         Keyboard.key(GLFW_KEY_E, 18, GLFW_PRESS);
         Keyboard.character('e');
         Keyboard.key(GLFW_KEY_E, 18, GLFW_REPEAT);
         Keyboard.character('e');
         Keyboard.character(0x301);
         Keyboard.key(GLFW_KEY_E, 18, GLFW_RELEASE);
         Keyboard.character('!');
         check(Keyboard.next() && Keyboard.getEventKeyState() && Keyboard.getEventCharacter() == 'e', "Initial text");
         check(Keyboard.next() && Keyboard.getEventKey() == 18 && !Keyboard.getEventKeyState(), "No extra repeated text");
         check(Keyboard.next() && Keyboard.getEventKey() == 0 && Keyboard.getEventCharacter() == '!', "Standalone text");
         check(!Keyboard.next(), "No duplicate input");
         Keyboard.enableRepeatEvents(true);
         Keyboard.key(GLFW_KEY_E, 18, GLFW_PRESS);
         Keyboard.key(GLFW_KEY_E, 18, GLFW_REPEAT);
         Keyboard.character('e');
         Keyboard.character(0x301);
         Keyboard.endPoll();
         Keyboard.character('!');
         check(Keyboard.next() && !Keyboard.isRepeatEvent(), "First press");
         check(Keyboard.next() && Keyboard.isRepeatEvent() && Keyboard.getEventCharacter() == 'e', "Repeated key");
         check(Keyboard.next() && Keyboard.isRepeatEvent() && Keyboard.getEventKey() == 0 && Keyboard.getEventCharacter() == 0x301,
            "Repeated combining mark");
         check(Keyboard.next() && !Keyboard.isRepeatEvent() && Keyboard.getEventCharacter() == '!', "Poll boundary");
      } finally {
         Keyboard.detach();
      }
   }

   @org.junit.Test
   public void fractionalEvents() {
      Mouse.detach();
      try {
         for (int i = 1; i <= 8; i++) {
            Mouse.move(-i * 0.25, -i * 0.5);
            if (i == 5) Mouse.scroll(0.5);
         }
         check(Mouse.getDX() == -2 && Mouse.getDY() == 4, "Polled motion");
         int count = 0, dx = 0, dy = 0;
         while (Mouse.next()) {
            if (Mouse.getEventDWheel() != 0) {
               check(count == 5 && Mouse.getEventDX() == 0 && Mouse.getEventDY() == 0, "Interleaved wheel");
            } else {
               count++;
               dx += Mouse.getEventDX();
               dy += Mouse.getEventDY();
            }
         }
         check(count == 8 && dx == -2 && dy == 4, "Subpixel motion lost from event stream");
      } finally {
         Mouse.detach();
      }
   }

   private static void testKeyboard() {
      check(Keyboard.getKeyIndex("LSHIFT") == 42 && Keyboard.getKeyIndex("NUMPADENTER") == 156, "Stored key IDs");
      check("RCONTROL".equals(Keyboard.getKeyName(157)) && !Keyboard.isKeyDown(-1) && !Keyboard.isKeyDown(256), "Query bounds");
      Keyboard.key(GLFW_KEY_W, 17, GLFW_PRESS);
      Keyboard.character(0x0446);
      Keyboard.key(GLFW_KEY_W, 17, GLFW_REPEAT);
      Keyboard.character(0x0446);
      Keyboard.endPoll();
      check(Keyboard.isKeyDown(17) && Keyboard.next() && Keyboard.getEventKeyState(), "W pressed");
      check(Keyboard.getEventKey() == 17 && Keyboard.getEventCharacter() == '\u0446', "One translated W");
      check(!Keyboard.next(), "Repeat suppressed with its character");
      Keyboard.enableRepeatEvents(true);
      Keyboard.key(GLFW_KEY_W, 17, GLFW_REPEAT);
      Keyboard.character('W');
      Keyboard.key(GLFW_KEY_LEFT_SHIFT, 42, GLFW_PRESS);
      Keyboard.releaseAll();
      Keyboard.key(GLFW_KEY_W, 17, GLFW_RELEASE);
      check(!Keyboard.isKeyDown(17) && !Keyboard.isKeyDown(42), "Focus reset");
      check(Keyboard.next() && Keyboard.isRepeatEvent() && Keyboard.getEventCharacter() == 'W', "Repeat preserved");
      check(Keyboard.next() && Keyboard.getEventKey() == 42 && Keyboard.getEventCharacter() == 0, "Modifier without text");
      check(Keyboard.next() && !Keyboard.getEventKeyState() && Keyboard.getEventKey() == 17, "W released");
      check(Keyboard.next() && !Keyboard.getEventKeyState() && Keyboard.getEventKey() == 42, "Shift released");
      check(!Keyboard.next(), "No duplicate GLFW release");
      Keyboard.character(0x1F431);
      check(Keyboard.next() && Keyboard.getEventKey() == 0 && Character.isHighSurrogate(Keyboard.getEventCharacter()), "High surrogate");
      check(Keyboard.next() && Character.isLowSurrogate(Keyboard.getEventCharacter()), "Low surrogate");
      Keyboard.key(GLFW_KEY_ENTER, 28, GLFW_PRESS);
      check(Keyboard.next() && Keyboard.getEventKey() == 28 && Keyboard.getEventCharacter() == '\r', "Return key");
      Keyboard.detach();
      check(!Keyboard.next() && !Keyboard.areRepeatEventsEnabled() && !Keyboard.isKeyDown(28), "No stale input");
   }

   private static void testMouse() {
      check(Mouse.pixel(320.5, 640, 1280) == 641, "HiDPI");
      check(Mouse.pixel(-1, 640, 1280) == 0 && Mouse.pixel(640, 640, 1280) == 1279, "Coordinate bounds");
      Mouse.move(1.75, -1.5);
      check(Mouse.getDX() == 1 && Mouse.getDY() == 1, "Relative position");
      Mouse.move(2.0, -2.0);
      check(Mouse.getDX() == 1 && Mouse.getDY() == 1, "Fractional deltas");
      check(Mouse.getDX() == 0 && Mouse.getDY() == 0, "Read clears integer part");
      check(Mouse.next() && Mouse.next() && !Mouse.next(), "Move count");
      Mouse.button(0, true);
      Mouse.scroll(1.25);
      Mouse.scroll(-0.25);
      Mouse.button(0, false);
      check(Mouse.next() && Mouse.getEventButtonState() && Mouse.getEventButton() == 0, "Button pressed");
      check(Mouse.next() && Mouse.getEventButton() == -1 && Mouse.getEventDWheel() == 150, "Wheel up");
      check(Mouse.next() && Mouse.getEventDWheel() == -30 && Mouse.getDWheel() == 120 && Mouse.getDWheel() == 0, "Wheel down");
      check(Mouse.next() && !Mouse.getEventButtonState() && Mouse.getEventButton() == 0 && !Mouse.next(), "Button released");
      for (int i = 0; i < 4096; i++) Mouse.button(3, i % 2 == 0);
      for (int i = 0; i < 4096; i++) check(Mouse.next() && Mouse.getEventButtonState() == (i % 2 == 0), "Burst ordering");
      check(!Mouse.isButtonDown(3) && !Mouse.isButtonDown(-1) && !Mouse.next(), "No stuck buttons");
   }
}

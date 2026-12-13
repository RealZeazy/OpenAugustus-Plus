package org.lwjgl.input;

import java.util.ArrayDeque;
import java.util.concurrent.atomic.AtomicIntegerArray;
import org.lwjgl.opengl.Display;
import org.lwjgl.system.Platform;

import static org.lwjgl.glfw.GLFW.*;

public final class Keyboard {
   // Stored key bindings are DirectInput IDs, never GLFW tokens or OS scancodes.
   public static final int KEYBOARD_SIZE = 256;
   public static final int KEY_NONE = 0, KEY_ESCAPE = 1, KEY_1 = 2, KEY_2 = 3;
   public static final int KEY_3 = 4, KEY_4 = 5, KEY_5 = 6, KEY_6 = 7;
   public static final int KEY_7 = 8, KEY_8 = 9, KEY_9 = 10, KEY_0 = 11;
   public static final int KEY_MINUS = 12, KEY_EQUALS = 13, KEY_BACK = 14, KEY_TAB = 15;
   public static final int KEY_Q = 16, KEY_W = 17, KEY_E = 18, KEY_R = 19;
   public static final int KEY_T = 20, KEY_Y = 21, KEY_U = 22, KEY_I = 23;
   public static final int KEY_O = 24, KEY_P = 25, KEY_LBRACKET = 26, KEY_RBRACKET = 27;
   public static final int KEY_RETURN = 28, KEY_LCONTROL = 29, KEY_A = 30, KEY_S = 31;
   public static final int KEY_D = 32, KEY_F = 33, KEY_G = 34, KEY_H = 35;
   public static final int KEY_J = 36, KEY_K = 37, KEY_L = 38, KEY_SEMICOLON = 39;
   public static final int KEY_APOSTROPHE = 40, KEY_GRAVE = 41, KEY_LSHIFT = 42, KEY_BACKSLASH = 43;
   public static final int KEY_Z = 44, KEY_X = 45, KEY_C = 46, KEY_V = 47;
   public static final int KEY_B = 48, KEY_N = 49, KEY_M = 50, KEY_COMMA = 51;
   public static final int KEY_PERIOD = 52, KEY_SLASH = 53, KEY_RSHIFT = 54, KEY_MULTIPLY = 55;
   public static final int KEY_LMENU = 56, KEY_SPACE = 57, KEY_CAPITAL = 58, KEY_F1 = 59;
   public static final int KEY_F2 = 60, KEY_F3 = 61, KEY_F4 = 62, KEY_F5 = 63;
   public static final int KEY_F6 = 64, KEY_F7 = 65, KEY_F8 = 66, KEY_F9 = 67;
   public static final int KEY_F10 = 68, KEY_NUMLOCK = 69, KEY_SCROLL = 70, KEY_NUMPAD7 = 71;
   public static final int KEY_NUMPAD8 = 72, KEY_NUMPAD9 = 73, KEY_SUBTRACT = 74, KEY_NUMPAD4 = 75;
   public static final int KEY_NUMPAD5 = 76, KEY_NUMPAD6 = 77, KEY_ADD = 78, KEY_NUMPAD1 = 79;
   public static final int KEY_NUMPAD2 = 80, KEY_NUMPAD3 = 81, KEY_NUMPAD0 = 82, KEY_DECIMAL = 83;
   public static final int KEY_F11 = 87, KEY_F12 = 88, KEY_F13 = 100, KEY_F14 = 101;
   public static final int KEY_F15 = 102, KEY_F16 = 103, KEY_F17 = 104, KEY_F18 = 105;
   public static final int KEY_KANA = 112, KEY_F19 = 113, KEY_CONVERT = 121, KEY_NOCONVERT = 123;
   public static final int KEY_YEN = 125, KEY_NUMPADEQUALS = 141, KEY_CIRCUMFLEX = 144, KEY_AT = 145;
   public static final int KEY_COLON = 146, KEY_UNDERLINE = 147, KEY_KANJI = 148, KEY_STOP = 149;
   public static final int KEY_AX = 150, KEY_UNLABELED = 151, KEY_NUMPADENTER = 156, KEY_RCONTROL = 157;
   public static final int KEY_SECTION = 167, KEY_NUMPADCOMMA = 179, KEY_DIVIDE = 181, KEY_SYSRQ = 183;
   public static final int KEY_RMENU = 184, KEY_FUNCTION = 196, KEY_PAUSE = 197, KEY_HOME = 199;
   public static final int KEY_UP = 200, KEY_PRIOR = 201, KEY_LEFT = 203, KEY_RIGHT = 205;
   public static final int KEY_END = 207, KEY_DOWN = 208, KEY_NEXT = 209, KEY_INSERT = 210;
   public static final int KEY_DELETE = 211, KEY_CLEAR = 218, KEY_LMETA = 219, KEY_LWIN = 219;
   public static final int KEY_RMETA = 220, KEY_RWIN = 220, KEY_APPS = 221, KEY_POWER = 222;
   public static final int KEY_SLEEP = 223;

   private static final int[] IDS = new int[GLFW_KEY_LAST + 1];
   private static final String[] NAMES = new String[KEYBOARD_SIZE];
   private static final AtomicIntegerArray DOWN = new AtomicIntegerArray(KEYBOARD_SIZE);
   private static final ArrayDeque<Event> events = new ArrayDeque<>();
   private static Event current;
   private static Event pending;
   private static boolean repeatEnabled;
   private static volatile boolean created;

   static {
      NAMES[KEY_NONE] = "NONE";
      bind(GLFW_KEY_ESCAPE, KEY_ESCAPE, "ESCAPE");
      bind(GLFW_KEY_1, KEY_1, "1");
      bind(GLFW_KEY_2, KEY_2, "2");
      bind(GLFW_KEY_3, KEY_3, "3");
      bind(GLFW_KEY_4, KEY_4, "4");
      bind(GLFW_KEY_5, KEY_5, "5");
      bind(GLFW_KEY_6, KEY_6, "6");
      bind(GLFW_KEY_7, KEY_7, "7");
      bind(GLFW_KEY_8, KEY_8, "8");
      bind(GLFW_KEY_9, KEY_9, "9");
      bind(GLFW_KEY_0, KEY_0, "0");
      bind(GLFW_KEY_MINUS, KEY_MINUS, "MINUS");
      bind(GLFW_KEY_EQUAL, KEY_EQUALS, "EQUALS");
      bind(GLFW_KEY_BACKSPACE, KEY_BACK, "BACK");
      bind(GLFW_KEY_TAB, KEY_TAB, "TAB");
      bind(GLFW_KEY_Q, KEY_Q, "Q");
      bind(GLFW_KEY_W, KEY_W, "W");
      bind(GLFW_KEY_E, KEY_E, "E");
      bind(GLFW_KEY_R, KEY_R, "R");
      bind(GLFW_KEY_T, KEY_T, "T");
      bind(GLFW_KEY_Y, KEY_Y, "Y");
      bind(GLFW_KEY_U, KEY_U, "U");
      bind(GLFW_KEY_I, KEY_I, "I");
      bind(GLFW_KEY_O, KEY_O, "O");
      bind(GLFW_KEY_P, KEY_P, "P");
      bind(GLFW_KEY_LEFT_BRACKET, KEY_LBRACKET, "LBRACKET");
      bind(GLFW_KEY_RIGHT_BRACKET, KEY_RBRACKET, "RBRACKET");
      bind(GLFW_KEY_ENTER, KEY_RETURN, "RETURN");
      bind(GLFW_KEY_LEFT_CONTROL, KEY_LCONTROL, "LCONTROL");
      bind(GLFW_KEY_A, KEY_A, "A");
      bind(GLFW_KEY_S, KEY_S, "S");
      bind(GLFW_KEY_D, KEY_D, "D");
      bind(GLFW_KEY_F, KEY_F, "F");
      bind(GLFW_KEY_G, KEY_G, "G");
      bind(GLFW_KEY_H, KEY_H, "H");
      bind(GLFW_KEY_J, KEY_J, "J");
      bind(GLFW_KEY_K, KEY_K, "K");
      bind(GLFW_KEY_L, KEY_L, "L");
      bind(GLFW_KEY_SEMICOLON, KEY_SEMICOLON, "SEMICOLON");
      bind(GLFW_KEY_APOSTROPHE, KEY_APOSTROPHE, "APOSTROPHE");
      bind(GLFW_KEY_GRAVE_ACCENT, KEY_GRAVE, "GRAVE");
      bind(GLFW_KEY_LEFT_SHIFT, KEY_LSHIFT, "LSHIFT");
      bind(GLFW_KEY_BACKSLASH, KEY_BACKSLASH, "BACKSLASH");
      bind(GLFW_KEY_Z, KEY_Z, "Z");
      bind(GLFW_KEY_X, KEY_X, "X");
      bind(GLFW_KEY_C, KEY_C, "C");
      bind(GLFW_KEY_V, KEY_V, "V");
      bind(GLFW_KEY_B, KEY_B, "B");
      bind(GLFW_KEY_N, KEY_N, "N");
      bind(GLFW_KEY_M, KEY_M, "M");
      bind(GLFW_KEY_COMMA, KEY_COMMA, "COMMA");
      bind(GLFW_KEY_PERIOD, KEY_PERIOD, "PERIOD");
      bind(GLFW_KEY_SLASH, KEY_SLASH, "SLASH");
      bind(GLFW_KEY_RIGHT_SHIFT, KEY_RSHIFT, "RSHIFT");
      bind(GLFW_KEY_KP_MULTIPLY, KEY_MULTIPLY, "MULTIPLY");
      bind(GLFW_KEY_LEFT_ALT, KEY_LMENU, "LMENU");
      bind(GLFW_KEY_SPACE, KEY_SPACE, "SPACE");
      bind(GLFW_KEY_CAPS_LOCK, KEY_CAPITAL, "CAPITAL");
      bind(GLFW_KEY_F1, KEY_F1, "F1");
      bind(GLFW_KEY_F2, KEY_F2, "F2");
      bind(GLFW_KEY_F3, KEY_F3, "F3");
      bind(GLFW_KEY_F4, KEY_F4, "F4");
      bind(GLFW_KEY_F5, KEY_F5, "F5");
      bind(GLFW_KEY_F6, KEY_F6, "F6");
      bind(GLFW_KEY_F7, KEY_F7, "F7");
      bind(GLFW_KEY_F8, KEY_F8, "F8");
      bind(GLFW_KEY_F9, KEY_F9, "F9");
      bind(GLFW_KEY_F10, KEY_F10, "F10");
      bind(GLFW_KEY_NUM_LOCK, KEY_NUMLOCK, "NUMLOCK");
      bind(GLFW_KEY_SCROLL_LOCK, KEY_SCROLL, "SCROLL");
      bind(GLFW_KEY_KP_7, KEY_NUMPAD7, "NUMPAD7");
      bind(GLFW_KEY_KP_8, KEY_NUMPAD8, "NUMPAD8");
      bind(GLFW_KEY_KP_9, KEY_NUMPAD9, "NUMPAD9");
      bind(GLFW_KEY_KP_SUBTRACT, KEY_SUBTRACT, "SUBTRACT");
      bind(GLFW_KEY_KP_4, KEY_NUMPAD4, "NUMPAD4");
      bind(GLFW_KEY_KP_5, KEY_NUMPAD5, "NUMPAD5");
      bind(GLFW_KEY_KP_6, KEY_NUMPAD6, "NUMPAD6");
      bind(GLFW_KEY_KP_ADD, KEY_ADD, "ADD");
      bind(GLFW_KEY_KP_1, KEY_NUMPAD1, "NUMPAD1");
      bind(GLFW_KEY_KP_2, KEY_NUMPAD2, "NUMPAD2");
      bind(GLFW_KEY_KP_3, KEY_NUMPAD3, "NUMPAD3");
      bind(GLFW_KEY_KP_0, KEY_NUMPAD0, "NUMPAD0");
      bind(GLFW_KEY_KP_DECIMAL, KEY_DECIMAL, "DECIMAL");
      bind(GLFW_KEY_F11, KEY_F11, "F11");
      bind(GLFW_KEY_F12, KEY_F12, "F12");
      bind(GLFW_KEY_F13, KEY_F13, "F13");
      bind(GLFW_KEY_F14, KEY_F14, "F14");
      bind(GLFW_KEY_F15, KEY_F15, "F15");
      bind(GLFW_KEY_F16, KEY_F16, "F16");
      bind(GLFW_KEY_F17, KEY_F17, "F17");
      bind(GLFW_KEY_F18, KEY_F18, "F18");
      NAMES[KEY_KANA] = "KANA";
      bind(GLFW_KEY_F19, KEY_F19, "F19");
      NAMES[KEY_CONVERT] = "CONVERT";
      NAMES[KEY_NOCONVERT] = "NOCONVERT";
      bind(GLFW_KEY_WORLD_2, KEY_YEN, "YEN");
      bind(GLFW_KEY_KP_EQUAL, KEY_NUMPADEQUALS, "NUMPADEQUALS");
      NAMES[KEY_CIRCUMFLEX] = "CIRCUMFLEX";
      NAMES[KEY_AT] = "AT";
      NAMES[KEY_COLON] = "COLON";
      NAMES[KEY_UNDERLINE] = "UNDERLINE";
      NAMES[KEY_KANJI] = "KANJI";
      NAMES[KEY_STOP] = "STOP";
      NAMES[KEY_AX] = "AX";
      NAMES[KEY_UNLABELED] = "UNLABELED";
      bind(GLFW_KEY_KP_ENTER, KEY_NUMPADENTER, "NUMPADENTER");
      bind(GLFW_KEY_RIGHT_CONTROL, KEY_RCONTROL, "RCONTROL");
      bind(GLFW_KEY_WORLD_1, KEY_SECTION, "SECTION");
      NAMES[KEY_NUMPADCOMMA] = "NUMPADCOMMA";
      bind(GLFW_KEY_KP_DIVIDE, KEY_DIVIDE, "DIVIDE");
      bind(GLFW_KEY_PRINT_SCREEN, KEY_SYSRQ, "SYSRQ");
      bind(GLFW_KEY_RIGHT_ALT, KEY_RMENU, "RMENU");
      NAMES[KEY_FUNCTION] = "FUNCTION";
      bind(GLFW_KEY_PAUSE, KEY_PAUSE, "PAUSE");
      bind(GLFW_KEY_HOME, KEY_HOME, "HOME");
      bind(GLFW_KEY_UP, KEY_UP, "UP");
      bind(GLFW_KEY_PAGE_UP, KEY_PRIOR, "PRIOR");
      bind(GLFW_KEY_LEFT, KEY_LEFT, "LEFT");
      bind(GLFW_KEY_RIGHT, KEY_RIGHT, "RIGHT");
      bind(GLFW_KEY_END, KEY_END, "END");
      bind(GLFW_KEY_DOWN, KEY_DOWN, "DOWN");
      bind(GLFW_KEY_PAGE_DOWN, KEY_NEXT, "NEXT");
      bind(GLFW_KEY_INSERT, KEY_INSERT, "INSERT");
      bind(GLFW_KEY_DELETE, KEY_DELETE, "DELETE");
      NAMES[KEY_CLEAR] = "CLEAR";
      bind(GLFW_KEY_LEFT_SUPER, KEY_LMETA, "LMETA");
      bind(GLFW_KEY_RIGHT_SUPER, KEY_RMETA, "RMETA");
      bind(GLFW_KEY_MENU, KEY_APPS, "APPS");
      NAMES[KEY_POWER] = "POWER";
      NAMES[KEY_SLEEP] = "SLEEP";
   }

   private Keyboard() {
   }

   private static void bind(int glfw, int id, String name) {
      IDS[glfw] = id;
      NAMES[id] = name;
   }

   public static void attach(long handle) {
      // Focus loss already released all keys. Late repeats must not press them again.
      glfwSetKeyCallback(handle, (window, key, scan, action, mods) -> {
         if (Display.isActive()) key(key, scan, action);
      });
      glfwSetCharCallback(handle, (window, codePoint) -> {
         if (Display.isActive()) character(codePoint);
      });
      created = true;
   }

   public static void detach() {
      created = false;
      events.clear();
      pending = current = null;
      repeatEnabled = false;
      for (int i = 0; i < KEYBOARD_SIZE; i++) DOWN.set(i, 0);
   }

   private static int translate(int key, int scan) {
      if (key >= 0 && key < IDS.length) return IDS[key];
      if (Platform.get() == Platform.WINDOWS) {
         int id = (scan & 0x100) == 0 ? scan : (scan & 0x7F) | 0x80;
         if (getKeyName(id) != null) return id;
      }
      return KEY_NONE;
   }

   static void key(int key, int scan, int action) {
      pending = null;
      int id = translate(key, scan);
      if (id == KEY_NONE) return;
      if (action == GLFW_RELEASE) {
         release(id);
         return;
      }
      DOWN.set(id, 1);
      Event event = new Event(id, true, action == GLFW_REPEAT);
      switch (id) {
         case KEY_RETURN:
         case KEY_NUMPADENTER: event.character = '\r'; break;
         case KEY_ESCAPE: event.character = 27; break;
         case KEY_TAB: event.character = '\t'; break;
         case KEY_BACK: event.character = '\b'; break;
         case KEY_DELETE: event.character = 127; break;
         default:
            if ((key >= GLFW_KEY_SPACE && key <= GLFW_KEY_WORLD_2) ||
               (key >= GLFW_KEY_KP_0 && key <= GLFW_KEY_KP_EQUAL)) pending = event;
      }
      events.addLast(event);
   }

   private static void release(int id) {
      if (DOWN.getAndSet(id, 0) != 0) events.addLast(new Event(id, false, false));
   }

   public static void releaseAll() {
      pending = null;
      for (int id = 1; id < KEYBOARD_SIZE; id++) {
         if (isKeyDown(id)) release(id);
      }
   }

   // GLFW delivers text after the physical key, in the user's layout. Keep a single
   // key press and emit any additional UTF-16 units as character-only events.
   static void character(int codePoint) {
      if (!Character.isValidCodePoint(codePoint) || codePoint == 0) return;
      boolean repeat = pending != null && pending.repeat;
      if (Character.isSupplementaryCodePoint(codePoint)) {
         append(Character.highSurrogate(codePoint), repeat);
         append(Character.lowSurrogate(codePoint), repeat);
      } else {
         append((char)codePoint, repeat);
      }
   }

   private static void append(char value, boolean repeat) {
      Event event = pending;
      // One key can produce several code points. Keep its repeat flag until the
      // next key or poll boundary, but only attach the first UTF-16 unit to it.
      if (event == null || event.character != 0) {
         event = new Event(KEY_NONE, false, repeat);
         events.addLast(event);
      }
      event.character = value;
   }

   public static void endPoll() {
      pending = null;
   }

   public static boolean next() {
      pending = null;
      do {
         current = events.pollFirst();
      } while (current != null && current.repeat && !repeatEnabled);
      return current != null;
   }

   public static boolean isKeyDown(int id) {
      return id > 0 && id < KEYBOARD_SIZE && DOWN.get(id) != 0;
   }

   public static String getKeyName(int id) {
      return id >= 0 && id < KEYBOARD_SIZE ? NAMES[id] : null;
   }

   public static int getKeyIndex(String name) {
      if (name != null) {
         for (int i = 1; i < NAMES.length; i++) if (name.equals(NAMES[i])) return i;
      }
      return KEY_NONE;
   }

   public static boolean isCreated() { return created; }
   public static int getEventKey() { return current == null ? KEY_NONE : current.key; }
   public static boolean getEventKeyState() { return current != null && current.down; }
   public static char getEventCharacter() { return current == null ? 0 : current.character; }
   public static boolean isRepeatEvent() { return current != null && current.repeat; }
   public static void enableRepeatEvents(boolean enabled) { repeatEnabled = enabled; }
   public static boolean areRepeatEventsEnabled() { return repeatEnabled; }

   private static final class Event {
      final int key;
      final boolean down;
      final boolean repeat;
      char character;

      Event(int key, boolean down, boolean repeat) {
         this.key = key;
         this.down = down;
         this.repeat = repeat;
      }
   }
}

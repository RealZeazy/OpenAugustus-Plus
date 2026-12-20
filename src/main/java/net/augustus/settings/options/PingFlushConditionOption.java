package net.augustus.settings.options;

import net.augustus.settings.SelectableOption;
import net.augustus.settings.DoubleValue;
import net.augustus.utils.TimeHelper;

public enum PingFlushConditionOption implements SelectableOption {
   STANDING_STILL("StandingStill", true),
   SCAFFOLD_TOGGLED("ScaffoldToggled", true),
   PLACE_BLOCK("PlaceBlocks", true),
   BREAK_BLOCKS("BreakBlocks", true),
   HOLDING_BLOCKS("HoldingBlocks", false),
   USE_ITEM("UseItem", true),
   OPEN_GUI("OpenedGui", true),
   INVENTORY_ACTIONS("InventoryActions", true),
   PLAYER_VELOCITY("PlayerVelocity", false),
   ANY_VELOCITY("AnyVelocity", false),
   EXPLOSION("Explosion", false),
   TELEPORT("Teleport", true),
   TIMER_RANGE("TimerRange", true),
   SPRINT_RESET("SprintReset", false),
   SPLASH_POTION("SplashPotion", false),
   ATTACK("Attack", true),
   PROJECTILE("Projectile", false),
   SLOT_SWITCH("SlotSwitch", false),
   WORLD_CHANGE("WorldChange", false),
   FALL("Fall", false),
   VOID_FALL("VoidFall", false),
   PEARL("Pearl", false),
   FIREBALL("Fireball", false);

   private final String name;
   private boolean selected = true;
   private DoubleValue flushDurationSetting;
   private DoubleValue ignoreFlushConditionSetting;
   private final TimeHelper timeHelper = new TimeHelper();
   private volatile long lastFlushTimeMs = 0L;
   private volatile boolean hasFlushed = false;

   private PingFlushConditionOption(String str, boolean flag) {
      this.name = str;
      this.selected = flag;
   }

   @Override
   public String getName() {
      return this.name;
   }

   @Override
   public boolean isSelected() {
      return this.selected;
   }

   @Override
   public void setSelected(boolean flag) {
      this.selected = flag;
   }

   public static DoubleValue setFlushDurationSetting(PingFlushConditionOption pingFlushConditionOption, DoubleValue stringValue) {
      return pingFlushConditionOption.flushDurationSetting = stringValue;
   }

   public static DoubleValue setIgnoreFlushConditionSetting(PingFlushConditionOption option, DoubleValue setting) {
      return option.ignoreFlushConditionSetting = setting;
   }

   public static TimeHelper getFlushTimer(PingFlushConditionOption pingFlushConditionOption) {
      return pingFlushConditionOption.timeHelper;
   }

   public static boolean isOptionSelected(PingFlushConditionOption pingFlushConditionOption) {
      return pingFlushConditionOption.selected;
   }

   public static DoubleValue getFlushDurationSetting(PingFlushConditionOption pingFlushConditionOption) {
      return pingFlushConditionOption.flushDurationSetting;
   }

   public static DoubleValue getIgnoreFlushConditionSetting(PingFlushConditionOption option) {
      return option.ignoreFlushConditionSetting;
   }

   /**
    * Flushes the given condition unless it is not selected or this same condition is still in its own
    * IgnoreFlushCondition cooldown. Other conditions keep their own independent cooldowns.
    */
   public static boolean tryFlush(PingFlushConditionOption option) {
      if (option == null || !option.selected) {
         return false;
      }

      long now = System.currentTimeMillis();
      if (option.hasFlushed && option.ignoreFlushConditionSetting != null) {
         long ignoreMs = (long)Math.max(0.0, option.ignoreFlushConditionSetting.getValue());
         if (ignoreMs > 0L && now - option.lastFlushTimeMs < ignoreMs) {
            return false;
         }
      }

      return triggerFlush(option, now);
   }

   /**
    * Flushes the condition and skips only this condition's IgnoreFlushCondition cooldown.
    */
   public static boolean tryFlushIgnoringCooldown(PingFlushConditionOption option) {
      if (option == null || !option.selected) {
         return false;
      }

      return triggerFlush(option, System.currentTimeMillis());
   }

   private static boolean triggerFlush(PingFlushConditionOption option, long now) {
      option.timeHelper.reset();
      option.lastFlushTimeMs = now;
      option.hasFlushed = true;
      return true;
   }
}

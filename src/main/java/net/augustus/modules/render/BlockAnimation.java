package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.clickgui.ClickGuiScreen;
import net.augustus.events.listeners.RenderListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.modules.render.helper.BlockingHudElement;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.settings.DoubleValue;
import net.minecraft.client.gui.ScaledResolution;

public class BlockAnimation extends Module implements RenderListener {
   public final StringValue blockAnimations;
   public final DoubleValue height;
   public final BooleanValue fakeBlock;
   public final BooleanValue onlyWhileKillAura;
   public final DoubleValue speed;
   private final SettingGroup hudGroup;
   public final BooleanValue blockingHud;
   public final DoubleValue blockingHudX;
   public final DoubleValue blockingHudY;
   private final BooleanValue blockingHudBackground;
   private final ColorSetting blockingHudBackgroundColor;
   private final ColorSetting blockingHudTextColor;
   private final BooleanValue blockingHudShadow;
   private final DoubleValue blockingHudScale;
   private final DoubleValue blockingHudPadding;
   private final BlockingHudElement blockingHudElement;

   public BlockAnimation() {
       super("BlockAnimation", "BlockAnimation", new Color(136, 29, 163), Categorys.RENDER);
      this.blockAnimations = new StringValue(
         this,
         "BlockAnimations",
         "Minimalistic",
         new String[]{"None", "1.7", "Wiggle", "Minimalistic", "Swong", "Jello", "Exhibition", "Exhibition2", "Forward", "Jigsaw", "Violence", "Sigma", "Spin"}
      );
      this.height = new DoubleValue(this, "Height", 0.1, -0.5, 1.5, 3);
      this.fakeBlock = new BooleanValue(this, "FakeBlock", false);
      BooleanValue booleanValue = new BooleanValue(this, "OnlyWhileKillAura", false);
      BooleanValue fakeBlock2 = this.fakeBlock;
      this.fakeBlock.getClass();
      this.onlyWhileKillAura = (BooleanValue)booleanValue.withVisibility(() -> fakeBlock2.getValue());
      this.speed = new DoubleValue(this, "Speed", 1.0, 0.1, 3.0, 3);
      this.hudGroup = new SettingGroup(this, "Hud", true);
      this.hudGroup.withDisplayName("HUD");
      this.blockingHud = (BooleanValue)new BooleanValue(this, "BlockingHUD", false, this.hudGroup).withDisplayName("Blocking HUD");
      this.blockingHudX = new DoubleValue(this, "BlockingHUDX", 2.0, 0.0, 100.0, 2, this.hudGroup)
         .named("HUD X")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudY = new DoubleValue(this, "BlockingHUDY", 20.0, 0.0, 100.0, 2, this.hudGroup)
         .named("HUD Y")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudBackground = (BooleanValue)new BooleanValue(this, "BlockingHUDBackground", true, this.hudGroup)
         .withDisplayName("HUD background")
         .withVisibility(() -> this.blockingHud.getValue());
      this.blockingHudBackgroundColor = (ColorSetting)new ColorSetting(this, "BlockingHUDBackgroundColor", new Color(0, 0, 0, 120), this.hudGroup)
         .withDisplayName("HUD background color")
         .withVisibility(() -> this.blockingHud.getValue() && this.blockingHudBackground.getValue());
      this.blockingHudTextColor = (ColorSetting)new ColorSetting(this, "BlockingHUDTextColor", this.getColor(), this.hudGroup)
         .withDisplayName("HUD text color")
         .withVisibility(() -> this.blockingHud.getValue());
      this.blockingHudShadow = (BooleanValue)new BooleanValue(this, "BlockingHUDShadow", true, this.hudGroup)
         .withDisplayName("HUD shadow")
         .withVisibility(() -> this.blockingHud.getValue());
      this.blockingHudScale = new DoubleValue(this, "BlockingHUDScale", 1.0, 0.5, 3.0, 2, this.hudGroup)
         .named("HUD scale")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudPadding = new DoubleValue(this, "BlockingHUDPadding", 2.0, 0.0, 10.0, 1, this.hudGroup)
         .named("HUD padding")
         .visibleWhen(() -> this.blockingHud.getValue());
      this.blockingHudElement = new BlockingHudElement(
         this,
         this.blockingHud,
         this.blockingHudX,
         this.blockingHudY,
         this.blockingHudBackground,
         this.blockingHudBackgroundColor,
         this.blockingHudTextColor,
         this.blockingHudShadow,
         this.blockingHudScale,
         this.blockingHudPadding
      );
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)32);
   }

   @Override
   public void onRender(float f, ScaledResolution sr) {
      if (!(mc.currentScreen instanceof ClickGuiScreen)) {
         this.blockingHudElement.renderInGame(sr);
      }
   }
}

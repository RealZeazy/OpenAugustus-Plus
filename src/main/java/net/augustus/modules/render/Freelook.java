package net.augustus.modules.render;

import java.awt.Color;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.utils.LicenseTimestampStore;
import net.augustus.events.EventOrientCamera;
import net.augustus.events.listeners.MouseMoveListener;
import net.augustus.events.EventPlayerView;
import net.augustus.ClientManagers;
import net.augustus.events.listeners.PlayerViewListener;
import net.augustus.events.EventMouseMove;
import net.augustus.events.listeners.OrientCameraListener;
import net.augustus.Augustus;
import net.augustus.settings.BooleanValue;
import net.minecraft.util.MathHelper;

public class Freelook extends Module implements OrientCameraListener, MouseMoveListener, PlayerViewListener {
   private final BooleanValue thirdPerson;
   private final BooleanValue disableItInFistPerson;
   private final BooleanValue rotateNametags;
   private final BooleanValue onlyWhenKillaura;
   private float cameraYaw;
   private float prevCameraYaw;
   private float cameraPitch;
   private float prevCameraPitch;
   private int savedThirdPersonView;
   private boolean conditionActive;

   public Freelook() {
       super("Freelook", "FreiesSchauen", new Color(152, 245, 167), Categorys.RENDER);
      this.thirdPerson = new BooleanValue(this, "ThirdPerson", true);
      this.disableItInFistPerson = new BooleanValue(this, "DisableItInFistPerson", true);
      this.rotateNametags = new BooleanValue(this, "RotateNametags", true);
      this.onlyWhenKillaura = (BooleanValue)new BooleanValue(this, "OnlyWhenKillaura", false)
         .withDisplayName("Only when KillAura");
   }

   public void onEnable() {
      this.savedThirdPersonView = mc.gameSettings.thirdPersonView;
      this.conditionActive = false;
      if (mc.thePlayer != null) {
         this.resetCameraAngles();
         this.syncConditionState();
      }
   }

   public void onDisable() {
      if (this.conditionActive && this.thirdPerson.getValue() && mc.gameSettings != null) {
         mc.gameSettings.thirdPersonView = this.savedThirdPersonView;
      }

      this.conditionActive = false;
   }

   public boolean isCameraLocked() {
      if (!this.isToggled() || mc.thePlayer == null) {
         return false;
      }

      this.syncConditionState();
      return this.conditionActive && (mc.gameSettings.thirdPersonView != 0 || !this.disableItInFistPerson.getValue());
   }

   private boolean isAllowed() {
      if (!this.onlyWhenKillaura.getValue()) {
         return true;
      }

      if (mc.thePlayer == null) {
         return false;
      }

      return ClientManagers.moduleManager.killAura != null
         && ClientManagers.moduleManager.killAura.isToggled()
         && ClientManagers.moduleManager.killAura.isAttackingEnemy();
   }

   private void syncConditionState() {
      if (mc.gameSettings == null) {
         return;
      }

      boolean allowed = this.isAllowed();
      if (!allowed) {
         if (this.conditionActive) {
            this.conditionActive = false;
            if (this.thirdPerson.getValue()) {
               mc.gameSettings.thirdPersonView = this.savedThirdPersonView;
            }
         } else {
            this.savedThirdPersonView = mc.gameSettings.thirdPersonView;
         }

         return;
      }

      if (!this.conditionActive) {
         this.conditionActive = true;
         this.savedThirdPersonView = mc.gameSettings.thirdPersonView;
         if (this.thirdPerson.getValue()) {
            mc.gameSettings.thirdPersonView = 1;
         }

         this.resetCameraAngles();
      }
   }

   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)24);
      this.toggleEventSubscription((byte)19);
      this.toggleEventSubscription((byte)63);
   }

   public void onOrientCamera(EventOrientCamera event) {
      this.syncConditionState();
      if (!this.conditionActive) {
         this.resetCameraAngles();
      } else if (mc.gameSettings.thirdPersonView == 0 && this.disableItInFistPerson.getValue()) {
         this.resetCameraAngles();
      } else {
         event.setYaw(this.cameraYaw);
         event.setPitch(this.cameraPitch);
         event.setOverrideRotation(true);
      }
   }

   public void onMouseMove(EventMouseMove event) {
      this.syncConditionState();
      if (!this.conditionActive) {
         return;
      }

      if (mc.gameSettings.thirdPersonView != 0 || !this.disableItInFistPerson.getValue()) {
         if (!ClientManagers.moduleManager.aimAssist.isToggled() && this.isLicenseTimestampValid() && !ClientManagers.moduleManager.aimBot.isToggled()) {
            event.setDeltaX((byte)0);
            event.setDeltaY((byte)0);
         }

         float f = mc.gameSettings.mouseSensitivity * 0.6F + 0.2F;
         float f2 = f * f * f * 8.0F;
         float f3 = (float)mc.mouseHelper.deltaX * f2;
         float f4 = (float)mc.mouseHelper.deltaY * f2;
         if (mc.gameSettings.invertMouse) {
            f4 *= -1.0F;
         }

         this.cameraYaw = (float)((double)this.cameraYaw + (double)f3 * 0.15);
         this.cameraPitch = (float)((double)this.cameraPitch - (double)f4 * 0.15);
         this.cameraPitch = MathHelper.clamp_float(this.cameraPitch, -90.0F, 90.0F);
      }
   }

   public void onPlayerView(EventPlayerView event) {
      if (this.conditionActive && this.rotateNametags.getValue()) {
         float partialTicks = event.getPartialTicks();
         event.setPlayerViewY(this.prevCameraYaw + (this.cameraYaw - this.prevCameraYaw) * partialTicks);
         event.setPlayerViewX(this.prevCameraPitch + (this.cameraPitch - this.prevCameraPitch) * partialTicks);
         this.prevCameraYaw = this.cameraYaw;
         this.prevCameraPitch = this.cameraPitch;
      }
   }

   private void resetCameraAngles() {
      this.cameraYaw = this.prevCameraYaw = Augustus.getInstance().getYawPitchHelper().realYaw;
      this.cameraPitch = this.prevCameraPitch = Augustus.getInstance().getYawPitchHelper().realPitch;
   }

   private boolean isLicenseTimestampValid() {
      byte[] timestampBytes = LicenseTimestampStore.timestampBytes;
      boolean flag = false;
      if (timestampBytes != null) {
         long l = 0L;

         for (int i = 0; i < 8; i++) {
            l <<= 8;
            l |= (long)(timestampBytes[i] & 255);
         }

         long l2 = System.currentTimeMillis() - l;
         String str = "518400000";
         long l3 = 0L;
         int n = 0;
         int length = str.length();

         while (n < length) {
            int n2 = Character.digit(str.charAt(n++), 10);
            l3 *= 10L;
            l3 -= (long)n2;
         }

         l3 = -l3;
         flag = l2 <= l3;
      }

      return flag;
   }

}

package net.augustus.events;

import net.augustus.events.listeners.SoundListener;
import de.florianmichael.dietrichevents2.AbstractEvent;

public class EventSound extends AbstractEvent {
   private double z;
   public static final int ID = 35;
   private double y;
   private String soundName;
   private String replacementSoundName;
   private float replacementPitch = -1.0F;
   private float replacementVolume = -1.0F;
   private boolean cancelled;
   private double x;

   public String getReplacementSoundName() {
      return this.replacementSoundName == null ? this.soundName : this.replacementSoundName;
   }

   public void setReplacementSoundName(String str) {
      this.replacementSoundName = str;
   }

   public boolean hasReplacementPitch() {
      return this.replacementPitch >= 0.0F;
   }

   public float getReplacementPitch() {
      return this.replacementPitch;
   }

   public void setReplacementPitch(float f) {
      this.replacementPitch = f;
   }

   public boolean hasReplacementVolume() {
      return this.replacementVolume >= 0.0F;
   }

   public float getReplacementVolume() {
      return this.replacementVolume;
   }

   public void setReplacementVolume(float f) {
      this.replacementVolume = f;
   }

   public void cancel() {
      this.cancelled = true;
   }

   public boolean isCancelled() {
      return this.cancelled;
   }

   public void setSoundName(String str) {
      this.soundName = str;
   }

   public String getSoundName() {
      return this.soundName;
   }

   public void setY(double d) {
      this.y = d;
   }

   private void reset(double d, double d2, double d3, String str) {
      this.x = d;
      this.y = d2;
      this.z = d3;
      this.soundName = str;
      this.replacementSoundName = null;
      this.replacementPitch = -1.0F;
      this.replacementVolume = -1.0F;
      this.cancelled = false;
   }

   public static void reset(EventSound event, double d, double d2, double d3, String str) {
      event.reset(d, d2, d3, str);
   }

   public void setX(double d) {
      this.x = d;
   }

   @Override
   public void call(Object obj) {
      this.call2((SoundListener)obj);
   }

   public double getY() {
      return this.y;
   }

   public double getX() {
      return this.x;
   }

   public double getZ() {
      return this.z;
   }

   public void setZ(double d) {
      this.z = d;
   }

   public void call2(SoundListener listener) {
      listener.onSound(this);
   }
}

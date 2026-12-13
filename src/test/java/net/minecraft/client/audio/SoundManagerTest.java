package net.minecraft.client.audio;

import net.minecraft.util.ResourceLocation;
import org.junit.Test;

import static org.junit.Assert.assertEquals;

public final class SoundManagerTest {
   private static final class DelayedSound extends MovingSound {
      int updates;

      DelayedSound() {
         super(new ResourceLocation("test", "delayed"));
      }

      @Override
      public void update() {
         updates++;
      }
   }

   @Test
   public void stopBeforeAudioIsReadyDiscardsPendingSounds() {
      SoundManager manager = new SoundManager(null, null);
      DelayedSound before = new DelayedSound();
      DelayedSound after = new DelayedSound();
      manager.playDelayedSound(before, 1);
      manager.stopAllSounds();
      manager.playDelayedSound(after, 2);
      manager.updateAllSounds();
      assertEquals(0, before.updates);
      assertEquals(0, after.updates);
      manager.updateAllSounds();
      assertEquals(1, after.updates);
   }

   @Test
   public void unloadOvertakingLoaderDiscardsPendingSounds() {
      SoundManager manager = new SoundManager(null, null);
      DelayedSound sound = new DelayedSound();
      // Hold the same monitor as the loader until unload has cancelled it.
      synchronized (manager) {
         manager.reloadSoundSystem();
         manager.playDelayedSound(sound, 1);
         manager.unloadSoundSystem();
      }
      manager.updateAllSounds();
      assertEquals(0, sound.updates);
   }
}

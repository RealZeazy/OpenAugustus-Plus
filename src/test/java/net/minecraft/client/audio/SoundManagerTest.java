package net.minecraft.client.audio;

import java.util.ArrayList;
import net.minecraft.util.ResourceLocation;
import org.junit.Test;
import paulscode.sound.CommandObject;

import static org.junit.Assert.assertArrayEquals;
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
   public void listenerWakesWorkerOncePerCompletePose() {
      class ListenerQueue extends SoundManager.SoundSystemStarterThread {
         int wakes;

         ListenerQueue() {
            super(null, null);
         }

         @Override
         protected void init(Class library) {
            this.commandQueue = new ArrayList<>();
         }

         @Override
         public void interruptCommandThread() {
            assertEquals(2, this.commandQueue.size());
            CommandObject position = this.commandQueue.get(0);
            CommandObject orientation = this.commandQueue.get(1);
            assertEquals(CommandObject.SET_LISTENER_POSITION, position.Command);
            assertArrayEquals(new float[]{this.wakes, -2.5F, 3}, position.floatArgs, 0);
            assertEquals(CommandObject.SET_LISTENER_ORIENTATION, orientation.Command);
            assertArrayEquals(new float[]{-1, 0, 0, 0, 1, 0}, orientation.floatArgs, 0);
            this.commandQueue.clear();
            this.wakes++;
         }
      }

      ListenerQueue system = new ListenerQueue();
      system.setListener(0, -2.5F, 3, -1, 0, 0, 0, 1, 0);
      system.setListener(1, -2.5F, 3, -1, 0, 0, 0, 1, 0);
      assertEquals(2, system.wakes);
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

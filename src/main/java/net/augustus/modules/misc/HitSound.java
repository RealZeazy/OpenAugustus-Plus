package net.augustus.modules.misc;

import java.awt.Color;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Map.Entry;
import java.util.concurrent.ThreadLocalRandom;
import net.augustus.ClientManagers;
import net.augustus.events.EventAttackEntity;
import net.augustus.events.EventEntityHurt;
import net.augustus.events.EventLoadWorld;
import net.augustus.events.EventSound;
import net.augustus.events.listeners.AttackEntityListener;
import net.augustus.events.listeners.EntityHurtListener;
import net.augustus.events.listeners.LoadWorldListener;
import net.augustus.events.listeners.SoundListener;
import net.augustus.events.listeners.TickListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.SettingVisibilityCondition;
import net.augustus.settings.StringValue;
import net.augustus.settings.TextLabelSetting;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

public class HitSound extends Module implements AttackEntityListener, EntityHurtListener, SoundListener, TickListener, LoadWorldListener {
   private static final String[] SOUND_OPTIONS = new String[]{
      "Default",
      "Off",
      "Bell",
      "Hit",
      "Orb",
      "Pop",
      "Click",
      "Anvil",
      "LevelUp",
      "Glass",
      "Break",
      "Explode",
      "Bonk",
      "UwU",
      "Moan",
      "Crit",
      "Slap",
      "Meow",
      "Sweep"
   };
   private static final long ATTACK_WINDOW_MS = 1500L;
   private static final long HURT_WINDOW_MS = 400L;
   private static final double SELF_SOUND_RANGE_SQ = 2.25;
   private static final double ENEMY_SOUND_RANGE_SQ = 9.0;
   private static final float BELL_PITCH = 1.8F;
   private static final float VOLUME_GAIN = 1.5F;
   private static final double DEFAULT_VOLUME = 100.0;
   private static final int LABEL_GREY = 0xFF9A9A9A;
   private static volatile long lastPlayedAtMs;
   private static volatile long playedCount;
   private final SettingGroup enemyGroup;
   private final StringValue enemySound;
   private final DoubleValue enemyVolume;
   private final DoubleValue enemyVolumeRandom;
   private final SettingGroup blockEnemyGroup;
   private final StringValue blockEnemySound;
   private final DoubleValue blockEnemyVolume;
   private final DoubleValue blockEnemyVolumeRandom;
   private final SettingGroup selfGroup;
   private final StringValue selfSound;
   private final DoubleValue selfVolume;
   private final DoubleValue selfVolumeRandom;
   private final SettingGroup blockSelfGroup;
   private final StringValue blockSelfSound;
   private final DoubleValue blockSelfVolume;
   private final DoubleValue blockSelfVolumeRandom;
   private final Map<EntityLivingBase, Long> recentlyAttacked = new HashMap<>();
   private final Map<EntityLivingBase, Long> recentlyAttackedBlocking = new HashMap<>();
   private final Map<EntityLivingBase, Long> recentlyHurtEnemies = new HashMap<>();
   private final Map<EntityLivingBase, Long> recentlyHurtBlockingEnemies = new HashMap<>();
   private long selfHurtAtMs;
   private boolean selfHurtWasBlocking;
   private long pendingBlockSelfAtMs;

   public HitSound() {
      super("HitSound", "TrefferTon", new Color(255, 196, 64), Categorys.MISC);

      new TextLabelSetting(this, null, "When enemy get's hit", LABEL_GREY);
      this.enemyGroup = (SettingGroup)new SettingGroup(this, "EnemySound").withDisplayName("EnemySound");
      this.enemySound = (StringValue)new StringValue(this, "EnemySound", "Bell", SOUND_OPTIONS, this.enemyGroup).withDisplayName("Sound");
      this.enemyVolume = new DoubleValue(this, "EnemyVolume", DEFAULT_VOLUME, 0.0, 200.0, 0, this.enemyGroup).named("Volume");
      this.enemyVolumeRandom = new DoubleValue(this, "EnemyVolumeRandom", 0.0, 0.0, 100.0, 0, this.enemyGroup).named("Volume randomness");

      this.blockEnemyGroup = (SettingGroup)new SettingGroup(this, "BlockEnemySound").withDisplayName("BlockEnemySound");
      this.blockEnemySound = (StringValue)new StringValue(this, "BlockEnemySound", "Bell", SOUND_OPTIONS, this.blockEnemyGroup).withDisplayName("Sound");
      this.blockEnemyVolume = new DoubleValue(this, "BlockEnemyVolume", DEFAULT_VOLUME, 0.0, 200.0, 0, this.blockEnemyGroup).named("Volume");
      this.blockEnemyVolumeRandom = new DoubleValue(this, "BlockEnemyVolumeRandom", 0.0, 0.0, 100.0, 0, this.blockEnemyGroup).named("Volume randomness");

      new TextLabelSetting(this, null, "When you get hit", LABEL_GREY);
      this.selfGroup = (SettingGroup)new SettingGroup(this, "SelfSound").withDisplayName("SelfSound");
      this.selfSound = (StringValue)new StringValue(this, "SelfSound", "Bell", SOUND_OPTIONS, this.selfGroup).withDisplayName("Sound");
      this.selfVolume = new DoubleValue(this, "SelfVolume", DEFAULT_VOLUME, 0.0, 200.0, 0, this.selfGroup).named("Volume");
      this.selfVolumeRandom = new DoubleValue(this, "SelfVolumeRandom", 0.0, 0.0, 100.0, 0, this.selfGroup).named("Volume randomness");

      this.blockSelfGroup = (SettingGroup)new SettingGroup(this, "BlockSelfSound").withDisplayName("SelfBlockSound");
      this.blockSelfSound = (StringValue)new StringValue(this, "BlockSelfSound", "Bell", SOUND_OPTIONS, this.blockSelfGroup).withDisplayName("Sound");
      this.blockSelfVolume = new DoubleValue(this, "BlockSelfVolume", DEFAULT_VOLUME, 0.0, 200.0, 0, this.blockSelfGroup).named("Volume");
      this.blockSelfVolumeRandom = new DoubleValue(this, "BlockSelfVolumeRandom", 0.0, 0.0, 100.0, 0, this.blockSelfGroup).named("Volume randomness");

      this.hideWhenDisabled(this.enemySound, this.enemyVolume, this.enemyVolumeRandom);
      this.hideWhenDisabled(this.blockEnemySound, this.blockEnemyVolume, this.blockEnemyVolumeRandom);
      this.hideWhenDisabled(this.selfSound, this.selfVolume, this.selfVolumeRandom);
      this.hideWhenDisabled(this.blockSelfSound, this.blockSelfVolume, this.blockSelfVolumeRandom);
      this.setDescription("Changes the hurt sound when you get hit or hit an enemy");
   }

   private void hideWhenDisabled(StringValue sound, DoubleValue... values) {
      SettingVisibilityCondition visible = () -> !"Off".equals(sound.getSelectedValue());
      for (DoubleValue value : values) {
         value.visibleWhen(visible);
      }
   }

   @Override
   public void onEnable() {
      this.clearState();
   }

   @Override
   public void onDisable() {
      this.clearState();
   }

   @Override
   public void onLoadWorld(EventLoadWorld event) {
      this.clearState();
   }

   private void clearState() {
      this.recentlyAttacked.clear();
      this.recentlyAttackedBlocking.clear();
      this.recentlyHurtEnemies.clear();
      this.recentlyHurtBlockingEnemies.clear();
      this.selfHurtAtMs = 0L;
      this.selfHurtWasBlocking = false;
      this.pendingBlockSelfAtMs = 0L;
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)1);
      this.toggleEventSubscription((byte)17);
      this.toggleEventSubscription((byte)50);
      this.toggleEventSubscription((byte)35);
      this.toggleEventSubscription((byte)40);
   }

   @Override
   public void onAttackEntity(EventAttackEntity event) {
      if (mc.thePlayer == null) {
         return;
      }

      Entity target = event.getTarget();
      if (target instanceof EntityLivingBase && target != mc.thePlayer) {
         long now = System.currentTimeMillis();
         this.prune(this.recentlyAttacked, now, ATTACK_WINDOW_MS);
         this.recentlyAttacked.put((EntityLivingBase)target, Long.valueOf(now));
         if (target instanceof EntityPlayer && ((EntityPlayer)target).isBlocking()) {
            this.prune(this.recentlyAttackedBlocking, now, ATTACK_WINDOW_MS);
            this.recentlyAttackedBlocking.put((EntityLivingBase)target, Long.valueOf(now));
         } else {
            this.recentlyAttackedBlocking.remove(target);
         }
      }
   }

   @Override
   public void onEntityHurt(EventEntityHurt event) {
      EntityLivingBase entity = event.getEntity();
      if (entity == null || mc.thePlayer == null) {
         return;
      }

      long now = System.currentTimeMillis();
      if (entity == mc.thePlayer) {
         this.selfHurtAtMs = now;
         this.selfHurtWasBlocking = this.isActivelyBlocking();
         this.pendingBlockSelfAtMs = this.selfHurtWasBlocking ? now : 0L;
         return;
      }

      this.prune(this.recentlyAttacked, now, ATTACK_WINDOW_MS);
      Long attackedAt = this.recentlyAttacked.get(entity);
      if (attackedAt != null && now - attackedAt <= ATTACK_WINDOW_MS) {
         this.prune(this.recentlyHurtEnemies, now, HURT_WINDOW_MS);
         this.recentlyHurtEnemies.put(entity, Long.valueOf(now));
         this.prune(this.recentlyAttackedBlocking, now, ATTACK_WINDOW_MS);
         Long blockingAt = this.recentlyAttackedBlocking.get(entity);
         if (blockingAt != null && now - blockingAt <= ATTACK_WINDOW_MS) {
            this.prune(this.recentlyHurtBlockingEnemies, now, HURT_WINDOW_MS);
            this.recentlyHurtBlockingEnemies.put(entity, Long.valueOf(now));
         }
      }
   }

   @Override
   public void onSound(EventSound event) {
      if (mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      String soundName = event.getSoundName();
      if (soundName == null) {
         return;
      }

      long now = System.currentTimeMillis();
      boolean selfHurtSound = now - this.selfHurtAtMs <= HURT_WINDOW_MS
         && "game.player.hurt".equals(soundName)
         && this.isNear(event, mc.thePlayer.posX, mc.thePlayer.posY, mc.thePlayer.posZ, SELF_SOUND_RANGE_SQ);
      if (selfHurtSound) {
         boolean wasBlocking = this.selfHurtWasBlocking || this.isActivelyBlocking();
         this.selfHurtAtMs = 0L;
         this.selfHurtWasBlocking = false;
         this.pendingBlockSelfAtMs = 0L;
         if (wasBlocking) {
            this.applySound(event, this.blockSelfSound.getSelectedValue(), this.blockSelfVolume.getValue(), this.blockSelfVolumeRandom.getValue());
         } else {
            this.applySound(event, this.selfSound.getSelectedValue(), this.selfVolume.getValue(), this.selfVolumeRandom.getValue());
         }

         return;
      }

      if (!this.isHurtOrDeathSound(soundName)) {
         return;
      }

      this.prune(this.recentlyHurtEnemies, now, HURT_WINDOW_MS);
      this.prune(this.recentlyHurtBlockingEnemies, now, HURT_WINDOW_MS);
      EntityLivingBase hurtEnemy = this.findNearestHurtEnemy(event.getX(), event.getY(), event.getZ());
      if (hurtEnemy != null) {
         this.recentlyHurtEnemies.remove(hurtEnemy);
         boolean wasBlocking = this.recentlyHurtBlockingEnemies.remove(hurtEnemy) != null;
         if (wasBlocking) {
            this.applySound(event, this.blockEnemySound.getSelectedValue(), this.blockEnemyVolume.getValue(), this.blockEnemyVolumeRandom.getValue());
         } else {
            this.applySound(event, this.enemySound.getSelectedValue(), this.enemyVolume.getValue(), this.enemyVolumeRandom.getValue());
         }

         markPlayed();
      }
   }

   private boolean isActivelyBlocking() {
      if (mc.thePlayer == null) {
         return false;
      }

      if (mc.thePlayer.isBlocking()) {
         return true;
      }

      return ClientManagers.moduleManager != null
         && ClientManagers.moduleManager.autoBlock != null
         && ClientManagers.moduleManager.autoBlock.isActivelyBlocking();
   }

   @Override
   public void onTick() {
      long now = System.currentTimeMillis();
      if (!this.recentlyAttacked.isEmpty()) {
         this.prune(this.recentlyAttacked, now, ATTACK_WINDOW_MS);
      }

      if (!this.recentlyAttackedBlocking.isEmpty()) {
         this.prune(this.recentlyAttackedBlocking, now, ATTACK_WINDOW_MS);
      }

      if (!this.recentlyHurtEnemies.isEmpty()) {
         this.prune(this.recentlyHurtEnemies, now, HURT_WINDOW_MS);
      }

      if (!this.recentlyHurtBlockingEnemies.isEmpty()) {
         this.prune(this.recentlyHurtBlockingEnemies, now, HURT_WINDOW_MS);
      }

      if (this.pendingBlockSelfAtMs == 0L) {
         return;
      }

      if (now - this.pendingBlockSelfAtMs <= 75L) {
         return;
      }

      this.pendingBlockSelfAtMs = 0L;
      this.selfHurtAtMs = 0L;
      this.selfHurtWasBlocking = false;
      this.playBlockSelfFallback();
   }

   private void playBlockSelfFallback() {
      if (mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      String option = this.blockSelfSound.getSelectedValue();
      if (option == null || "Off".equals(option)) {
         return;
      }

      String soundName = "Default".equals(option) ? "game.player.hurt" : this.mapSound(option);
      if (!this.hasSoundEvent(soundName)) {
         return;
      }

      float volume = this.resolveVolume(this.blockSelfVolume.getValue(), this.blockSelfVolumeRandom.getValue());
      float finalPitch = basePitchFor(option);
      int layers = Math.max(1, (int)Math.ceil((double)volume));

      for (int layer = 0; layer < layers; layer++) {
         float layerVolume = Math.min(1.0F, volume - (float)layer);
         if (layerVolume > 0.0F) {
            PositionedSoundRecord record = new PositionedSoundRecord(
               new ResourceLocation(soundName),
               layerVolume,
               finalPitch,
               (float)mc.thePlayer.posX,
               (float)mc.thePlayer.posY,
               (float)mc.thePlayer.posZ
            );
            mc.getSoundHandler().playSound(record);
         }
      }
   }

   private boolean hasSoundEvent(String soundName) {
      return soundName != null && mc.getSoundHandler() != null && mc.getSoundHandler().getSound(new ResourceLocation(soundName)) != null;
   }

   private void applySound(EventSound event, String option, double volumePercent, double volumeRandomPercent) {
      if (option == null) {
         return;
      }

      if ("Off".equals(option)) {
         event.cancel();
         return;
      }

      float volume = this.resolveVolume(volumePercent, volumeRandomPercent);
      if ("Default".equals(option)) {
         if (Math.abs(volume - 1.0F) > 0.001F) {
            event.setReplacementVolume(volume);
         }

         return;
      }

      String replacement = this.mapSound(option);
      if (replacement != null && this.hasSoundEvent(replacement)) {
         event.setReplacementSoundName(replacement);
         event.setReplacementVolume(volume);
         event.setReplacementPitch(basePitchFor(option));
      }
   }

   private static float basePitchFor(String option) {
      return "Bell".equals(option) ? BELL_PITCH : 1.0F;
   }

   public static long getLastPlayedAtMs() {
      return lastPlayedAtMs;
   }

   public static long getPlayedCount() {
      return playedCount;
   }

   private static synchronized void markPlayed() {
      lastPlayedAtMs = System.currentTimeMillis();
      playedCount++;
   }

   private float resolveVolume(double volumePercent, double randomPercent) {
      double value = volumePercent;
      if (randomPercent > 0.0) {
         value += (ThreadLocalRandom.current().nextDouble() * 2.0 - 1.0) * randomPercent;
      }

      value = MathHelper.clamp_double(value, 0.0, 200.0);
      return (float)(value / 100.0 * (double)VOLUME_GAIN);
   }

   private String mapSound(String option) {
      switch (option) {
         case "Bell":
            return "random.orb";
         case "Hit":
            return "random.successful_hit";
         case "Orb":
            return "random.orb";
         case "Pop":
            return "random.pop";
         case "Click":
            return "random.click";
         case "Anvil":
            return "random.anvil_land";
         case "LevelUp":
            return "random.levelup";
         case "Glass":
            return "dig.glass";
         case "Break":
            return "random.break";
         case "Explode":
            return "random.explode";
         case "Bonk":
            return "augustus:hitsounds/bonk";
         case "UwU":
            return "augustus:hitsounds/uwu";
         case "Moan":
            return "augustus:hitsounds/moan";
         case "Crit":
            return "game.player.attack.crit";
         case "Slap":
            return "game.player.attack.strong";
         case "Meow":
            return "mob.cat.meow";
         case "Sweep":
            return "game.player.attack.sweep";
         default:
            return null;
      }
   }

   private boolean isHurtOrDeathSound(String soundName) {
      return soundName.endsWith(".hurt") || soundName.endsWith(".die") || soundName.endsWith(".death");
   }

   private boolean isNear(EventSound event, double x, double y, double z, double rangeSq) {
      double dx = event.getX() - x;
      double dy = event.getY() - y;
      double dz = event.getZ() - z;
      return dx * dx + dy * dy + dz * dz <= rangeSq;
   }

   private EntityLivingBase findNearestHurtEnemy(double x, double y, double z) {
      EntityLivingBase nearest = null;
      double nearestDistanceSq = ENEMY_SOUND_RANGE_SQ;

      for (EntityLivingBase entity : this.recentlyHurtEnemies.keySet()) {
         if (entity != null) {
            double dx = entity.posX - x;
            double dy = entity.posY - y;
            double dz = entity.posZ - z;
            double distanceSq = dx * dx + dy * dy + dz * dz;
            if (distanceSq <= nearestDistanceSq) {
               nearestDistanceSq = distanceSq;
               nearest = entity;
            }
         }
      }

      return nearest;
   }

   private void prune(Map<EntityLivingBase, Long> entries, long now, long maxAgeMs) {
      Iterator<Entry<EntityLivingBase, Long>> iterator = entries.entrySet().iterator();

      while (iterator.hasNext()) {
         Entry<EntityLivingBase, Long> entry = iterator.next();
         if (now - entry.getValue() > maxAgeMs) {
            iterator.remove();
         }
      }
   }
}

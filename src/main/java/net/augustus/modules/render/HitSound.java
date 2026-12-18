package net.augustus.modules.render;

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
import net.augustus.settings.StringValue;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.client.audio.PositionedSoundRecord;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.ResourceLocation;

public class HitSound extends Module implements AttackEntityListener, EntityHurtListener, SoundListener, TickListener, LoadWorldListener {
   private static final String[] SOUND_OPTIONS = new String[]{
      "Default", "Off", "Bell", "Hit", "Orb", "Pop", "Click", "Anvil", "LevelUp", "Glass", "Break", "Explode", "Bonk", "UwU", "Moan"
   };
   private static final long ATTACK_WINDOW_MS = 1500L;
   private static final long HURT_WINDOW_MS = 400L;
   private static final double SELF_SOUND_RANGE_SQ = 2.25;
   private static final double ENEMY_SOUND_RANGE_SQ = 9.0;
   private static final float BELL_PITCH = 1.8F;
   private final SettingGroup selfGroup;
   private final StringValue selfSound;
   private final DoubleValue selfVolume;
   private final DoubleValue selfPitch;
   private final DoubleValue selfVolumeRandom;
   private final DoubleValue selfPitchRandom;
   private final DoubleValue selfChance;
   private final DoubleValue selfCooldown;
   private final SettingGroup enemyGroup;
   private final StringValue enemySound;
   private final DoubleValue enemyVolume;
   private final DoubleValue enemyPitch;
   private final DoubleValue enemyVolumeRandom;
   private final DoubleValue enemyPitchRandom;
   private final DoubleValue enemyChance;
   private final DoubleValue enemyCooldown;
   private final SettingGroup blockSelfGroup;
   private final StringValue blockSelfSound;
   private final DoubleValue blockSelfVolume;
   private final DoubleValue blockSelfPitch;
   private final DoubleValue blockSelfVolumeRandom;
   private final DoubleValue blockSelfPitchRandom;
   private final DoubleValue blockSelfChance;
   private final DoubleValue blockSelfCooldown;
   private final SettingGroup blockEnemyGroup;
   private final StringValue blockEnemySound;
   private final DoubleValue blockEnemyVolume;
   private final DoubleValue blockEnemyPitch;
   private final DoubleValue blockEnemyVolumeRandom;
   private final DoubleValue blockEnemyPitchRandom;
   private final DoubleValue blockEnemyChance;
   private final DoubleValue blockEnemyCooldown;
   private final Map<EntityLivingBase, Long> recentlyAttacked = new HashMap<>();
   private final Map<EntityLivingBase, Long> recentlyAttackedBlocking = new HashMap<>();
   private final Map<EntityLivingBase, Long> recentlyHurtEnemies = new HashMap<>();
   private final Map<EntityLivingBase, Long> recentlyHurtBlockingEnemies = new HashMap<>();
   private final Map<String, Long> lastAppliedAtMs = new HashMap<>();
   private long selfHurtAtMs;
   private boolean selfHurtWasBlocking;
   private long pendingBlockSelfAtMs;

   public HitSound() {
      super("HitSound", "TrefferTon", new Color(255, 196, 64), Categorys.RENDER);

      this.selfGroup = (SettingGroup)new SettingGroup(this, "SelfSound").withDisplayName("SelfSound");
      this.selfSound = (StringValue)new StringValue(this, "SelfSound", "Bell", SOUND_OPTIONS, this.selfGroup).withDisplayName("Sound");
      this.selfVolume = new DoubleValue(this, "SelfVolume", 100.0, 0.0, 200.0, 0, this.selfGroup).named("Volume");
      this.selfPitch = new DoubleValue(this, "SelfPitch", 1.0, 0.5, 2.0, 2, this.selfGroup).named("Pitch");
      this.selfVolumeRandom = new DoubleValue(this, "SelfVolumeRandom", 0.0, 0.0, 100.0, 0, this.selfGroup).named("Volume randomness");
      this.selfPitchRandom = new DoubleValue(this, "SelfPitchRandom", 0.0, 0.0, 1.0, 2, this.selfGroup).named("Pitch randomness");
      this.selfChance = new DoubleValue(this, "SelfChance", 100.0, 0.0, 100.0, 0, this.selfGroup).named("Chance");
      this.selfCooldown = new DoubleValue(this, "SelfCooldown", 0.0, 0.0, 2000.0, 0, this.selfGroup).named("Cooldown (ms)");
      this.bindSoundHeader(this.selfGroup, "SelfSound", this.selfSound);

      this.enemyGroup = (SettingGroup)new SettingGroup(this, "EnemySound").withDisplayName("EnemySound");
      this.enemySound = (StringValue)new StringValue(this, "EnemySound", "Bell", SOUND_OPTIONS, this.enemyGroup).withDisplayName("Sound");
      this.enemyVolume = new DoubleValue(this, "EnemyVolume", 100.0, 0.0, 200.0, 0, this.enemyGroup).named("Volume");
      this.enemyPitch = new DoubleValue(this, "EnemyPitch", 1.0, 0.5, 2.0, 2, this.enemyGroup).named("Pitch");
      this.enemyVolumeRandom = new DoubleValue(this, "EnemyVolumeRandom", 0.0, 0.0, 100.0, 0, this.enemyGroup).named("Volume randomness");
      this.enemyPitchRandom = new DoubleValue(this, "EnemyPitchRandom", 0.0, 0.0, 1.0, 2, this.enemyGroup).named("Pitch randomness");
      this.enemyChance = new DoubleValue(this, "EnemyChance", 100.0, 0.0, 100.0, 0, this.enemyGroup).named("Chance");
      this.enemyCooldown = new DoubleValue(this, "EnemyCooldown", 0.0, 0.0, 2000.0, 0, this.enemyGroup).named("Cooldown (ms)");
      this.bindSoundHeader(this.enemyGroup, "EnemySound", this.enemySound);

      this.blockSelfGroup = (SettingGroup)new SettingGroup(this, "BlockSelfSound").withDisplayName("BlockSelfSound");
      this.blockSelfSound = (StringValue)new StringValue(this, "BlockSelfSound", "Bell", SOUND_OPTIONS, this.blockSelfGroup).withDisplayName("Sound");
      this.blockSelfVolume = new DoubleValue(this, "BlockSelfVolume", 100.0, 0.0, 200.0, 0, this.blockSelfGroup).named("Volume");
      this.blockSelfPitch = new DoubleValue(this, "BlockSelfPitch", 1.0, 0.5, 2.0, 2, this.blockSelfGroup).named("Pitch");
      this.blockSelfVolumeRandom = new DoubleValue(this, "BlockSelfVolumeRandom", 0.0, 0.0, 100.0, 0, this.blockSelfGroup).named("Volume randomness");
      this.blockSelfPitchRandom = new DoubleValue(this, "BlockSelfPitchRandom", 0.0, 0.0, 1.0, 2, this.blockSelfGroup).named("Pitch randomness");
      this.blockSelfChance = new DoubleValue(this, "BlockSelfChance", 100.0, 0.0, 100.0, 0, this.blockSelfGroup).named("Chance");
      this.blockSelfCooldown = new DoubleValue(this, "BlockSelfCooldown", 0.0, 0.0, 2000.0, 0, this.blockSelfGroup).named("Cooldown (ms)");
      this.bindSoundHeader(this.blockSelfGroup, "BlockSelfSound", this.blockSelfSound);

      this.blockEnemyGroup = (SettingGroup)new SettingGroup(this, "BlockEnemySound").withDisplayName("BlockEnemySound");
      this.blockEnemySound = (StringValue)new StringValue(this, "BlockEnemySound", "Bell", SOUND_OPTIONS, this.blockEnemyGroup).withDisplayName("Sound");
      this.blockEnemyVolume = new DoubleValue(this, "BlockEnemyVolume", 100.0, 0.0, 200.0, 0, this.blockEnemyGroup).named("Volume");
      this.blockEnemyPitch = new DoubleValue(this, "BlockEnemyPitch", 1.0, 0.5, 2.0, 2, this.blockEnemyGroup).named("Pitch");
      this.blockEnemyVolumeRandom = new DoubleValue(this, "BlockEnemyVolumeRandom", 0.0, 0.0, 100.0, 0, this.blockEnemyGroup).named("Volume randomness");
      this.blockEnemyPitchRandom = new DoubleValue(this, "BlockEnemyPitchRandom", 0.0, 0.0, 1.0, 2, this.blockEnemyGroup).named("Pitch randomness");
      this.blockEnemyChance = new DoubleValue(this, "BlockEnemyChance", 100.0, 0.0, 100.0, 0, this.blockEnemyGroup).named("Chance");
      this.blockEnemyCooldown = new DoubleValue(this, "BlockEnemyCooldown", 0.0, 0.0, 2000.0, 0, this.blockEnemyGroup).named("Cooldown (ms)");
      this.bindSoundHeader(this.blockEnemyGroup, "BlockEnemySound", this.blockEnemySound);
      this.setDescription("Changes the hurt sound when you get hit or hit an enemy");
   }

   private void bindSoundHeader(SettingGroup group, String label, StringValue sound) {
      group.updateDisplayName(label + ": " + sound.getSelectedValue());
      sound.withChangeListener(() -> group.updateDisplayName(label + ": " + sound.getSelectedValue()));
   }

   private void refreshSoundHeaders() {
      this.selfGroup.updateDisplayName("SelfSound: " + this.selfSound.getSelectedValue());
      this.enemyGroup.updateDisplayName("EnemySound: " + this.enemySound.getSelectedValue());
      this.blockSelfGroup.updateDisplayName("BlockSelfSound: " + this.blockSelfSound.getSelectedValue());
      this.blockEnemyGroup.updateDisplayName("BlockEnemySound: " + this.blockEnemySound.getSelectedValue());
   }

   @Override
   public void onEnable() {
      this.refreshSoundHeaders();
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
      this.lastAppliedAtMs.clear();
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
            this.applySound(
               event,
               "blockSelf",
               this.blockSelfSound.getSelectedValue(),
               this.blockSelfVolume.getValue(),
               this.blockSelfPitch.getValue(),
               this.blockSelfVolumeRandom.getValue(),
               this.blockSelfPitchRandom.getValue(),
               this.blockSelfChance.getValue(),
               this.blockSelfCooldown.getValue()
            );
         } else {
            this.applySound(
               event,
               "self",
               this.selfSound.getSelectedValue(),
               this.selfVolume.getValue(),
               this.selfPitch.getValue(),
               this.selfVolumeRandom.getValue(),
               this.selfPitchRandom.getValue(),
               this.selfChance.getValue(),
               this.selfCooldown.getValue()
            );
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
         boolean produced = wasBlocking
            ? this.applySound(
               event,
               "blockEnemy",
               this.blockEnemySound.getSelectedValue(),
               this.blockEnemyVolume.getValue(),
               this.blockEnemyPitch.getValue(),
               this.blockEnemyVolumeRandom.getValue(),
               this.blockEnemyPitchRandom.getValue(),
               this.blockEnemyChance.getValue(),
               this.blockEnemyCooldown.getValue()
            )
            : this.applySound(
               event,
               "enemy",
               this.enemySound.getSelectedValue(),
               this.enemyVolume.getValue(),
               this.enemyPitch.getValue(),
               this.enemyVolumeRandom.getValue(),
               this.enemyPitchRandom.getValue(),
               this.enemyChance.getValue(),
               this.enemyCooldown.getValue()
            );
         if (produced && ClientManagers.moduleManager.targetHud != null) {
            ClientManagers.moduleManager.targetHud.onEnemyHit(hurtEnemy);
         }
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
         && ClientManagers.moduleManager.autoBlockV2 != null
         && ClientManagers.moduleManager.autoBlockV2.isActivelyBlocking();
   }

   @Override
   public void onTick() {
      if (this.pendingBlockSelfAtMs == 0L) {
         return;
      }

      if (System.currentTimeMillis() - this.pendingBlockSelfAtMs <= 75L) {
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

      long now = System.currentTimeMillis();
      double cooldownMs = this.blockSelfCooldown.getValue();
      if (cooldownMs > 0.0) {
         Long last = this.lastAppliedAtMs.get("blockSelf");
         if (last != null && now - last < (long)cooldownMs) {
            return;
         }
      }

      if (this.blockSelfChance.getValue() < 100.0
         && ThreadLocalRandom.current().nextDouble(100.0) >= this.blockSelfChance.getValue()) {
         return;
      }

      String soundName = "Default".equals(option) ? "game.player.hurt" : this.mapSound(option);
      if (!this.hasSoundEvent(soundName)) {
         return;
      }

      float volume = this.resolveVolume(this.blockSelfVolume.getValue(), this.blockSelfVolumeRandom.getValue());
      float pitchValue = this.resolvePitch(this.blockSelfPitch.getValue(), this.blockSelfPitchRandom.getValue());
      float basePitch = "Bell".equals(option) ? BELL_PITCH : 1.0F;
      float finalPitch = (float)MathHelper.clamp_double((double)(basePitch * pitchValue), 0.5, 2.0);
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

      this.lastAppliedAtMs.put("blockSelf", now);
   }

   private boolean hasSoundEvent(String soundName) {
      return soundName != null && mc.getSoundHandler() != null && mc.getSoundHandler().getSound(new ResourceLocation(soundName)) != null;
   }

   private boolean applySound(
      EventSound event,
      String key,
      String option,
      double volumePercent,
      double pitchMultiplier,
      double volumeRandomPercent,
      double pitchRandom,
      double chancePercent,
      double cooldownMs
   ) {
      if (option == null) {
         return false;
      }

      if ("Off".equals(option)) {
         event.cancel();
         return false;
      }

      long now = System.currentTimeMillis();
      if (cooldownMs > 0.0) {
         Long last = this.lastAppliedAtMs.get(key);
         if (last != null && now - last < (long)cooldownMs) {
            return false;
         }
      }

      if (chancePercent < 100.0 && ThreadLocalRandom.current().nextDouble(100.0) >= chancePercent) {
         return false;
      }

      float volume = this.resolveVolume(volumePercent, volumeRandomPercent);
      float pitchValue = this.resolvePitch(pitchMultiplier, pitchRandom);
      if ("Default".equals(option)) {
         if (Math.abs(volume - 1.0F) > 0.001F) {
            event.setReplacementVolume(volume);
         }

         if (Math.abs(pitchValue - 1.0F) > 0.001F) {
            event.setReplacementPitch(Math.max(0.1F, pitchValue));
         }

         this.lastAppliedAtMs.put(key, now);
         return true;
      }

      String replacement = this.mapSound(option);
      if (replacement != null && this.hasSoundEvent(replacement)) {
         float basePitch = "Bell".equals(option) ? BELL_PITCH : 1.0F;
         float finalPitch = (float)MathHelper.clamp_double((double)(basePitch * pitchValue), 0.5, 2.0);
         event.setReplacementSoundName(replacement);
         event.setReplacementVolume(volume);
         event.setReplacementPitch(finalPitch);
         this.lastAppliedAtMs.put(key, now);
         return true;
      }

      // Keep the original hurt sound if a configured custom event is unavailable.
      return false;
   }

   private float resolveVolume(double volumePercent, double randomPercent) {
      double value = volumePercent;
      if (randomPercent > 0.0) {
         value += (ThreadLocalRandom.current().nextDouble() * 2.0 - 1.0) * randomPercent;
      }

      value = MathHelper.clamp_double(value, 0.0, 200.0);
      return (float)(value / 100.0);
   }

   private float resolvePitch(double pitchMultiplier, double random) {
      double value = pitchMultiplier;
      if (random > 0.0) {
         value += (ThreadLocalRandom.current().nextDouble() * 2.0 - 1.0) * random;
      }

      return (float)MathHelper.clamp_double(value, 0.5, 2.0);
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

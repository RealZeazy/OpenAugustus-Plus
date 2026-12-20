package net.augustus.modules.render;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;
import net.augustus.ClientManagers;
import net.augustus.events.listeners.RenderListener;
import net.augustus.modules.Categorys;
import net.augustus.modules.Module;
import net.augustus.render.RenderUtil;
import net.augustus.settings.BooleanValue;
import net.augustus.settings.ColorSetting;
import net.augustus.settings.DoubleValue;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.StringValue;
import net.augustus.utils.combat.EntityTypeUtil;
import net.augustus.utils.render.CircleRenderer;
import net.augustus.utils.render.ColorUtil;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import org.lwjgl.opengl.GL11;

public class Radius extends Module implements RenderListener {
   public final SettingGroup targetsGroup;
   public final BooleanValue players;
   public final BooleanValue mobs;
   public final BooleanValue invisible;
   public final BooleanValue onlyTarget;
   public final BooleanValue ignoreFriends;
   public final BooleanValue ignoreTeammates;
   public final BooleanValue heightCheck;
   public final DoubleValue heightRange;
   public final DoubleValue range;

   public final SettingGroup enemyGroup;
   public final BooleanValue enemyCircle;
   public final DoubleValue enemyRadius;
   public final DoubleValue enemyThickness;
   public final BooleanValue enemyFill;
   public final StringValue enemyInRange;
   public final DoubleValue enemyReach;
   public final ColorSetting enemyColor;
   public final ColorSetting enemyInsideColor;
   public final ColorSetting enemyMeColor;
   public final ColorSetting enemyBothColor;

   public final SettingGroup mineGroup;
   public final BooleanValue mineCircle;
   public final DoubleValue mineRadius;
   public final DoubleValue mineThickness;
   public final BooleanValue mineFill;
   public final StringValue mineInRange;
   public final DoubleValue mineReach;
   public final ColorSetting mineColor;
   public final ColorSetting mineInsideColor;
   public final ColorSetting mineEnemyColor;
   public final ColorSetting mineBothColor;

   public final SettingGroup pingSettings;
   public final BooleanValue ping;
   public final DoubleValue pingFactor;
   public final DoubleValue pingMaxBonus;

   public final SettingGroup renderGroup;
   public final DoubleValue segments;
   public final DoubleValue height;
   public final BooleanValue throughWalls;
   private final List<EntityLivingBase> enemies;
   private boolean[] meCanHitFlags = new boolean[16];
   private boolean[] enemyCanHitFlags = new boolean[16];

   public Radius() {
      super("Radius", "Radius", new Color(86, 156, 255), Categorys.RENDER);
      this.enemies = new ArrayList<>();
      this.targetsGroup = new SettingGroup(this, "Targets", true);
      this.players = new BooleanValue(this, "Players", true, this.targetsGroup);
      this.mobs = new BooleanValue(this, "Mobs", true, this.targetsGroup);
      this.invisible = new BooleanValue(this, "Invisible", false, this.targetsGroup);
      this.onlyTarget = new BooleanValue(this, "OnlyTarget", false, this.targetsGroup);
      this.ignoreFriends = new BooleanValue(this, "IgnoreFriends", false, this.targetsGroup);
      this.ignoreTeammates = new BooleanValue(this, "IgnoreTeammates", false, this.targetsGroup);
      this.heightCheck = new BooleanValue(this, "HeightCheck", false, this.targetsGroup);
      this.heightRange = new DoubleValue(this, "HeightRange", 4.0, 0.5, 16.0, 1, this.targetsGroup)
         .visibleWhen(() -> this.heightCheck.getValue());
      this.range = new DoubleValue(this, "Range", 24.0, 4.0, 64.0, 1, this.targetsGroup);

      this.enemyGroup = new SettingGroup(this, "Enemy", true);
      this.enemyCircle = new BooleanValue(this, "EnemyCircle", true, this.enemyGroup);
      this.enemyRadius = new DoubleValue(this, "EnemyRadius", 3.0, 0.5, 8.0, 2, this.enemyGroup).visibleWhen(() -> this.enemyCircle.getValue());
      this.enemyThickness = new DoubleValue(this, "EnemyThickness", 2.0, 1.0, 6.0, 1, this.enemyGroup).visibleWhen(() -> this.enemyCircle.getValue());
      this.enemyFill = (BooleanValue)new BooleanValue(this, "EnemyFill", false, this.enemyGroup).withVisibility(() -> this.enemyCircle.getValue());
      this.enemyInRange = (StringValue)new StringValue(
            this, "EnemyInRange", "EnemyCanHit", new String[]{"None", "ICanHit", "EnemyCanHit", "EnemyOnly", "BothCanHit"}, this.enemyGroup
         )
         .withVisibility(() -> this.enemyCircle.getValue());
      this.enemyReach = new DoubleValue(this, "EnemyReach", 3.0, 1.0, 6.0, 2, this.enemyGroup).visibleWhen(() -> this.enemyCircle.getValue());
      this.enemyColor = (ColorSetting)new ColorSetting(this, "EnemyColor", new Color(80, 170, 255, 170), this.enemyGroup).withVisibility(() -> this.enemyCircle.getValue());
      this.enemyInsideColor = (ColorSetting)new ColorSetting(this, "EnemyInsideColor", new Color(255, 60, 60, 220), this.enemyGroup)
         .withVisibility(() -> this.enemyCircle.getValue() && this.isEnemyMode("EnemyCanHit", "EnemyOnly"));
      this.enemyMeColor = (ColorSetting)new ColorSetting(this, "EnemyMeColor", new Color(60, 220, 100, 220), this.enemyGroup)
         .withVisibility(() -> this.enemyCircle.getValue() && this.isEnemyMode("ICanHit"));
      this.enemyBothColor = (ColorSetting)new ColorSetting(this, "EnemyBothColor", new Color(255, 170, 50, 220), this.enemyGroup)
         .withVisibility(() -> this.enemyCircle.getValue() && this.isEnemyMode("BothCanHit"));

      this.mineGroup = new SettingGroup(this, "Mine", true);
      this.mineCircle = new BooleanValue(this, "MineCircle", true, this.mineGroup);
      this.mineRadius = new DoubleValue(this, "MineRadius", 3.0, 0.5, 8.0, 2, this.mineGroup).visibleWhen(() -> this.mineCircle.getValue());
      this.mineThickness = new DoubleValue(this, "MineThickness", 2.0, 1.0, 6.0, 1, this.mineGroup).visibleWhen(() -> this.mineCircle.getValue());
      this.mineFill = (BooleanValue)new BooleanValue(this, "MineFill", false, this.mineGroup).withVisibility(() -> this.mineCircle.getValue());
      this.mineInRange = (StringValue)new StringValue(
            this, "MineInRange", "ICanHit", new String[]{"None", "ICanHit", "EnemyCanHit", "EnemyOnly", "BothCanHit"}, this.mineGroup
         )
         .withVisibility(() -> this.mineCircle.getValue());
      this.mineReach = new DoubleValue(this, "MineReach", 3.0, 1.0, 6.0, 2, this.mineGroup).visibleWhen(() -> this.mineCircle.getValue());
      this.mineColor = (ColorSetting)new ColorSetting(this, "MineColor", new Color(70, 220, 140, 170), this.mineGroup).withVisibility(() -> this.mineCircle.getValue());
      this.mineInsideColor = (ColorSetting)new ColorSetting(this, "MineInsideColor", new Color(255, 180, 60, 220), this.mineGroup)
         .withVisibility(() -> this.mineCircle.getValue() && this.isMineMode("ICanHit"));
      this.mineEnemyColor = (ColorSetting)new ColorSetting(this, "MineEnemyColor", new Color(255, 60, 60, 220), this.mineGroup)
         .withVisibility(() -> this.mineCircle.getValue() && this.isMineMode("EnemyCanHit", "EnemyOnly"));
      this.mineBothColor = (ColorSetting)new ColorSetting(this, "MineBothColor", new Color(255, 170, 50, 220), this.mineGroup)
         .withVisibility(() -> this.mineCircle.getValue() && this.isMineMode("BothCanHit"));

      this.pingSettings = (SettingGroup)((SettingGroup)new SettingGroup(this, "PingSettings", true).withDisplayName("Ping"));
      this.ping = new BooleanValue(this, "Ping", true, this.pingSettings);
      this.pingFactor = new DoubleValue(this, "PingFactor", 0.2, 0.0, 1.0, 2, this.pingSettings)
         .named("PingFactor")
         .visibleWhen(() -> this.ping.getValue());
      this.pingMaxBonus = new DoubleValue(this, "PingMaxBonus", 1.0, 0.0, 3.0, 2, this.pingSettings)
         .named("PingMaxBonus")
         .visibleWhen(() -> this.ping.getValue());

      this.renderGroup = new SettingGroup(this, "Render", true);
      this.segments = new DoubleValue(this, "Segments", 48.0, 8.0, 128.0, 0, this.renderGroup);
      this.height = new DoubleValue(this, "Height", 0.05, 0.0, 1.0, 2, this.renderGroup);
      this.throughWalls = new BooleanValue(this, "ThroughWalls", true, this.renderGroup);
   }

   @Override
   public void onEnable() {
   }

   @Override
   public void onDisable() {
      this.enemies.clear();
   }

   @Override
   public void updateEventSubscriptions() {
      this.toggleEventSubscription((byte)32);
   }

   @Override
   public void onRender(float partialTicks) {
      if (mc.thePlayer == null || mc.theWorld == null) {
         return;
      }

      boolean drawEnemy = this.enemyCircle.getValue();
      boolean drawMine = this.mineCircle.getValue();
      if (!drawEnemy && !drawMine) {
         return;
      }

      double enemyRadiusValue = this.enemyRadius.getValue();
      double mineRadiusValue = this.mineRadius.getValue();
      int segmentsValue = (int)Math.round(this.segments.getValue());
      boolean fillEnemy = this.enemyFill.getValue();
      boolean fillMine = this.mineFill.getValue();
      float enemyWidth = (float)this.enemyThickness.getValue();
      float mineWidth = (float)this.mineThickness.getValue();
      double yOffset = this.height.getValue();
      boolean usePing = this.ping.getValue();

      double renderX = mc.getRenderManager().getRenderPosX();
      double renderY = mc.getRenderManager().getRenderPosY();
      double renderZ = mc.getRenderManager().getRenderPosZ();
      float renderPartialTicks = mc.getTimer().renderPartialTicks;

      this.enemies.clear();
      for (Entity entity : (Iterable<Entity>)mc.theWorld.loadedEntityList) {
         if (entity instanceof EntityLivingBase && this.isTarget((EntityLivingBase)entity)) {
            this.enemies.add((EntityLivingBase)entity);
         }
      }

      int enemyCount = this.enemies.size();
      this.ensureHitFlags(enemyCount);
      double meReach = this.mineReach.getValue();
      double enemyReachBase = this.enemyReach.getValue();
      if (usePing) {
         meReach += this.getPingBonus(mc.thePlayer);
      }

      double meReachSq = meReach * meReach;
      for (int i = 0; i < enemyCount; i++) {
         EntityLivingBase enemy = this.enemies.get(i);
         double dx = mc.thePlayer.posX - enemy.posX;
         double dz = mc.thePlayer.posZ - enemy.posZ;
         double distSq = dx * dx + dz * dz;
         double enemyReach = enemyReachBase;
         if (usePing) {
            enemyReach += this.getPingBonus(enemy);
         }

         this.meCanHitFlags[i] = distSq <= meReachSq;
         this.enemyCanHitFlags[i] = distSq <= enemyReach * enemyReach;
      }

      double playerX = mc.thePlayer.lastTickPosX + (mc.thePlayer.posX - mc.thePlayer.lastTickPosX) * (double)renderPartialTicks - renderX;
      double playerY = mc.thePlayer.lastTickPosY + (mc.thePlayer.posY - mc.thePlayer.lastTickPosY) * (double)renderPartialTicks - renderY;
      double playerZ = mc.thePlayer.lastTickPosZ + (mc.thePlayer.posZ - mc.thePlayer.lastTickPosZ) * (double)renderPartialTicks - renderZ;

      RenderUtil.begin3DRender();
      if (!this.throughWalls.getValue()) {
         GlStateManager.enableDepth();
      }

      if (drawMine) {
         int color = this.mineColor.getColorInt((byte)0);
         String mineMode = this.mineInRange.getSelectedValue();
         if (!"None".equals(mineMode)) {
            for (int i = 0; i < enemyCount; i++) {
               if (this.matchesMode(mineMode, this.meCanHitFlags[i], this.enemyCanHitFlags[i])) {
                  color = this.getMineInsideColor(mineMode);
                  break;
               }
            }
         }

         CircleRenderer.drawCircle(
            playerX,
            playerY + yOffset,
            playerZ,
            mineRadiusValue,
            segmentsValue,
            mineWidth,
            color,
            fillMine,
            ColorUtil.scaleAlpha(color, 0.3F)
         );
      }

      if (drawEnemy) {
         String enemyMode = this.enemyInRange.getSelectedValue();
         boolean checkRange = !"None".equals(enemyMode);
         int enemyOutside = this.enemyColor.getColorInt((byte)0);
         int enemyInsideCached = 0;
         boolean enemyInsideResolved = false;

         for (int i = 0; i < enemyCount; i++) {
            EntityLivingBase enemy = this.enemies.get(i);
            double enemyX = enemy.lastTickPosX + (enemy.posX - enemy.lastTickPosX) * (double)renderPartialTicks - renderX;
            double enemyY = enemy.lastTickPosY + (enemy.posY - enemy.lastTickPosY) * (double)renderPartialTicks - renderY;
            double enemyZ = enemy.lastTickPosZ + (enemy.posZ - enemy.lastTickPosZ) * (double)renderPartialTicks - renderZ;
            int color = enemyOutside;
            if (checkRange && this.matchesMode(enemyMode, this.meCanHitFlags[i], this.enemyCanHitFlags[i])) {
               if (!enemyInsideResolved) {
                  enemyInsideCached = this.getEnemyInsideColor(enemyMode);
                  enemyInsideResolved = true;
               }

               color = enemyInsideCached;
            }

            CircleRenderer.drawCircle(
               enemyX,
               enemyY + yOffset,
               enemyZ,
               enemyRadiusValue,
               segmentsValue,
               enemyWidth,
               color,
               fillEnemy,
               ColorUtil.scaleAlpha(color, 0.3F)
            );
         }
      }

      GL11.glLineWidth(1.0F);
      RenderUtil.end3DRender();
   }

   private void ensureHitFlags(int size) {
      if (this.meCanHitFlags.length < size) {
         int newSize = Math.max(size, this.meCanHitFlags.length * 2);
         this.meCanHitFlags = new boolean[newSize];
         this.enemyCanHitFlags = new boolean[newSize];
      }
   }

   private boolean matchesMode(String mode, boolean meCanHit, boolean enemyCanHit) {
      switch (mode) {
         case "ICanHit":
            return meCanHit;
         case "EnemyCanHit":
            return enemyCanHit;
         case "EnemyOnly":
            return enemyCanHit && !meCanHit;
         case "BothCanHit":
            return meCanHit && enemyCanHit;
         case "None":
         default:
            return false;
      }
   }

   private int getEnemyInsideColor(String mode) {
      if ("ICanHit".equals(mode)) {
         return this.enemyMeColor.getColorInt((byte)0);
      } else if ("BothCanHit".equals(mode)) {
         return this.enemyBothColor.getColorInt((byte)0);
      } else {
         return this.enemyInsideColor.getColorInt((byte)0);
      }
   }

   private int getMineInsideColor(String mode) {
      if ("ICanHit".equals(mode)) {
         return this.mineInsideColor.getColorInt((byte)0);
      } else if ("BothCanHit".equals(mode)) {
         return this.mineBothColor.getColorInt((byte)0);
      } else {
         return this.mineEnemyColor.getColorInt((byte)0);
      }
   }

   private boolean isEnemyMode(String... modes) {
      if (this.enemyInRange == null) {
         return false;
      }

      String selected = this.enemyInRange.getSelectedValue();
      for (String mode : modes) {
         if (mode.equals(selected)) {
            return true;
         }
      }

      return false;
   }

   private boolean isMineMode(String... modes) {
      if (this.mineInRange == null) {
         return false;
      }

      String selected = this.mineInRange.getSelectedValue();
      for (String mode : modes) {
         if (mode.equals(selected)) {
            return true;
         }
      }

      return false;
   }

   private double getPingBonus(Entity entity) {
      int pingMs = this.getPingMs(entity);
      if (pingMs <= 0) {
         return 0.0;
      }

      double bonus = (double)pingMs / 100.0 * this.pingFactor.getValue();
      return Math.min(bonus, this.pingMaxBonus.getValue());
   }

   private int getPingMs(Entity entity) {
      if (!(entity instanceof EntityPlayer) || mc.getNetHandler() == null) {
         return 0;
      }

      NetworkPlayerInfo info = mc.getNetHandler().getPlayerInfo(entity.getUniqueID());
      return info != null ? info.getResponseTime() : 0;
   }

   private boolean isTarget(EntityLivingBase living) {
      if (living == mc.thePlayer || living.isDead || living.getCurrentHealth() <= 0.0F) {
         return false;
      }

      if (!this.invisible.getValue() && living.isInvisible()) {
         return false;
      }

      if (this.onlyTarget.getValue() && living != ClientManagers.moduleManager.killAura.target) {
         return false;
      }

      if (living instanceof EntityPlayer) {
         if (!this.players.getValue() || ((EntityPlayer)living).isSpectator()) {
            return false;
         }

         if (this.ignoreFriends.getValue() && EntityTypeUtil.isFriend(living)) {
            return false;
         }

         if (this.ignoreTeammates.getValue() && EntityTypeUtil.isTeammate(living)) {
            return false;
         }
      } else if (!this.mobs.getValue() || living instanceof EntityArmorStand) {
         return false;
      }

      if (this.heightCheck.getValue() && Math.abs(mc.thePlayer.posY - living.posY) > this.heightRange.getValue()) {
         return false;
      }

      return mc.thePlayer.getDistanceToEntity(living) <= this.range.getValue();
   }
}

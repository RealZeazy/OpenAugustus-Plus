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
import net.augustus.settings.MultiOptionSetting;
import net.augustus.settings.SettingGroup;
import net.augustus.settings.options.RadiusEnemyInRangeOption;
import net.augustus.settings.options.RadiusMineInRangeOption;
import net.augustus.settings.options.RadiusShowOption;
import net.augustus.utils.combat.EntityTypeUtil;
import net.augustus.utils.render.CircleRenderer;
import net.augustus.utils.render.ColorUtil;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityArmorStand;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.MathHelper;
import net.minecraft.util.Vec3;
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

   public final SettingGroup circleGroup;
   public final MultiOptionSetting show;
   public final DoubleValue mineReach;
   public final DoubleValue enemyReach;
   public final DoubleValue thickness;
   public final BooleanValue fill;
   public final MultiOptionSetting mineInRange;
   public final MultiOptionSetting enemyInRange;
   public final ColorSetting color;
   public final ColorSetting enemyCanHitColor;
   public final ColorSetting iCanHitColor;
   public final ColorSetting bothCanHitColor;

   public final SettingGroup pingSettings;
   public final BooleanValue ping;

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

      this.circleGroup = new SettingGroup(this, "Circle", true);
      this.show = new MultiOptionSetting(this, "Show", RadiusShowOption.values(), this.circleGroup);
      this.mineReach = new DoubleValue(this, "MineReach", 3.0, 1.0, 6.0, 2, this.circleGroup);
      this.enemyReach = new DoubleValue(this, "EnemyReach", 3.0, 1.0, 6.0, 2, this.circleGroup);
      this.thickness = new DoubleValue(this, "Thickness", 2.0, 1.0, 6.0, 1, this.circleGroup);
      this.fill = new BooleanValue(this, "Fill", false, this.circleGroup);
      this.mineInRange = new MultiOptionSetting(this, "MineInRange", RadiusMineInRangeOption.values(), this.circleGroup)
         .visibleWhen(() -> RadiusShowOption.MINE.isSelected());
      this.enemyInRange = new MultiOptionSetting(this, "EnemyInRange", RadiusEnemyInRangeOption.values(), this.circleGroup)
         .visibleWhen(() -> RadiusShowOption.ENEMY.isSelected());
      this.color = new ColorSetting(this, "Color", new Color(80, 170, 255, 170), this.circleGroup);
      this.enemyCanHitColor = new ColorSetting(this, "EnemyCanHitColor", new Color(255, 60, 60, 220), this.circleGroup);
      this.iCanHitColor = new ColorSetting(this, "ICanHitColor", new Color(60, 220, 100, 220), this.circleGroup);
      this.bothCanHitColor = new ColorSetting(this, "BothCanHitColor", new Color(255, 170, 50, 220), this.circleGroup);

      this.pingSettings = (SettingGroup)((SettingGroup)new SettingGroup(this, "PingSettings", true).withDisplayName("Ping"));
      this.ping = new BooleanValue(this, "Ping", true, this.pingSettings);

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

      boolean drawEnemy = RadiusShowOption.ENEMY.isSelected();
      boolean drawMine = RadiusShowOption.MINE.isSelected();
      if (!drawEnemy && !drawMine) {
         return;
      }

      int segmentsValue = (int)Math.round(this.segments.getValue());
      boolean fillValue = this.fill.getValue();
      float width = (float)this.thickness.getValue();
      double yOffset = this.height.getValue();
      double mineReachValue = this.mineReach.getValue();
      double enemyReachValue = this.enemyReach.getValue();
      boolean usePing = this.ping.getValue();

      double renderX = mc.getRenderManager().getRenderPosX();
      double renderY = mc.getRenderManager().getRenderPosY();
      double renderZ = mc.getRenderManager().getRenderPosZ();
      float renderPartialTicks = mc.getTimer().renderPartialTicks;

      this.enemies.clear();
      for (Object obj : mc.theWorld.loadedEntityList) {
         if (obj instanceof EntityLivingBase && this.isTarget((EntityLivingBase)obj)) {
            this.enemies.add((EntityLivingBase)obj);
         }
      }

      int enemyCount = this.enemies.size();
      this.ensureHitFlags(enemyCount);
      double meReachSq = mineReachValue * mineReachValue;
      double enemyReachSq = enemyReachValue * enemyReachValue;
      double myX = mc.thePlayer.posX;
      double myZ = mc.thePlayer.posZ;
      Vec3 serverPos = usePing ? this.getServerPosition(mc.thePlayer) : null;
      double serverCheckX = serverPos != null ? serverPos.xCoord : myX;
      double serverCheckZ = serverPos != null ? serverPos.zCoord : myZ;

      for (int i = 0; i < enemyCount; i++) {
         EntityLivingBase enemy = this.enemies.get(i);
         double meDx = myX - enemy.posX;
         double meDz = myZ - enemy.posZ;
         this.meCanHitFlags[i] = meDx * meDx + meDz * meDz <= meReachSq;
         double enemyDx = enemy.posX - serverCheckX;
         double enemyDz = enemy.posZ - serverCheckZ;
         this.enemyCanHitFlags[i] = enemyDx * enemyDx + enemyDz * enemyDz <= enemyReachSq;
      }

      int baseColor = this.color.getColorInt((byte)0);
      int enemyHitColor = this.enemyCanHitColor.getColorInt((byte)0);
      int meHitColor = this.iCanHitColor.getColorInt((byte)0);
      int bothHitColor = this.bothCanHitColor.getColorInt((byte)0);

      double playerX = mc.thePlayer.lastTickPosX + (mc.thePlayer.posX - mc.thePlayer.lastTickPosX) * (double)renderPartialTicks - renderX;
      double playerY = mc.thePlayer.lastTickPosY + (mc.thePlayer.posY - mc.thePlayer.lastTickPosY) * (double)renderPartialTicks - renderY;
      double playerZ = mc.thePlayer.lastTickPosZ + (mc.thePlayer.posZ - mc.thePlayer.lastTickPosZ) * (double)renderPartialTicks - renderZ;

      RenderUtil.begin3DRender();
      if (!this.throughWalls.getValue()) {
         GlStateManager.enableDepth();
      }

      if (drawMine) {
         boolean mineICanHit = RadiusMineInRangeOption.I_CAN_HIT.isSelected();
         boolean mineEnemyCanHit = RadiusMineInRangeOption.ENEMY_CAN_HIT.isSelected();
         boolean mineEnemyOnly = RadiusMineInRangeOption.ENEMY_ONLY.isSelected();
         boolean mineBothCanHit = RadiusMineInRangeOption.BOTH_CAN_HIT.isSelected();
         int mineColor = baseColor;

         for (int i = 0; i < enemyCount; i++) {
            boolean meCanHit = this.meCanHitFlags[i];
            boolean enemyCanHit = this.enemyCanHitFlags[i];
            if (this.matchesOptions(meCanHit, enemyCanHit, mineICanHit, mineEnemyCanHit, mineEnemyOnly, mineBothCanHit)) {
               mineColor = this.getOptionColor(
                  meCanHit, enemyCanHit, mineEnemyCanHit, mineBothCanHit, enemyHitColor, meHitColor, bothHitColor
               );
               break;
            }
         }

         CircleRenderer.drawCircle(
            playerX,
            playerY + yOffset,
            playerZ,
            mineReachValue,
            segmentsValue,
            width,
            mineColor,
            fillValue,
            ColorUtil.scaleAlpha(mineColor, 0.3F)
         );
      }

      if (drawEnemy) {
         boolean enemyICanHit = RadiusEnemyInRangeOption.I_CAN_HIT.isSelected();
         boolean enemyCanHitOption = RadiusEnemyInRangeOption.ENEMY_CAN_HIT.isSelected();
         boolean enemyEnemyOnly = RadiusEnemyInRangeOption.ENEMY_ONLY.isSelected();
         boolean enemyBothCanHit = RadiusEnemyInRangeOption.BOTH_CAN_HIT.isSelected();

         for (int i = 0; i < enemyCount; i++) {
            EntityLivingBase enemy = this.enemies.get(i);
            double enemyX = enemy.lastTickPosX + (enemy.posX - enemy.lastTickPosX) * (double)renderPartialTicks - renderX;
            double enemyY = enemy.lastTickPosY + (enemy.posY - enemy.lastTickPosY) * (double)renderPartialTicks - renderY;
            double enemyZ = enemy.lastTickPosZ + (enemy.posZ - enemy.lastTickPosZ) * (double)renderPartialTicks - renderZ;
            boolean meCanHit = this.meCanHitFlags[i];
            boolean enemyCanHit = this.enemyCanHitFlags[i];
            int enemyColor = baseColor;
            if (this.matchesOptions(meCanHit, enemyCanHit, enemyICanHit, enemyCanHitOption, enemyEnemyOnly, enemyBothCanHit)) {
               enemyColor = this.getOptionColor(
                  meCanHit, enemyCanHit, enemyCanHitOption, enemyBothCanHit, enemyHitColor, meHitColor, bothHitColor
               );
            }

            CircleRenderer.drawCircle(
               enemyX,
               enemyY + yOffset,
               enemyZ,
               enemyReachValue,
               segmentsValue,
               width,
               enemyColor,
               fillValue,
               ColorUtil.scaleAlpha(enemyColor, 0.3F)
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

   private boolean matchesOptions(
      boolean meCanHit, boolean enemyCanHit, boolean showMe, boolean showEnemy, boolean showEnemyOnly, boolean showBoth
   ) {
      if (showBoth && meCanHit && enemyCanHit) {
         return true;
      }

      if (showEnemy && enemyCanHit) {
         return true;
      }

      if (showEnemyOnly && enemyCanHit && !meCanHit) {
         return true;
      }

      return showMe && meCanHit;
   }

   private int getOptionColor(boolean meCanHit, boolean enemyCanHit, boolean showEnemy, boolean showBoth, int enemyColor, int meColor, int bothColor) {
      if (showBoth && meCanHit && enemyCanHit) {
         return bothColor;
      }

      if (meCanHit && enemyCanHit) {
         return showEnemy ? enemyColor : meColor;
      }

      return enemyCanHit ? enemyColor : meColor;
   }

   private Vec3 getServerPosition(EntityLivingBase player) {
      if (!(player instanceof EntityPlayer)) {
         return null;
      }

      int pingMs = this.getPingMs(player);
      if (pingMs <= 0 || player.positionHistory == null || player.positionHistory.size() <= 1) {
         return null;
      }

      int lagTicks = MathHelper.clamp_int((int)Math.round((double)pingMs / 100.0), 0, 22);
      if (lagTicks <= 0) {
         return null;
      }

      Object pos = player.positionHistory.getFromEnd(Math.min(lagTicks, player.positionHistory.size() - 1));
      return pos instanceof Vec3 ? (Vec3)pos : null;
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

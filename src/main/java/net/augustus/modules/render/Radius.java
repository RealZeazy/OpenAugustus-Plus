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
import net.augustus.utils.render.CircleRenderer;
import net.augustus.utils.render.ColorUtil;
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
   public final DoubleValue range;
   public final SettingGroup enemyGroup;
   public final BooleanValue enemyCircle;
   public final DoubleValue enemyRadius;
   public final DoubleValue enemyThickness;
   public final BooleanValue enemyFill;
   public final ColorSetting enemyColor;
   public final ColorSetting enemyInsideColor;
   public final SettingGroup mineGroup;
   public final BooleanValue mineCircle;
   public final DoubleValue mineRadius;
   public final DoubleValue mineThickness;
   public final BooleanValue mineFill;
   public final ColorSetting mineColor;
   public final ColorSetting mineInsideColor;
   public final SettingGroup renderGroup;
   public final DoubleValue segments;
   public final DoubleValue height;
   public final BooleanValue throughWalls;
   private final List<EntityLivingBase> enemies;

   public Radius() {
      super("Radius", "Radius", new Color(86, 156, 255), Categorys.RENDER);
      this.enemies = new ArrayList<>();
      this.targetsGroup = new SettingGroup(this, "Targets", true);
      this.players = new BooleanValue(this, "Players", true, this.targetsGroup);
      this.mobs = new BooleanValue(this, "Mobs", true, this.targetsGroup);
      this.invisible = new BooleanValue(this, "Invisible", false, this.targetsGroup);
      this.onlyTarget = new BooleanValue(this, "OnlyTarget", false, this.targetsGroup);
      this.range = new DoubleValue(this, "Range", 24.0, 4.0, 64.0, 1, this.targetsGroup);

      this.enemyGroup = new SettingGroup(this, "Enemy", true);
      this.enemyCircle = new BooleanValue(this, "EnemyCircle", true, this.enemyGroup);
      this.enemyRadius = new DoubleValue(this, "EnemyRadius", 3.0, 0.5, 8.0, 2, this.enemyGroup).visibleWhen(() -> this.enemyCircle.getValue());
      this.enemyThickness = new DoubleValue(this, "EnemyThickness", 2.0, 1.0, 6.0, 1, this.enemyGroup).visibleWhen(() -> this.enemyCircle.getValue());
      this.enemyFill = (BooleanValue)new BooleanValue(this, "EnemyFill", false, this.enemyGroup).withVisibility(() -> this.enemyCircle.getValue());
      this.enemyColor = (ColorSetting)new ColorSetting(this, "EnemyColor", new Color(80, 170, 255, 170), this.enemyGroup).withVisibility(() -> this.enemyCircle.getValue());
      this.enemyInsideColor = (ColorSetting)new ColorSetting(this, "EnemyInsideColor", new Color(255, 60, 60, 220), this.enemyGroup)
         .withVisibility(() -> this.enemyCircle.getValue());

      this.mineGroup = new SettingGroup(this, "Mine", true);
      this.mineCircle = new BooleanValue(this, "MineCircle", true, this.mineGroup);
      this.mineRadius = new DoubleValue(this, "MineRadius", 3.0, 0.5, 8.0, 2, this.mineGroup).visibleWhen(() -> this.mineCircle.getValue());
      this.mineThickness = new DoubleValue(this, "MineThickness", 2.0, 1.0, 6.0, 1, this.mineGroup).visibleWhen(() -> this.mineCircle.getValue());
      this.mineFill = (BooleanValue)new BooleanValue(this, "MineFill", false, this.mineGroup).withVisibility(() -> this.mineCircle.getValue());
      this.mineColor = (ColorSetting)new ColorSetting(this, "MineColor", new Color(70, 220, 140, 170), this.mineGroup).withVisibility(() -> this.mineCircle.getValue());
      this.mineInsideColor = (ColorSetting)new ColorSetting(this, "MineInsideColor", new Color(255, 180, 60, 220), this.mineGroup)
         .withVisibility(() -> this.mineCircle.getValue());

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

      int enemyOutside = this.enemyColor.getColorInt((byte)0);
      int enemyInside = this.enemyInsideColor.getColorInt((byte)0);
      int mineOutside = this.mineColor.getColorInt((byte)0);
      int mineInside = this.mineInsideColor.getColorInt((byte)0);
      double enemyRadiusValue = this.enemyRadius.getValue();
      double mineRadiusValue = this.mineRadius.getValue();
      double enemyRadiusSq = enemyRadiusValue * enemyRadiusValue;
      double mineRadiusSq = mineRadiusValue * mineRadiusValue;
      int segmentsValue = (int)Math.round(this.segments.getValue());
      boolean fillEnemy = this.enemyFill.getValue();
      boolean fillMine = this.mineFill.getValue();
      float enemyWidth = (float)this.enemyThickness.getValue();
      float mineWidth = (float)this.mineThickness.getValue();
      double yOffset = this.height.getValue();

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

      double playerX = mc.thePlayer.lastTickPosX + (mc.thePlayer.posX - mc.thePlayer.lastTickPosX) * (double)renderPartialTicks - renderX;
      double playerY = mc.thePlayer.lastTickPosY + (mc.thePlayer.posY - mc.thePlayer.lastTickPosY) * (double)renderPartialTicks - renderY;
      double playerZ = mc.thePlayer.lastTickPosZ + (mc.thePlayer.posZ - mc.thePlayer.lastTickPosZ) * (double)renderPartialTicks - renderZ;

      RenderUtil.begin3DRender();
      if (!this.throughWalls.getValue()) {
         GlStateManager.enableDepth();
      }

      if (drawMine) {
         boolean inside = false;
         for (int i = 0; i < this.enemies.size(); i++) {
            EntityLivingBase enemy = this.enemies.get(i);
            double dx = mc.thePlayer.posX - enemy.posX;
            double dz = mc.thePlayer.posZ - enemy.posZ;
            if (dx * dx + dz * dz <= mineRadiusSq) {
               inside = true;
               break;
            }
         }

         int color = inside ? mineInside : mineOutside;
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
         for (int i = 0; i < this.enemies.size(); i++) {
            EntityLivingBase enemy = this.enemies.get(i);
            double enemyX = enemy.lastTickPosX + (enemy.posX - enemy.lastTickPosX) * (double)renderPartialTicks - renderX;
            double enemyY = enemy.lastTickPosY + (enemy.posY - enemy.lastTickPosY) * (double)renderPartialTicks - renderY;
            double enemyZ = enemy.lastTickPosZ + (enemy.posZ - enemy.lastTickPosZ) * (double)renderPartialTicks - renderZ;
            double dx = mc.thePlayer.posX - enemy.posX;
            double dz = mc.thePlayer.posZ - enemy.posZ;
            boolean inside = dx * dx + dz * dz <= enemyRadiusSq;
            int color = inside ? enemyInside : enemyOutside;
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
      } else if (!this.mobs.getValue() || living instanceof EntityArmorStand) {
         return false;
      }

      return mc.thePlayer.getDistanceToEntity(living) <= this.range.getValue();
   }
}

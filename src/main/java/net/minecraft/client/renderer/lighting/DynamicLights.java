package net.minecraft.client.renderer.lighting;

import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.chunk.CompiledChunk;
import net.minecraft.client.renderer.chunk.RenderChunk;
import net.minecraft.client.renderer.lighting.LightSectionIndex.Light;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.item.EntityItem;
import net.minecraft.entity.item.EntityTNTPrimed;
import net.minecraft.entity.monster.EntityBlaze;
import net.minecraft.entity.monster.EntityCreeper;
import net.minecraft.entity.monster.EntityMagmaCube;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.projectile.EntityFireball;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.util.BlockPos;
import net.minecraft.util.MathHelper;

public final class DynamicLights {
   private static final long UPDATE_NANOS = 50000000L;
   private static final long FAST_NANOS = 500000000L;
   private static final IdentityHashMap<Entity, Emitter> emitters = new IdentityHashMap<>();
   private static final LongOpenHashSet dirty = new LongOpenHashSet();
   private static final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();
   private static volatile LightSectionIndex index = LightSectionIndex.EMPTY;
   private static long lastUpdate;

   private DynamicLights() {
   }

   public static int getCount() {
      return index.size;
   }

   public static int getCombinedLight(int x, int y, int z, int packed) {
      LightSectionIndex snapshot = index;
      return snapshot.size == 0 ? packed : snapshot.combine(x, y, z, packed, VideoSettings.current().ofClearWater);
   }

   public static int getCombinedLight(Entity entity, int packed) {
      int light = emission(entity) * 16;
      return light > (packed & 255) ? packed & ~255 | light : packed;
   }

   public static synchronized void update(RenderGlobal renderer) {
      long now = System.nanoTime();
      if (lastUpdate != 0 && now - lastUpdate < UPDATE_NANOS) {
         return;
      }
      WorldClient world = renderer.getTheWorld();
      if (world == null) {
         clear();
         return;
      }

      lastUpdate = now;
      boolean fast = VideoSettings.isDynamicLightsFast();
      List<?> entities = world.getLoadedEntityList();
      for (int i = 0; i < entities.size(); i++) {
         Entity entity = (Entity)entities.get(i);
         int level = emission(entity);
         if (level == 0) {
            continue;
         }
         Emitter emitter = emitters.get(entity);
         if (emitter == null) {
            emitter = new Emitter(entity);
            emitters.put(entity, emitter);
         }
         emitter.seen = now;
         if (!fast || emitter.light == null || now - emitter.checked >= FAST_NANOS) {
            emitter.checked = now;
            emitter.sample(world, entity, level);
         }
      }

      Iterator<Emitter> iterator = emitters.values().iterator();
      while (iterator.hasNext()) {
         Emitter emitter = iterator.next();
         if (emitter.seen != now) {
            emitter.light.markSections(dirty);
            iterator.remove();
         }
      }
      publish(renderer);
   }

   public static synchronized void entityRemoved(Entity entity, RenderGlobal renderer) {
      Emitter emitter = emitters.remove(entity);
      if (emitter != null) {
         emitter.light.markSections(dirty);
         publish(renderer);
      }
   }

   public static synchronized void removeLights(RenderGlobal renderer) {
      for (Emitter emitter : emitters.values()) {
         emitter.light.markSections(dirty);
      }
      emitters.clear();
      lastUpdate = 0;
      publish(renderer);
   }

   public static synchronized void clear() {
      emitters.clear();
      dirty.clear();
      index = LightSectionIndex.EMPTY;
      lastUpdate = 0;
   }

   private static void publish(RenderGlobal renderer) {
      if (dirty.isEmpty()) {
         return;
      }
      if (emitters.isEmpty()) {
         index = LightSectionIndex.EMPTY;
      } else {
         Light[] lights = new Light[emitters.size()];
         int offset = 0;
         for (Emitter emitter : emitters.values()) {
            lights[offset++] = emitter.light;
         }
         index = new LightSectionIndex(lights);
      }

      // Publish before scheduling rebuilds: workers never read live entities.
      LongIterator sections = dirty.iterator();
      while (sections.hasNext()) {
         long key = sections.nextLong();
         cursor.set(LightSectionIndex.sectionX(key) << 4, LightSectionIndex.sectionY(key) << 4, LightSectionIndex.sectionZ(key) << 4);
         RenderChunk chunk = renderer.getRenderChunk(cursor);
         if (chunk != null && chunk.getPosition().equals(cursor)) {
            CompiledChunk mesh = chunk.getCompiledChunk();
            if (mesh != null && !mesh.isEmpty()) {
               chunk.setNeedsUpdate(true);
            }
         }
      }
      dirty.clear();
   }

   private static int emission(Entity entity) {
      if (entity == null || entity == Minecraft.getMinecraft().getRenderViewEntity() && !VideoSettings.isDynamicHandLight()) {
         return 0;
      }
      if (entity instanceof EntityPlayer && ((EntityPlayer)entity).isSpectator()) {
         return 0;
      }
      if (entity.isBurning() || entity instanceof EntityFireball || entity instanceof EntityTNTPrimed) {
         return 15;
      }
      if (entity instanceof EntityBlaze) {
         return ((EntityBlaze)entity).isCharged() ? 15 : 10;
      }
      if (entity instanceof EntityMagmaCube) {
         return ((EntityMagmaCube)entity).squishFactor > 0.6 ? 13 : 8;
      }
      if (entity instanceof EntityCreeper && ((EntityCreeper)entity).getCreeperFlashIntensity(0.0F) > 0.001) {
         return 15;
      }
      if (entity instanceof EntityLivingBase) {
         EntityLivingBase living = (EntityLivingBase)entity;
         return Math.max(emission(living.getHeldItem()), emission(living.getEquipmentInSlot(4)));
      }
      if (entity instanceof EntityItem) {
         return emission(entity.getDataWatcher().getWatchableObjectItemStack(10));
      }
      return 0;
   }

   private static int emission(ItemStack stack) {
      if (stack == null) {
         return 0;
      }
      Item item = stack.getItem();
      if (item instanceof ItemBlock) {
         Block block = ((ItemBlock)item).getBlock();
         return block == null ? 0 : block.getLightValue();
      }
      if (item == Items.lava_bucket) {
         return Blocks.lava.getLightValue();
      }
      if (item == Items.blaze_rod || item == Items.blaze_powder) {
         return 10;
      }
      if (item == Items.glowstone_dust || item == Items.prismarine_crystals || item == Items.magma_cream) {
         return 8;
      }
      return item == Items.nether_star ? Blocks.beacon.getLightValue() / 2 : 0;
   }

   private static final class Emitter {
      final double eyeHeight;
      long seen;
      long checked;
      Light light;

      Emitter(Entity entity) {
         this.eyeHeight = entity.getEyeHeight();
      }

      void sample(WorldClient world, Entity entity, int level) {
         double x = entity.posX - 0.5;
         double y = entity.posY - 0.5 + this.eyeHeight;
         double z = entity.posZ - 0.5;
         if (this.light != null) {
            if (this.light.level == level && Math.abs(x - this.light.x) <= 0.1 && Math.abs(y - this.light.y) <= 0.1
               && Math.abs(z - this.light.z) <= 0.1) {
               return;
            }
            this.light.markSections(dirty);
         }
         cursor.set(MathHelper.floor_double(x), MathHelper.floor_double(y), MathHelper.floor_double(z));
         boolean underwater = world.getBlockState(cursor).getBlock() == Blocks.water;
         this.light = new Light(x, y, z, level, underwater);
         this.light.markSections(dirty);
      }
   }
}

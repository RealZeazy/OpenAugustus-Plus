package net.minecraft.client.renderer.texture;

import net.minecraft.client.resources.PackValues;
import net.minecraft.client.resources.util.TileEntityUtils;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.BlockPos;
import net.minecraft.world.biome.BiomeGenBase;

public class RandomTileEntity implements IRandomEntity {
   private TileEntity tileEntity;

   public void setTileEntity(TileEntity tileEntity2) {
      this.tileEntity = tileEntity2;
   }

   @Override
   public BiomeGenBase getSpawnBiome() {
      return this.tileEntity.getWorldObj().getBiomeGenForCoords(this.tileEntity.getPos());
   }

   public TileEntity getTileEntity() {
      return this.tileEntity;
   }

   @Override
   public int getId() {
      return PackValues.getRandom(this.tileEntity.getPos(), this.tileEntity.getBlockMetadata());
   }

   @Override
   public int getHealth() {
      return -1;
   }

   @Override
   public int getMaxHealth() {
      return -1;
   }

   @Override
   public String getName() {
      return TileEntityUtils.getTileEntityName(this.tileEntity);
   }

   @Override
   public BlockPos getSpawnPosition() {
      return this.tileEntity.getPos();
   }
}

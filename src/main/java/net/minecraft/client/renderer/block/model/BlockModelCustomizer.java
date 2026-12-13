package net.minecraft.client.renderer.block.model;

import com.google.common.collect.ImmutableList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.BlockRenderContext;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.settings.VideoSettings;
import net.minecraft.util.BlockPos;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.EnumWorldBlockLayer;
import net.minecraft.world.IBlockAccess;

public class BlockModelCustomizer {
   private static final List NO_QUADS = ImmutableList.of();

   public static List getRenderQuads(List list, IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing facing, EnumWorldBlockLayer enumWorldBlockLayer, long l, BlockRenderContext renderEnv) {
      if (facing != null) {
         if (renderEnv.isSmartLeaves() && SmartLeaves.isSameLeaves(world.getBlockState(pos.offset(facing)), state)) {
            return NO_QUADS;
         }

         if (!renderEnv.isBreakingAnimation2(list) && VideoSettings.isBetterGrass()) {
            list = BetterGrass.getFaceQuads(world, state, pos, facing, list);
         }
      }

      List output = null;
      for (int i = 0; i < list.size(); i++) {
         BakedQuad original = (BakedQuad)list.get(i);
         BakedQuad[] result = getRenderQuads(original, world, state, pos, facing, l, renderEnv);
         if (output == null && (result.length != 1 || result[0] != original)) {
            output = renderEnv.getListQuadsCustomizer();
            output.clear();
            for (int j = 0; j < i; j++) {
               output.add(list.get(j));
            }
         }
         for (BakedQuad quad : result) {
            if (output != null) {
               output.add(quad);
            }
            BakedQuad emissive = quad.getQuadEmissive();
            if (emissive != null) {
               renderEnv.getListQuadsOverlay(getOverlayLayer(enumWorldBlockLayer)).addQuad(emissive, state);
               renderEnv.setOverlaysRendered(true);
            }
         }
      }
      return output == null ? list : output;
   }

   public static IBakedModel getRenderModel(IBakedModel bakedModel, IBlockState state, BlockRenderContext renderEnv) {
      if (renderEnv.isSmartLeaves()) {
         bakedModel = SmartLeaves.getLeavesModel(bakedModel, state);
      }

      return bakedModel;
   }

   private static EnumWorldBlockLayer getOverlayLayer(EnumWorldBlockLayer enumWorldBlockLayer) {
      return enumWorldBlockLayer != null && enumWorldBlockLayer != EnumWorldBlockLayer.SOLID ? enumWorldBlockLayer : EnumWorldBlockLayer.CUTOUT_MIPPED;
   }

   private static BakedQuad[] getRenderQuads(BakedQuad bakedQuad, IBlockAccess world, IBlockState state, BlockPos pos, EnumFacing facing, long l, BlockRenderContext renderEnv) {
      if (renderEnv.isBreakingAnimation(bakedQuad)) {
         return renderEnv.getArrayQuadsCtm(bakedQuad);
      } else {
         BakedQuad bakedQuad2 = bakedQuad;
         if (VideoSettings.isConnectedTextures()) {
            BakedQuad[] connectedTexture = ConnectedTextures.getConnectedTexture(world, state, pos, bakedQuad, renderEnv);
            if (connectedTexture.length != 1 || connectedTexture[0] != bakedQuad) {
               return connectedTexture;
            }
         }

         if (VideoSettings.current().ofNaturalTextures) {
            bakedQuad = NaturalTextures.getNaturalTexture(pos, bakedQuad);
            if (bakedQuad != bakedQuad2) {
               return renderEnv.getArrayQuadsCtm(bakedQuad);
            }
         }

         return renderEnv.getArrayQuadsCtm(bakedQuad);
      }
   }
}

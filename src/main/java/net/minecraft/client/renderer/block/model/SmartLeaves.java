package net.minecraft.client.renderer.block.model;

import net.minecraft.client.settings.VideoSettings;
import net.minecraft.client.resources.RenderResources;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.Minecraft;
import net.minecraft.block.BlockPlanks;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.Block;
import net.minecraft.block.BlockNewLeaf;
import net.minecraft.block.BlockOldLeaf;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.IBakedModel;
import net.minecraft.client.resources.model.ModelManager;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ResourceLocation;

public class SmartLeaves {
   private static final String[] WOODS = {"acacia", "birch", "dark_oak", "jungle", "oak", "spruce"};
   private static volatile java.util.IdentityHashMap<List, IBakedModel> doubleSided = new java.util.IdentityHashMap<>();

   private static IBakedModel getModelDoubleFace(IBakedModel bakedModel) {
      if (bakedModel == null) {
         return null;
      } else if (bakedModel.getGeneralQuads().size() > 0) {
         RenderLog.warn("SmartLeaves: Model is not cube, general quads: " + bakedModel.getGeneralQuads().size() + ", model: " + bakedModel);
         return bakedModel;
      } else {
         EnumFacing[] values = EnumFacing.VALUES;

         for (int i = 0; i < values.length; i++) {
            EnumFacing facing = values[i];
            List faceQuads = bakedModel.getFaceQuads(facing);
            if (faceQuads.size() != 1) {
               RenderLog.warn("SmartLeaves: Model is not cube, side: " + facing + ", quads: " + faceQuads.size() + ", model: " + bakedModel);
               return bakedModel;
            }
         }

         IBakedModel bakedModel2 = ModelUtils.duplicateModel(bakedModel);
         for (EnumFacing side : values) {
            List quads = bakedModel2.getFaceQuads(side);
            BakedQuad front = (BakedQuad)quads.get(0);
            int[] vertices = front.getVertexData();
            int stride = vertices.length / 4;
            int[] reversed = new int[vertices.length];
            for (int i = 0; i < 4; i++) {
               System.arraycopy(vertices, stride * i, reversed, (3 - i) * stride, stride);
            }
            quads.add(new BakedQuad(reversed, front.getTintIndex(), front.getFace(), front.getSprite()));
         }
         return bakedModel2;
      }
   }

   public static void updateLeavesModels() {
      java.util.IdentityHashMap<List, IBakedModel> models = new java.util.IdentityHashMap<>();
      ArrayList<String> names = new ArrayList<>();
      for (String wood : WOODS) {
         IBakedModel source = getModelCull(wood, names);
         if (source != null) {
            models.put(source.getGeneralQuads(), getModelDoubleFace(source));
         }
      }
      doubleSided = models;
   }

   public static boolean isSameLeaves(IBlockState state, IBlockState state2) {
      if (state == state2) {
         return true;
      } else {
         Block block = state.getBlock();
         return block != state2.getBlock()
            ? false
            : (
               block instanceof BlockOldLeaf
                  ? ((BlockPlanks.EnumType)state.getValue(BlockOldLeaf.VARIANT)).equals(state2.getValue(BlockOldLeaf.VARIANT))
                  : (
                     block instanceof BlockNewLeaf
                        ? ((BlockPlanks.EnumType)state.getValue(BlockNewLeaf.VARIANT)).equals(state2.getValue(BlockNewLeaf.VARIANT))
                        : false
                  )
            );
      }
   }

   public static IBakedModel getLeavesModel(IBakedModel bakedModel, IBlockState state) {
      if (!VideoSettings.isTreesSmart()) {
         return bakedModel;
      }
      IBakedModel model = doubleSided.get(bakedModel.getGeneralQuads());
      return model != null ? model : bakedModel;
   }

   public static IBakedModel getModelCull(String str, List list) {
      ModelManager modelManager = Minecraft.getMinecraft().getRenderItem().modelManager;
      if (modelManager == null) {
         return null;
      } else {
         if (RenderResources.getDefiningResourcePack(new ResourceLocation("blockstates/" + str + "_leaves.json")) != RenderResources.getDefaultResourcePack()) {
            return null;
         } else {
            if (RenderResources.getDefiningResourcePack(new ResourceLocation("models/block/" + str + "_leaves.json")) != RenderResources.getDefaultResourcePack()) {
               return null;
            } else {
               IBakedModel model = modelManager.getModel(new ModelResourceLocation(str + "_leaves", "normal"));
               if (model != null && model != modelManager.getMissingModel()) {
                  List generalQuads = model.getGeneralQuads();
                  if (generalQuads.size() == 0) {
                     return model;
                  } else if (generalQuads.size() != 6) {
                     return null;
                  } else {
                     int seen = 0;
                     for (Object obj : generalQuads) {
                        EnumFacing side = ((BakedQuad)obj).getFace();
                        int bit = 1 << side.ordinal();
                        if ((seen & bit) != 0 || !model.getFaceQuads(side).isEmpty()) {
                           return null;
                        }
                        seen |= bit;
                     }
                     for (Object obj : generalQuads) {
                        BakedQuad quad = (BakedQuad)obj;
                        model.getFaceQuads(quad.getFace()).add(quad);
                     }
                     generalQuads.clear();
                     list.add(str + "_leaves");
                     return model;
                  }
               } else {
                  return null;
               }
            }
         }
      }
   }
}

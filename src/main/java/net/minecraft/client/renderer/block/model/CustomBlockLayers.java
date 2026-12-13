package net.minecraft.client.renderer.block.model;

import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import net.minecraft.block.state.BlockStateBase;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.RenderLog;
import net.minecraft.client.renderer.shader.BlockAliases;
import net.minecraft.client.renderer.shader.ShaderPipeline;
import net.minecraft.client.resources.ResUtils;
import net.minecraft.client.resources.rules.ConnectedParser;
import net.minecraft.client.resources.rules.MatchBlock;
import net.minecraft.client.resources.util.PropertiesOrdered;
import net.minecraft.util.EnumWorldBlockLayer;

public class CustomBlockLayers {
   private static volatile EnumWorldBlockLayer[] renderLayers;
   public static boolean active = false;

   private static void readLayers(String str, Properties properties, List list) {
      RenderLog.debug("CustomBlockLayers: " + str);
      readLayer("solid", EnumWorldBlockLayer.SOLID, properties, list);
      readLayer("cutout", EnumWorldBlockLayer.CUTOUT, properties, list);
      readLayer("cutout_mipped", EnumWorldBlockLayer.CUTOUT_MIPPED, properties, list);
      readLayer("translucent", EnumWorldBlockLayer.TRANSLUCENT, properties, list);
   }

   private static void readLayer(String str, EnumWorldBlockLayer enumWorldBlockLayer, Properties properties, List list) {
      String property = properties.getProperty("layer." + str);
      if (property != null) {
         MatchBlock[] matchBlocks = new ConnectedParser("CustomBlockLayers").parseMatchBlocks(property);
         if (matchBlocks != null) {
            for (int i = 0; i < matchBlocks.length; i++) {
               int blockId = matchBlocks[i].getBlockId();
               if (blockId > 0) {
                  while (list.size() < blockId + 1) {
                     list.add(null);
                  }

                  if (list.get(blockId) != null) {
                     RenderLog.warn("CustomBlockLayers: Block layer is already set, block: " + blockId + ", layer: " + str);
                  }

                  list.set(blockId, enumWorldBlockLayer);
               }
            }
         }
      }
   }

   public static EnumWorldBlockLayer getRenderLayer(IBlockState state) {
      EnumWorldBlockLayer[] table = renderLayers;
      if (table == null) {
         return null;
      } else if (state.getBlock().isOpaqueCube()) {
         return null;
      } else if (!(state instanceof BlockStateBase)) {
         return null;
      } else {
         int blockId = ((BlockStateBase)state).getBlockId();
         return blockId > 0 && blockId < table.length ? table[blockId] : null;
      }
   }

   public static boolean isActive() {
      return active;
   }

   public static void update() {
      ArrayList list = new ArrayList();
      String str = "optifine/block.properties";
      Properties properties = ResUtils.readProperties(str, "CustomBlockLayers");
      if (properties != null) {
         readLayers(str, properties, list);
      }

      if (ShaderPipeline.shaderPackLoaded) {
         PropertiesOrdered blockLayerProperties = BlockAliases.getBlockLayerProperties();
         if (blockLayerProperties != null) {
            readLayers("shaders/block.properties", blockLayerProperties, list);
         }
      }

      renderLayers = list.isEmpty() ? null : (EnumWorldBlockLayer[])list.toArray(new EnumWorldBlockLayer[list.size()]);
      active = renderLayers != null;
   }
}
